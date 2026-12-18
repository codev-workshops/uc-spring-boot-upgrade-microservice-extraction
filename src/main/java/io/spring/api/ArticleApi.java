package io.spring.api;

import io.spring.api.exception.ErrorResource;
import io.spring.api.exception.NoAuthorizationException;
import io.spring.api.exception.ResourceNotFoundException;
import io.spring.api.security.OpenApiConfig;
import io.spring.application.ArticleQueryService;
import io.spring.application.article.ArticleCommandService;
import io.spring.application.article.UpdateArticleParam;
import io.spring.application.data.ArticleData;
import io.spring.core.article.Article;
import io.spring.core.article.ArticleRepository;
import io.spring.core.service.AuthorizationService;
import io.spring.core.user.User;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.HashMap;
import java.util.Map;
import javax.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.http.MediaType;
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
@Tag(name = "Articles", description = "Create, read, update, delete, and list articles")
public class ArticleApi {
  private static final String ARTICLE_RESPONSE_EXAMPLE =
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

  private ArticleQueryService articleQueryService;
  private ArticleRepository articleRepository;
  private ArticleCommandService articleCommandService;

  @Operation(
      summary = "Get an article by slug",
      description = "Returns a single article by its URL slug. Authentication is optional.")
  @SecurityRequirements
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Article retrieved",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = OpenApiSchemas.ArticleResponse.class),
                examples = @ExampleObject(name = "Article", value = ARTICLE_RESPONSE_EXAMPLE))),
    @ApiResponse(responseCode = "404", description = "Article not found", content = @Content)
  })
  @GetMapping
  public ResponseEntity<?> article(
      @Parameter(description = "URL slug of the article", example = "how-to-train-your-dragon")
          @PathVariable("slug")
          String slug,
      @AuthenticationPrincipal User user) {
    return articleQueryService
        .findBySlug(slug, user)
        .map(articleData -> ResponseEntity.ok(articleResponse(articleData)))
        .orElseThrow(ResourceNotFoundException::new);
  }

  @Operation(
      summary = "Update an article",
      description =
          "Updates an existing article's title, description, or body. Only the article's author can update it.")
  @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Article updated",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = OpenApiSchemas.ArticleResponse.class),
                examples =
                    @ExampleObject(name = "UpdatedArticle", value = ARTICLE_RESPONSE_EXAMPLE))),
    @ApiResponse(
        responseCode = "401",
        description = "Missing or invalid JWT token",
        content = @Content),
    @ApiResponse(
        responseCode = "403",
        description = "Authenticated user is not the author of the article",
        content = @Content),
    @ApiResponse(responseCode = "404", description = "Article not found", content = @Content),
    @ApiResponse(
        responseCode = "422",
        description = "Validation error",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = ErrorResource.class)))
  })
  @PutMapping
  public ResponseEntity<?> updateArticle(
      @Parameter(description = "URL slug of the article", example = "how-to-train-your-dragon")
          @PathVariable("slug")
          String slug,
      @AuthenticationPrincipal User user,
      @io.swagger.v3.oas.annotations.parameters.RequestBody(
              description = "Fields to update wrapped in an `article` object",
              required = true,
              content =
                  @Content(
                      mediaType = MediaType.APPLICATION_JSON_VALUE,
                      schema = @Schema(implementation = OpenApiSchemas.UpdateArticleRequest.class),
                      examples =
                          @ExampleObject(
                              name = "UpdateArticleRequest",
                              value =
                                  "{\"article\":{\"title\":\"Did you train your dragon?\","
                                      + "\"description\":\"Updated description\","
                                      + "\"body\":\"Updated body content\"}}")))
          @Valid
          @RequestBody
          UpdateArticleParam updateArticleParam) {
    return articleRepository
        .findBySlug(slug)
        .map(
            article -> {
              if (!AuthorizationService.canWriteArticle(user, article)) {
                throw new NoAuthorizationException();
              }
              Article updatedArticle =
                  articleCommandService.updateArticle(article, updateArticleParam);
              return ResponseEntity.ok(
                  articleResponse(
                      articleQueryService.findBySlug(updatedArticle.getSlug(), user).get()));
            })
        .orElseThrow(ResourceNotFoundException::new);
  }

  @Operation(
      summary = "Delete an article",
      description = "Deletes an article by its slug. Only the article's author can delete it.")
  @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
  @ApiResponses({
    @ApiResponse(responseCode = "204", description = "Article deleted", content = @Content),
    @ApiResponse(
        responseCode = "401",
        description = "Missing or invalid JWT token",
        content = @Content),
    @ApiResponse(
        responseCode = "403",
        description = "Authenticated user is not the author of the article",
        content = @Content),
    @ApiResponse(responseCode = "404", description = "Article not found", content = @Content)
  })
  @DeleteMapping
  public ResponseEntity deleteArticle(
      @Parameter(description = "URL slug of the article", example = "how-to-train-your-dragon")
          @PathVariable("slug")
          String slug,
      @AuthenticationPrincipal User user) {
    return articleRepository
        .findBySlug(slug)
        .map(
            article -> {
              if (!AuthorizationService.canWriteArticle(user, article)) {
                throw new NoAuthorizationException();
              }
              articleRepository.remove(article);
              return ResponseEntity.noContent().build();
            })
        .orElseThrow(ResourceNotFoundException::new);
  }

  private Map<String, Object> articleResponse(ArticleData articleData) {
    return new HashMap<String, Object>() {
      {
        put("article", articleData);
      }
    };
  }
}
