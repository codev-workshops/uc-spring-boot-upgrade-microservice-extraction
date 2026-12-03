package io.spring.comments.application;

import io.spring.comments.application.data.CommentData;
import io.spring.comments.core.comment.Comment;
import io.spring.comments.core.comment.CommentRepository;
import io.spring.comments.core.comment.CursorDirection;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import org.joda.time.DateTime;
import org.springframework.stereotype.Service;

@Service
public class CommentService {
  private final CommentRepository commentRepository;

  public CommentService(CommentRepository commentRepository) {
    this.commentRepository = commentRepository;
  }

  public CommentData createComment(String articleId, String authorId, String body) {
    Comment comment = new Comment(body, authorId, articleId);
    commentRepository.save(comment);
    return CommentData.from(comment);
  }

  public Optional<CommentData> findById(String articleId, String id) {
    return commentRepository.findById(articleId, id).map(CommentData::from);
  }

  public List<CommentData> findByArticleId(String articleId) {
    return toData(commentRepository.findByArticleId(articleId));
  }

  public List<CommentData> findByArticleIdWithCursor(
      String articleId, DateTime cursor, CursorDirection direction, Integer limit) {
    return toData(commentRepository.findByArticleIdWithCursor(articleId, cursor, direction, limit));
  }

  public boolean deleteComment(String articleId, String id) {
    return commentRepository
        .findById(articleId, id)
        .map(
            comment -> {
              commentRepository.remove(comment);
              return true;
            })
        .orElse(false);
  }

  private List<CommentData> toData(List<Comment> comments) {
    return comments.stream().map(CommentData::from).collect(Collectors.toList());
  }
}
