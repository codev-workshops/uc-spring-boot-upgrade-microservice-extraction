package io.spring.comments.application.data;

import io.spring.comments.core.comment.Comment;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.joda.time.DateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CommentData {
  private String id;
  private String body;
  private String articleId;
  private String authorId;
  private DateTime createdAt;
  private DateTime updatedAt;

  public static CommentData from(Comment comment) {
    return new CommentData(
        comment.getId(),
        comment.getBody(),
        comment.getArticleId(),
        comment.getUserId(),
        comment.getCreatedAt(),
        comment.getCreatedAt());
  }
}
