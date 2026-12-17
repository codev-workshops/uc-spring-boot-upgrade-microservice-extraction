package io.spring.application.article;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.spring.api.exception.NoAuthorizationException;
import io.spring.api.exception.ResourceNotFoundException;
import io.spring.core.article.Article;
import io.spring.core.article.ArticleRepository;
import io.spring.core.article.Tag;
import io.spring.core.user.User;
import java.util.Arrays;
import java.util.Optional;
import java.util.stream.Collectors;
import org.joda.time.DateTime;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

public class ArticleCommandServiceTest {
  private ArticleRepository articleRepository;
  private ArticleCommandService articleCommandService;
  private User user;
  private SimpleMeterRegistry meterRegistry;

  @BeforeEach
  public void setUp() {
    articleRepository = mock(ArticleRepository.class);
    meterRegistry = new SimpleMeterRegistry();
    articleCommandService = new ArticleCommandService(articleRepository, meterRegistry);
    user = new User("john@jacob.com", "johnjacob", "123", "", "");
  }

  @Test
  public void should_create_and_save_article_for_creator() {
    NewArticleParam param =
        NewArticleParam.builder()
            .title("How to train your dragon")
            .description("desc")
            .body("body")
            .tagList(Arrays.asList("java", "spring"))
            .build();

    Article article = articleCommandService.createArticle(param, user);

    ArgumentCaptor<Article> captor = ArgumentCaptor.forClass(Article.class);
    verify(articleRepository).save(captor.capture());
    Article saved = captor.getValue();
    Assertions.assertEquals(article, saved);
    Assertions.assertEquals("How to train your dragon", saved.getTitle());
    Assertions.assertEquals("how-to-train-your-dragon", saved.getSlug());
    Assertions.assertEquals(user.getId(), saved.getUserId());
    Assertions.assertEquals(
        Arrays.asList("java", "spring"),
        saved.getTags().stream().map(Tag::getName).collect(Collectors.toList()));
    Assertions.assertEquals(1.0, meterRegistry.counter("articles.created").count());
  }

  @Test
  public void should_update_and_save_article() {
    Article article =
        new Article(
            "old title",
            "old desc",
            "old body",
            Arrays.asList("java"),
            user.getId(),
            new DateTime(2020, 1, 1, 0, 0));

    articleCommandService.updateArticle(
        article, new UpdateArticleParam("new title", "new body", ""), user);

    ArgumentCaptor<Article> captor = ArgumentCaptor.forClass(Article.class);
    verify(articleRepository).save(captor.capture());
    Article saved = captor.getValue();
    Assertions.assertEquals("new title", saved.getTitle());
    Assertions.assertEquals("new-title", saved.getSlug());
    Assertions.assertEquals("new body", saved.getBody());
    Assertions.assertEquals("old desc", saved.getDescription());
    Assertions.assertTrue(saved.getUpdatedAt().isAfter(saved.getCreatedAt()));
    Assertions.assertEquals(1.0, meterRegistry.counter("articles.updated").count());
  }

  @Test
  public void should_update_article_by_slug_for_author() {
    Article article = new Article("old title", "desc", "body", Arrays.asList("java"), user.getId());
    when(articleRepository.findBySlug(eq(article.getSlug()))).thenReturn(Optional.of(article));

    Article updated =
        articleCommandService.updateArticle(
            article.getSlug(), new UpdateArticleParam("new title", "", ""), user);

    Assertions.assertEquals("new title", updated.getTitle());
    verify(articleRepository).save(eq(article));
  }

  @Test
  public void should_reject_update_by_other_user() {
    User other = new User("other@test.com", "other", "123", "", "");
    Article article = new Article("title", "desc", "body", Arrays.asList("java"), user.getId());

    Assertions.assertThrows(
        NoAuthorizationException.class,
        () -> articleCommandService.updateArticle(article, new UpdateArticleParam(), other));
    verify(articleRepository, never()).save(any());
  }

  @Test
  public void should_throw_not_found_for_unknown_slug() {
    when(articleRepository.findBySlug(eq("missing"))).thenReturn(Optional.empty());

    Assertions.assertThrows(
        ResourceNotFoundException.class, () -> articleCommandService.findBySlug("missing"));
    Assertions.assertThrows(
        ResourceNotFoundException.class,
        () -> articleCommandService.deleteArticle("missing", user));
  }

  @Test
  public void should_delete_article_of_author() {
    Article article = new Article("title", "desc", "body", Arrays.asList("java"), user.getId());
    when(articleRepository.findBySlug(eq(article.getSlug()))).thenReturn(Optional.of(article));

    articleCommandService.deleteArticle(article.getSlug(), user);

    verify(articleRepository).remove(eq(article));
  }

  @Test
  public void should_reject_delete_by_other_user() {
    User other = new User("other@test.com", "other", "123", "", "");
    Article article = new Article("title", "desc", "body", Arrays.asList("java"), user.getId());
    when(articleRepository.findBySlug(eq(article.getSlug()))).thenReturn(Optional.of(article));

    Assertions.assertThrows(
        NoAuthorizationException.class,
        () -> articleCommandService.deleteArticle(article.getSlug(), other));
    verify(articleRepository, never()).remove(any());
  }
}
