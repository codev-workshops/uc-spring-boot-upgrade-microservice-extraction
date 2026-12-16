package io.spring.infrastructure.mybatis.readservice;

import io.spring.CacheConfig;
import io.spring.application.data.ArticleFavoriteCount;
import io.spring.core.user.User;
import java.util.List;
import java.util.Set;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.cache.annotation.Cacheable;

@Mapper
public interface ArticleFavoritesReadService {
  boolean isUserFavorite(@Param("userId") String userId, @Param("articleId") String articleId);

  @Cacheable(cacheNames = CacheConfig.ARTICLE_FAVORITE_COUNT, key = "#articleId")
  int articleFavoriteCount(@Param("articleId") String articleId);

  @Cacheable(cacheNames = CacheConfig.ARTICLES_FAVORITE_COUNT, key = "#ids")
  List<ArticleFavoriteCount> articlesFavoriteCount(@Param("ids") List<String> ids);

  Set<String> userFavorites(@Param("ids") List<String> ids, @Param("currentUser") User currentUser);
}
