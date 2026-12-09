package io.spring.application.data;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Aggregated statistics for an article")
public class ArticleStatsData {
  @Schema(description = "Unique identifier of the article", example = "article-1")
  private String articleId;

  @Schema(
      description = "URL-friendly slug of the article",
      example = "getting-started-with-spring-boot")
  private String slug;

  @Schema(description = "Title of the article", example = "Getting Started with Spring Boot")
  private String title;

  @Schema(description = "Total number of recorded article views", example = "42")
  private int viewCount;

  @Schema(description = "Total number of favorites for the article", example = "12")
  private int favoriteCount;

  @Schema(description = "Total number of comments on the article", example = "5")
  private int commentCount;

  @Schema(description = "Number of full days elapsed since publication", example = "7")
  private int daysSincePublished;
}
