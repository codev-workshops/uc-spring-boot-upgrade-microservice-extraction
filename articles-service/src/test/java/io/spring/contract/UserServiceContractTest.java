package io.spring.contract;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.spring.infrastructure.client.UserProfile;
import io.spring.infrastructure.client.UserServiceClient;
import io.spring.infrastructure.client.UserServiceClientConfig;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.contract.stubrunner.spring.AutoConfigureStubRunner;
import org.springframework.cloud.contract.stubrunner.spring.StubRunnerProperties;

/**
 * Consumer side: runs {@link UserServiceClient} against stubs generated on the fly from the
 * monolith's producer contracts, so drift on either side fails the build.
 */
@SpringBootTest(
    classes = UserServiceContractTest.Config.class,
    webEnvironment = SpringBootTest.WebEnvironment.NONE)
@AutoConfigureStubRunner(
    stubsMode = StubRunnerProperties.StubsMode.REMOTE,
    repositoryRoot = "stubs://file://${monolith.contracts.dir}",
    ids = "io.spring:monolith:+:stubs",
    generateStubs = true)
class UserServiceContractTest {
  @Value("${stubrunner.runningstubs.monolith.port}")
  private int port;

  private UserServiceClient client;

  @BeforeEach
  void setUp() {
    client =
        new UserServiceClient(
            UserServiceClientConfig.buildWebClient(
                "http://localhost:" + port,
                Duration.ofSeconds(1),
                Duration.ofSeconds(2),
                "consumer-token"));
  }

  @Test
  void should_batch_lookup_profiles() {
    List<UserProfile> profiles = client.findProfiles(Arrays.asList("u1", "u2"), "v1").block();

    assertEquals(2, profiles.size());
    assertEquals("jake", profiles.get(0).getUsername());
    assertTrue(profiles.get(0).isFollowing());
    assertFalse(profiles.get(1).isFollowing());
  }

  @Test
  void should_list_followed_users() {
    assertEquals(Arrays.asList("u1", "u2"), client.findFollowedUserIds("v1").block());
  }

  @Test
  void should_resolve_username() {
    assertEquals("u1", client.findByUsername("jake").block().getId());
  }

  @Test
  void should_treat_unknown_username_as_empty() {
    assertNull(client.findByUsername("ghost").block());
  }

  // @AutoConfigureStubRunner imports the stub runner auto-configuration; nothing else is needed.
  static class Config {}
}
