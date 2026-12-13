package io.spring.infrastructure.observability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class ObservabilityIntegrationTest {

  private final ObjectMapper objectMapper = new ObjectMapper();

  @Autowired private TestRestTemplate restTemplate;

  @Test
  public void should_expose_public_health_and_info_and_protect_metrics_endpoints()
      throws Exception {
    ResponseEntity<String> health = restTemplate.getForEntity("/actuator/health", String.class);
    assertEquals(HttpStatus.OK, health.getStatusCode());
    JsonNode healthJson = objectMapper.readTree(health.getBody());
    assertEquals("UP", healthJson.get("status").asText());
    assertFalse(healthJson.has("components"));

    ResponseEntity<String> info = restTemplate.getForEntity("/actuator/info", String.class);
    assertEquals(HttpStatus.OK, info.getStatusCode());
    JsonNode infoJson = objectMapper.readTree(info.getBody());
    assertEquals("realworld-conduit", infoJson.path("app").path("name").asText());

    ResponseEntity<String> unauthMetrics =
        restTemplate.getForEntity("/actuator/metrics", String.class);
    assertEquals(HttpStatus.UNAUTHORIZED, unauthMetrics.getStatusCode());

    ResponseEntity<String> unauthPrometheus =
        restTemplate.getForEntity("/actuator/prometheus", String.class);
    assertEquals(HttpStatus.UNAUTHORIZED, unauthPrometheus.getStatusCode());
  }

  @Test
  public void should_echo_and_generate_correlation_id_header() {
    ResponseEntity<String> generated = restTemplate.getForEntity("/actuator/health", String.class);
    String generatedId = generated.getHeaders().getFirst(CorrelationIdFilter.CORRELATION_ID_HEADER);
    assertNotNull(generatedId);

    HttpHeaders headers = new HttpHeaders();
    headers.set(CorrelationIdFilter.CORRELATION_ID_HEADER, "integration-corr-id");
    ResponseEntity<String> propagated =
        restTemplate.exchange(
            "/actuator/health", HttpMethod.GET, new HttpEntity<>(headers), String.class);
    assertEquals(
        "integration-corr-id",
        propagated.getHeaders().getFirst(CorrelationIdFilter.CORRELATION_ID_HEADER));
  }

  @Test
  public void should_increment_custom_metrics_on_user_and_article_operations() throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    String email = "obs-" + suffix + "@example.com";
    String username = "obsuser" + suffix;
    String password = "password123";

    HttpHeaders jsonHeaders = new HttpHeaders();
    jsonHeaders.setContentType(MediaType.APPLICATION_JSON);

    Map<String, Object> registerPayload =
        Collections.singletonMap(
            "user", Map.of("email", email, "username", username, "password", password));
    ResponseEntity<String> registerResp =
        restTemplate.postForEntity(
            "/users",
            new HttpEntity<>(objectMapper.writeValueAsString(registerPayload), jsonHeaders),
            String.class);
    assertEquals(HttpStatus.CREATED, registerResp.getStatusCode());

    Map<String, Object> loginPayload =
        Collections.singletonMap("user", Map.of("email", email, "password", password));
    ResponseEntity<String> loginResp =
        restTemplate.postForEntity(
            "/users/login",
            new HttpEntity<>(objectMapper.writeValueAsString(loginPayload), jsonHeaders),
            String.class);
    assertEquals(HttpStatus.OK, loginResp.getStatusCode());

    JsonNode loginJson = objectMapper.readTree(loginResp.getBody());
    String token = loginJson.path("user").path("token").asText();

    HttpHeaders authHeaders = new HttpHeaders();
    authHeaders.setContentType(MediaType.APPLICATION_JSON);
    authHeaders.set("Authorization", "Token " + token);

    ResponseEntity<String> authHealth =
        restTemplate.exchange(
            "/actuator/health", HttpMethod.GET, new HttpEntity<>(authHeaders), String.class);
    assertEquals(HttpStatus.OK, authHealth.getStatusCode());
    JsonNode authHealthJson = objectMapper.readTree(authHealth.getBody());
    assertTrue(authHealthJson.has("components"));

    Map<String, Object> articleBody = new HashMap<>();
    articleBody.put("title", "Observability Article " + suffix);
    articleBody.put("description", "Testing custom metrics");
    articleBody.put("body", "Metrics body content");
    articleBody.put("tagList", Collections.singletonList("observability"));
    Map<String, Object> articlePayload = Collections.singletonMap("article", articleBody);

    ResponseEntity<String> articleResp =
        restTemplate.postForEntity(
            "/articles",
            new HttpEntity<>(objectMapper.writeValueAsString(articlePayload), authHeaders),
            String.class);
    assertEquals(HttpStatus.OK, articleResp.getStatusCode());

    ResponseEntity<String> metrics =
        restTemplate.exchange(
            "/actuator/metrics", HttpMethod.GET, new HttpEntity<>(authHeaders), String.class);
    assertEquals(HttpStatus.OK, metrics.getStatusCode());
    assertNotNull(metrics.getBody());
    assertTrue(metrics.getBody().contains("articles.created"));
    assertTrue(metrics.getBody().contains("users.registered"));

    ResponseEntity<String> usersRegisteredMetric =
        restTemplate.exchange(
            "/actuator/metrics/users.registered",
            HttpMethod.GET,
            new HttpEntity<>(authHeaders),
            String.class);
    assertEquals(HttpStatus.OK, usersRegisteredMetric.getStatusCode());
    JsonNode usersRegisteredJson = objectMapper.readTree(usersRegisteredMetric.getBody());
    assertTrue(usersRegisteredJson.path("measurements").get(0).path("value").asDouble() >= 1.0);

    ResponseEntity<String> articlesCreatedMetric =
        restTemplate.exchange(
            "/actuator/metrics/articles.created",
            HttpMethod.GET,
            new HttpEntity<>(authHeaders),
            String.class);
    assertEquals(HttpStatus.OK, articlesCreatedMetric.getStatusCode());
    JsonNode articlesCreatedJson = objectMapper.readTree(articlesCreatedMetric.getBody());
    assertTrue(articlesCreatedJson.path("measurements").get(0).path("value").asDouble() >= 1.0);

    ResponseEntity<String> prometheus =
        restTemplate.exchange(
            "/actuator/prometheus", HttpMethod.GET, new HttpEntity<>(authHeaders), String.class);
    assertEquals(HttpStatus.OK, prometheus.getStatusCode());
    String body = prometheus.getBody();
    assertNotNull(body);
    assertTrue(body.contains("users_registered_total{application=\"realworld-conduit\",}"));
    assertTrue(body.contains("articles_created_total{application=\"realworld-conduit\",}"));
    assertTrue(body.contains("users_login_attempts_total"));
  }
}
