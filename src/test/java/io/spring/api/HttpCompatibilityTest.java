package io.spring.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

/**
 * Pins HTTP behaviour that the Spring Boot 2.7 -> 3.2 upgrade would otherwise change (see
 * MIGRATION-NOTES.md, phase2). Runs against a real server so error dispatches and forwards happen.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public class HttpCompatibilityTest {
  private static final String LONG_PASSWORD = "p".repeat(100);

  private final HttpClient client = HttpClient.newHttpClient();
  private final ObjectMapper mapper = new ObjectMapper();

  @LocalServerPort private int port;
  private String token;

  @BeforeEach
  public void signUp() throws Exception {
    String username = "compat" + System.nanoTime();
    HttpResponse<String> response =
        send(
            "POST",
            "/users",
            "{\"user\":{\"email\":\""
                + username
                + "@example.com\",\"password\":\""
                + LONG_PASSWORD
                + "\",\"username\":\""
                + username
                + "\"}}",
            null);
    assertThat(response.statusCode()).isEqualTo(201);
    token = mapper.readTree(response.body()).at("/user/token").asText();
    HttpResponse<String> login =
        send(
            "POST",
            "/users/login",
            "{\"user\":{\"email\":\""
                + username
                + "@example.com\",\"password\":\""
                + LONG_PASSWORD
                + "\"}}",
            null);
    assertThat(login.statusCode()).isEqualTo(200);
  }

  @Test
  public void trailingSlashStillMatchesHandlers() throws Exception {
    HttpResponse<String> articles = send("GET", "/articles/", null, null);
    assertThat(articles.statusCode()).isEqualTo(200);
    assertThat(mapper.readTree(articles.body()).has("articles")).isTrue();

    HttpResponse<String> user = send("GET", "/user/", null, token);
    assertThat(user.statusCode()).isEqualTo(200);
    assertThat(mapper.readTree(user.body()).at("/user/token").asText()).isNotEmpty();

    assertThat(send("GET", "/tags/", null, token).statusCode()).isEqualTo(200);
  }

  @Test
  public void accessRulesUseExactPaths() throws Exception {
    assertThat(send("GET", "/tags", null, null).statusCode()).isEqualTo(200);
    assertThat(send("GET", "/tags/", null, null).statusCode()).isEqualTo(401);
    assertThat(send("GET", "/user", null, null).statusCode()).isEqualTo(401);
    assertThat(send("GET", "/articles/feed", null, null).statusCode()).isEqualTo(401);
  }

  @Test
  public void frameworkErrorsKeepEmptyBodies() throws Exception {
    HttpResponse<String> malformed = send("POST", "/users", "{not json", null);
    assertThat(malformed.statusCode()).isEqualTo(400);
    assertThat(malformed.body()).isEmpty();

    HttpResponse<String> notAllowed = send("DELETE", "/tags", null, token);
    assertThat(notAllowed.statusCode()).isEqualTo(405);
    assertThat(notAllowed.body()).isEmpty();

    HttpResponse<String> badParam = send("GET", "/articles?limit=abc", null, null);
    assertThat(badParam.statusCode()).isEqualTo(400);
    assertThat(badParam.body()).isEmpty();
  }

  @Test
  public void unknownPathsUseSpringBootErrorBody() throws Exception {
    HttpResponse<String> response = send("GET", "/no-such-path", null, token);
    assertThat(response.statusCode()).isEqualTo(404);
    JsonNode body = mapper.readTree(response.body());
    assertThat(body.get("status").asInt()).isEqualTo(404);
    assertThat(body.get("error").asText()).isEqualTo("Not Found");
    assertThat(body.get("path").asText()).isEqualTo("/no-such-path");

    assertThat(send("GET", "/no-such-path", null, null).statusCode()).isEqualTo(401);
  }

  @Test
  public void graphiqlIsServedAnonymously() throws Exception {
    HttpResponse<String> response = send("GET", "/graphiql", null, null);
    assertThat(response.statusCode()).isEqualTo(200);
    assertThat(response.headers().firstValue("Content-Type").orElse("")).startsWith("text/html");
  }

  @Test
  public void actuatorEndpointsKeepTheirSecurity() throws Exception {
    assertThat(send("GET", "/actuator/health", null, null).statusCode()).isEqualTo(200);
    assertThat(send("GET", "/actuator/health/liveness", null, null).statusCode()).isEqualTo(200);
    assertThat(send("GET", "/actuator/info", null, null).statusCode()).isEqualTo(200);
    assertThat(send("GET", "/actuator/metrics", null, null).statusCode()).isEqualTo(401);
    assertThat(send("GET", "/actuator/prometheus", null, null).statusCode()).isEqualTo(401);
    assertThat(send("GET", "/actuator/metrics", null, token).statusCode()).isEqualTo(200);
  }

  private HttpResponse<String> send(String method, String path, String json, String authToken)
      throws Exception {
    HttpRequest.Builder request =
        HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
            .method(
                method,
                json == null
                    ? HttpRequest.BodyPublishers.noBody()
                    : HttpRequest.BodyPublishers.ofString(json));
    if (json != null) {
      request.header("Content-Type", "application/json");
    }
    if (authToken != null) {
      request.header("Authorization", "Token " + authToken);
    }
    return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
  }
}
