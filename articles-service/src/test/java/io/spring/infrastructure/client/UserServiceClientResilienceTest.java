package io.spring.infrastructure.client;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.tomakehurst.wiremock.WireMockServer;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import java.util.Collections;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** Verifies circuit breaker, retry, time limiter and fallbacks wired through the Spring aspects. */
@SpringBootTest(
    properties = {
      "resilience4j.circuitbreaker.instances.userService.sliding-window-size=4",
      "resilience4j.circuitbreaker.instances.userService.minimum-number-of-calls=4",
      "resilience4j.circuitbreaker.instances.userService.wait-duration-in-open-state=1m",
      "resilience4j.circuitbreaker.instances.userService.automatic-transition-from-open-to-half-open-enabled=false",
      "resilience4j.retry.instances.userService.max-attempts=2",
      "resilience4j.retry.instances.userService.wait-duration=10ms",
      "resilience4j.timelimiter.instances.userService.timeout-duration=300ms"
    })
class UserServiceClientResilienceTest {
  private static final WireMockServer SERVER = new WireMockServer(options().dynamicPort());

  static {
    SERVER.start();
  }

  @Autowired private UserServiceClient client;
  @Autowired private CircuitBreakerRegistry circuitBreakerRegistry;

  private CircuitBreaker circuitBreaker;

  @DynamicPropertySource
  static void properties(DynamicPropertyRegistry registry) {
    registry.add("services.users.base-url", SERVER::baseUrl);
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
    circuitBreaker = circuitBreakerRegistry.circuitBreaker(UserServiceClient.USER_SERVICE);
    circuitBreaker.reset();
  }

  @Test
  void should_retry_then_fall_back_to_empty_profiles_on_5xx() {
    SERVER.stubFor(
        get(urlPathEqualTo("/internal/v1/users")).willReturn(aResponse().withStatus(500)));

    assertTrue(client.findProfiles(Collections.singletonList("u1"), null).block().isEmpty());

    SERVER.verify(2, getRequestedFor(urlPathEqualTo("/internal/v1/users")));
    // The circuit breaker wraps the retry, so one exhausted retry sequence is one failed call.
    assertEquals(1, circuitBreaker.getMetrics().getNumberOfFailedCalls());
  }

  @Test
  void should_recover_when_retry_succeeds() {
    SERVER.stubFor(
        get(urlPathEqualTo("/internal/v1/users/u1/followed-users"))
            .inScenario("flaky")
            .whenScenarioStateIs("Started")
            .willReturn(aResponse().withStatus(502))
            .willSetStateTo("recovered"));
    SERVER.stubFor(
        get(urlPathEqualTo("/internal/v1/users/u1/followed-users"))
            .inScenario("flaky")
            .whenScenarioStateIs("recovered")
            .willReturn(okJson("{\"userIds\":[\"u2\"]}")));

    assertEquals(Collections.singletonList("u2"), client.findFollowedUserIds("u1").block());
  }

  @Test
  void should_fall_back_when_call_times_out() {
    SERVER.stubFor(
        get(urlPathMatching("/internal/v1/users/by-username/.*"))
            .willReturn(okJson("{\"user\":{\"id\":\"u1\"}}").withFixedDelay(1500)));

    long start = System.currentTimeMillis();
    assertNull(client.findByUsername("slow").block());
    assertTrue(System.currentTimeMillis() - start < 1500 * 2);
  }

  @Test
  void should_fall_back_on_connection_failure() {
    SERVER.stubFor(
        get(urlPathMatching("/internal/v1/users/.*/followed-users"))
            .willReturn(
                aResponse()
                    .withFault(
                        com.github.tomakehurst.wiremock.http.Fault.CONNECTION_RESET_BY_PEER)));

    assertTrue(client.findFollowedUserIds("u1").block().isEmpty());
  }

  @Test
  void should_open_circuit_after_repeated_failures_and_short_circuit_calls() {
    SERVER.stubFor(
        get(urlPathEqualTo("/internal/v1/users")).willReturn(aResponse().withStatus(500)));

    assertEquals(CircuitBreaker.State.CLOSED, circuitBreaker.getState());
    for (int i = 0; i < 3; i++) {
      client.findProfiles(Collections.singletonList("u1"), null).block();
      assertEquals(CircuitBreaker.State.CLOSED, circuitBreaker.getState());
    }
    client.findProfiles(Collections.singletonList("u1"), null).block();
    assertEquals(CircuitBreaker.State.OPEN, circuitBreaker.getState());

    int callsBefore = SERVER.getAllServeEvents().size();
    assertTrue(client.findProfiles(Collections.singletonList("u1"), null).block().isEmpty());
    assertNull(client.findByUsername("jake").block());
    assertEquals(callsBefore, SERVER.getAllServeEvents().size());
    assertTrue(circuitBreaker.getMetrics().getNumberOfNotPermittedCalls() >= 2);
  }

  @Test
  void should_close_circuit_again_after_successful_half_open_calls() {
    circuitBreaker.transitionToOpenState();
    circuitBreaker.transitionToHalfOpenState();
    SERVER.stubFor(get(urlPathEqualTo("/internal/v1/users")).willReturn(okJson("{\"users\":[]}")));

    client.findProfiles(Collections.singletonList("u1"), null).block();
    client.findProfiles(Collections.singletonList("u1"), null).block();

    assertEquals(CircuitBreaker.State.CLOSED, circuitBreaker.getState());
  }
}
