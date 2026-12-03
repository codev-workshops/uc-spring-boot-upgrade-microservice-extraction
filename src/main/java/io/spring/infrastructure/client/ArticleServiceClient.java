package io.spring.infrastructure.client;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import io.github.resilience4j.timelimiter.annotation.TimeLimiter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

/** Resilient client for articles-service's internal API. */
@Slf4j
@Component
public class ArticleServiceClient {
  public static final String ARTICLE_SERVICE = "articleService";
  static final String EXISTS_PATH = "/internal/v1/articles/exists";

  private final WebClient webClient;

  public ArticleServiceClient(
      @Qualifier(ArticleServiceClientConfig.ARTICLE_SERVICE_WEB_CLIENT) WebClient webClient) {
    this.webClient = webClient;
  }

  /**
   * Emits the article when it exists, completes empty when it does not, and errors with {@link
   * ArticleServiceUnavailableException} when existence cannot be verified (fail closed).
   */
  @CircuitBreaker(name = ARTICLE_SERVICE, fallbackMethod = "findBySlugFallback")
  @Retry(name = ARTICLE_SERVICE)
  @TimeLimiter(name = ARTICLE_SERVICE)
  public Mono<ArticleSummary> findBySlug(String slug) {
    String authorization = currentAuthorization();
    return webClient
        .get()
        .uri(builder -> builder.path(EXISTS_PATH).queryParam("slug", slug).build())
        .headers(
            headers -> {
              if (authorization != null) {
                headers.set(HttpHeaders.AUTHORIZATION, authorization);
              }
            })
        .exchangeToMono(this::handle)
        .filter(ArticleSummary::isExists);
  }

  private Mono<ArticleSummary> findBySlugFallback(String slug, Throwable cause) {
    log.warn("Article existence check failed for {}, failing closed: {}", slug, cause.toString());
    return Mono.error(
        new ArticleServiceUnavailableException("article service is unavailable", cause));
  }

  private Mono<ArticleSummary> handle(ClientResponse response) {
    HttpStatus status = response.statusCode();
    if (status == HttpStatus.NOT_FOUND) {
      return response.releaseBody().then(Mono.empty());
    }
    if (status.is5xxServerError()) {
      return response
          .releaseBody()
          .then(
              Mono.error(
                  new ArticleServiceException("article service responded " + status.value())));
    }
    if (status.isError()) {
      return response.createException().flatMap(Mono::error);
    }
    return response.bodyToMono(ArticleSummary.class);
  }

  private static String currentAuthorization() {
    RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
    if (attributes instanceof ServletRequestAttributes) {
      return ((ServletRequestAttributes) attributes)
          .getRequest()
          .getHeader(HttpHeaders.AUTHORIZATION);
    }
    return null;
  }
}
