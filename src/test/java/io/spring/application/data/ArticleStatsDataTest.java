package io.spring.application.data;

import org.joda.time.DateTime;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class ArticleStatsDataTest {
  private static final DateTime NOW = new DateTime(2024, 3, 10, 12, 0);

  @Test
  public void should_compute_whole_days_since_creation() {
    ArticleStatsData stats = new ArticleStatsData(1, 2, 3, 0, NOW.minusDays(4).minusHours(1));

    stats.computeDaysSincePublished(NOW);

    Assertions.assertEquals(4, stats.getDaysSincePublished());
  }

  @Test
  public void should_not_go_negative_for_future_creation_time() {
    ArticleStatsData stats = new ArticleStatsData(1, 2, 3, 9, NOW.plusDays(2));

    stats.computeDaysSincePublished(NOW);

    Assertions.assertEquals(0, stats.getDaysSincePublished());
  }

  @Test
  public void should_keep_value_without_creation_time() {
    ArticleStatsData stats = new ArticleStatsData(1, 2, 3, 7);

    stats.computeDaysSincePublished(NOW);

    Assertions.assertEquals(7, stats.getDaysSincePublished());
  }

  @Test
  public void should_keep_value_without_reference_time() {
    ArticleStatsData stats = new ArticleStatsData(1, 2, 3, 7, DateTime.now().minusDays(3));

    stats.computeDaysSincePublished(null);

    Assertions.assertEquals(7, stats.getDaysSincePublished());
  }
}
