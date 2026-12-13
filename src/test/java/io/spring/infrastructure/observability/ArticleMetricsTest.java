package io.spring.infrastructure.observability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class ArticleMetricsTest {

  private SimpleMeterRegistry meterRegistry;
  private ArticleMetrics articleMetrics;

  @BeforeEach
  public void setUp() {
    meterRegistry = new SimpleMeterRegistry();
    articleMetrics = new ArticleMetrics(meterRegistry);
  }

  @Test
  public void should_record_article_lifecycle_counters_and_timers() {
    articleMetrics.recordArticleCreated(1_000_000L);
    articleMetrics.recordArticleUpdated(2_000_000L);
    articleMetrics.recordArticleDeleted(3_000_000L);
    articleMetrics.recordArticleFavorited();
    articleMetrics.recordArticleUnfavorited();
    articleMetrics.recordArticleViewed();

    assertCounter("articles.created", 1.0);
    assertCounter("articles.updated", 1.0);
    assertCounter("articles.deleted", 1.0);
    assertCounter("articles.favorited", 1.0);
    assertCounter("articles.unfavorited", 1.0);
    assertCounter("articles.viewed", 1.0);

    assertTimerCount("create", 1L);
    assertTimerCount("update", 1L);
    assertTimerCount("delete", 1L);
  }

  private void assertCounter(String name, double expected) {
    Counter counter = meterRegistry.find(name).counter();
    assertNotNull(counter, "Expected counter " + name);
    assertEquals(expected, counter.count());
  }

  private void assertTimerCount(String operation, long expectedCount) {
    Timer timer =
        meterRegistry.find("articles.operation.duration").tag("operation", operation).timer();
    assertNotNull(timer, "Expected timer for operation " + operation);
    assertEquals(expectedCount, timer.count());
  }
}
