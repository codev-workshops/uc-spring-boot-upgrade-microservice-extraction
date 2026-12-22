package io.spring.api;

import io.spring.api.exception.ResourceNotFoundException;
import io.spring.application.ArticleQueryService;
import io.spring.application.data.ArticleStatsData;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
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
@RequestMapping(path = "/articles/{slug}/stats")
@AllArgsConstructor
@Tag(
    name = "Stats",
    description = "Article engagement statistics and trending articles (REST-only)")
public class ArticleStatsApi {
  private final ArticleQueryService articleQueryService;

  @GetMapping
  @Operation(
      summary = "Get article statistics",
      description =
          "Returns view count, favorite count, comment count, and days since publication for an "
              + "article.")
  @SecurityRequirements({})
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Article statistics",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = OpenApiSchemas.ArticleStatsResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            """
                            {
                              "stats": {
                                "viewCount": 42,
                                "favoritesCount": 7,
                                "commentCount": 3,
                                "daysSincePublished": 5
                              }
                            }
                            """))),
    @ApiResponse(responseCode = "404", description = "Article not found", content = @Content)
  })
  public ResponseEntity<Map<String, Object>> getArticleStats(
      @Parameter(description = "URL-friendly article slug", example = "how-to-train-your-dragon")
          @PathVariable("slug")
          String slug) {
    return articleQueryService
        .findStatsBySlug(slug)
        .map(stats -> ResponseEntity.ok(statsResponse(stats)))
        .orElseThrow(ResourceNotFoundException::new);
  }

  private Map<String, Object> statsResponse(ArticleStatsData stats) {
    Map<String, Object> response = new HashMap<>();
    response.put("stats", stats);
    return response;
  }
}
