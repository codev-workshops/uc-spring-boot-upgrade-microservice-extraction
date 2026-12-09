package io.spring.api;

import io.spring.api.exception.ResourceNotFoundException;
import io.spring.application.ArticleStatsQueryService;
import io.spring.application.data.ArticleStatsData;
import io.spring.core.article.Article;
import io.spring.core.article.ArticleRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.HashMap;
import java.util.Map;
import lombok.AllArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "articles/{slug}/stats")
@AllArgsConstructor
@Tag(name = "Article Stats", description = "Endpoints for article engagement statistics")
public class ArticleStatsApi {
  private ArticleRepository articleRepository;
  private ArticleStatsQueryService articleStatsQueryService;

  @Operation(
      summary = "Get article statistics",
      description =
          "Returns view count, favorite count, comment count, and days since published for the"
              + " specified article.")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "Article statistics retrieved successfully",
            content =
                @Content(
                    mediaType = "application/json",
                    examples =
                        @ExampleObject(
                            value =
                                "{\"stats\":{\"articleId\":\"article-1\",\"slug\":\"getting-started-with-spring-boot\",\"title\":\"Getting"
                                    + " Started with Spring"
                                    + " Boot\",\"viewCount\":42,\"favoriteCount\":12,\"commentCount\":5,\"daysSincePublished\":7}}"))),
        @ApiResponse(responseCode = "404", description = "Article not found", content = @Content)
      })
  @GetMapping
  public ResponseEntity<Map<String, Object>> getArticleStats(
      @Parameter(description = "Slug of the article", required = true) @PathVariable("slug")
          String slug) {
    Article article =
        articleRepository.findBySlug(slug).orElseThrow(ResourceNotFoundException::new);
    ArticleStatsData stats = articleStatsQueryService.getStatsForArticle(article);
    return ResponseEntity.ok(
        new HashMap<String, Object>() {
          {
            put("stats", stats);
          }
        });
  }
}
