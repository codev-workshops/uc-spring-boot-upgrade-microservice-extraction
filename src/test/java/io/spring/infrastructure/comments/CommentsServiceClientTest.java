package io.spring.infrastructure.comments;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.delete;
import static com.github.tomakehurst.wiremock.client.WireMock.deleteRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.tomakehurst.wiremock.WireMockServer;
import io.spring.application.CursorPager.Direction;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.joda.time.DateTime;
import org.joda.time.DateTimeZone;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.web.client.RestTemplateBuilder;

public class CommentsServiceClientTest {
  private static final String COMMENT_JSON =
      "{\"id\":\"c1\",\"body\":\"hello\",\"articleId\":\"a1\",\"authorId\":\"u1\","
          + "\"createdAt\":\"2026-01-02T03:04:05.006Z\",\"updatedAt\":\"2026-01-02T03:04:05.006Z\"}";

  private WireMockServer server;
  private CommentsServiceClient client;

  @BeforeEach
  public void setUp() {
    server = new WireMockServer(options().dynamicPort());
    server.start();
    client = clientFor("http://localhost:" + server.port());
  }

  @AfterEach
  public void tearDown() {
    server.stop();
  }

  private static CommentsServiceClient clientFor(String url) {
    return new CommentsServiceClient(
        new RestTemplateBuilder(), url, Duration.ofSeconds(1), Duration.ofSeconds(1));
  }

  @Test
  public void should_create_comment() {
    server.stubFor(
        post(urlEqualTo("/articles/a1/comments"))
            .willReturn(
                aResponse()
                    .withStatus(201)
                    .withHeader("Content-Type", "application/json")
                    .withBody("{\"comment\":" + COMMENT_JSON + "}")));

    RemoteComment comment = client.createComment("a1", "u1", "hello");

    assertEquals("c1", comment.getId());
    assertEquals("u1", comment.getAuthorId());
    assertEquals(new DateTime(2026, 1, 2, 3, 4, 5, 6, DateTimeZone.UTC), comment.getCreatedAt());
    server.verify(
        postRequestedFor(urlEqualTo("/articles/a1/comments"))
            .withRequestBody(
                equalToJson("{\"comment\":{\"body\":\"hello\",\"authorId\":\"u1\"}}")));
  }

  @Test
  public void should_find_comment_and_handle_404() {
    server.stubFor(
        get(urlEqualTo("/articles/a1/comments/c1"))
            .willReturn(okJson("{\"comment\":" + COMMENT_JSON + "}")));
    server.stubFor(
        get(urlEqualTo("/articles/a1/comments/missing")).willReturn(aResponse().withStatus(404)));

    Optional<RemoteComment> found = client.findById("a1", "c1");
    assertTrue(found.isPresent());
    assertEquals("hello", found.get().getBody());
    assertFalse(client.findById("a1", "missing").isPresent());
  }

  @Test
  public void should_list_comments() {
    server.stubFor(
        get(urlEqualTo("/articles/a1/comments"))
            .willReturn(okJson("{\"comments\":[" + COMMENT_JSON + "]}")));

    assertEquals(1, client.findByArticleId("a1").size());
  }

  @Test
  public void should_list_comments_with_cursor() {
    DateTime cursor = new DateTime(1000L, DateTimeZone.UTC);
    server.stubFor(
        get(urlPathEqualTo("/articles/a1/comments"))
            .withQueryParam("direction", equalTo("PREV"))
            .withQueryParam("cursor", equalTo("1000"))
            .withQueryParam("limit", equalTo("3"))
            .willReturn(okJson("{\"comments\":[" + COMMENT_JSON + "]}")));
    server.stubFor(
        get(urlPathEqualTo("/articles/a2/comments"))
            .withQueryParam("direction", equalTo("NEXT"))
            .willReturn(okJson("{}")));

    List<RemoteComment> comments =
        client.findByArticleIdWithCursor("a1", cursor, Direction.PREV, 3);
    assertEquals(1, comments.size());
    assertTrue(client.findByArticleIdWithCursor("a2", null, Direction.NEXT, 3).isEmpty());
  }

  @Test
  public void should_delete_comment_and_handle_404() {
    server.stubFor(
        delete(urlEqualTo("/articles/a1/comments/c1")).willReturn(aResponse().withStatus(204)));
    server.stubFor(
        delete(urlEqualTo("/articles/a1/comments/gone")).willReturn(aResponse().withStatus(404)));

    assertTrue(client.deleteComment("a1", "c1"));
    assertFalse(client.deleteComment("a1", "gone"));
    server.verify(deleteRequestedFor(urlEqualTo("/articles/a1/comments/c1")));
  }

  @Test
  public void should_wrap_server_errors() {
    server.stubFor(
        get(urlEqualTo("/articles/a1/comments")).willReturn(aResponse().withStatus(500)));

    assertThrows(CommentsServiceUnavailableException.class, () -> client.findByArticleId("a1"));
  }

  @Test
  public void should_wrap_empty_create_response() {
    server.stubFor(
        post(urlEqualTo("/articles/a1/comments"))
            .willReturn(
                aResponse()
                    .withStatus(201)
                    .withHeader("Content-Type", "application/json")
                    .withBody("{}")));

    assertThrows(
        CommentsServiceUnavailableException.class, () -> client.createComment("a1", "u1", "x"));
  }

  @Test
  public void should_wrap_connection_failures() {
    int port = server.port();
    server.stop();
    CommentsServiceClient downClient = clientFor("http://localhost:" + port);

    assertThrows(CommentsServiceUnavailableException.class, () -> downClient.findById("a1", "c1"));
    assertThrows(
        CommentsServiceUnavailableException.class, () -> downClient.deleteComment("a1", "c1"));
  }
}
