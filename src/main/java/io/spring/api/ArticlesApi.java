package io.spring.api;

import io.spring.api.exception.ErrorResource;
import io.spring.api.security.OpenApiConfig;
import io.spring.application.ArticleQueryService;
import io.spring.application.Page;
import io.spring.application.article.ArticleCommandService;
import io.spring.application.article.NewArticleParam;
import io.spring.application.data.ArticleData;
import io.spring.application.data.ArticleDataList;
import io.spring.core.article.Article;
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
import javax.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/articles")
@AllArgsConstructor
@Tag(name = "Articles", description = "Create, read, update, delete, and list articles")
public class ArticlesApi {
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

  private static final String ARTICLES_LIST_RESPONSE_EXAMPLE =
      "{\"articles\":[{\"slug\":\"how-to-train-your-dragon\","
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
          + "\"following\":false}}],\"articlesCount\":1}";

  private ArticleCommandService articleCommandService;
  private ArticleQueryService articleQueryService;

  @Operation(
      summary = "Create an article",
      description = "Publishes a new article authored by the currently authenticated user.")
  @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Article created",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = ArticleData.class),
                examples =
                    @ExampleObject(name = "CreatedArticle", value = ARTICLE_RESPONSE_EXAMPLE))),
    @ApiResponse(
        responseCode = "401",
        description = "Missing or invalid JWT token",
        content = @Content),
    @ApiResponse(
        responseCode = "422",
        description = "Validation error (e.g. missing required fields or duplicate title)",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = ErrorResource.class),
                examples =
                    @ExampleObject(
                        name = "ValidationError",
                        value = "{\"errors\":{\"title\":[\"can't be empty\"]}}")))
  })
  @PostMapping
  public ResponseEntity createArticle(
      @io.swagger.v3.oas.annotations.parameters.RequestBody(
              description = "Article payload wrapped in an `article` object",
              required = true,
              content =
                  @Content(
                      mediaType = MediaType.APPLICATION_JSON_VALUE,
                      schema = @Schema(implementation = NewArticleParam.class),
                      examples =
                          @ExampleObject(
                              name = "CreateArticleRequest",
                              value =
                                  "{\"article\":{\"title\":\"How to train your dragon\","
                                      + "\"description\":\"Ever wonder how?\","
                                      + "\"body\":\"You have to believe\","
                                      + "\"tagList\":[\"dragons\",\"training\"]}}")))
          @Valid
          @RequestBody
          NewArticleParam newArticleParam,
      @AuthenticationPrincipal User user) {
    Article article = articleCommandService.createArticle(newArticleParam, user);
    return ResponseEntity.ok(
        new HashMap<String, Object>() {
          {
            put("article", articleQueryService.findById(article.getId(), user).get());
          }
        });
  }

  @Operation(
      summary = "Get articles feed",
      description =
          "Returns recent articles written by users followed by the currently authenticated user, ordered by most recent first.")
  @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Feed articles retrieved",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = ArticleDataList.class),
                examples =
                    @ExampleObject(name = "ArticleFeed", value = ARTICLES_LIST_RESPONSE_EXAMPLE))),
    @ApiResponse(
        responseCode = "401",
        description = "Missing or invalid JWT token",
        content = @Content)
  })
  @GetMapping(path = "feed")
  public ResponseEntity getFeed(
      @Parameter(description = "Number of articles to skip (pagination offset)", example = "0")
          @RequestParam(value = "offset", defaultValue = "0")
          int offset,
      @Parameter(description = "Maximum number of articles to return", example = "20")
          @RequestParam(value = "limit", defaultValue = "20")
          int limit,
      @AuthenticationPrincipal User user) {
    return ResponseEntity.ok(articleQueryService.findUserFeed(user, new Page(offset, limit)));
  }

  @Operation(
      summary = "List articles",
      description =
          "Returns recent articles globally, optionally filtered by tag, author, or favorited username. Authentication is optional.")
  @SecurityRequirements
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Articles retrieved",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = ArticleDataList.class),
                examples =
                    @ExampleObject(name = "ArticlesList", value = ARTICLES_LIST_RESPONSE_EXAMPLE)))
  })
  @GetMapping
  public ResponseEntity getArticles(
      @Parameter(description = "Number of articles to skip (pagination offset)", example = "0")
          @RequestParam(value = "offset", defaultValue = "0")
          int offset,
      @Parameter(description = "Maximum number of articles to return", example = "20")
          @RequestParam(value = "limit", defaultValue = "20")
          int limit,
      @Parameter(description = "Filter by tag name", example = "java")
          @RequestParam(value = "tag", required = false)
          String tag,
      @Parameter(description = "Filter by username who favorited the article", example = "john")
          @RequestParam(value = "favorited", required = false)
          String favoritedBy,
      @Parameter(description = "Filter by author username", example = "john")
          @RequestParam(value = "author", required = false)
          String author,
      @AuthenticationPrincipal User user) {
    return ResponseEntity.ok(
        articleQueryService.findRecentArticles(
            tag, author, favoritedBy, new Page(offset, limit), user));
  }
}
