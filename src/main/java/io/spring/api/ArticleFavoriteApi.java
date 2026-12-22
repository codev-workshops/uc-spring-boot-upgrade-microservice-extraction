package io.spring.api;

import io.spring.api.exception.ResourceNotFoundException;
import io.spring.application.ArticleQueryService;
import io.spring.application.data.ArticleData;
import io.spring.application.favorite.FavoriteService;
import io.spring.core.user.User;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import lombok.AllArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/articles/{slug}/favorite")
@AllArgsConstructor
@Tag(name = "Favorites", description = "Favorite and unfavorite articles")
public class ArticleFavoriteApi {
  private static final String FAVORITED_ARTICLE_EXAMPLE =
      """
      {
        "article": {
          "id": "b7b3e6e2-8f6a-4a51-9e1a-2c5d4e3f2a1b",
          "slug": "how-to-train-your-dragon",
          "title": "How to train your dragon",
          "description": "Ever wonder how?",
          "body": "It takes a Jacobian",
          "tagList": ["dragons", "training"],
          "createdAt": "2026-01-15T10:30:00.000Z",
          "updatedAt": "2026-01-15T10:30:00.000Z",
          "favorited": true,
          "favoritesCount": 1,
          "author": {
            "username": "jake",
            "bio": "I work at statefarm",
            "image": "https://static.productionready.io/images/smiley-cyrus.jpg",
            "following": false
          }
        }
      }
      """;

  private final FavoriteService favoriteService;
  private final ArticleQueryService articleQueryService;

  @PostMapping
  @Operation(
      summary = "Favorite an article",
      description = "Marks an article as favorited by the authenticated user.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Article favorited",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = OpenApiSchemas.ArticleResponse.class),
                examples = @ExampleObject(value = FAVORITED_ARTICLE_EXAMPLE))),
    @ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content),
    @ApiResponse(responseCode = "404", description = "Article not found", content = @Content)
  })
  public ResponseEntity<Map<String, ArticleData>> favoriteArticle(
      @Parameter(description = "URL-friendly article slug", example = "how-to-train-your-dragon")
          @PathVariable("slug")
          String slug,
      @Parameter(hidden = true) @AuthenticationPrincipal User user) {
    favoriteService.favorite(slug, user);
    return articleResponse(slug, user);
  }

  @DeleteMapping
  @Operation(
      summary = "Unfavorite an article",
      description = "Removes the authenticated user's favorite from an article.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Article unfavorited",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = OpenApiSchemas.ArticleResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            """
                            {
                              "article": {
                                "id": "b7b3e6e2-8f6a-4a51-9e1a-2c5d4e3f2a1b",
                                "slug": "how-to-train-your-dragon",
                                "title": "How to train your dragon",
                                "description": "Ever wonder how?",
                                "body": "It takes a Jacobian",
                                "tagList": ["dragons", "training"],
                                "createdAt": "2026-01-15T10:30:00.000Z",
                                "updatedAt": "2026-01-15T10:30:00.000Z",
                                "favorited": false,
                                "favoritesCount": 0,
                                "author": {
                                  "username": "jake",
                                  "bio": "I work at statefarm",
                                  "image": "https://static.productionready.io/images/smiley-cyrus.jpg",
                                  "following": false
                                }
                              }
                            }
                            """))),
    @ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content),
    @ApiResponse(responseCode = "404", description = "Article not found", content = @Content)
  })
  public ResponseEntity<Map<String, ArticleData>> unfavoriteArticle(
      @Parameter(description = "URL-friendly article slug", example = "how-to-train-your-dragon")
          @PathVariable("slug")
          String slug,
      @Parameter(hidden = true) @AuthenticationPrincipal User user) {
    favoriteService.unfavorite(slug, user);
    return articleResponse(slug, user);
  }

  private ResponseEntity<Map<String, ArticleData>> articleResponse(String slug, User user) {
    ArticleData articleData =
        articleQueryService.findBySlug(slug, user).orElseThrow(ResourceNotFoundException::new);
    return ResponseEntity.ok(Map.of("article", articleData));
  }
}
