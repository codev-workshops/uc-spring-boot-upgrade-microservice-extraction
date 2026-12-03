package io.spring.comments.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.spring.comments.application.data.CommentData;
import io.spring.comments.core.comment.Comment;
import io.spring.comments.core.comment.CommentRepository;
import io.spring.comments.core.comment.CursorDirection;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.joda.time.DateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

public class CommentServiceTest {
  private CommentRepository commentRepository;
  private CommentService commentService;

  @BeforeEach
  public void setUp() {
    commentRepository = Mockito.mock(CommentRepository.class);
    commentService = new CommentService(commentRepository);
  }

  @Test
  public void should_create_comment() {
    CommentData data = commentService.createComment("article-1", "user-1", "hello");

    verify(commentRepository).save(any(Comment.class));
    assertEquals("article-1", data.getArticleId());
    assertEquals("user-1", data.getAuthorId());
    assertEquals("hello", data.getBody());
    assertEquals(data.getCreatedAt(), data.getUpdatedAt());
  }

  @Test
  public void should_find_comment_by_id() {
    Comment comment = new Comment("hello", "user-1", "article-1");
    when(commentRepository.findById("article-1", comment.getId())).thenReturn(Optional.of(comment));

    Optional<CommentData> data = commentService.findById("article-1", comment.getId());

    assertTrue(data.isPresent());
    assertEquals(comment.getId(), data.get().getId());
    assertFalse(commentService.findById("article-1", "missing").isPresent());
  }

  @Test
  public void should_find_comments_by_article() {
    Comment comment = new Comment("hello", "user-1", "article-1");
    when(commentRepository.findByArticleId("article-1")).thenReturn(Arrays.asList(comment));

    List<CommentData> comments = commentService.findByArticleId("article-1");

    assertEquals(1, comments.size());
    assertEquals(comment.getId(), comments.get(0).getId());
  }

  @Test
  public void should_find_comments_by_article_with_cursor() {
    DateTime cursor = new DateTime();
    Comment comment = new Comment("hello", "user-1", "article-1");
    when(commentRepository.findByArticleIdWithCursor("article-1", cursor, CursorDirection.NEXT, 5))
        .thenReturn(Arrays.asList(comment));

    List<CommentData> comments =
        commentService.findByArticleIdWithCursor("article-1", cursor, CursorDirection.NEXT, 5);

    assertEquals(1, comments.size());
  }

  @Test
  public void should_delete_existing_comment_only() {
    Comment comment = new Comment("hello", "user-1", "article-1");
    when(commentRepository.findById("article-1", comment.getId())).thenReturn(Optional.of(comment));

    assertTrue(commentService.deleteComment("article-1", comment.getId()));
    verify(commentRepository).remove(comment);

    assertFalse(commentService.deleteComment("article-1", "missing"));
    verify(commentRepository, never()).remove(Mockito.argThat(c -> c != comment));
  }
}
