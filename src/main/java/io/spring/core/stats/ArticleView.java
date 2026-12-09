package io.spring.core.stats;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.joda.time.DateTime;

@Getter
@NoArgsConstructor
@EqualsAndHashCode
public class ArticleView {
  private String articleId;
  private String userId;
  private DateTime viewedAt;

  public ArticleView(String articleId, String userId) {
    this(articleId, userId, new DateTime());
  }

  public ArticleView(String articleId, String userId, DateTime viewedAt) {
    this.articleId = articleId;
    this.userId = userId;
    this.viewedAt = viewedAt;
  }
}
