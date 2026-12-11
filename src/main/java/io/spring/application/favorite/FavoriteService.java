package io.spring.application.favorite;

import io.spring.api.exception.ResourceNotFoundException;
import io.spring.core.article.Article;
import io.spring.core.article.ArticleRepository;
import io.spring.core.favorite.ArticleFavorite;
import io.spring.core.favorite.ArticleFavoriteRepository;
import io.spring.core.user.User;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@AllArgsConstructor
public class FavoriteService {
  private final ArticleRepository articleRepository;
  private final ArticleFavoriteRepository articleFavoriteRepository;

  public Article favorite(String slug, User user) {
    Article article = findArticle(slug);
    articleFavoriteRepository.save(new ArticleFavorite(article.getId(), user.getId()));
    return article;
  }

  public Article unfavorite(String slug, User user) {
    Article article = findArticle(slug);
    articleFavoriteRepository
        .find(article.getId(), user.getId())
        .ifPresent(articleFavoriteRepository::remove);
    return article;
  }

  private Article findArticle(String slug) {
    return articleRepository.findBySlug(slug).orElseThrow(ResourceNotFoundException::new);
  }
}
