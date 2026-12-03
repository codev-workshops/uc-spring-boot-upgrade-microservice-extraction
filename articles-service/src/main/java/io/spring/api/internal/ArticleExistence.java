package io.spring.api.internal;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.spring.core.article.Article;
import lombok.AllArgsConstructor;
import lombok.Getter;

/** Response of {@code GET /internal/v1/articles/exists}. */
@Getter
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ArticleExistence {
  private final boolean exists;
  private final String id;
  private final String slug;
  private final String authorId;

  public static ArticleExistence of(Article article) {
    return new ArticleExistence(true, article.getId(), article.getSlug(), article.getUserId());
  }

  public static ArticleExistence missing() {
    return new ArticleExistence(false, null, null, null);
  }
}
