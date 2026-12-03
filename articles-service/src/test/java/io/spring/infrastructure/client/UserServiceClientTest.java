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
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.tomakehurst.wiremock.WireMockServer;
import io.spring.api.security.InternalApiTokenFilter;
import io.spring.core.user.CurrentUser;
import java.time.Duration;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.reactive.function.client.WebClientResponseException;

/** Exercises the raw HTTP mapping of {@link UserServiceClient} without the Resilience4j aspects. */
class UserServiceClientTest {
  private static final String TOKEN = "test-internal-token";
  private static WireMockServer server;

  private UserServiceClient client;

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
        new UserServiceClient(
            UserServiceClientConfig.buildWebClient(
                server.baseUrl(), Duration.ofSeconds(1), Duration.ofSeconds(2), TOKEN));
  }

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void should_fetch_profiles_in_one_batch_call() {
    server.stubFor(
        get(urlPathEqualTo("/internal/v1/users"))
            .willReturn(
                okJson(
                    "{\"users\":[{\"id\":\"u1\",\"username\":\"jake\",\"bio\":\"b\","
                        + "\"image\":\"i\",\"following\":true,\"extra\":1}]}")));

    List<UserProfile> profiles = client.findProfiles(Arrays.asList("u1", "u2"), "viewer").block();

    assertEquals(1, profiles.size());
    assertEquals("jake", profiles.get(0).getUsername());
    assertTrue(profiles.get(0).isFollowing());
    server.verify(
        1,
        getRequestedFor(urlPathEqualTo("/internal/v1/users"))
            .withQueryParam("ids", equalTo("u1,u2"))
            .withQueryParam("viewerId", equalTo("viewer"))
            .withHeader(InternalApiTokenFilter.HEADER, equalTo(TOKEN)));
  }

  @Test
  void should_skip_remote_call_for_empty_ids() {
    assertTrue(client.findProfiles(Collections.emptyList(), null).block().isEmpty());
    assertTrue(client.findProfiles(null, null).block().isEmpty());
    assertEquals(0, server.getAllServeEvents().size());
  }

  @Test
  void should_omit_viewer_for_anonymous_requests() {
    server.stubFor(get(urlPathEqualTo("/internal/v1/users")).willReturn(okJson("{\"users\":[]}")));

    client.findProfiles(Collections.singletonList("u1"), null).block();

    server.verify(
        getRequestedFor(urlPathEqualTo("/internal/v1/users"))
            .withoutHeader("Authorization")
            .withQueryParam("ids", equalTo("u1")));
    assertFalse(
        server.getAllServeEvents().get(0).getRequest().queryParameter("viewerId").isPresent());
  }

  @Test
  void should_fetch_followed_users() {
    server.stubFor(
        get(urlPathEqualTo("/internal/v1/users/u1/followed-users"))
            .willReturn(okJson("{\"userIds\":[\"u2\",\"u3\"]}")));

    assertEquals(Arrays.asList("u2", "u3"), client.findFollowedUserIds("u1").block());
  }

  @Test
  void should_resolve_username() {
    server.stubFor(
        get(urlPathEqualTo("/internal/v1/users/by-username/jake"))
            .willReturn(okJson("{\"user\":{\"id\":\"u1\",\"username\":\"jake\"}}")));

    UserProfile profile = client.findByUsername("jake").block();

    assertEquals("u1", profile.getId());
    assertFalse(profile.isFollowing());
  }

  @Test
  void should_map_404_to_empty() {
    server.stubFor(
        get(urlPathEqualTo("/internal/v1/users/by-username/ghost"))
            .willReturn(aResponse().withStatus(404)));
    server.stubFor(
        get(urlPathEqualTo("/internal/v1/users/ghost/followed-users"))
            .willReturn(aResponse().withStatus(404)));
    server.stubFor(
        get(urlPathEqualTo("/internal/v1/users")).willReturn(aResponse().withStatus(404)));

    assertNull(client.findByUsername("ghost").block());
    assertTrue(client.findFollowedUserIds("ghost").block().isEmpty());
    assertTrue(client.findProfiles(Collections.singletonList("ghost"), null).block().isEmpty());
  }

  @Test
  void should_map_5xx_to_domain_exception() {
    server.stubFor(
        get(urlPathEqualTo("/internal/v1/users/by-username/jake"))
            .willReturn(aResponse().withStatus(503)));

    UserServiceException error =
        assertThrows(UserServiceException.class, () -> client.findByUsername("jake").block());
    assertTrue(error.getMessage().contains("503"));
  }

  @Test
  void should_surface_other_client_errors() {
    server.stubFor(
        get(urlPathEqualTo("/internal/v1/users/by-username/jake"))
            .willReturn(aResponse().withStatus(401)));

    assertThrows(
        WebClientResponseException.Unauthorized.class, () -> client.findByUsername("jake").block());
  }

  @Test
  void should_propagate_caller_jwt() {
    server.stubFor(
        get(urlPathEqualTo("/internal/v1/users/u1/followed-users"))
            .willReturn(okJson("{\"userIds\":[]}")));
    SecurityContextHolder.getContext()
        .setAuthentication(
            new UsernamePasswordAuthenticationToken(
                new CurrentUser("u1", "jake"), "jwt-value", Collections.emptyList()));

    client.findFollowedUserIds("u1").block();

    server.verify(
        getRequestedFor(urlPathEqualTo("/internal/v1/users/u1/followed-users"))
            .withHeader("Authorization", equalTo("Token jwt-value")));
  }
}
