package io.spring.comments.infrastructure;

import io.spring.comments.core.comment.Comment;
import io.spring.comments.core.comment.CommentRepository;
import io.spring.comments.core.comment.CursorDirection;
import io.spring.comments.infrastructure.repository.MyBatisCommentRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase.Replace;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = Replace.NONE)
@MybatisTest
@Import({MyBatisCommentRepository.class})
public class MyBatisCommentRepositoryTest {
  @Autowired private CommentRepository commentRepository;

  @Test
  public void should_create_and_fetch_comment_success() {
    Comment comment = new Comment("content", "123", "456");
    commentRepository.save(comment);

    Optional<Comment> optional = commentRepository.findById("456", comment.getId());
    Assertions.assertTrue(optional.isPresent());
    Assertions.assertEquals(optional.get(), comment);
    Assertions.assertEquals("123", optional.get().getUserId());
  }

  @Test
  public void should_find_by_article_and_remove() {
    Comment comment = new Comment("content", "123", "article-x");
    commentRepository.save(comment);

    List<Comment> comments = commentRepository.findByArticleId("article-x");
    Assertions.assertEquals(1, comments.size());
    Assertions.assertEquals(
        1,
        commentRepository
            .findByArticleIdWithCursor("article-x", null, CursorDirection.NEXT, 10)
            .size());

    commentRepository.remove(comment);
    Assertions.assertFalse(commentRepository.findById("article-x", comment.getId()).isPresent());
  }
}
