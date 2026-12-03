package io.spring.application.article;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.spring.TestUser;
import io.spring.application.ArticleQueryService;
import io.spring.application.CursorPageParameter;
import io.spring.application.CursorPager;
import io.spring.application.CursorPager.Direction;
import io.spring.application.DateTimeCursor;
import io.spring.application.Page;
import io.spring.application.data.ArticleData;
import io.spring.application.data.ArticleDataList;
import io.spring.application.data.ProfileData;
import io.spring.core.article.Article;
import io.spring.core.article.ArticleRepository;
import io.spring.core.favorite.ArticleFavorite;
import io.spring.core.favorite.ArticleFavoriteRepository;
import io.spring.infrastructure.DbTestBase;
import io.spring.infrastructure.client.UserProfile;
import io.spring.infrastructure.client.UserServiceClient;
import io.spring.infrastructure.repository.MyBatisArticleFavoriteRepository;
import io.spring.infrastructure.repository.MyBatisArticleRepository;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.joda.time.DateTime;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import reactor.core.publisher.Mono;

@Import({
  ArticleQueryService.class,
  MyBatisArticleRepository.class,
  MyBatisArticleFavoriteRepository.class
})
public class ArticleQueryServiceTest extends DbTestBase {
  @Autowired private ArticleQueryService queryService;

  @Autowired private ArticleRepository articleRepository;

  @Autowired private ArticleFavoriteRepository articleFavoriteRepository;

  @MockBean private UserServiceClient userServiceClient;

  private final Map<String, TestUser> users = new HashMap<>();
  private final Map<String, Set<String>> follows = new HashMap<>();

  private TestUser user;
  private Article article;

  @BeforeEach
  public void setUp() {
    stubUserServiceFromDirectory();
    user = register(new TestUser("aisensiy@gmail.com", "aisensiy", "123", "", ""));
    article =
        new Article(
            "test", "desc", "body", Arrays.asList("java", "spring"), user.getId(), new DateTime());
    articleRepository.save(article);
  }

  @Test
  public void should_fetch_article_success() {
    Optional<ArticleData> optional = queryService.findById(article.getId(), user.toCurrentUser());
    Assertions.assertTrue(optional.isPresent());

    ArticleData fetched = optional.get();
    Assertions.assertEquals(fetched.getFavoritesCount(), 0);
    Assertions.assertFalse(fetched.isFavorited());
    Assertions.assertNotNull(fetched.getCreatedAt());
    Assertions.assertNotNull(fetched.getUpdatedAt());
    Assertions.assertTrue(fetched.getTagList().contains("java"));
    Assertions.assertEquals("aisensiy", fetched.getProfileData().getUsername());
  }

  @Test
  public void should_fetch_article_by_slug_anonymously() {
    Optional<ArticleData> optional = queryService.findBySlug(article.getSlug(), null);
    Assertions.assertTrue(optional.isPresent());
    Assertions.assertEquals(user.getId(), optional.get().getProfileData().getId());
    verify(userServiceClient).findProfiles(eq(Collections.singletonList(user.getId())), eq(null));
  }

  @Test
  public void should_return_empty_for_unknown_article() {
    Assertions.assertFalse(queryService.findById("missing", null).isPresent());
    Assertions.assertFalse(queryService.findBySlug("missing", null).isPresent());
    verify(userServiceClient, never()).findProfiles(anyCollection(), any());
  }

  @Test
  public void should_get_article_with_right_favorite_and_favorite_count() {
    TestUser anotherUser = register(new TestUser("other@test.com", "other", "123", "", ""));
    articleFavoriteRepository.save(new ArticleFavorite(article.getId(), anotherUser.getId()));

    Optional<ArticleData> optional =
        queryService.findById(article.getId(), anotherUser.toCurrentUser());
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
        queryService.findRecentArticles(null, null, null, new Page(), user.toCurrentUser());
    Assertions.assertEquals(recentArticles.getCount(), 2);
    Assertions.assertEquals(recentArticles.getArticleDatas().size(), 2);
    Assertions.assertEquals(recentArticles.getArticleDatas().get(0).getId(), article.getId());

    ArticleDataList nodata =
        queryService.findRecentArticles(null, null, null, new Page(2, 10), user.toCurrentUser());
    Assertions.assertEquals(nodata.getCount(), 2);
    Assertions.assertEquals(nodata.getArticleDatas().size(), 0);
  }

  @Test
  public void should_batch_author_profiles_in_a_single_call() {
    TestUser anotherUser = register(new TestUser("other@test.com", "other", "123", "", ""));
    for (int i = 0; i < 3; i++) {
      articleRepository.save(
          new Article("by other " + i, "desc", "body", Arrays.asList("test"), anotherUser.getId()));
    }

    ArticleDataList articles = queryService.findRecentArticles(null, null, null, new Page(), null);

    Assertions.assertEquals(4, articles.getArticleDatas().size());
    verify(userServiceClient, times(1)).findProfiles(anyCollection(), any());
    Set<String> usernames =
        articles.getArticleDatas().stream()
            .map(articleData -> articleData.getProfileData().getUsername())
            .collect(Collectors.toSet());
    Assertions.assertEquals(new HashSet<>(Arrays.asList("aisensiy", "other")), usernames);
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
            null,
            null,
            null,
            new CursorPageParameter<>(null, 20, Direction.NEXT),
            user.toCurrentUser());
    Assertions.assertEquals(recentArticles.getData().size(), 2);
    Assertions.assertEquals(recentArticles.getData().get(0).getId(), article.getId());

    CursorPager<ArticleData> nodata =
        queryService.findRecentArticlesWithCursor(
            null,
            null,
            null,
            new CursorPageParameter<DateTime>(
                DateTimeCursor.parse(recentArticles.getEndCursor().toString()), 20, Direction.NEXT),
            user.toCurrentUser());
    Assertions.assertEquals(nodata.getData().size(), 0);
    Assertions.assertEquals(nodata.getStartCursor(), null);

    CursorPager<ArticleData> prevArticles =
        queryService.findRecentArticlesWithCursor(
            null,
            null,
            null,
            new CursorPageParameter<>(null, 20, Direction.PREV),
            user.toCurrentUser());
    Assertions.assertEquals(prevArticles.getData().size(), 2);
  }

  @Test
  public void should_report_extra_page_when_cursor_limit_is_exceeded() {
    articleRepository.save(
        new Article(
            "older",
            "desc",
            "body",
            Arrays.asList("x"),
            user.getId(),
            new DateTime().minusDays(1)));

    CursorPager<ArticleData> firstPage =
        queryService.findRecentArticlesWithCursor(
            null, null, null, new CursorPageParameter<>(null, 1, Direction.NEXT), null);
    Assertions.assertEquals(1, firstPage.getData().size());
    Assertions.assertTrue(firstPage.hasNext());
  }

  @Test
  public void should_query_article_by_author() {
    TestUser anotherUser = register(new TestUser("other@email.com", "other", "123", "", ""));

    Article anotherArticle =
        new Article("new article", "desc", "body", Arrays.asList("test"), anotherUser.getId());
    articleRepository.save(anotherArticle);

    ArticleDataList recentArticles =
        queryService.findRecentArticles(
            null, user.getUsername(), null, new Page(), user.toCurrentUser());
    Assertions.assertEquals(recentArticles.getArticleDatas().size(), 1);
    Assertions.assertEquals(recentArticles.getCount(), 1);
  }

  @Test
  public void should_return_nothing_for_unknown_author_or_favoriter() {
    ArticleDataList byAuthor =
        queryService.findRecentArticles(null, "nobody", null, new Page(), null);
    Assertions.assertEquals(0, byAuthor.getCount());

    CursorPager<ArticleData> byFavoriter =
        queryService.findRecentArticlesWithCursor(
            null, null, "nobody", new CursorPageParameter<>(null, 20, Direction.NEXT), null);
    Assertions.assertTrue(byFavoriter.getData().isEmpty());
    Assertions.assertFalse(byFavoriter.hasNext());
  }

  @Test
  public void should_query_article_by_favorite() {
    TestUser anotherUser = register(new TestUser("other@email.com", "other", "123", "", ""));

    Article anotherArticle =
        new Article("new article", "desc", "body", Arrays.asList("test"), anotherUser.getId());
    articleRepository.save(anotherArticle);

    ArticleFavorite articleFavorite = new ArticleFavorite(article.getId(), anotherUser.getId());
    articleFavoriteRepository.save(articleFavorite);

    ArticleDataList recentArticles =
        queryService.findRecentArticles(
            null, null, anotherUser.getUsername(), new Page(), anotherUser.toCurrentUser());
    Assertions.assertEquals(recentArticles.getArticleDatas().size(), 1);
    Assertions.assertEquals(recentArticles.getCount(), 1);
    ArticleData articleData = recentArticles.getArticleDatas().get(0);
    Assertions.assertEquals(articleData.getId(), article.getId());
    Assertions.assertEquals(articleData.getFavoritesCount(), 1);
    Assertions.assertTrue(articleData.isFavorited());

    CursorPager<ArticleData> cursorResult =
        queryService.findRecentArticlesWithCursor(
            null,
            null,
            anotherUser.getUsername(),
            new CursorPageParameter<>(null, 20, Direction.NEXT),
            null);
    Assertions.assertEquals(1, cursorResult.getData().size());
  }

  @Test
  public void should_query_article_by_tag() {
    Article anotherArticle =
        new Article("new article", "desc", "body", Arrays.asList("test"), user.getId());
    articleRepository.save(anotherArticle);

    ArticleDataList recentArticles =
        queryService.findRecentArticles("spring", null, null, new Page(), user.toCurrentUser());
    Assertions.assertEquals(recentArticles.getArticleDatas().size(), 1);
    Assertions.assertEquals(recentArticles.getCount(), 1);
    Assertions.assertEquals(recentArticles.getArticleDatas().get(0).getId(), article.getId());

    ArticleDataList notag =
        queryService.findRecentArticles("notag", null, null, new Page(), user.toCurrentUser());
    Assertions.assertEquals(notag.getCount(), 0);
  }

  @Test
  public void should_show_following_if_user_followed_author() {
    TestUser anotherUser = register(new TestUser("other@email.com", "other", "123", "", ""));
    follow(anotherUser, user);

    ArticleDataList recentArticles =
        queryService.findRecentArticles(null, null, null, new Page(), anotherUser.toCurrentUser());
    Assertions.assertEquals(recentArticles.getCount(), 1);
    ArticleData articleData = recentArticles.getArticleDatas().get(0);
    Assertions.assertTrue(articleData.getProfileData().isFollowing());
  }

  @Test
  public void should_get_user_feed() {
    TestUser anotherUser = register(new TestUser("other@email.com", "other", "123", "", ""));
    follow(anotherUser, user);

    ArticleDataList userFeed = queryService.findUserFeed(user.toCurrentUser(), new Page());
    Assertions.assertEquals(userFeed.getCount(), 0);

    ArticleDataList anotherUserFeed =
        queryService.findUserFeed(anotherUser.toCurrentUser(), new Page());
    Assertions.assertEquals(anotherUserFeed.getCount(), 1);
    ArticleData articleData = anotherUserFeed.getArticleDatas().get(0);
    Assertions.assertTrue(articleData.getProfileData().isFollowing());
  }

  @Test
  public void should_get_user_feed_by_cursor() {
    TestUser anotherUser = register(new TestUser("other@email.com", "other", "123", "", ""));
    follow(anotherUser, user);
    articleRepository.save(
        new Article(
            "older",
            "desc",
            "body",
            Arrays.asList("x"),
            user.getId(),
            new DateTime().minusDays(1)));

    CursorPager<ArticleData> empty =
        queryService.findUserFeedWithCursor(
            user.toCurrentUser(), new CursorPageParameter<>(null, 20, Direction.NEXT));
    Assertions.assertTrue(empty.getData().isEmpty());

    CursorPager<ArticleData> firstPage =
        queryService.findUserFeedWithCursor(
            anotherUser.toCurrentUser(), new CursorPageParameter<>(null, 1, Direction.NEXT));
    Assertions.assertEquals(1, firstPage.getData().size());
    Assertions.assertTrue(firstPage.hasNext());

    CursorPager<ArticleData> prev =
        queryService.findUserFeedWithCursor(
            anotherUser.toCurrentUser(), new CursorPageParameter<>(null, 20, Direction.PREV));
    Assertions.assertEquals(2, prev.getData().size());
  }

  @Test
  public void should_degrade_author_profile_when_user_service_returns_nothing() {
    when(userServiceClient.findProfiles(anyCollection(), any()))
        .thenReturn(Mono.just(Collections.emptyList()));

    ArticleData articleData = queryService.findById(article.getId(), null).get();

    Assertions.assertEquals(user.getId(), articleData.getProfileData().getId());
    Assertions.assertEquals(
        ProfileData.UNAVAILABLE_USERNAME, articleData.getProfileData().getUsername());
    Assertions.assertFalse(articleData.getProfileData().isFollowing());
  }

  private TestUser register(TestUser testUser) {
    users.put(testUser.getId(), testUser);
    return testUser;
  }

  private void follow(TestUser follower, TestUser target) {
    follows.computeIfAbsent(follower.getId(), id -> new HashSet<>()).add(target.getId());
  }

  @SuppressWarnings("unchecked")
  private void stubUserServiceFromDirectory() {
    when(userServiceClient.findProfiles(anyCollection(), any()))
        .thenAnswer(
            invocation -> {
              Collection<String> ids = invocation.getArgument(0);
              String viewerId = invocation.getArgument(1);
              Set<String> followed =
                  viewerId == null
                      ? Collections.emptySet()
                      : follows.getOrDefault(viewerId, Collections.emptySet());
              List<UserProfile> profiles = new ArrayList<>();
              ids.stream()
                  .map(users::get)
                  .filter(java.util.Objects::nonNull)
                  .forEach(u -> profiles.add(u.toProfile(followed.contains(u.getId()))));
              return Mono.just(profiles);
            });
    when(userServiceClient.findFollowedUserIds(anyString()))
        .thenAnswer(
            invocation ->
                Mono.just(
                    new ArrayList<>(
                        follows.getOrDefault(invocation.getArgument(0), Collections.emptySet()))));
    when(userServiceClient.findByUsername(anyString()))
        .thenAnswer(
            invocation ->
                users.values().stream()
                    .filter(u -> u.getUsername().equals(invocation.getArgument(0)))
                    .findFirst()
                    .map(u -> Mono.just(u.toProfile(false)))
                    .orElse(Mono.empty()));
  }
}
