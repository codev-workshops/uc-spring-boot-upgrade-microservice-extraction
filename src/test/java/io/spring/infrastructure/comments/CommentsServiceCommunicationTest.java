package io.spring.infrastructure.comments;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;

import com.github.tomakehurst.wiremock.WireMockServer;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.path.json.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Boots the whole monolith and checks the HTTP contract it uses to talk to comments-service, with
 * comments-service replaced by a WireMock HTTP server.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
public class CommentsServiceCommunicationTest {
  private static final WireMockServer COMMENTS_SERVICE =
      new WireMockServer(options().dynamicPort());

  static {
    COMMENTS_SERVICE.start();
  }

  @LocalServerPort private int port;

  private String token;
  private String username;
  private String slug;
  private String articleId;

  @DynamicPropertySource
  static void properties(DynamicPropertyRegistry registry) {
    registry.add("comments.service.url", () -> "http://localhost:" + COMMENTS_SERVICE.port());
    registry.add("spring.datasource.url", () -> "jdbc:sqlite:build/comments-communication.db");
  }

  @AfterAll
  static void stopCommentsService() {
    COMMENTS_SERVICE.stop();
  }

  @BeforeEach
  public void setUp() {
    RestAssured.port = port;
    COMMENTS_SERVICE.resetAll();
    username = "u" + UUID.randomUUID().toString().substring(0, 8);
    token =
        given()
            .contentType(ContentType.JSON)
            .body(
                "{\"user\":{\"email\":\""
                    + username
                    + "@example.com\",\"username\":\""
                    + username
                    + "\",\"password\":\"password\"}}")
            .post("/users")
            .then()
            .statusCode(201)
            .extract()
            .path("user.token");
    slug =
        given()
            .contentType(ContentType.JSON)
            .header("Authorization", "Token " + token)
            .body(
                "{\"article\":{\"title\":\"Article "
                    + username
                    + "\",\"description\":\"d\",\"body\":\"b\",\"tagList\":[]}}")
            .post("/articles")
            .then()
            .statusCode(200)
            .extract()
            .path("article.slug");
    articleId =
        given().get("/articles/{slug}", slug).then().statusCode(200).extract().path("article.id");
  }

  private String userId() {
    String payload = token.split("\\.")[1];
    String json = new String(Base64.getUrlDecoder().decode(payload), StandardCharsets.UTF_8);
    return JsonPath.from(json).getString("sub");
  }

  private String remoteComment(String id, String authorId) {
    return "{\"id\":\""
        + id
        + "\",\"body\":\"hello\",\"articleId\":\""
        + articleId
        + "\",\"authorId\":\""
        + authorId
        + "\",\"createdAt\":\"2026-01-02T03:04:05.006Z\",\"updatedAt\":\"2026-01-02T03:04:05.006Z\"}";
  }

  @Test
  public void should_forward_new_comment_to_comments_service_and_enrich_author() {
    String authorId = userId();
    COMMENTS_SERVICE.stubFor(
        post(urlEqualTo("/articles/" + articleId + "/comments"))
            .willReturn(
                aResponse()
                    .withStatus(201)
                    .withHeader("Content-Type", "application/json")
                    .withBody("{\"comment\":" + remoteComment("c1", authorId) + "}")));
    COMMENTS_SERVICE.stubFor(
        get(urlEqualTo("/articles/" + articleId + "/comments/c1"))
            .willReturn(
                aResponse()
                    .withHeader("Content-Type", "application/json")
                    .withBody("{\"comment\":" + remoteComment("c1", authorId) + "}")));

    given()
        .contentType(ContentType.JSON)
        .header("Authorization", "Token " + token)
        .body("{\"comment\":{\"body\":\"hello\"}}")
        .post("/articles/{slug}/comments", slug)
        .then()
        .statusCode(201)
        .body("comment.id", equalTo("c1"))
        .body("comment.body", equalTo("hello"))
        .body("comment.createdAt", equalTo("2026-01-02T03:04:05.006Z"))
        .body("comment.author.username", equalTo(username))
        .body("comment.author.following", equalTo(false));

    COMMENTS_SERVICE.verify(
        postRequestedFor(urlEqualTo("/articles/" + articleId + "/comments"))
            .withRequestBody(
                equalToJson(
                    "{\"comment\":{\"body\":\"hello\",\"authorId\":\"" + authorId + "\"}}")));
  }

  @Test
  public void should_list_comments_from_comments_service() {
    COMMENTS_SERVICE.stubFor(
        get(urlEqualTo("/articles/" + articleId + "/comments"))
            .willReturn(
                aResponse()
                    .withHeader("Content-Type", "application/json")
                    .withBody("{\"comments\":[" + remoteComment("c1", userId()) + "]}")));

    given()
        .get("/articles/{slug}/comments", slug)
        .then()
        .statusCode(200)
        .body("comments.size()", equalTo(1))
        .body("comments[0].id", equalTo("c1"))
        .body("comments[0].author.username", equalTo(username));
  }

  @Test
  public void should_return_503_when_comments_service_fails() {
    COMMENTS_SERVICE.stubFor(
        get(urlEqualTo("/articles/" + articleId + "/comments"))
            .willReturn(aResponse().withStatus(500)));

    given()
        .get("/articles/{slug}/comments", slug)
        .then()
        .statusCode(503)
        .body("message", equalTo("Comments service is unavailable (list comments failed)"));
  }
}
