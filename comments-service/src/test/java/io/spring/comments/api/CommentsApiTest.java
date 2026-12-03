package io.spring.comments.api;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;

import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public class CommentsApiTest {
  @LocalServerPort private int port;

  private String articleId;

  @BeforeEach
  public void setUp() {
    RestAssured.port = port;
    articleId = UUID.randomUUID().toString();
  }

  private String createComment(String body, String authorId) {
    return given()
        .contentType(ContentType.JSON)
        .body("{\"comment\": {\"body\": \"" + body + "\", \"authorId\": \"" + authorId + "\"}}")
        .when()
        .post("/articles/{articleId}/comments", articleId)
        .then()
        .statusCode(201)
        .body("comment.id", notNullValue())
        .body("comment.body", equalTo(body))
        .body("comment.articleId", equalTo(articleId))
        .body("comment.authorId", equalTo(authorId))
        .body("comment.createdAt", notNullValue())
        .extract()
        .path("comment.id");
  }

  @Test
  public void should_create_and_fetch_comment() {
    String id = createComment("first", "user-1");

    given()
        .when()
        .get("/articles/{articleId}/comments/{id}", articleId, id)
        .then()
        .statusCode(200)
        .body("comment.id", equalTo(id))
        .body("comment.authorId", equalTo("user-1"));
  }

  @Test
  public void should_list_comments_of_article_only() {
    String id1 = createComment("one", "user-1");
    String id2 = createComment("two", "user-2");
    given()
        .contentType(ContentType.JSON)
        .body("{\"comment\": {\"body\": \"other\", \"authorId\": \"user-1\"}}")
        .post("/articles/{articleId}/comments", "another-article")
        .then()
        .statusCode(201);

    given()
        .when()
        .get("/articles/{articleId}/comments", articleId)
        .then()
        .statusCode(200)
        .body("comments", hasSize(2))
        .body("comments.id", hasItem(id1))
        .body("comments.id", hasItem(id2));
  }

  @Test
  public void should_list_comments_with_cursor_in_requested_order() throws Exception {
    String older = createComment("older", "user-1");
    Thread.sleep(5);
    String newer = createComment("newer", "user-1");

    given()
        .queryParam("direction", "NEXT")
        .when()
        .get("/articles/{articleId}/comments", articleId)
        .then()
        .statusCode(200)
        .body("comments.id[0]", equalTo(newer))
        .body("comments.id[1]", equalTo(older));

    given()
        .queryParam("direction", "PREV")
        .when()
        .get("/articles/{articleId}/comments", articleId)
        .then()
        .statusCode(200)
        .body("comments.id[0]", equalTo(older))
        .body("comments.id[1]", equalTo(newer));

    given()
        .queryParam("direction", "NEXT")
        .queryParam("limit", 1)
        .when()
        .get("/articles/{articleId}/comments", articleId)
        .then()
        .statusCode(200)
        .body("comments", hasSize(1))
        .body("comments.id[0]", equalTo(newer));
  }

  @Test
  public void should_get_422_with_empty_body() {
    given()
        .contentType(ContentType.JSON)
        .body("{\"comment\": {\"body\": \"\", \"authorId\": \"user-1\"}}")
        .when()
        .post("/articles/{articleId}/comments", articleId)
        .then()
        .statusCode(422)
        .body("errors.body[0]", equalTo("can't be empty"));
  }

  @Test
  public void should_delete_comment() {
    String id = createComment("to delete", "user-1");

    given()
        .when()
        .delete("/articles/{articleId}/comments/{id}", articleId, id)
        .then()
        .statusCode(204);
    given().when().get("/articles/{articleId}/comments/{id}", articleId, id).then().statusCode(404);
  }

  @Test
  public void should_get_404_when_comment_belongs_to_another_article() {
    String id = createComment("scoped", "user-1");

    given().when().get("/articles/{articleId}/comments/{id}", "other", id).then().statusCode(404);
    given()
        .when()
        .delete("/articles/{articleId}/comments/{id}", "other", id)
        .then()
        .statusCode(404);
  }

  @Test
  public void should_expose_health() {
    given().when().get("/actuator/health").then().statusCode(200).body("status", equalTo("UP"));
  }
}
