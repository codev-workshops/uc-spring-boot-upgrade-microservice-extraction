package io.spring.infrastructure.stats;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.spring.application.ArticleStatsQueryService;
import io.spring.application.data.ArticleStatsData;
import io.spring.application.data.TrendingArticleData;
import io.spring.core.article.Article;
import io.spring.core.article.ArticleRepository;
import io.spring.core.comment.Comment;
import io.spring.core.comment.CommentRepository;
import io.spring.core.favorite.ArticleFavorite;
import io.spring.core.favorite.ArticleFavoriteRepository;
import io.spring.core.stats.ArticleView;
import io.spring.core.stats.ArticleViewRepository;
import io.spring.infrastructure.DbTestBase;
import io.spring.infrastructure.mybatis.readservice.ArticleStatsReadService;
import io.spring.infrastructure.repository.MyBatisArticleFavoriteRepository;
import io.spring.infrastructure.repository.MyBatisArticleRepository;
import io.spring.infrastructure.repository.MyBatisArticleViewRepository;
import io.spring.infrastructure.repository.MyBatisCommentRepository;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.joda.time.DateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "spring.flyway.target=latest")
@Import({
  MyBatisArticleViewRepository.class,
  MyBatisArticleRepository.class,
  MyBatisArticleFavoriteRepository.class,
  MyBatisCommentRepository.class,
  ArticleStatsQueryService.class
})
public class MyBatisArticleStatsRepositoryTest extends DbTestBase {
  @Autowired private ArticleViewRepository articleViewRepository;

  @Autowired private ArticleRepository articleRepository;

  @Autowired private ArticleFavoriteRepository articleFavoriteRepository;

  @Autowired private CommentRepository commentRepository;

  @Autowired private ArticleStatsReadService articleStatsReadService;

  @Autowired private ArticleStatsQueryService articleStatsQueryService;

  @Autowired private JdbcTemplate jdbcTemplate;

  @Test
  public void should_save_views_and_compute_article_stats() {
    Article article =
        new Article(
            "Stats Query Test Article",
            "desc",
            "body",
            Collections.singletonList("java"),
            "user-1",
            DateTime.now().minusDays(3));
    articleRepository.save(article);

    articleViewRepository.save(new ArticleView(article.getId(), "user-1"));
    articleViewRepository.save(new ArticleView(article.getId(), null));

    articleFavoriteRepository.save(new ArticleFavorite(article.getId(), "user-1"));
    articleFavoriteRepository.save(new ArticleFavorite(article.getId(), "user-2"));

    commentRepository.save(new Comment("Great article", "user-2", article.getId()));

    Optional<ArticleStatsData> result = articleStatsQueryService.findBySlug(article.getSlug());
    assertTrue(result.isPresent());
    ArticleStatsData stats = result.get();
    assertEquals(article.getId(), stats.getArticleId());
    assertEquals(article.getSlug(), stats.getSlug());
    assertEquals(2, stats.getViewCount());
    assertEquals(2, stats.getFavoriteCount());
    assertEquals(1, stats.getCommentCount());
    assertEquals(3, stats.getDaysSincePublished());
  }

  @Test
  public void should_find_trending_articles_within_time_window_ordered_desc() {
    Article popular =
        new Article(
            "Popular Recent Article",
            "desc",
            "body",
            Collections.singletonList("java"),
            "user-1",
            DateTime.now().minusDays(2));
    Article oldArticle =
        new Article(
            "Old Favorited Article",
            "desc",
            "body",
            Collections.singletonList("java"),
            "user-1",
            DateTime.now().minusDays(30));
    articleRepository.save(popular);
    articleRepository.save(oldArticle);

    articleFavoriteRepository.save(new ArticleFavorite(popular.getId(), "user-1"));
    articleFavoriteRepository.save(new ArticleFavorite(popular.getId(), "user-2"));
    articleFavoriteRepository.save(new ArticleFavorite(popular.getId(), "user-3"));

    jdbcTemplate.update(
        "INSERT INTO article_favorites (article_id, user_id, created_at) VALUES (?, ?, datetime('now', '-20 days'))",
        oldArticle.getId(),
        "user-1");

    List<TrendingArticleData> trending =
        articleStatsReadService.findTrending(DateTime.now().minusDays(7));

    assertFalse(trending.isEmpty());
    assertTrue(trending.size() <= 10);
    assertEquals(popular.getId(), trending.get(0).getArticleId());
    assertEquals(popular.getSlug(), trending.get(0).getSlug());
    assertEquals(popular.getTitle(), trending.get(0).getTitle());
    assertEquals(3, trending.get(0).getFavoriteCount());
    assertTrue(trending.stream().noneMatch(a -> a.getArticleId().equals(oldArticle.getId())));
    for (int i = 1; i < trending.size(); i++) {
      assertTrue(trending.get(i - 1).getFavoriteCount() >= trending.get(i).getFavoriteCount());
    }
  }
}
