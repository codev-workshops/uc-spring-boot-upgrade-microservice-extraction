package io.spring.application.data;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.joda.time.DateTime;
import org.joda.time.Days;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ArticleStatsData {
  private int viewCount;
  private int favoritesCount;
  private int commentCount;
  private int daysSincePublished;

  @JsonIgnore private DateTime createdAt;

  public ArticleStatsData(
      int viewCount, int favoritesCount, int commentCount, int daysSincePublished) {
    this.viewCount = viewCount;
    this.favoritesCount = favoritesCount;
    this.commentCount = commentCount;
    this.daysSincePublished = daysSincePublished;
  }

  public void computeDaysSincePublished(DateTime now) {
    if (createdAt != null && now != null) {
      this.daysSincePublished = Math.max(0, Days.daysBetween(createdAt, now).getDays());
    }
  }
}
