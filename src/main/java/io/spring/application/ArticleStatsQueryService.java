package io.spring.application;

import io.spring.application.data.ArticleStatsData;
import io.spring.application.data.TrendingArticleData;
import io.spring.core.article.Article;
import io.spring.core.article.ArticleRepository;
import io.spring.infrastructure.mybatis.readservice.ArticleFavoritesReadService;
import io.spring.infrastructure.mybatis.readservice.ArticleStatsReadService;
import java.util.List;
import java.util.Optional;
import lombok.AllArgsConstructor;
import org.joda.time.DateTime;
import org.joda.time.Days;
import org.springframework.stereotype.Service;

@Service
@AllArgsConstructor
public class ArticleStatsQueryService {
  private ArticleRepository articleRepository;
  private ArticleStatsReadService articleStatsReadService;
  private ArticleFavoritesReadService articleFavoritesReadService;

  public Optional<ArticleStatsData> findBySlug(String slug) {
    return articleRepository.findBySlug(slug).map(this::getStatsForArticle);
  }

  public ArticleStatsData getStatsForArticle(Article article) {
    int viewCount = articleStatsReadService.viewCount(article.getId());
    int favoriteCount = articleFavoritesReadService.articleFavoriteCount(article.getId());
    int commentCount = articleStatsReadService.commentCount(article.getId());
    int daysSincePublished =
        article.getCreatedAt() != null
            ? Math.max(0, Days.daysBetween(article.getCreatedAt(), DateTime.now()).getDays())
            : 0;
    return new ArticleStatsData(
        article.getId(),
        article.getSlug(),
        article.getTitle(),
        viewCount,
        favoriteCount,
        commentCount,
        daysSincePublished);
  }

  public List<TrendingArticleData> findTrending() {
    return findTrending(DateTime.now().minusDays(7));
  }

  public List<TrendingArticleData> findTrending(DateTime since) {
    return articleStatsReadService.findTrending(since);
  }
}
