package io.spring.e2e;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;

import io.restassured.http.ContentType;
import io.restassured.path.json.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Runs against a live monolith and comments-service (scripts/integration-test.sh starts both with
 * docker compose) and checks that comment traffic on the monolith reaches comments-service.
 */
public class MonolithCommentsServiceE2ETest {
  private static final String MONOLITH = System.getProperty("monolith.url");
  private static final String COMMENTS = System.getProperty("comments.service.url");

  private String username;
  private String token;
  private String userId;
  private String slug;
  private String articleId;

  @BeforeEach
  public void setUp() {
    username = "e2e" + UUID.randomUUID().toString().substring(0, 8);
    token = register(username);
    userId = subject(token);
    JsonPath article =
        given()
            .baseUri(MONOLITH)
            .contentType(ContentType.JSON)
            .header("Authorization", "Token " + token)
            .body(
                "{\"article\":{\"title\":\"E2E "
                    + username
                    + "\",\"description\":\"d\",\"body\":\"b\",\"tagList\":[]}}")
            .post("/articles")
            .then()
            .statusCode(200)
            .extract()
            .jsonPath();
    slug = article.getString("article.slug");
    articleId = article.getString("article.id");
  }

  private static String register(String username) {
    return given()
        .baseUri(MONOLITH)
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
  }

  private static String subject(String jwt) {
    String payload = jwt.split("\\.")[1];
    return JsonPath.from(new String(Base64.getUrlDecoder().decode(payload), StandardCharsets.UTF_8))
        .getString("sub");
  }

  private String createComment(String body) {
    return given()
        .baseUri(MONOLITH)
        .contentType(ContentType.JSON)
        .header("Authorization", "Token " + token)
        .body("{\"comment\":{\"body\":\"" + body + "\"}}")
        .post("/articles/{slug}/comments", slug)
        .then()
        .statusCode(201)
        .body("comment.body", equalTo(body))
        .body("comment.author.username", equalTo(username))
        .body("comment.createdAt", notNullValue())
        .extract()
        .path("comment.id");
  }

  @Test
  public void comment_created_through_monolith_is_stored_in_comments_service() {
    String commentId = createComment("stored remotely");

    given()
        .baseUri(COMMENTS)
        .get("/articles/{articleId}/comments/{id}", articleId, commentId)
        .then()
        .statusCode(200)
        .body("comment.body", equalTo("stored remotely"))
        .body("comment.articleId", equalTo(articleId))
        .body("comment.authorId", equalTo(userId));
  }

  @Test
  public void comment_stored_in_comments_service_is_listed_by_monolith() {
    String commentId =
        given()
            .baseUri(COMMENTS)
            .contentType(ContentType.JSON)
            .body("{\"comment\":{\"body\":\"written directly\",\"authorId\":\"" + userId + "\"}}")
            .post("/articles/{articleId}/comments", articleId)
            .then()
            .statusCode(201)
            .extract()
            .path("comment.id");

    given()
        .baseUri(MONOLITH)
        .get("/articles/{slug}/comments", slug)
        .then()
        .statusCode(200)
        .body("comments.id", hasItem(commentId))
        .body("comments.find { it.id == '" + commentId + "' }.author.username", equalTo(username));
  }

  @Test
  public void comment_deleted_through_monolith_is_removed_from_comments_service() {
    String commentId = createComment("to be deleted");

    given()
        .baseUri(MONOLITH)
        .header("Authorization", "Token " + token)
        .delete("/articles/{slug}/comments/{id}", slug, commentId)
        .then()
        .statusCode(204);

    given()
        .baseUri(COMMENTS)
        .get("/articles/{articleId}/comments/{id}", articleId, commentId)
        .then()
        .statusCode(404);
    given()
        .baseUri(MONOLITH)
        .get("/articles/{slug}/comments", slug)
        .then()
        .statusCode(200)
        .body("comments.id", not(hasItem(commentId)));
  }

  @Test
  public void monolith_enforces_authorization_before_calling_comments_service_delete() {
    String commentId = createComment("protected");
    String otherToken = register("e2e" + UUID.randomUUID().toString().substring(0, 8));

    given()
        .baseUri(MONOLITH)
        .header("Authorization", "Token " + otherToken)
        .delete("/articles/{slug}/comments/{id}", slug, commentId)
        .then()
        .statusCode(403);

    given()
        .baseUri(COMMENTS)
        .get("/articles/{articleId}/comments/{id}", articleId, commentId)
        .then()
        .statusCode(200);
  }

  @Test
  public void graphql_comments_are_served_from_comments_service() {
    String commentId = createComment("via graphql");

    given()
        .baseUri(MONOLITH)
        .contentType(ContentType.JSON)
        .body(
            "{\"query\":\"{ article(slug: \\\""
                + slug
                + "\\\") { comments(first: 10) { edges { node { id body author { username } } } } }"
                + " }\"}")
        .post("/graphql")
        .then()
        .statusCode(200)
        .body("data.article.comments.edges[0].node.id", equalTo(commentId))
        .body("data.article.comments.edges[0].node.author.username", equalTo(username));
  }
}
