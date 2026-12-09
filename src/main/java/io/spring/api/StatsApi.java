package io.spring.api;

import io.spring.application.ArticleStatsQueryService;
import io.spring.application.data.TrendingArticleData;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.AllArgsConstructor;
import org.joda.time.DateTime;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "stats")
@AllArgsConstructor
@Tag(name = "Article Stats", description = "Endpoints for article engagement statistics")
public class StatsApi {
  private ArticleStatsQueryService articleStatsQueryService;

  @Operation(
      summary = "Get trending articles",
      description =
          "Returns up to 10 trending articles ordered by favorite count over the last 7 days.")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "Trending articles retrieved successfully",
            content =
                @Content(
                    mediaType = "application/json",
                    examples =
                        @ExampleObject(
                            value =
                                "{\"trending\":[{\"articleId\":\"article-1\",\"slug\":\"getting-started-with-spring-boot\",\"title\":\"Getting"
                                    + " Started with Spring Boot\",\"favoriteCount\":12}]}")))
      })
  @GetMapping("/trending")
  public ResponseEntity<Map<String, Object>> getTrendingArticles() {
    List<TrendingArticleData> trending =
        articleStatsQueryService.findTrending(DateTime.now().minusDays(7));
    return ResponseEntity.ok(
        new HashMap<String, Object>() {
          {
            put("trending", trending);
          }
        });
  }
}
