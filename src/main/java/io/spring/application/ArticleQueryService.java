package io.spring.application;

import static java.util.stream.Collectors.toList;

import io.spring.application.data.ArticleData;
import io.spring.application.data.ArticleDataList;
import io.spring.application.data.ArticleFavoriteCount;
import io.spring.application.data.ArticleStatsData;
import io.spring.application.readservice.ArticleFavoritesReadService;
import io.spring.application.readservice.ArticleReadService;
import io.spring.application.readservice.UserRelationshipReadService;
import io.spring.core.user.User;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import lombok.AllArgsConstructor;
import org.joda.time.DateTime;
import org.springframework.stereotype.Service;

@Service
@AllArgsConstructor
public class ArticleQueryService {
  private final ArticleReadService articleReadService;
  private final UserRelationshipReadService userRelationshipReadService;
  private final ArticleFavoritesReadService articleFavoritesReadService;

  public Optional<ArticleData> findById(String id, User user) {
    return withExtraInfo(articleReadService.findById(id), user);
  }

  public Optional<ArticleData> findBySlug(String slug, User user) {
    return withExtraInfo(articleReadService.findBySlug(slug), user);
  }

  public CursorPager<ArticleData> findRecentArticlesWithCursor(
      String tag,
      String author,
      String favoritedBy,
      CursorPageParameter<DateTime> page,
      User currentUser) {
    List<String> articleIds =
        articleReadService.findArticlesWithCursor(tag, author, favoritedBy, page);
    return toCursorPager(articleIds, page, currentUser);
  }

  public CursorPager<ArticleData> findUserFeedWithCursor(
      User user, CursorPageParameter<DateTime> page) {
    List<String> followedUsers = userRelationshipReadService.followedUsers(user.getId());
    if (followedUsers.isEmpty()) {
      return new CursorPager<>(new ArrayList<>(), page.getDirection(), false);
    }
    List<String> articleIds =
        articleReadService.findArticleIdsOfAuthorsWithCursor(followedUsers, page);
    return toCursorPager(articleIds, page, user);
  }

  public ArticleDataList findRecentArticles(
      String tag, String author, String favoritedBy, Page page, User currentUser) {
    List<String> articleIds = articleReadService.queryArticles(tag, author, favoritedBy, page);
    int articleCount = articleReadService.countArticle(tag, author, favoritedBy);
    if (articleIds.isEmpty()) {
      return new ArticleDataList(new ArrayList<>(), articleCount);
    }
    List<ArticleData> articles = articleReadService.findArticles(articleIds);
    fillExtraInfo(articles, currentUser);
    return new ArticleDataList(articles, articleCount);
  }

  public ArticleDataList findUserFeed(User user, Page page) {
    List<String> followedUsers = userRelationshipReadService.followedUsers(user.getId());
    if (followedUsers.isEmpty()) {
      return new ArticleDataList(new ArrayList<>(), 0);
    }
    List<String> articleIds = articleReadService.findArticleIdsOfAuthors(followedUsers, page);
    int count = articleReadService.countFeedSize(followedUsers);
    if (articleIds.isEmpty()) {
      return new ArticleDataList(new ArrayList<>(), count);
    }
    List<ArticleData> articles = articleReadService.findArticles(articleIds);
    fillExtraInfo(articles, user);
    return new ArticleDataList(articles, count);
  }

  public ArticleDataList findBookmarkedArticles(User user, Page page) {
    List<String> articleIds = articleReadService.findBookmarkedArticleIds(user.getId(), page);
    int count = articleReadService.countBookmarkedArticles(user.getId());
    if (articleIds.isEmpty()) {
      return new ArticleDataList(new ArrayList<>(), count);
    }
    List<ArticleData> articles = findArticlesInOrder(articleIds);
    fillExtraInfo(articles, user);
    return new ArticleDataList(articles, count);
  }

  public Optional<ArticleStatsData> findStatsBySlug(String slug) {
    ArticleStatsData stats = articleReadService.findArticleStats(slug);
    if (stats == null) {
      return Optional.empty();
    }
    stats.computeDaysSincePublished(DateTime.now());
    return Optional.of(stats);
  }

  public ArticleDataList findTrendingArticles(User user) {
    List<String> articleIds =
        articleReadService.findTrendingArticleIds(DateTime.now().minusDays(7));
    if (articleIds.isEmpty()) {
      return new ArticleDataList(new ArrayList<>(), 0);
    }
    List<ArticleData> articles = findArticlesInOrder(articleIds);
    fillExtraInfo(articles, user);
    return new ArticleDataList(articles, articles.size());
  }

  public void recordView(String articleId, User user) {
    articleReadService.insertArticleView(
        articleId, user != null ? user.getId() : null, DateTime.now());
  }

  private CursorPager<ArticleData> toCursorPager(
      List<String> articleIds, CursorPageParameter<DateTime> page, User currentUser) {
    boolean hasExtra = CursorPager.trimToPage(articleIds, page);
    if (articleIds.isEmpty()) {
      return new CursorPager<>(new ArrayList<>(), page.getDirection(), hasExtra);
    }
    List<ArticleData> articles = articleReadService.findArticles(articleIds);
    fillExtraInfo(articles, currentUser);
    return new CursorPager<>(articles, page.getDirection(), hasExtra);
  }

  private Optional<ArticleData> withExtraInfo(ArticleData articleData, User user) {
    if (articleData != null && user != null) {
      fillExtraInfo(articleData, user);
    }
    return Optional.ofNullable(articleData);
  }

  // findArticles sorts by article creation time; keep the order of the given ids instead.
  private List<ArticleData> findArticlesInOrder(List<String> articleIds) {
    Map<String, ArticleData> articleById = new HashMap<>();
    articleReadService
        .findArticles(articleIds)
        .forEach(articleData -> articleById.put(articleData.getId(), articleData));
    return articleIds.stream().map(articleById::get).filter(Objects::nonNull).collect(toList());
  }

  private void fillExtraInfo(List<ArticleData> articles, User currentUser) {
    // All listed articles may have been deleted before findArticles loaded them.
    if (articles.isEmpty()) {
      return;
    }
    setFavoriteCount(articles);
    if (currentUser != null) {
      setIsFavorite(articles, currentUser);
      FollowedAuthors.mark(
          userRelationshipReadService,
          currentUser,
          articles.stream().map(ArticleData::getProfileData).collect(toList()));
    }
  }

  private void fillExtraInfo(ArticleData articleData, User currentUser) {
    String id = articleData.getId();
    articleData.setFavorited(articleFavoritesReadService.isUserFavorite(currentUser.getId(), id));
    articleData.setFavoritesCount(articleFavoritesReadService.articleFavoriteCount(id));
    articleData
        .getProfileData()
        .setFollowing(
            userRelationshipReadService.isUserFollowing(
                currentUser.getId(), articleData.getProfileData().getId()));
  }

  private void setFavoriteCount(List<ArticleData> articles) {
    List<ArticleFavoriteCount> favoritesCounts =
        articleFavoritesReadService.articlesFavoriteCount(
            articles.stream().map(ArticleData::getId).collect(toList()));
    Map<String, Integer> countMap = new HashMap<>();
    favoritesCounts.forEach(item -> countMap.put(item.getId(), item.getCount()));
    // An article deleted after the page was loaded has no row here; treat it as unfavorited.
    articles.forEach(
        articleData ->
            articleData.setFavoritesCount(countMap.getOrDefault(articleData.getId(), 0)));
  }

  private void setIsFavorite(List<ArticleData> articles, User currentUser) {
    Set<String> favoritedArticles =
        articleFavoritesReadService.userFavorites(
            articles.stream().map(ArticleData::getId).collect(toList()), currentUser);
    articles.forEach(
        articleData -> {
          if (favoritedArticles.contains(articleData.getId())) {
            articleData.setFavorited(true);
          }
        });
  }
}
