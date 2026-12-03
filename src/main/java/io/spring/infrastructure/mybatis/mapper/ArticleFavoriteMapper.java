package io.spring.infrastructure.mybatis.mapper;

import io.spring.core.favorite.ArticleFavorite;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.joda.time.DateTime;

@Mapper
public interface ArticleFavoriteMapper {
  ArticleFavorite find(@Param("articleId") String articleId, @Param("userId") String userId);

  void insert(
      @Param("articleFavorite") ArticleFavorite articleFavorite,
      @Param("createdAt") DateTime createdAt);

  void delete(@Param("favorite") ArticleFavorite favorite);
}
