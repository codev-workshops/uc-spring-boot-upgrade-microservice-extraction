package io.spring.e2e;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertEquals;

import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.path.json.JsonPath;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.ImageFromDockerfile;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.MountableFile;

/** Composes gateway + monolith + articles-service and exercises the cross-service flows. */
@Testcontainers
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class CrossServiceE2ETest {
  private static final String INTERNAL_TOKEN = "e2e-internal-token";
  private static final String JWT_SECRET =
      "e2e-jwt-secret-that-is-long-enough-for-hs512-e2e-jwt-secret-that-is-long-enough-for-hs512";
  private static final Network NETWORK = Network.newNetwork();

  @Container
  private static final GenericContainer<?> MONOLITH =
      service("monolith.jar", 8080, "monolith")
          .withEnv("ARTICLES_SERVICE_BASE_URL", "http://articles-service:8081")
          .withEnv("MONOLITH_DB_URL", "jdbc:sqlite:/tmp/monolith.db");

  @Container
  private static final GenericContainer<?> ARTICLES =
      service("articles.jar", 8081, "articles-service")
          .withEnv("MONOLITH_BASE_URL", "http://monolith:8080")
          .withEnv("ARTICLES_DB_URL", "jdbc:sqlite:/tmp/articles.db")
          .withEnv("USER_SERVICE_CB_WINDOW", "4")
          .withEnv("USER_SERVICE_CB_MIN_CALLS", "4")
          .withEnv("USER_SERVICE_CB_OPEN_WAIT", "5m");

  @Container
  private static final GenericContainer<?> GATEWAY =
      new GenericContainer<>("nginx:1.25-alpine")
          .withNetwork(NETWORK)
          .withCopyFileToContainer(
              MountableFile.forHostPath(System.getProperty("gateway.conf")),
              "/etc/nginx/conf.d/default.conf")
          .withExposedPorts(8080)
          .dependsOn(MONOLITH, ARTICLES)
          .waitingFor(Wait.forListeningPort());

  private static String gateway;
  private static String authorToken;
  private static String readerToken;
  private static String slug;

  private static GenericContainer<?> service(String jarProperty, int port, String alias) {
    return new GenericContainer<>(
            new ImageFromDockerfile()
                .withFileFromPath("app.jar", Paths.get(System.getProperty(jarProperty)))
                .withDockerfileFromBuilder(
                    builder ->
                        builder
                            .from("eclipse-temurin:11-jre")
                            .copy("app.jar", "/app.jar")
                            .entryPoint("java", "-jar", "/app.jar")
                            .build()))
        .withNetwork(NETWORK)
        .withNetworkAliases(alias)
        .withEnv("INTERNAL_TOKEN", INTERNAL_TOKEN)
        .withEnv("JWT_SECRET", JWT_SECRET)
        .withExposedPorts(port)
        .waitingFor(
            Wait.forHttp("/actuator/health")
                .forStatusCode(200)
                .withStartupTimeout(Duration.ofMinutes(3)));
  }

  @BeforeAll
  static void seed() {
    RestAssured.enableLoggingOfRequestAndResponseIfValidationFails();
    gateway = "http://" + GATEWAY.getHost() + ":" + GATEWAY.getMappedPort(8080);
    authorToken = register("author");
    readerToken = register("reader");
    given()
        .baseUri(gateway)
        .header("Authorization", "Token " + readerToken)
        .post("/profiles/author/follow")
        .then()
        .statusCode(200);

    Map<String, Object> article = new HashMap<>();
    article.put("title", "Cross service " + System.nanoTime());
    article.put("description", "desc");
    article.put("body", "body");
    article.put("tagList", Collections.singletonList("e2e"));
    slug =
        given()
            .baseUri(gateway)
            .contentType(ContentType.JSON)
            .header("Authorization", "Token " + authorToken)
            .body(Collections.singletonMap("article", article))
            .post("/articles")
            .then()
            .statusCode(200)
            .body("article.author.username", equalTo("author"))
            .extract()
            .path("article.slug");
  }

  @Test
  @Order(1)
  void feed_composes_followed_authors_from_the_monolith() {
    given()
        .baseUri(gateway)
        .header("Authorization", "Token " + readerToken)
        .get("/articles/feed")
        .then()
        .statusCode(200)
        .body("articles.slug", hasItem(slug))
        .body("articles[0].author.username", equalTo("author"))
        .body("articles[0].author.following", equalTo(true));
  }

  @Test
  @Order(2)
  void comment_creation_is_validated_by_articles_service() {
    given()
        .baseUri(gateway)
        .contentType(ContentType.JSON)
        .header("Authorization", "Token " + readerToken)
        .body(Collections.singletonMap("comment", Collections.singletonMap("body", "nice")))
        .post("/articles/{slug}/comments", slug)
        .then()
        .statusCode(201)
        .body("comment.author.username", equalTo("reader"));

    given()
        .baseUri(gateway)
        .contentType(ContentType.JSON)
        .header("Authorization", "Token " + readerToken)
        .body(Collections.singletonMap("comment", Collections.singletonMap("body", "nice")))
        .post("/articles/{slug}/comments", "no-such-article")
        .then()
        .statusCode(404);
  }

  @Test
  @Order(3)
  void favorited_by_resolves_username_across_the_boundary() {
    given()
        .baseUri(gateway)
        .header("Authorization", "Token " + readerToken)
        .post("/articles/{slug}/favorite", slug)
        .then()
        .statusCode(200)
        .body("article.favorited", equalTo(true));

    given()
        .baseUri(gateway)
        .queryParam("favoritedBy", "reader")
        .get("/articles")
        .then()
        .statusCode(200)
        .body("articlesCount", equalTo(1))
        .body("articles[0].slug", equalTo(slug))
        .body("articles[0].favoritesCount", equalTo(1));
  }

  @Test
  @Order(4)
  void articles_degrade_and_circuit_opens_when_monolith_is_down() {
    MONOLITH.stop();

    for (int i = 0; i < 8; i++) {
      given()
          .baseUri(gateway)
          .get("/articles")
          .then()
          .statusCode(200)
          .body("articles.slug", hasItem(slug))
          .body("articles[0].author.username", equalTo("unavailable"));
    }

    String articles = "http://" + ARTICLES.getHost() + ":" + ARTICLES.getMappedPort(8081);
    JsonPath health = given().baseUri(articles).get("/actuator/health").jsonPath();
    assertEquals(
        "OPEN", health.getString("components.circuitBreakers.details.userService.details.state"));
  }

  private static String register(String username) {
    Map<String, String> user = new HashMap<>();
    user.put("email", username + "@e2e.test");
    user.put("username", username);
    user.put("password", "password123");
    return given()
        .baseUri(gateway)
        .contentType(ContentType.JSON)
        .body(Collections.singletonMap("user", user))
        .post("/users")
        .then()
        .statusCode(201)
        .extract()
        .path("user.token");
  }
}
