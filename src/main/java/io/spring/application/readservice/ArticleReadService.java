package io.spring.application.readservice;

import io.spring.application.CacheNames;
import io.spring.application.CursorPageParameter;
import io.spring.application.Page;
import io.spring.application.data.ArticleData;
import io.spring.application.data.ArticleStatsData;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.joda.time.DateTime;
import org.springframework.cache.annotation.Cacheable;

@Mapper
public interface ArticleReadService {
  ArticleData findById(@Param("id") String id);

  ArticleData findBySlug(@Param("slug") String slug);

  List<String> queryArticles(
      @Param("tag") String tag,
      @Param("author") String author,
      @Param("favoritedBy") String favoritedBy,
      @Param("page") Page page);

  @Cacheable(CacheNames.ARTICLE_COUNTS)
  int countArticle(
      @Param("tag") String tag,
      @Param("author") String author,
      @Param("favoritedBy") String favoritedBy);

  List<ArticleData> findArticles(@Param("articleIds") List<String> articleIds);

  List<String> findArticleIdsOfAuthors(
      @Param("authors") List<String> authors, @Param("page") Page page);

  List<String> findArticleIdsOfAuthorsWithCursor(
      @Param("authors") List<String> authors, @Param("page") CursorPageParameter page);

  int countFeedSize(@Param("authors") List<String> authors);

  List<String> findBookmarkedArticleIds(@Param("userId") String userId, @Param("page") Page page);

  int countBookmarkedArticles(@Param("userId") String userId);

  List<String> findArticlesWithCursor(
      @Param("tag") String tag,
      @Param("author") String author,
      @Param("favoritedBy") String favoritedBy,
      @Param("page") CursorPageParameter page);

  ArticleStatsData findArticleStats(@Param("slug") String slug);

  List<String> findTrendingArticleIds(@Param("since") DateTime since);

  void insertArticleView(
      @Param("articleId") String articleId,
      @Param("userId") String userId,
      @Param("viewedAt") DateTime viewedAt);
}
