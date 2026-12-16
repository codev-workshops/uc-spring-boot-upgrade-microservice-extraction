package io.spring;

import com.github.benmanes.caffeine.cache.Caffeine;
import java.util.concurrent.TimeUnit;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableCaching
public class CacheConfig {
  public static final String FOLLOWED_USERS = "followedUsers";
  public static final String ARTICLE_FAVORITE_COUNT = "articleFavoriteCount";
  public static final String ARTICLES_FAVORITE_COUNT = "articlesFavoriteCount";
  public static final String ARTICLE_BY_ID = "articleById";
  public static final String ARTICLE_BY_SLUG = "articleBySlug";

  @Bean
  public CacheManager cacheManager() {
    CaffeineCacheManager cacheManager =
        new CaffeineCacheManager(
            FOLLOWED_USERS,
            ARTICLE_FAVORITE_COUNT,
            ARTICLES_FAVORITE_COUNT,
            ARTICLE_BY_ID,
            ARTICLE_BY_SLUG);
    cacheManager.setCaffeine(
        Caffeine.newBuilder()
            .maximumSize(10_000)
            .expireAfterWrite(10, TimeUnit.MINUTES)
            .recordStats());
    return cacheManager;
  }
}
