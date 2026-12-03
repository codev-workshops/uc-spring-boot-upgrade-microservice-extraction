package io.spring.application.favorite;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.spring.api.exception.ResourceNotFoundException;
import io.spring.core.article.Article;
import io.spring.core.article.ArticleRepository;
import io.spring.core.favorite.ArticleFavorite;
import io.spring.core.favorite.ArticleFavoriteRepository;
import io.spring.core.user.User;
import java.util.Arrays;
import java.util.Optional;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

public class FavoriteServiceTest {
  private ArticleRepository articleRepository;
  private ArticleFavoriteRepository articleFavoriteRepository;
  private FavoriteService favoriteService;
  private User user;
  private Article article;

  @BeforeEach
  public void setUp() {
    articleRepository = mock(ArticleRepository.class);
    articleFavoriteRepository = mock(ArticleFavoriteRepository.class);
    favoriteService = new FavoriteService(articleRepository, articleFavoriteRepository);
    user = new User("john@jacob.com", "johnjacob", "123", "", "");
    article = new Article("title", "desc", "body", Arrays.asList("java"), "author-id");
    when(articleRepository.findBySlug(eq(article.getSlug()))).thenReturn(Optional.of(article));
  }

  @Test
  public void should_favorite_article() {
    Assertions.assertEquals(article, favoriteService.favorite(article.getSlug(), user));

    ArgumentCaptor<ArticleFavorite> captor = ArgumentCaptor.forClass(ArticleFavorite.class);
    verify(articleFavoriteRepository).save(captor.capture());
    Assertions.assertEquals(article.getId(), captor.getValue().getArticleId());
    Assertions.assertEquals(user.getId(), captor.getValue().getUserId());
  }

  @Test
  public void should_unfavorite_favorited_article() {
    ArticleFavorite favorite = new ArticleFavorite(article.getId(), user.getId());
    when(articleFavoriteRepository.find(eq(article.getId()), eq(user.getId())))
        .thenReturn(Optional.of(favorite));

    Assertions.assertEquals(article, favoriteService.unfavorite(article.getSlug(), user));
    verify(articleFavoriteRepository).remove(eq(favorite));
  }

  @Test
  public void should_ignore_unfavorite_of_article_not_favorited() {
    when(articleFavoriteRepository.find(eq(article.getId()), eq(user.getId())))
        .thenReturn(Optional.empty());

    favoriteService.unfavorite(article.getSlug(), user);

    verify(articleFavoriteRepository, never()).remove(any());
  }

  @Test
  public void should_throw_not_found_for_unknown_article() {
    when(articleRepository.findBySlug(eq("missing"))).thenReturn(Optional.empty());

    Assertions.assertThrows(
        ResourceNotFoundException.class, () -> favoriteService.favorite("missing", user));
    Assertions.assertThrows(
        ResourceNotFoundException.class, () -> favoriteService.unfavorite("missing", user));
    verify(articleFavoriteRepository, never()).save(any());
  }
}
