package io.spring.comments.infrastructure.mybatis.mapper;

import io.spring.comments.core.comment.Comment;
import io.spring.comments.core.comment.CursorDirection;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.joda.time.DateTime;

@Mapper
public interface CommentMapper {
  void insert(@Param("comment") Comment comment);

  Comment findById(@Param("articleId") String articleId, @Param("id") String id);

  List<Comment> findByArticleId(@Param("articleId") String articleId);

  List<Comment> findByArticleIdWithCursor(
      @Param("articleId") String articleId,
      @Param("cursor") DateTime cursor,
      @Param("direction") CursorDirection direction,
      @Param("limit") Integer limit);

  void delete(@Param("id") String id);
}
