package io.spring.infrastructure.client;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Article identity as reported by articles-service {@code /internal/v1/articles/exists}. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ArticleSummary {
  private boolean exists;
  private String id;
  private String slug;
  private String authorId;
}
