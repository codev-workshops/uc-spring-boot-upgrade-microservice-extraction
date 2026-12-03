package io.spring.application.comment;

import io.spring.application.CommentQueryService;
import io.spring.application.data.CommentData;
import io.spring.core.article.Article;
import io.spring.core.service.AuthorizationService;
import io.spring.core.user.User;
import io.spring.infrastructure.comments.CommentsServiceClient;
import io.spring.infrastructure.comments.RemoteComment;
import java.util.Optional;
import org.springframework.stereotype.Service;

/** Writes comments through comments-service; article lookup and authorization stay here. */
@Service
public class CommentCommandService {
  private final CommentsServiceClient commentsServiceClient;
  private final CommentQueryService commentQueryService;

  public CommentCommandService(
      CommentsServiceClient commentsServiceClient, CommentQueryService commentQueryService) {
    this.commentsServiceClient = commentsServiceClient;
    this.commentQueryService = commentQueryService;
  }

  public CommentData createComment(Article article, User user, String body) {
    RemoteComment created =
        commentsServiceClient.createComment(article.getId(), user.getId(), body);
    return commentQueryService
        .findById(article.getId(), created.getId(), user)
        .orElseThrow(
            () -> new IllegalStateException("Created comment " + created.getId() + " not found"));
  }

  public DeleteResult deleteComment(Article article, String commentId, User user) {
    Optional<RemoteComment> comment = commentsServiceClient.findById(article.getId(), commentId);
    if (!comment.isPresent()) {
      return DeleteResult.NOT_FOUND;
    }
    if (!AuthorizationService.canWriteComment(user, article, comment.get().getAuthorId())) {
      return DeleteResult.FORBIDDEN;
    }
    return commentsServiceClient.deleteComment(article.getId(), commentId)
        ? DeleteResult.DELETED
        : DeleteResult.NOT_FOUND;
  }

  public enum DeleteResult {
    DELETED,
    NOT_FOUND,
    FORBIDDEN
  }
}
