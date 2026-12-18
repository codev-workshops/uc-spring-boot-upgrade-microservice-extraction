package io.spring.api;

import io.spring.api.exception.ResourceNotFoundException;
import io.spring.api.security.OpenApiConfig;
import io.spring.application.ArticleQueryService;
import io.spring.application.data.ArticleData;
import io.spring.core.article.Article;
import io.spring.core.article.ArticleRepository;
import io.spring.core.favorite.ArticleFavorite;
import io.spring.core.favorite.ArticleFavoriteRepository;
import io.spring.core.user.User;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.HashMap;
import lombok.AllArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "articles/{slug}/favorite")
@AllArgsConstructor
@Tag(name = "Favorites", description = "Favorite and unfavorite articles")
public class ArticleFavoriteApi {
  private static final String FAVORITED_ARTICLE_EXAMPLE =
      "{\"article\":{\"slug\":\"how-to-train-your-dragon\","
          + "\"title\":\"How to train your dragon\","
          + "\"description\":\"Ever wonder how?\","
          + "\"body\":\"You have to believe\","
          + "\"tagList\":[\"dragons\",\"training\"],"
          + "\"createdAt\":\"2026-01-01T12:00:00.000Z\","
          + "\"updatedAt\":\"2026-01-01T12:00:00.000Z\","
          + "\"favorited\":true,"
          + "\"favoritesCount\":1,"
          + "\"author\":{\"username\":\"john\",\"bio\":\"Software engineer\","
          + "\"image\":\"https://static.productionready.io/images/smiley-cyrus.jpg\","
          + "\"following\":false}}}";

  private static final String UNFAVORITED_ARTICLE_EXAMPLE =
      "{\"article\":{\"slug\":\"how-to-train-your-dragon\","
          + "\"title\":\"How to train your dragon\","
          + "\"description\":\"Ever wonder how?\","
          + "\"body\":\"You have to believe\","
          + "\"tagList\":[\"dragons\",\"training\"],"
          + "\"createdAt\":\"2026-01-01T12:00:00.000Z\","
          + "\"updatedAt\":\"2026-01-01T12:00:00.000Z\","
          + "\"favorited\":false,"
          + "\"favoritesCount\":0,"
          + "\"author\":{\"username\":\"john\",\"bio\":\"Software engineer\","
          + "\"image\":\"https://static.productionready.io/images/smiley-cyrus.jpg\","
          + "\"following\":false}}}";

  private ArticleFavoriteRepository articleFavoriteRepository;
  private ArticleRepository articleRepository;
  private ArticleQueryService articleQueryService;

  @Operation(
      summary = "Favorite an article",
      description =
          "Adds the article to the authenticated user's favorites and returns the updated article.")
  @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Article favorited",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = OpenApiSchemas.ArticleResponse.class),
                examples =
                    @ExampleObject(name = "FavoritedArticle", value = FAVORITED_ARTICLE_EXAMPLE))),
    @ApiResponse(
        responseCode = "401",
        description = "Missing or invalid JWT token",
        content = @Content),
    @ApiResponse(responseCode = "404", description = "Article not found", content = @Content)
  })
  @PostMapping
  public ResponseEntity favoriteArticle(
      @Parameter(description = "URL slug of the article", example = "how-to-train-your-dragon")
          @PathVariable("slug")
          String slug,
      @AuthenticationPrincipal User user) {
    Article article =
        articleRepository.findBySlug(slug).orElseThrow(ResourceNotFoundException::new);
    ArticleFavorite articleFavorite = new ArticleFavorite(article.getId(), user.getId());
    articleFavoriteRepository.save(articleFavorite);
    return responseArticleData(articleQueryService.findBySlug(slug, user).get());
  }

  @Operation(
      summary = "Unfavorite an article",
      description =
          "Removes the article from the authenticated user's favorites and returns the updated article.")
  @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Article unfavorited",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = OpenApiSchemas.ArticleResponse.class),
                examples =
                    @ExampleObject(
                        name = "UnfavoritedArticle",
                        value = UNFAVORITED_ARTICLE_EXAMPLE))),
    @ApiResponse(
        responseCode = "401",
        description = "Missing or invalid JWT token",
        content = @Content),
    @ApiResponse(responseCode = "404", description = "Article not found", content = @Content)
  })
  @DeleteMapping
  public ResponseEntity unfavoriteArticle(
      @Parameter(description = "URL slug of the article", example = "how-to-train-your-dragon")
          @PathVariable("slug")
          String slug,
      @AuthenticationPrincipal User user) {
    Article article =
        articleRepository.findBySlug(slug).orElseThrow(ResourceNotFoundException::new);
    articleFavoriteRepository
        .find(article.getId(), user.getId())
        .ifPresent(
            favorite -> {
              articleFavoriteRepository.remove(favorite);
            });
    return responseArticleData(articleQueryService.findBySlug(slug, user).get());
  }

  private ResponseEntity<HashMap<String, Object>> responseArticleData(
      final ArticleData articleData) {
    return ResponseEntity.ok(
        new HashMap<String, Object>() {
          {
            put("article", articleData);
          }
        });
  }
}
