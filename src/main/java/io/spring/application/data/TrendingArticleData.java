package io.spring.application.data;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Summary statistics for a trending article")
public class TrendingArticleData {
  @Schema(description = "Unique identifier of the article", example = "article-1")
  private String articleId;

  @Schema(
      description = "URL-friendly slug of the article",
      example = "getting-started-with-spring-boot")
  private String slug;

  @Schema(description = "Title of the article", example = "Getting Started with Spring Boot")
  private String title;

  @Schema(description = "Number of favorites within the trending window", example = "12")
  private int favoriteCount;
}
