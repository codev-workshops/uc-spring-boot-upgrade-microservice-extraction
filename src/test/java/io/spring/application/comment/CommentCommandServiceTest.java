package io.spring.application.comment;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.spring.api.exception.NoAuthorizationException;
import io.spring.api.exception.ResourceNotFoundException;
import io.spring.core.article.Article;
import io.spring.core.article.ArticleRepository;
import io.spring.core.comment.Comment;
import io.spring.core.comment.CommentRepository;
import io.spring.core.user.User;
import java.util.Arrays;
import java.util.Optional;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class CommentCommandServiceTest {
  private ArticleRepository articleRepository;
  private CommentRepository commentRepository;
  private CommentCommandService commentCommandService;
  private User user;
  private User articleAuthor;
  private Article article;

  @BeforeEach
  public void setUp() {
    articleRepository = mock(ArticleRepository.class);
    commentRepository = mock(CommentRepository.class);
    commentCommandService = new CommentCommandService(articleRepository, commentRepository);
    user = new User("john@jacob.com", "johnjacob", "123", "", "");
    articleAuthor = new User("author@test.com", "author", "123", "", "");
    article = new Article("title", "desc", "body", Arrays.asList("java"), articleAuthor.getId());
    when(articleRepository.findBySlug(eq(article.getSlug()))).thenReturn(Optional.of(article));
  }

  @Test
  public void should_create_comment_on_article() {
    Comment comment = commentCommandService.createComment(article.getSlug(), "hello", user);

    Assertions.assertEquals("hello", comment.getBody());
    Assertions.assertEquals(user.getId(), comment.getUserId());
    Assertions.assertEquals(article.getId(), comment.getArticleId());
    verify(commentRepository).save(eq(comment));
  }

  @Test
  public void should_throw_not_found_when_commenting_unknown_article() {
    when(articleRepository.findBySlug(eq("missing"))).thenReturn(Optional.empty());

    Assertions.assertThrows(
        ResourceNotFoundException.class,
        () -> commentCommandService.createComment("missing", "hello", user));
    verify(commentRepository, never()).save(any());
  }

  @Test
  public void should_let_comment_and_article_authors_delete_comment() {
    Comment comment = new Comment("body", user.getId(), article.getId());
    when(commentRepository.findById(eq(article.getId()), eq(comment.getId())))
        .thenReturn(Optional.of(comment));

    commentCommandService.deleteComment(article.getSlug(), comment.getId(), user);
    commentCommandService.deleteComment(article.getSlug(), comment.getId(), articleAuthor);

    verify(commentRepository, org.mockito.Mockito.times(2)).remove(eq(comment));
  }

  @Test
  public void should_reject_delete_by_other_user() {
    User stranger = new User("stranger@test.com", "stranger", "123", "", "");
    Comment comment = new Comment("body", user.getId(), article.getId());
    when(commentRepository.findById(eq(article.getId()), eq(comment.getId())))
        .thenReturn(Optional.of(comment));

    Assertions.assertThrows(
        NoAuthorizationException.class,
        () -> commentCommandService.deleteComment(article.getSlug(), comment.getId(), stranger));
    verify(commentRepository, never()).remove(any());
  }

  @Test
  public void should_throw_not_found_for_unknown_comment() {
    when(commentRepository.findById(eq(article.getId()), eq("missing")))
        .thenReturn(Optional.empty());

    Assertions.assertThrows(
        ResourceNotFoundException.class,
        () -> commentCommandService.deleteComment(article.getSlug(), "missing", user));
  }
}
