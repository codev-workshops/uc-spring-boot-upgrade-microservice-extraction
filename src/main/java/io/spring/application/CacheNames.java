package io.spring.application;

/** Spring Cache names; sizes and expiry are set by {@code spring.cache.caffeine.spec}. */
public final class CacheNames {
  public static final String TAGS = "tags";
  public static final String ARTICLE_COUNTS = "articleCounts";

  private CacheNames() {}
}
