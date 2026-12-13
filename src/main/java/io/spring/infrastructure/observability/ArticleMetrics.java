package io.spring.infrastructure.observability;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Component;

@Component
public class ArticleMetrics {

  private final Counter createdCounter;
  private final Counter updatedCounter;
  private final Counter deletedCounter;
  private final Counter favoritedCounter;
  private final Counter unfavoritedCounter;
  private final Counter viewedCounter;

  private final Timer createTimer;
  private final Timer updateTimer;
  private final Timer deleteTimer;

  public ArticleMetrics(MeterRegistry meterRegistry) {
    this.createdCounter =
        Counter.builder("articles.created")
            .description("Total number of articles created")
            .register(meterRegistry);
    this.updatedCounter =
        Counter.builder("articles.updated")
            .description("Total number of articles updated")
            .register(meterRegistry);
    this.deletedCounter =
        Counter.builder("articles.deleted")
            .description("Total number of articles deleted")
            .register(meterRegistry);
    this.favoritedCounter =
        Counter.builder("articles.favorited")
            .description("Total number of article favorites")
            .register(meterRegistry);
    this.unfavoritedCounter =
        Counter.builder("articles.unfavorited")
            .description("Total number of article unfavorites")
            .register(meterRegistry);
    this.viewedCounter =
        Counter.builder("articles.viewed")
            .description("Total number of article views")
            .register(meterRegistry);

    this.createTimer =
        Timer.builder("articles.operation.duration")
            .description("Duration of article operations")
            .tag("operation", "create")
            .register(meterRegistry);
    this.updateTimer =
        Timer.builder("articles.operation.duration")
            .description("Duration of article operations")
            .tag("operation", "update")
            .register(meterRegistry);
    this.deleteTimer =
        Timer.builder("articles.operation.duration")
            .description("Duration of article operations")
            .tag("operation", "delete")
            .register(meterRegistry);
  }

  public void recordArticleCreated(long durationNanos) {
    createdCounter.increment();
    createTimer.record(durationNanos, TimeUnit.NANOSECONDS);
  }

  public void recordArticleUpdated(long durationNanos) {
    updatedCounter.increment();
    updateTimer.record(durationNanos, TimeUnit.NANOSECONDS);
  }

  public void recordArticleDeleted(long durationNanos) {
    deletedCounter.increment();
    deleteTimer.record(durationNanos, TimeUnit.NANOSECONDS);
  }

  public void recordArticleFavorited() {
    favoritedCounter.increment();
  }

  public void recordArticleUnfavorited() {
    unfavoritedCounter.increment();
  }

  public void recordArticleViewed() {
    viewedCounter.increment();
  }
}
