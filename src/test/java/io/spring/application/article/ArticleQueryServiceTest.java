package io.spring.application.article;

import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;

import io.spring.application.ArticleQueryService;
import io.spring.application.CursorPageParameter;
import io.spring.application.CursorPager;
import io.spring.application.CursorPager.Direction;
import io.spring.application.DateTimeCursor;
import io.spring.application.Page;
import io.spring.application.data.ArticleData;
import io.spring.application.data.ArticleDataList;
import io.spring.application.data.ArticleStatsData;
import io.spring.application.readservice.ArticleFavoritesReadService;
import io.spring.application.readservice.ArticleReadService;
import io.spring.application.readservice.UserRelationshipReadService;
import io.spring.core.article.Article;
import io.spring.core.article.ArticleRepository;
import io.spring.core.comment.Comment;
import io.spring.core.comment.CommentRepository;
import io.spring.core.favorite.ArticleFavorite;
import io.spring.core.favorite.ArticleFavoriteRepository;
import io.spring.core.user.FollowRelation;
import io.spring.core.user.User;
import io.spring.core.user.UserRepository;
import io.spring.infrastructure.DbTestBase;
import io.spring.infrastructure.mybatis.mapper.ArticleFavoriteMapper;
import io.spring.infrastructure.repository.MyBatisArticleFavoriteRepository;
import io.spring.infrastructure.repository.MyBatisArticleRepository;
import io.spring.infrastructure.repository.MyBatisCommentRepository;
import io.spring.infrastructure.repository.MyBatisUserRepository;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.joda.time.DateTime;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.AdditionalAnswers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

@Import({
  ArticleQueryService.class,
  MyBatisUserRepository.class,
  MyBatisArticleRepository.class,
  MyBatisArticleFavoriteRepository.class,
  MyBatisCommentRepository.class
})
public class ArticleQueryServiceTest extends DbTestBase {
  @Autowired private ArticleQueryService queryService;

  @Autowired private ArticleRepository articleRepository;

  @Autowired private UserRepository userRepository;

  @Autowired private ArticleFavoriteRepository articleFavoriteRepository;

  @Autowired private ArticleFavoriteMapper articleFavoriteMapper;

  @Autowired private CommentRepository commentRepository;

  @Autowired private ArticleReadService articleReadService;

  @Autowired private UserRelationshipReadService userRelationshipReadService;

  @Autowired private ArticleFavoritesReadService articleFavoritesReadService;

  private User user;
  private Article article;

  @BeforeEach
  public void setUp() {
    user = new User("aisensiy@gmail.com", "aisensiy", "123", "", "");
    userRepository.save(user);
    article =
        new Article(
            "test", "desc", "body", Arrays.asList("java", "spring"), user.getId(), new DateTime());
    articleRepository.save(article);
  }

  @Test
  public void should_fetch_article_success() {
    Optional<ArticleData> optional = queryService.findById(article.getId(), user);
    Assertions.assertTrue(optional.isPresent());

    ArticleData fetched = optional.get();
    Assertions.assertEquals(fetched.getFavoritesCount(), 0);
    Assertions.assertFalse(fetched.isFavorited());
    Assertions.assertNotNull(fetched.getCreatedAt());
    Assertions.assertNotNull(fetched.getUpdatedAt());
    Assertions.assertTrue(fetched.getTagList().contains("java"));
  }

  @Test
  public void should_get_article_with_right_favorite_and_favorite_count() {
    User anotherUser = new User("other@test.com", "other", "123", "", "");
    userRepository.save(anotherUser);
    articleFavoriteRepository.save(new ArticleFavorite(article.getId(), anotherUser.getId()));

    Optional<ArticleData> optional = queryService.findById(article.getId(), anotherUser);
    Assertions.assertTrue(optional.isPresent());

    ArticleData articleData = optional.get();
    Assertions.assertEquals(articleData.getFavoritesCount(), 1);
    Assertions.assertTrue(articleData.isFavorited());
  }

  @Test
  public void should_get_default_article_list() {
    Article anotherArticle =
        new Article(
            "new article",
            "desc",
            "body",
            Arrays.asList("test"),
            user.getId(),
            new DateTime().minusHours(1));
    articleRepository.save(anotherArticle);

    ArticleDataList recentArticles =
        queryService.findRecentArticles(null, null, null, new Page(), user);
    Assertions.assertEquals(recentArticles.getCount(), 2);
    Assertions.assertEquals(recentArticles.getArticleDatas().size(), 2);
    Assertions.assertEquals(recentArticles.getArticleDatas().get(0).getId(), article.getId());

    ArticleDataList nodata =
        queryService.findRecentArticles(null, null, null, new Page(2, 10), user);
    Assertions.assertEquals(nodata.getCount(), 2);
    Assertions.assertEquals(nodata.getArticleDatas().size(), 0);
  }

  @Test
  public void should_get_default_article_list_by_cursor() {
    Article anotherArticle =
        new Article(
            "new article",
            "desc",
            "body",
            Arrays.asList("test"),
            user.getId(),
            new DateTime().minusHours(1));
    articleRepository.save(anotherArticle);

    CursorPager<ArticleData> recentArticles =
        queryService.findRecentArticlesWithCursor(
            null, null, null, new CursorPageParameter<>(null, 20, Direction.NEXT), user);
    Assertions.assertEquals(recentArticles.getData().size(), 2);
    Assertions.assertEquals(recentArticles.getData().get(0).getId(), article.getId());

    CursorPager<ArticleData> nodata =
        queryService.findRecentArticlesWithCursor(
            null,
            null,
            null,
            new CursorPageParameter<DateTime>(
                DateTimeCursor.parse(recentArticles.getEndCursor().toString()), 20, Direction.NEXT),
            user);
    Assertions.assertEquals(nodata.getData().size(), 0);
    Assertions.assertEquals(nodata.getStartCursor(), null);

    CursorPager<ArticleData> prevArticles =
        queryService.findRecentArticlesWithCursor(
            null, null, null, new CursorPageParameter<>(null, 20, Direction.PREV), user);
    Assertions.assertEquals(prevArticles.getData().size(), 2);
  }

  @Test
  public void should_query_article_by_author() {
    User anotherUser = new User("other@email.com", "other", "123", "", "");
    userRepository.save(anotherUser);

    Article anotherArticle =
        new Article("new article", "desc", "body", Arrays.asList("test"), anotherUser.getId());
    articleRepository.save(anotherArticle);

    ArticleDataList recentArticles =
        queryService.findRecentArticles(null, user.getUsername(), null, new Page(), user);
    Assertions.assertEquals(recentArticles.getArticleDatas().size(), 1);
    Assertions.assertEquals(recentArticles.getCount(), 1);
  }

  @Test
  public void should_query_article_by_favorite() {
    User anotherUser = new User("other@email.com", "other", "123", "", "");
    userRepository.save(anotherUser);

    Article anotherArticle =
        new Article("new article", "desc", "body", Arrays.asList("test"), anotherUser.getId());
    articleRepository.save(anotherArticle);

    ArticleFavorite articleFavorite = new ArticleFavorite(article.getId(), anotherUser.getId());
    articleFavoriteRepository.save(articleFavorite);

    ArticleDataList recentArticles =
        queryService.findRecentArticles(
            null, null, anotherUser.getUsername(), new Page(), anotherUser);
    Assertions.assertEquals(recentArticles.getArticleDatas().size(), 1);
    Assertions.assertEquals(recentArticles.getCount(), 1);
    ArticleData articleData = recentArticles.getArticleDatas().get(0);
    Assertions.assertEquals(articleData.getId(), article.getId());
    Assertions.assertEquals(articleData.getFavoritesCount(), 1);
    Assertions.assertTrue(articleData.isFavorited());
  }

  @Test
  public void should_query_article_by_tag() {
    Article anotherArticle =
        new Article("new article", "desc", "body", Arrays.asList("test"), user.getId());
    articleRepository.save(anotherArticle);

    ArticleDataList recentArticles =
        queryService.findRecentArticles("spring", null, null, new Page(), user);
    Assertions.assertEquals(recentArticles.getArticleDatas().size(), 1);
    Assertions.assertEquals(recentArticles.getCount(), 1);
    Assertions.assertEquals(recentArticles.getArticleDatas().get(0).getId(), article.getId());

    ArticleDataList notag = queryService.findRecentArticles("notag", null, null, new Page(), user);
    Assertions.assertEquals(notag.getCount(), 0);
  }

  @Test
  public void should_show_following_if_user_followed_author() {
    User anotherUser = new User("other@email.com", "other", "123", "", "");
    userRepository.save(anotherUser);

    FollowRelation followRelation = new FollowRelation(anotherUser.getId(), user.getId());
    userRepository.saveRelation(followRelation);

    ArticleDataList recentArticles =
        queryService.findRecentArticles(null, null, null, new Page(), anotherUser);
    Assertions.assertEquals(recentArticles.getCount(), 1);
    ArticleData articleData = recentArticles.getArticleDatas().get(0);
    Assertions.assertTrue(articleData.getProfileData().isFollowing());
  }

  @Test
  public void should_get_user_feed() {
    User anotherUser = new User("other@email.com", "other", "123", "", "");
    userRepository.save(anotherUser);

    FollowRelation followRelation = new FollowRelation(anotherUser.getId(), user.getId());
    userRepository.saveRelation(followRelation);

    ArticleDataList userFeed = queryService.findUserFeed(user, new Page());
    Assertions.assertEquals(userFeed.getCount(), 0);

    ArticleDataList anotherUserFeed = queryService.findUserFeed(anotherUser, new Page());
    Assertions.assertEquals(anotherUserFeed.getCount(), 1);
    ArticleData articleData = anotherUserFeed.getArticleDatas().get(0);
    Assertions.assertTrue(articleData.getProfileData().isFollowing());
  }

  @Test
  public void should_page_user_feed_by_article_newest_first() {
    User follower = new User("follower@email.com", "follower", "123", "", "");
    userRepository.save(follower);
    userRepository.saveRelation(new FollowRelation(follower.getId(), user.getId()));
    for (int i = 1; i <= 3; i++) {
      articleRepository.save(
          new Article(
              "older " + i,
              "desc",
              "body",
              Arrays.asList("java", "spring", "tag" + i),
              user.getId(),
              new DateTime().minusHours(i)));
    }

    ArticleDataList firstPage = queryService.findUserFeed(follower, new Page(0, 3));
    Assertions.assertEquals(4, firstPage.getCount());
    Assertions.assertEquals(3, firstPage.getArticleDatas().size());
    Assertions.assertEquals(article.getId(), firstPage.getArticleDatas().get(0).getId());
    Assertions.assertEquals("older 2", firstPage.getArticleDatas().get(2).getTitle());
    Assertions.assertEquals(3, firstPage.getArticleDatas().get(1).getTagList().size());

    ArticleDataList secondPage = queryService.findUserFeed(follower, new Page(3, 3));
    Assertions.assertEquals(1, secondPage.getArticleDatas().size());
    Assertions.assertEquals("older 3", secondPage.getArticleDatas().get(0).getTitle());

    ArticleDataList pastTheEnd = queryService.findUserFeed(follower, new Page(10, 3));
    Assertions.assertTrue(pastTheEnd.getArticleDatas().isEmpty());
    Assertions.assertEquals(4, pastTheEnd.getCount());

    CursorPager<ArticleData> cursorPage =
        queryService.findUserFeedWithCursor(
            follower, new CursorPageParameter<>(null, 3, Direction.NEXT));
    Assertions.assertEquals(3, cursorPage.getData().size());
    Assertions.assertTrue(cursorPage.hasNext());
    Assertions.assertEquals(article.getId(), cursorPage.getData().get(0).getId());
  }

  @Test
  public void should_compute_article_stats_and_record_views() {
    User viewer = new User("viewer@email.com", "viewer", "123", "", "");
    userRepository.save(viewer);

    Article oldArticle =
        new Article(
            "stats article",
            "desc",
            "body",
            Arrays.asList("java"),
            user.getId(),
            DateTime.now().minusDays(4));
    articleRepository.save(oldArticle);

    queryService.recordView(oldArticle.getId(), viewer);
    queryService.recordView(oldArticle.getId(), null);
    articleFavoriteRepository.save(new ArticleFavorite(oldArticle.getId(), viewer.getId()));
    commentRepository.save(new Comment("nice", viewer.getId(), oldArticle.getId()));

    Optional<ArticleStatsData> statsOpt = queryService.findStatsBySlug(oldArticle.getSlug());
    Assertions.assertTrue(statsOpt.isPresent());
    ArticleStatsData stats = statsOpt.get();
    Assertions.assertEquals(2, stats.getViewCount());
    Assertions.assertEquals(1, stats.getFavoritesCount());
    Assertions.assertEquals(1, stats.getCommentCount());
    Assertions.assertEquals(4, stats.getDaysSincePublished());

    Assertions.assertFalse(queryService.findStatsBySlug("does-not-exist").isPresent());
  }

  @Test
  public void should_return_trending_articles_ordered_by_recent_favorites() {
    User user2 = new User("u2@email.com", "user2", "123", "", "");
    User user3 = new User("u3@email.com", "user3", "123", "", "");
    userRepository.save(user2);
    userRepository.save(user3);

    Article popular =
        new Article(
            "popular article",
            "desc",
            "body",
            Arrays.asList("java"),
            user.getId(),
            DateTime.now().minusDays(2));
    Article stale =
        new Article(
            "stale article",
            "desc",
            "body",
            Arrays.asList("java"),
            user.getId(),
            DateTime.now().minusDays(10));
    articleRepository.save(popular);
    articleRepository.save(stale);

    articleFavoriteRepository.save(new ArticleFavorite(popular.getId(), user2.getId()));
    articleFavoriteRepository.save(new ArticleFavorite(popular.getId(), user3.getId()));
    articleFavoriteRepository.save(new ArticleFavorite(article.getId(), user2.getId()));
    articleFavoriteMapper.insert(
        new ArticleFavorite(stale.getId(), user2.getId()), DateTime.now().minusDays(10));

    ArticleDataList trending = queryService.findTrendingArticles(user2);
    Assertions.assertEquals(2, trending.getCount());
    Assertions.assertEquals(popular.getId(), trending.getArticleDatas().get(0).getId());
    Assertions.assertEquals(article.getId(), trending.getArticleDatas().get(1).getId());
    Assertions.assertTrue(trending.getArticleDatas().get(0).isFavorited());
  }

  @Test
  public void should_list_articles_when_an_article_is_deleted_while_the_page_is_assembled() {
    Article deleted = saveArticleToBeDeleted();
    ArticleQueryService racingQueryService = queryServiceDeletingAfterPageLoad(deleted);

    ArticleDataList list =
        racingQueryService.findRecentArticles(null, null, null, new Page(), user);

    assertFavoriteCounts(list.getArticleDatas(), deleted);
  }

  @Test
  public void
      should_list_articles_by_cursor_when_an_article_is_deleted_while_the_page_is_assembled() {
    Article deleted = saveArticleToBeDeleted();
    ArticleQueryService racingQueryService = queryServiceDeletingAfterPageLoad(deleted);

    CursorPager<ArticleData> pager =
        racingQueryService.findRecentArticlesWithCursor(
            null, null, null, new CursorPageParameter<>(null, 20, Direction.NEXT), user);

    assertFavoriteCounts(pager.getData(), deleted);
  }

  @Test
  public void should_return_empty_page_when_all_listed_articles_are_deleted_before_loading() {
    ArticleDataList list =
        queryServiceDeletingAllBeforePageLoad()
            .findRecentArticles(null, null, null, new Page(), user);

    Assertions.assertTrue(list.getArticleDatas().isEmpty());
  }

  @Test
  public void
      should_return_empty_cursor_page_when_all_listed_articles_are_deleted_before_loading() {
    CursorPager<ArticleData> pager =
        queryServiceDeletingAllBeforePageLoad()
            .findRecentArticlesWithCursor(
                null, null, null, new CursorPageParameter<>(null, 20, Direction.NEXT), user);

    Assertions.assertTrue(pager.getData().isEmpty());
  }

  private ArticleQueryService queryServiceDeletingAllBeforePageLoad() {
    Article deleted = saveArticleToBeDeleted();
    ArticleReadService racingReadService =
        mock(ArticleReadService.class, AdditionalAnswers.delegatesTo(articleReadService));
    doAnswer(
            invocation -> {
              articleRepository.remove(article);
              articleRepository.remove(deleted);
              return articleReadService.findArticles(invocation.getArgument(0));
            })
        .when(racingReadService)
        .findArticles(anyList());
    return new ArticleQueryService(
        racingReadService, userRelationshipReadService, articleFavoritesReadService);
  }

  private Article saveArticleToBeDeleted() {
    Article deleted =
        new Article("deleted", "desc", "body", Arrays.asList("java"), user.getId(), new DateTime());
    articleRepository.save(deleted);
    articleFavoriteRepository.save(new ArticleFavorite(article.getId(), user.getId()));
    return deleted;
  }

  // Simulates another user deleting an article between the page query and the favorite-count
  // lookup, as seen under the Gatling create/delete load.
  private ArticleQueryService queryServiceDeletingAfterPageLoad(Article deleted) {
    ArticleReadService racingReadService =
        mock(ArticleReadService.class, AdditionalAnswers.delegatesTo(articleReadService));
    doAnswer(
            invocation -> {
              List<ArticleData> page = articleReadService.findArticles(invocation.getArgument(0));
              articleRepository.remove(deleted);
              return page;
            })
        .when(racingReadService)
        .findArticles(anyList());
    return new ArticleQueryService(
        racingReadService, userRelationshipReadService, articleFavoritesReadService);
  }

  private void assertFavoriteCounts(List<ArticleData> articles, Article deleted) {
    Assertions.assertEquals(2, articles.size());
    for (ArticleData data : articles) {
      int expected = data.getId().equals(article.getId()) ? 1 : 0;
      Assertions.assertEquals(expected, data.getFavoritesCount(), data.getId());
    }
    Assertions.assertTrue(articles.stream().anyMatch(a -> a.getId().equals(deleted.getId())));
  }
}
