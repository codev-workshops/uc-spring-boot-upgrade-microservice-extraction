package io.spring.api.security;

import static io.restassured.module.mockmvc.RestAssuredMockMvc.given;
import static org.hamcrest.Matchers.equalTo;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import io.restassured.module.mockmvc.RestAssuredMockMvc;
import io.spring.infrastructure.client.UserServiceClient;
import io.spring.infrastructure.service.DefaultJwtServiceTest;
import java.util.Collections;
import java.util.Date;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import reactor.core.publisher.Mono;

/** Tokens issued by the monolith with the shared secret are accepted end to end. */
@SpringBootTest
@AutoConfigureMockMvc
public class JwtSecurityIntegrationTest {
  @Autowired private MockMvc mvc;

  @Value("${jwt.secret}")
  private String secret;

  @MockBean private UserServiceClient userServiceClient;

  @DynamicPropertySource
  static void properties(DynamicPropertyRegistry registry) {
    registry.add(
        "spring.datasource.url", () -> "jdbc:sqlite:build/security-" + UUID.randomUUID() + ".db");
  }

  @BeforeEach
  public void setUp() {
    RestAssuredMockMvc.mockMvc(mvc);
    when(userServiceClient.findFollowedUserIds(anyString()))
        .thenReturn(Mono.just(Collections.emptyList()));
    when(userServiceClient.findProfiles(anyCollection(), any()))
        .thenReturn(Mono.just(Collections.emptyList()));
  }

  private String token(String secretToUse, long expiresInMillis) {
    return DefaultJwtServiceTest.sign(
        secretToUse, "u1", "jake", new Date(System.currentTimeMillis() + expiresInMillis));
  }

  @Test
  public void should_accept_token_signed_with_shared_secret() {
    given()
        .header("Authorization", "Token " + token(secret, 60_000))
        .when()
        .get("/articles/feed")
        .then()
        .statusCode(200)
        .body("articlesCount", equalTo(0));
  }

  @Test
  public void should_reject_expired_token() {
    given()
        .header("Authorization", "Token " + token(secret, -60_000))
        .when()
        .get("/articles/feed")
        .then()
        .statusCode(401);
  }

  @Test
  public void should_reject_token_signed_with_other_secret() {
    given()
        .header("Authorization", "Token " + token(secret + "x", 60_000))
        .when()
        .get("/articles/feed")
        .then()
        .statusCode(401);
  }

  @Test
  public void should_reject_missing_token() {
    given().when().get("/articles/feed").then().statusCode(401);
  }

  @Test
  public void should_expose_health_without_auth() {
    given().when().get("/actuator/health").then().statusCode(200);
  }
}
