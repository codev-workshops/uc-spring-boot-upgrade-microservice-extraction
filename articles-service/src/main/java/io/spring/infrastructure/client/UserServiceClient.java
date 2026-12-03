package io.spring.infrastructure.client;

import static io.spring.infrastructure.client.UserServiceClientConfig.USER_SERVICE_WEB_CLIENT;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import io.github.resilience4j.timelimiter.annotation.TimeLimiter;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

/**
 * Calls the monolith's {@code /internal/v1/users} API. Every call is wrapped in a circuit breaker,
 * retry and time limiter named {@value #USER_SERVICE}; read fallbacks degrade to empty results.
 */
@Slf4j
@Component
public class UserServiceClient {
  public static final String USER_SERVICE = "userService";
  static final String USERS_PATH = "/internal/v1/users";

  private final WebClient webClient;

  public UserServiceClient(@Qualifier(USER_SERVICE_WEB_CLIENT) WebClient webClient) {
    this.webClient = webClient;
  }

  @CircuitBreaker(name = USER_SERVICE, fallbackMethod = "findProfilesFallback")
  @Retry(name = USER_SERVICE)
  @TimeLimiter(name = USER_SERVICE)
  public Mono<List<UserProfile>> findProfiles(Collection<String> ids, String viewerId) {
    if (ids == null || ids.isEmpty()) {
      return Mono.just(Collections.emptyList());
    }
    String authorization = currentAuthorization();
    return webClient
        .get()
        .uri(
            builder -> {
              builder.path(USERS_PATH).queryParam("ids", String.join(",", ids));
              if (viewerId != null) {
                builder.queryParam("viewerId", viewerId);
              }
              return builder.build();
            })
        .headers(headers -> propagate(headers, authorization))
        .exchangeToMono(response -> handle(response, UserProfilesResponse.class))
        .map(UserProfilesResponse::getUsers)
        .defaultIfEmpty(Collections.emptyList());
  }

  @CircuitBreaker(name = USER_SERVICE, fallbackMethod = "findFollowedUserIdsFallback")
  @Retry(name = USER_SERVICE)
  @TimeLimiter(name = USER_SERVICE)
  public Mono<List<String>> findFollowedUserIds(String userId) {
    String authorization = currentAuthorization();
    return webClient
        .get()
        .uri(USERS_PATH + "/{id}/followed-users", userId)
        .headers(headers -> propagate(headers, authorization))
        .exchangeToMono(response -> handle(response, FollowedUsersResponse.class))
        .map(FollowedUsersResponse::getUserIds)
        .defaultIfEmpty(Collections.emptyList());
  }

  /** Emits nothing when the username is unknown (404) or the user service is unavailable. */
  @CircuitBreaker(name = USER_SERVICE, fallbackMethod = "findByUsernameFallback")
  @Retry(name = USER_SERVICE)
  @TimeLimiter(name = USER_SERVICE)
  public Mono<UserProfile> findByUsername(String username) {
    String authorization = currentAuthorization();
    return webClient
        .get()
        .uri(USERS_PATH + "/by-username/{username}", username)
        .headers(headers -> propagate(headers, authorization))
        .exchangeToMono(response -> handle(response, UserProfileResponse.class))
        .map(UserProfileResponse::getUser);
  }

  private Mono<List<UserProfile>> findProfilesFallback(
      Collection<String> ids, String viewerId, Throwable cause) {
    log.warn("User profiles unavailable, degrading to defaults: {}", cause.toString());
    return Mono.just(Collections.emptyList());
  }

  private Mono<List<String>> findFollowedUserIdsFallback(String userId, Throwable cause) {
    log.warn("Followed users unavailable, degrading to empty feed: {}", cause.toString());
    return Mono.just(Collections.emptyList());
  }

  private Mono<UserProfile> findByUsernameFallback(String username, Throwable cause) {
    log.warn("Username lookup unavailable, degrading to no match: {}", cause.toString());
    return Mono.empty();
  }

  private <T> Mono<T> handle(ClientResponse response, Class<T> type) {
    HttpStatus status = response.statusCode();
    if (status == HttpStatus.NOT_FOUND) {
      return response.releaseBody().then(Mono.empty());
    }
    if (status.is5xxServerError()) {
      return response
          .releaseBody()
          .then(Mono.error(new UserServiceException("user service responded " + status.value())));
    }
    if (status.isError()) {
      return response.createException().flatMap(Mono::error);
    }
    return response.bodyToMono(type);
  }

  private static void propagate(HttpHeaders headers, String authorization) {
    if (authorization != null) {
      headers.set(HttpHeaders.AUTHORIZATION, authorization);
    }
  }

  private static String currentAuthorization() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication != null && authentication.getCredentials() instanceof String) {
      return "Token " + authentication.getCredentials();
    }
    return null;
  }
}
