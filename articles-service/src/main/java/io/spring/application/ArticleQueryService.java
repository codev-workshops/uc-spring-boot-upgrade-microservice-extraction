package io.spring.application;

import static java.util.stream.Collectors.toList;

import io.spring.application.data.ArticleData;
import io.spring.application.data.ArticleDataList;
import io.spring.application.data.ArticleFavoriteCount;
import io.spring.application.data.ProfileData;
import io.spring.core.user.CurrentUser;
import io.spring.infrastructure.client.UserProfile;
import io.spring.infrastructure.client.UserServiceClient;
import io.spring.infrastructure.mybatis.readservice.ArticleFavoritesReadService;
import io.spring.infrastructure.mybatis.readservice.ArticleReadService;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import lombok.AllArgsConstructor;
import org.joda.time.DateTime;
import org.springframework.stereotype.Service;

/**
 * Reads articles from the local database and composes author profiles, following and favorite
 * flags. Author profiles come from the monolith in one batch call per request.
 */
@Service
@AllArgsConstructor
public class ArticleQueryService {
  private ArticleReadService articleReadService;
  private ArticleFavoritesReadService articleFavoritesReadService;
  private UserServiceClient userServiceClient;

  public Optional<ArticleData> findById(String id, CurrentUser user) {
    return compose(articleReadService.findById(id), user);
  }

  public Optional<ArticleData> findBySlug(String slug, CurrentUser user) {
    return compose(articleReadService.findBySlug(slug), user);
  }

  public CursorPager<ArticleData> findRecentArticlesWithCursor(
      String tag,
      String author,
      String favoritedBy,
      CursorPageParameter<DateTime> page,
      CurrentUser currentUser) {
    Optional<UserFilter> filter = resolveFilter(author, favoritedBy);
    if (!filter.isPresent()) {
      return new CursorPager<>(new ArrayList<>(), page.getDirection(), false);
    }
    List<String> articleIds =
        articleReadService.findArticlesWithCursor(
            tag, filter.get().authorId, filter.get().favoritedById, page);
    if (articleIds.size() == 0) {
      return new CursorPager<>(new ArrayList<>(), page.getDirection(), false);
    }
    boolean hasExtra = articleIds.size() > page.getLimit();
    if (hasExtra) {
      articleIds.remove(page.getLimit());
    }
    if (!page.isNext()) {
      Collections.reverse(articleIds);
    }

    List<ArticleData> articles = articleReadService.findArticles(articleIds);
    fillExtraInfo(articles, currentUser);

    return new CursorPager<>(articles, page.getDirection(), hasExtra);
  }

  public CursorPager<ArticleData> findUserFeedWithCursor(
      CurrentUser user, CursorPageParameter<DateTime> page) {
    List<String> followedUsers = followedUsers(user);
    if (followedUsers.size() == 0) {
      return new CursorPager<>(new ArrayList<>(), page.getDirection(), false);
    }
    List<String> articleIds =
        articleReadService.findArticleIdsOfAuthorsWithCursor(followedUsers, page);
    if (articleIds.isEmpty()) {
      return new CursorPager<>(new ArrayList<>(), page.getDirection(), false);
    }
    boolean hasExtra = articleIds.size() > page.getLimit();
    if (hasExtra) {
      articleIds.remove(page.getLimit());
    }
    List<ArticleData> articles = articleReadService.findArticles(articleIds);
    if (!page.isNext()) {
      Collections.reverse(articles);
    }
    fillExtraInfo(articles, user);
    return new CursorPager<>(articles, page.getDirection(), hasExtra);
  }

  public ArticleDataList findRecentArticles(
      String tag, String author, String favoritedBy, Page page, CurrentUser currentUser) {
    Optional<UserFilter> filter = resolveFilter(author, favoritedBy);
    if (!filter.isPresent()) {
      return new ArticleDataList(new ArrayList<>(), 0);
    }
    String authorId = filter.get().authorId;
    String favoritedById = filter.get().favoritedById;
    List<String> articleIds = articleReadService.queryArticles(tag, authorId, favoritedById, page);
    int articleCount = articleReadService.countArticle(tag, authorId, favoritedById);
    if (articleIds.size() == 0) {
      return new ArticleDataList(new ArrayList<>(), articleCount);
    }
    List<ArticleData> articles = articleReadService.findArticles(articleIds);
    fillExtraInfo(articles, currentUser);
    return new ArticleDataList(articles, articleCount);
  }

  public ArticleDataList findUserFeed(CurrentUser user, Page page) {
    List<String> followedUsers = followedUsers(user);
    if (followedUsers.size() == 0) {
      return new ArticleDataList(new ArrayList<>(), 0);
    }
    List<String> articleIds = articleReadService.findArticleIdsOfAuthors(followedUsers, page);
    List<ArticleData> articles =
        articleIds.isEmpty() ? new ArrayList<>() : articleReadService.findArticles(articleIds);
    fillExtraInfo(articles, user);
    int count = articleReadService.countFeedSize(followedUsers);
    return new ArticleDataList(articles, count);
  }

  private Optional<ArticleData> compose(ArticleData articleData, CurrentUser user) {
    if (articleData == null) {
      return Optional.empty();
    }
    fillExtraInfo(Collections.singletonList(articleData), user);
    return Optional.of(articleData);
  }

  private List<String> followedUsers(CurrentUser user) {
    List<String> ids = userServiceClient.findFollowedUserIds(user.getId()).block();
    return ids == null ? Collections.emptyList() : ids;
  }

  /** Empty when a username filter names a user that cannot be resolved. */
  private Optional<UserFilter> resolveFilter(String author, String favoritedBy) {
    UserFilter filter = new UserFilter();
    if (author != null) {
      Optional<String> authorId = resolveUserId(author);
      if (!authorId.isPresent()) {
        return Optional.empty();
      }
      filter.authorId = authorId.get();
    }
    if (favoritedBy != null) {
      Optional<String> favoritedById = resolveUserId(favoritedBy);
      if (!favoritedById.isPresent()) {
        return Optional.empty();
      }
      filter.favoritedById = favoritedById.get();
    }
    return Optional.of(filter);
  }

  private Optional<String> resolveUserId(String username) {
    return Optional.ofNullable(userServiceClient.findByUsername(username).block())
        .map(UserProfile::getId);
  }

  private void fillExtraInfo(List<ArticleData> articles, CurrentUser currentUser) {
    if (articles.isEmpty()) {
      return;
    }
    setFavoriteCount(articles);
    if (currentUser != null) {
      setIsFavorite(articles, currentUser);
    }
    setAuthorProfiles(articles, currentUser);
  }

  private void setAuthorProfiles(List<ArticleData> articles, CurrentUser currentUser) {
    List<String> authorIds =
        articles.stream()
            .map(articleData -> articleData.getProfileData().getId())
            .distinct()
            .collect(toList());
    List<UserProfile> profiles =
        userServiceClient
            .findProfiles(authorIds, currentUser == null ? null : currentUser.getId())
            .block();
    Map<String, UserProfile> profilesById = new HashMap<>();
    if (profiles != null) {
      profiles.forEach(profile -> profilesById.put(profile.getId(), profile));
    }
    articles.forEach(
        articleData -> {
          String authorId = articleData.getProfileData().getId();
          articleData.setProfileData(
              Optional.ofNullable(profilesById.get(authorId))
                  .map(toProfileData())
                  .orElseGet(() -> ProfileData.unavailable(authorId)));
        });
  }

  private static Function<UserProfile, ProfileData> toProfileData() {
    return profile ->
        new ProfileData(
            profile.getId(),
            profile.getUsername(),
            profile.getBio(),
            profile.getImage(),
            profile.isFollowing());
  }

  private void setFavoriteCount(List<ArticleData> articles) {
    List<ArticleFavoriteCount> favoritesCounts =
        articleFavoritesReadService.articlesFavoriteCount(
            articles.stream().map(ArticleData::getId).collect(toList()));
    Map<String, Integer> countMap = new HashMap<>();
    favoritesCounts.forEach(item -> countMap.put(item.getId(), item.getCount()));
    articles.forEach(
        articleData ->
            articleData.setFavoritesCount(countMap.getOrDefault(articleData.getId(), 0)));
  }

  private void setIsFavorite(List<ArticleData> articles, CurrentUser currentUser) {
    Set<String> favoritedArticles =
        articleFavoritesReadService.userFavorites(
            articles.stream().map(ArticleData::getId).collect(toList()), currentUser.getId());
    articles.forEach(
        articleData -> articleData.setFavorited(favoritedArticles.contains(articleData.getId())));
  }

  private static class UserFilter {
    private String authorId;
    private String favoritedById;
  }
}
