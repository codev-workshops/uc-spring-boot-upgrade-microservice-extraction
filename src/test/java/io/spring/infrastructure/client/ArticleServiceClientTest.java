package io.spring.infrastructure.client;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.github.tomakehurst.wiremock.WireMockServer;
import io.spring.api.security.InternalApiTokenFilter;
import java.time.Duration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.reactive.function.client.WebClientResponseException;

/** Raw HTTP mapping of {@link ArticleServiceClient}, without the Resilience4j aspects. */
class ArticleServiceClientTest {
  private static final String TOKEN = "test-internal-token";
  private static final String EXISTS = "/internal/v1/articles/exists";
  private static WireMockServer server;

  private ArticleServiceClient client;

  @BeforeAll
  static void startServer() {
    server = new WireMockServer(options().dynamicPort());
    server.start();
  }

  @AfterAll
  static void stopServer() {
    server.stop();
  }

  @BeforeEach
  void setUp() {
    server.resetAll();
    client =
        new ArticleServiceClient(
            ArticleServiceClientConfig.buildWebClient(
                server.baseUrl(), Duration.ofSeconds(1), Duration.ofSeconds(2), TOKEN));
  }

  @AfterEach
  void clearRequestContext() {
    RequestContextHolder.resetRequestAttributes();
  }

  @Test
  void should_return_article_when_it_exists() {
    server.stubFor(
        get(urlPathEqualTo(EXISTS))
            .withQueryParam("slug", equalTo("how-to"))
            .withHeader(InternalApiTokenFilter.HEADER, equalTo(TOKEN))
            .willReturn(
                okJson(
                    "{\"exists\":true,\"id\":\"a1\",\"slug\":\"how-to\",\"authorId\":\"u1\","
                        + "\"extra\":1}")));

    ArticleSummary summary = client.findBySlug("how-to").block();

    assertEquals("a1", summary.getId());
    assertEquals("u1", summary.getAuthorId());
  }

  @Test
  void should_complete_empty_on_404() {
    server.stubFor(get(urlPathEqualTo(EXISTS)).willReturn(aResponse().withStatus(404)));

    assertNull(client.findBySlug("missing").block());
  }

  @Test
  void should_complete_empty_when_service_reports_not_exists() {
    server.stubFor(get(urlPathEqualTo(EXISTS)).willReturn(okJson("{\"exists\":false}")));

    assertFalse(client.findBySlug("missing").blockOptional().isPresent());
  }

  @Test
  void should_raise_domain_exception_on_5xx() {
    server.stubFor(get(urlPathEqualTo(EXISTS)).willReturn(aResponse().withStatus(503)));

    assertThrows(ArticleServiceException.class, () -> client.findBySlug("s").block());
  }

  @Test
  void should_raise_client_error_on_other_4xx() {
    server.stubFor(get(urlPathEqualTo(EXISTS)).willReturn(aResponse().withStatus(401)));

    assertThrows(WebClientResponseException.class, () -> client.findBySlug("s").block());
  }

  @Test
  void should_propagate_caller_jwt() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader("Authorization", "Token abc.def.ghi");
    RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    server.stubFor(get(urlPathEqualTo(EXISTS)).willReturn(okJson("{\"exists\":true}")));

    client.findBySlug("s").block();

    server.verify(
        getRequestedFor(urlPathEqualTo(EXISTS))
            .withHeader("Authorization", equalTo("Token abc.def.ghi")));
  }

  @Test
  void should_not_send_authorization_without_caller_request() {
    server.stubFor(get(urlPathEqualTo(EXISTS)).willReturn(okJson("{\"exists\":true}")));

    client.findBySlug("s").block();

    assertFalse(server.getAllServeEvents().get(0).getRequest().containsHeader("Authorization"));
  }
}
