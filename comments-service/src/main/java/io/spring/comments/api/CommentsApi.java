package io.spring.comments.api;

import com.fasterxml.jackson.annotation.JsonRootName;
import io.spring.comments.api.exception.ResourceNotFoundException;
import io.spring.comments.application.CommentService;
import io.spring.comments.application.data.CommentData;
import io.spring.comments.core.comment.CursorDirection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.validation.Valid;
import javax.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.joda.time.DateTime;
import org.joda.time.DateTimeZone;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/articles/{articleId}/comments")
public class CommentsApi {
  private final CommentService commentService;

  public CommentsApi(CommentService commentService) {
    this.commentService = commentService;
  }

  @PostMapping
  public ResponseEntity<Map<String, Object>> createComment(
      @PathVariable("articleId") String articleId,
      @Valid @RequestBody NewCommentParam newCommentParam) {
    CommentData comment =
        commentService.createComment(
            articleId, newCommentParam.getAuthorId(), newCommentParam.getBody());
    return ResponseEntity.status(201).body(commentResponse(comment));
  }

  @GetMapping
  public ResponseEntity<Map<String, Object>> getComments(
      @PathVariable("articleId") String articleId,
      @RequestParam(value = "direction", required = false) CursorDirection direction,
      @RequestParam(value = "cursor", required = false) Long cursor,
      @RequestParam(value = "limit", required = false) Integer limit) {
    List<CommentData> comments =
        direction == null
            ? commentService.findByArticleId(articleId)
            : commentService.findByArticleIdWithCursor(
                articleId,
                cursor == null ? null : new DateTime(cursor, DateTimeZone.UTC),
                direction,
                limit);
    Map<String, Object> body = new HashMap<>();
    body.put("comments", comments);
    return ResponseEntity.ok(body);
  }

  @GetMapping(path = "{id}")
  public ResponseEntity<Map<String, Object>> getComment(
      @PathVariable("articleId") String articleId, @PathVariable("id") String id) {
    return commentService
        .findById(articleId, id)
        .map(comment -> ResponseEntity.ok(commentResponse(comment)))
        .orElseThrow(ResourceNotFoundException::new);
  }

  @DeleteMapping(path = "{id}")
  public ResponseEntity<Void> deleteComment(
      @PathVariable("articleId") String articleId, @PathVariable("id") String id) {
    if (!commentService.deleteComment(articleId, id)) {
      throw new ResourceNotFoundException();
    }
    return ResponseEntity.noContent().build();
  }

  private Map<String, Object> commentResponse(CommentData commentData) {
    Map<String, Object> body = new HashMap<>();
    body.put("comment", commentData);
    return body;
  }
}

@Getter
@NoArgsConstructor
@JsonRootName("comment")
class NewCommentParam {
  @NotBlank(message = "can't be empty")
  private String body;

  @NotBlank(message = "can't be empty")
  private String authorId;
}
