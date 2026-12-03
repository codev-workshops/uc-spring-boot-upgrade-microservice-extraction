package io.spring.comments.infrastructure.repository;

import io.spring.comments.core.comment.Comment;
import io.spring.comments.core.comment.CommentRepository;
import io.spring.comments.core.comment.CursorDirection;
import io.spring.comments.infrastructure.mybatis.mapper.CommentMapper;
import java.util.List;
import java.util.Optional;
import org.joda.time.DateTime;
import org.springframework.stereotype.Repository;

@Repository
public class MyBatisCommentRepository implements CommentRepository {
  private final CommentMapper commentMapper;

  public MyBatisCommentRepository(CommentMapper commentMapper) {
    this.commentMapper = commentMapper;
  }

  @Override
  public void save(Comment comment) {
    commentMapper.insert(comment);
  }

  @Override
  public Optional<Comment> findById(String articleId, String id) {
    return Optional.ofNullable(commentMapper.findById(articleId, id));
  }

  @Override
  public List<Comment> findByArticleId(String articleId) {
    return commentMapper.findByArticleId(articleId);
  }

  @Override
  public List<Comment> findByArticleIdWithCursor(
      String articleId, DateTime cursor, CursorDirection direction, Integer limit) {
    return commentMapper.findByArticleIdWithCursor(articleId, cursor, direction, limit);
  }

  @Override
  public void remove(Comment comment) {
    commentMapper.delete(comment.getId());
  }
}
