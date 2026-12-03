package io.spring.infrastructure.comments;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.spring.JacksonCustomizations.RealWorldModules;
import io.spring.application.CursorPager.Direction;
import java.time.Duration;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.joda.time.DateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

/** HTTP client for comments-service, which owns the comments data. */
@Component
public class CommentsServiceClient {
  private static final Logger log = LoggerFactory.getLogger(CommentsServiceClient.class);
  private static final String COMMENTS_PATH = "/articles/{articleId}/comments";
  private static final String COMMENT_PATH = "/articles/{articleId}/comments/{id}";

  private final RestTemplate restTemplate;

  public CommentsServiceClient(
      RestTemplateBuilder restTemplateBuilder,
      @Value("${comments.service.url}") String baseUrl,
      @Value("${comments.service.connect-timeout:2s}") Duration connectTimeout,
      @Value("${comments.service.read-timeout:5s}") Duration readTimeout) {
    // Own ObjectMapper: the app-wide one unwraps root values, which the envelopes below don't use.
    ObjectMapper objectMapper =
        new ObjectMapper()
            .registerModule(new RealWorldModules())
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    this.restTemplate =
        restTemplateBuilder
            .rootUri(baseUrl)
            .setConnectTimeout(connectTimeout)
            .setReadTimeout(readTimeout)
            .messageConverters(new MappingJackson2HttpMessageConverter(objectMapper))
            .build();
  }

  RestTemplate getRestTemplate() {
    return restTemplate;
  }

  public RemoteComment createComment(String articleId, String authorId, String body) {
    NewCommentRequest request = new NewCommentRequest(body, authorId);
    CommentEnvelope response =
        call(
            "create comment",
            () ->
                restTemplate.postForObject(
                    COMMENTS_PATH, request, CommentEnvelope.class, articleId));
    if (response == null || response.getComment() == null) {
      throw new CommentsServiceUnavailableException(
          "Comments service returned an empty response when creating a comment", null);
    }
    return response.getComment();
  }

  public Optional<RemoteComment> findById(String articleId, String commentId) {
    try {
      CommentEnvelope response =
          call(
              "fetch comment",
              () ->
                  restTemplate.getForObject(
                      COMMENT_PATH, CommentEnvelope.class, articleId, commentId));
      return Optional.ofNullable(response).map(CommentEnvelope::getComment);
    } catch (HttpClientErrorException.NotFound e) {
      return Optional.empty();
    }
  }

  public List<RemoteComment> findByArticleId(String articleId) {
    CommentListEnvelope response =
        call(
            "list comments",
            () -> restTemplate.getForObject(COMMENTS_PATH, CommentListEnvelope.class, articleId));
    return comments(response);
  }

  public List<RemoteComment> findByArticleIdWithCursor(
      String articleId, DateTime cursor, Direction direction, int limit) {
    UriComponentsBuilder uri =
        UriComponentsBuilder.fromPath(COMMENTS_PATH)
            .queryParam("direction", direction.name())
            .queryParam("limit", limit);
    if (cursor != null) {
      uri.queryParam("cursor", cursor.getMillis());
    }
    String path = uri.build().toUriString();
    CommentListEnvelope response =
        call(
            "list comments",
            () -> restTemplate.getForObject(path, CommentListEnvelope.class, articleId));
    return comments(response);
  }

  /** Returns false when the comment does not exist (anymore). */
  public boolean deleteComment(String articleId, String commentId) {
    try {
      call(
          "delete comment",
          () -> {
            restTemplate.delete(COMMENT_PATH, articleId, commentId);
            return null;
          });
      return true;
    } catch (HttpClientErrorException.NotFound e) {
      return false;
    }
  }

  private static List<RemoteComment> comments(CommentListEnvelope response) {
    if (response == null || response.getComments() == null) {
      return Collections.emptyList();
    }
    return response.getComments();
  }

  private <T> T call(String action, RestCall<T> restCall) {
    try {
      return restCall.execute();
    } catch (HttpClientErrorException.NotFound e) {
      throw e;
    } catch (RestClientException e) {
      log.warn("Comments service call failed: {}", action, e);
      throw new CommentsServiceUnavailableException(
          "Comments service is unavailable (" + action + " failed)", e);
    }
  }

  @FunctionalInterface
  private interface RestCall<T> {
    T execute();
  }

  @Data
  @NoArgsConstructor
  static class CommentEnvelope {
    private RemoteComment comment;
  }

  @Data
  @NoArgsConstructor
  static class CommentListEnvelope {
    private List<RemoteComment> comments;
  }

  @Data
  @NoArgsConstructor
  static class NewCommentRequest {
    private Map<String, String> comment;

    NewCommentRequest(String body, String authorId) {
      comment = new HashMap<>();
      comment.put("body", body);
      comment.put("authorId", authorId);
    }
  }
}
