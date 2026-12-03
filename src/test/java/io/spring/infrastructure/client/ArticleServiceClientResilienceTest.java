package io.spring.infrastructure.client;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.http.Fault;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import java.util.UUID;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** Circuit breaker, retry, time limiter and the fail-closed fallback through Spring aspects. */
@SpringBootTest(
    properties = {
      "resilience4j.circuitbreaker.instances.articleService.sliding-window-size=3",
      "resilience4j.circuitbreaker.instances.articleService.minimum-number-of-calls=3",
      "resilience4j.circuitbreaker.instances.articleService.wait-duration-in-open-state=1m",
      "resilience4j.circuitbreaker.instances.articleService.automatic-transition-from-open-to-half-open-enabled=false",
      "resilience4j.retry.instances.articleService.max-attempts=2",
      "resilience4j.retry.instances.articleService.wait-duration=10ms",
      "resilience4j.timelimiter.instances.articleService.timeout-duration=300ms"
    })
class ArticleServiceClientResilienceTest {
  private static final String EXISTS = "/internal/v1/articles/exists";
  private static final WireMockServer SERVER = new WireMockServer(options().dynamicPort());

  static {
    SERVER.start();
  }

  @Autowired private ArticleServiceClient client;
  @Autowired private CircuitBreakerRegistry circuitBreakerRegistry;

  private CircuitBreaker circuitBreaker;

  @DynamicPropertySource
  static void properties(DynamicPropertyRegistry registry) {
    registry.add("services.articles.base-url", SERVER::baseUrl);
    registry.add(
        "spring.datasource.url", () -> "jdbc:sqlite:build/resilience-" + UUID.randomUUID() + ".db");
  }

  @AfterAll
  static void stopServer() {
    SERVER.stop();
  }

  @BeforeEach
  void setUp() {
    SERVER.resetAll();
    circuitBreaker = circuitBreakerRegistry.circuitBreaker(ArticleServiceClient.ARTICLE_SERVICE);
    circuitBreaker.reset();
  }

  @Test
  void should_retry_then_fail_closed_on_5xx() {
    SERVER.stubFor(get(urlPathEqualTo(EXISTS)).willReturn(aResponse().withStatus(500)));

    ArticleServiceUnavailableException e =
        assertThrows(
            ArticleServiceUnavailableException.class, () -> client.findBySlug("s").block());

    assertInstanceOf(ArticleServiceException.class, e.getCause());
    SERVER.verify(2, getRequestedFor(urlPathEqualTo(EXISTS)));
    assertEquals(1, circuitBreaker.getMetrics().getNumberOfFailedCalls());
  }

  @Test
  void should_recover_when_retry_succeeds() {
    SERVER.stubFor(
        get(urlPathEqualTo(EXISTS))
            .inScenario("flaky")
            .whenScenarioStateIs("Started")
            .willReturn(aResponse().withStatus(502))
            .willSetStateTo("healthy"));
    SERVER.stubFor(
        get(urlPathEqualTo(EXISTS))
            .inScenario("flaky")
            .whenScenarioStateIs("healthy")
            .willReturn(okJson("{\"exists\":true,\"id\":\"a1\",\"slug\":\"s\"}")));

    assertEquals("a1", client.findBySlug("s").block().getId());
  }

  @Test
  void should_fail_closed_on_timeout() {
    SERVER.stubFor(
        get(urlPathEqualTo(EXISTS)).willReturn(okJson("{\"exists\":true}").withFixedDelay(1000)));

    ArticleServiceUnavailableException e =
        assertThrows(
            ArticleServiceUnavailableException.class, () -> client.findBySlug("s").block());

    assertInstanceOf(TimeoutException.class, e.getCause());
  }

  @Test
  void should_fail_closed_on_connection_reset() {
    SERVER.stubFor(
        get(urlPathEqualTo(EXISTS))
            .willReturn(aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER)));

    assertThrows(ArticleServiceUnavailableException.class, () -> client.findBySlug("s").block());
  }

  @Test
  void should_not_count_404_as_failure() {
    SERVER.stubFor(get(urlPathEqualTo(EXISTS)).willReturn(aResponse().withStatus(404)));

    for (int i = 0; i < 4; i++) {
      client.findBySlug("missing").block();
    }

    assertEquals(CircuitBreaker.State.CLOSED, circuitBreaker.getState());
    assertEquals(0, circuitBreaker.getMetrics().getNumberOfFailedCalls());
  }

  @Test
  void should_open_circuit_after_repeated_failures_and_short_circuit() {
    SERVER.stubFor(get(urlPathEqualTo(EXISTS)).willReturn(aResponse().withStatus(500)));

    for (int i = 0; i < 3; i++) {
      assertThrows(ArticleServiceUnavailableException.class, () -> client.findBySlug("s").block());
    }
    assertEquals(CircuitBreaker.State.OPEN, circuitBreaker.getState());
    SERVER.resetRequests();

    ArticleServiceUnavailableException e =
        assertThrows(
            ArticleServiceUnavailableException.class, () -> client.findBySlug("s").block());

    assertInstanceOf(CallNotPermittedException.class, e.getCause());
    SERVER.verify(0, getRequestedFor(urlPathEqualTo(EXISTS)));
  }

  @Test
  void should_close_circuit_after_successful_half_open_calls() {
    circuitBreaker.transitionToOpenState();
    circuitBreaker.transitionToHalfOpenState();
    SERVER.stubFor(get(urlPathEqualTo(EXISTS)).willReturn(okJson("{\"exists\":true}")));

    client.findBySlug("s").block();
    client.findBySlug("s").block();

    assertEquals(CircuitBreaker.State.CLOSED, circuitBreaker.getState());
  }
}
