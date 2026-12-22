package io.spring.api;

import io.spring.application.ArticleQueryService;
import io.spring.application.data.ArticleDataList;
import io.spring.core.user.User;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/stats")
@AllArgsConstructor
@Tag(
    name = "Stats",
    description = "Article engagement statistics and trending articles (REST-only)")
public class StatsApi {
  private final ArticleQueryService articleQueryService;

  @GetMapping(path = "/trending")
  @Operation(
      summary = "Get trending articles",
      description = "Returns trending articles ranked by recent engagement. Publicly accessible.")
  @SecurityRequirements({})
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Trending articles",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ArticleDataList.class),
                examples =
                    @ExampleObject(
                        value =
                            """
                            {
                              "articles": [
                                {
                                  "id": "b7b3e6e2-8f6a-4a51-9e1a-2c5d4e3f2a1b",
                                  "slug": "how-to-train-your-dragon",
                                  "title": "How to train your dragon",
                                  "description": "Ever wonder how?",
                                  "body": "It takes a Jacobian",
                                  "tagList": ["dragons", "training"],
                                  "createdAt": "2026-01-15T10:30:00.000Z",
                                  "updatedAt": "2026-01-15T10:30:00.000Z",
                                  "favorited": false,
                                  "favoritesCount": 12,
                                  "author": {
                                    "username": "jake",
                                    "bio": "I work at statefarm",
                                    "image": "https://static.productionready.io/images/smiley-cyrus.jpg",
                                    "following": false
                                  }
                                }
                              ],
                              "articlesCount": 1
                            }
                            """)))
  })
  public ResponseEntity<ArticleDataList> getTrendingArticles(
      @Parameter(hidden = true) @AuthenticationPrincipal User user) {
    return ResponseEntity.ok(articleQueryService.findTrendingArticles(user));
  }
}
