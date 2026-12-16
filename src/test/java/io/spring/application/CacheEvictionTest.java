package io.spring.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.spring.CacheConfig;
import io.spring.application.data.ArticleData;
import io.spring.core.article.Article;
import io.spring.core.article.ArticleRepository;
import io.spring.core.favorite.ArticleFavorite;
import io.spring.core.favorite.ArticleFavoriteRepository;
import io.spring.core.user.FollowRelation;
import io.spring.core.user.User;
import io.spring.core.user.UserRepository;
import io.spring.infrastructure.DbTestBase;
import io.spring.infrastructure.mybatis.readservice.ArticleFavoritesReadService;
import io.spring.infrastructure.mybatis.readservice.ArticleReadService;
import io.spring.infrastructure.mybatis.readservice.UserRelationshipQueryService;
import io.spring.infrastructure.repository.MyBatisArticleFavoriteRepository;
import io.spring.infrastructure.repository.MyBatisArticleRepository;
import io.spring.infrastructure.repository.MyBatisUserRepository;
import java.util.Collections;
import java.util.List;
import org.joda.time.DateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Import;

@Import({
  CacheConfig.class,
  ArticleQueryService.class,
  MyBatisUserRepository.class,
  MyBatisArticleRepository.class,
  MyBatisArticleFavoriteRepository.class
})
public class CacheEvictionTest extends DbTestBase {
  @Autowired private CacheManager cacheManager;
  @Autowired private UserRepository userRepository;
  @Autowired private ArticleRepository articleRepository;
  @Autowired private ArticleFavoriteRepository articleFavoriteRepository;
  @Autowired private UserRelationshipQueryService userRelationshipQueryService;
  @Autowired private ArticleFavoritesReadService articleFavoritesReadService;
  @Autowired private ArticleReadService articleReadService;
  @Autowired private ArticleQueryService articleQueryService;

  private User author;
  private User viewer;
  private Article article;

  @BeforeEach
  public void setUp() {
    cacheManager.getCacheNames().forEach(name -> cacheManager.getCache(name).clear());
    author = new User("cache-author@test.com", "cacheauthor", "123", "", "");
    viewer = new User("cache-viewer@test.com", "cacheviewer", "123", "", "");
    userRepository.save(author);
    userRepository.save(viewer);
    article =
        new Article(
            "Cache Test Article",
            "desc",
            "body",
            Collections.singletonList("java"),
            author.getId(),
            new DateTime());
    articleRepository.save(article);
  }

  @Test
  public void should_cache_and_evict_followed_users_on_follow_and_unfollow() {
    List<String> initial = userRelationshipQueryService.followedUsers(viewer.getId());
    assertTrue(initial.isEmpty());

    Cache cache = cacheManager.getCache(CacheConfig.FOLLOWED_USERS);
    assertNotNull(cache.get(viewer.getId()));

    FollowRelation relation = new FollowRelation(viewer.getId(), author.getId());
    userRepository.saveRelation(relation);
    assertNull(cache.get(viewer.getId()));

    List<String> afterFollow = userRelationshipQueryService.followedUsers(viewer.getId());
    assertEquals(Collections.singletonList(author.getId()), afterFollow);
    assertNotNull(cache.get(viewer.getId()));

    userRepository.removeRelation(relation);
    assertNull(cache.get(viewer.getId()));

    List<String> afterUnfollow = userRelationshipQueryService.followedUsers(viewer.getId());
    assertTrue(afterUnfollow.isEmpty());
  }

  @Test
  public void should_cache_and_evict_favorite_counts_on_favorite_and_unfavorite() {
    List<String> ids = Collections.singletonList(article.getId());
    assertEquals(0, articleFavoritesReadService.articleFavoriteCount(article.getId()));
    assertEquals(0, articleFavoritesReadService.articlesFavoriteCount(ids).get(0).getCount());

    Cache singleCache = cacheManager.getCache(CacheConfig.ARTICLE_FAVORITE_COUNT);
    Cache batchCache = cacheManager.getCache(CacheConfig.ARTICLES_FAVORITE_COUNT);
    assertNotNull(singleCache.get(article.getId()));
    assertNotNull(batchCache.get(ids));

    ArticleFavorite favorite = new ArticleFavorite(article.getId(), viewer.getId());
    articleFavoriteRepository.save(favorite);
    assertNull(singleCache.get(article.getId()));
    assertNull(batchCache.get(ids));

    assertEquals(1, articleFavoritesReadService.articleFavoriteCount(article.getId()));
    assertEquals(1, articleFavoritesReadService.articlesFavoriteCount(ids).get(0).getCount());

    articleFavoriteRepository.remove(favorite);
    assertNull(singleCache.get(article.getId()));
    assertNull(batchCache.get(ids));
    assertEquals(0, articleFavoritesReadService.articleFavoriteCount(article.getId()));
  }

  @Test
  public void should_cache_and_evict_article_on_update_and_delete() {
    ArticleData loaded = articleReadService.findById(article.getId());
    assertNotNull(loaded);
    ArticleData loadedBySlug = articleReadService.findBySlug(article.getSlug());
    assertNotNull(loadedBySlug);

    Cache byIdCache = cacheManager.getCache(CacheConfig.ARTICLE_BY_ID);
    Cache bySlugCache = cacheManager.getCache(CacheConfig.ARTICLE_BY_SLUG);
    assertNotNull(byIdCache.get(article.getId()));
    assertNotNull(bySlugCache.get(article.getSlug()));

    String oldSlug = article.getSlug();
    article.update("Updated Cache Title", "updated desc", "updated body");
    articleRepository.save(article);

    assertNull(byIdCache.get(article.getId()));
    assertNull(bySlugCache.get(oldSlug));
    assertEquals("Updated Cache Title", articleReadService.findById(article.getId()).getTitle());
    assertNotNull(articleReadService.findBySlug(article.getSlug()));

    articleRepository.remove(article);
    assertNull(byIdCache.get(article.getId()));
    assertNull(bySlugCache.get(article.getSlug()));
    assertNull(articleReadService.findById(article.getId()));
  }

  @Test
  public void should_not_leak_viewer_specific_flags_through_cached_article() {
    articleFavoriteRepository.save(new ArticleFavorite(article.getId(), viewer.getId()));
    userRepository.saveRelation(new FollowRelation(viewer.getId(), author.getId()));

    ArticleData forViewer = articleQueryService.findBySlug(article.getSlug(), viewer).get();
    assertTrue(forViewer.isFavorited());
    assertTrue(forViewer.getProfileData().isFollowing());

    ArticleData forAuthor = articleQueryService.findBySlug(article.getSlug(), author).get();
    assertFalse(forAuthor.isFavorited());
    assertFalse(forAuthor.getProfileData().isFollowing());
  }

  @Test
  public void should_evict_cached_articles_when_author_updates_profile() {
    ArticleData beforeRename = articleReadService.findBySlug(article.getSlug());
    assertEquals("cacheauthor", beforeRename.getProfileData().getUsername());

    author.update(author.getEmail(), "renamedauthor", author.getPassword(), "new bio", "");
    userRepository.save(author);

    ArticleData afterRename = articleReadService.findBySlug(article.getSlug());
    assertEquals("renamedauthor", afterRename.getProfileData().getUsername());
  }
}
