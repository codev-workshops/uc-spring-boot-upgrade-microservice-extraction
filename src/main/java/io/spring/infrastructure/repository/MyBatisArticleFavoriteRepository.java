package io.spring.infrastructure.repository;

import io.spring.CacheConfig;
import io.spring.core.favorite.ArticleFavorite;
import io.spring.core.favorite.ArticleFavoriteRepository;
import io.spring.infrastructure.mybatis.mapper.ArticleFavoriteMapper;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Repository;

@Repository
public class MyBatisArticleFavoriteRepository implements ArticleFavoriteRepository {
  private ArticleFavoriteMapper mapper;

  @Autowired
  public MyBatisArticleFavoriteRepository(ArticleFavoriteMapper mapper) {
    this.mapper = mapper;
  }

  @Override
  @Caching(
      evict = {
        @CacheEvict(
            cacheNames = CacheConfig.ARTICLE_FAVORITE_COUNT,
            key = "#articleFavorite.articleId"),
        @CacheEvict(cacheNames = CacheConfig.ARTICLES_FAVORITE_COUNT, allEntries = true)
      })
  public void save(ArticleFavorite articleFavorite) {
    if (mapper.find(articleFavorite.getArticleId(), articleFavorite.getUserId()) == null) {
      mapper.insert(articleFavorite);
    }
  }

  @Override
  public Optional<ArticleFavorite> find(String articleId, String userId) {
    return Optional.ofNullable(mapper.find(articleId, userId));
  }

  @Override
  @Caching(
      evict = {
        @CacheEvict(cacheNames = CacheConfig.ARTICLE_FAVORITE_COUNT, key = "#favorite.articleId"),
        @CacheEvict(cacheNames = CacheConfig.ARTICLES_FAVORITE_COUNT, allEntries = true)
      })
  public void remove(ArticleFavorite favorite) {
    mapper.delete(favorite);
  }
}
