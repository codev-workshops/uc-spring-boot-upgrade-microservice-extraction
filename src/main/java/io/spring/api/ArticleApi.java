package io.spring.api;

import io.spring.api.exception.ResourceNotFoundException;
import io.spring.application.ArticleQueryService;
import io.spring.application.article.ArticleCommandService;
import io.spring.application.article.UpdateArticleParam;
import io.spring.application.data.ArticleData;
import io.spring.core.article.Article;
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
import jakarta.validation.Valid;
import java.util.Map;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/articles/{slug}")
@AllArgsConstructor
@Tag(name = "Articles", description = "Create, retrieve, update, and delete articles")
public class ArticleApi {
  private static final String ARTICLE_RESPONSE_EXAMPLE =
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
      """;

  private final ArticleQueryService articleQueryService;
  private final ArticleCommandService articleCommandService;

  @GetMapping
  @Operation(
      summary = "Get an article by slug",
      description =
          "Returns a single article. Publicly accessible; when authenticated, `favorited` and "
              + "`author.following` reflect the current user. Also records a view on GET requests.")
  @SecurityRequirements({})
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Article found",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = OpenApiSchemas.ArticleResponse.class),
                examples = @ExampleObject(value = ARTICLE_RESPONSE_EXAMPLE))),
    @ApiResponse(responseCode = "404", description = "Article not found", content = @Content)
  })
  public ResponseEntity<Map<String, ArticleData>> article(
      @Parameter(description = "URL-friendly article slug", example = "how-to-train-your-dragon")
          @PathVariable("slug")
          String slug,
      @Parameter(hidden = true) @AuthenticationPrincipal User user,
      @Parameter(hidden = true) HttpMethod method) {
    ArticleData articleData =
        articleQueryService.findBySlug(slug, user).orElseThrow(ResourceNotFoundException::new);
    if (HttpMethod.GET.equals(method)) {
      articleQueryService.recordView(articleData.getId(), user);
    }
    return ResponseEntity.ok(Map.of("article", articleData));
  }

  @PutMapping
  @Operation(
      summary = "Update an article",
      description = "Updates an existing article. Only the article's author may update it.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Article updated",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = OpenApiSchemas.ArticleResponse.class),
                examples = @ExampleObject(value = ARTICLE_RESPONSE_EXAMPLE))),
    @ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content),
    @ApiResponse(
        responseCode = "403",
        description = "Forbidden — caller is not the author",
        content = @Content),
    @ApiResponse(responseCode = "404", description = "Article not found", content = @Content),
    @ApiResponse(
        responseCode = "422",
        description = "Validation error",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = OpenApiSchemas.ValidationErrorResponse.class),
                examples =
                    @ExampleObject(value = "{\"errors\": {\"title\": [\"already exists\"]}}")))
  })
  public ResponseEntity<Map<String, ArticleData>> updateArticle(
      @Parameter(description = "URL-friendly article slug", example = "how-to-train-your-dragon")
          @PathVariable("slug")
          String slug,
      @Parameter(hidden = true) @AuthenticationPrincipal User user,
      @io.swagger.v3.oas.annotations.parameters.RequestBody(
              description = "Fields to update wrapped in an `article` root object",
              required = true,
              content =
                  @Content(
                      mediaType = "application/json",
                      schema = @Schema(implementation = OpenApiSchemas.UpdateArticleRequest.class),
                      examples =
                          @ExampleObject(
                              value =
                                  """
                                  {
                                    "article": {
                                      "title": "Did you train your dragon?",
                                      "description": "Updated description",
                                      "body": "Updated body content"
                                    }
                                  }
                                  """)))
          @Valid
          @RequestBody
          UpdateArticleParam updateArticleParam) {
    Article updatedArticle = articleCommandService.updateArticle(slug, updateArticleParam, user);
    ArticleData articleData =
        articleQueryService
            .findBySlug(updatedArticle.getSlug(), user)
            .orElseThrow(ResourceNotFoundException::new);
    return ResponseEntity.ok(Map.of("article", articleData));
  }

  @DeleteMapping
  @Operation(
      summary = "Delete an article",
      description = "Deletes an article by slug. Only the article's author may delete it.")
  @ApiResponses({
    @ApiResponse(responseCode = "204", description = "Article deleted", content = @Content),
    @ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content),
    @ApiResponse(
        responseCode = "403",
        description = "Forbidden — caller is not the author",
        content = @Content),
    @ApiResponse(responseCode = "404", description = "Article not found", content = @Content)
  })
  public ResponseEntity<Void> deleteArticle(
      @Parameter(description = "URL-friendly article slug", example = "how-to-train-your-dragon")
          @PathVariable("slug")
          String slug,
      @Parameter(hidden = true) @AuthenticationPrincipal User user) {
    articleCommandService.deleteArticle(slug, user);
    return ResponseEntity.noContent().build();
  }
}
