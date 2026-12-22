package io.spring.api;

import io.spring.api.exception.ResourceNotFoundException;
import io.spring.application.ArticleQueryService;
import io.spring.application.Page;
import io.spring.application.article.ArticleCommandService;
import io.spring.application.article.NewArticleParam;
import io.spring.application.data.ArticleData;
import io.spring.application.data.ArticleDataList;
import io.spring.core.article.Article;
import io.spring.core.user.User;
import io.spring.infrastructure.AppProperties;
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
@Tag(name = "Articles", description = "Create, retrieve, update, and delete articles")
public class ArticlesApi {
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

  private static final String ARTICLES_LIST_EXAMPLE =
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
            "favoritesCount": 0,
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
      """;

  private final ArticleCommandService articleCommandService;
  private final ArticleQueryService articleQueryService;
  private final AppProperties appProperties;

  @PostMapping
  @Operation(
      summary = "Create an article",
      description = "Publishes a new article authored by the authenticated user.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Article created",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = OpenApiSchemas.ArticleResponse.class),
                examples = @ExampleObject(value = ARTICLE_RESPONSE_EXAMPLE))),
    @ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content),
    @ApiResponse(
        responseCode = "422",
        description = "Validation error",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = OpenApiSchemas.ValidationErrorResponse.class),
                examples =
                    @ExampleObject(value = "{\"errors\": {\"title\": [\"can't be empty\"]}}")))
  })
  public ResponseEntity<Map<String, ArticleData>> createArticle(
      @io.swagger.v3.oas.annotations.parameters.RequestBody(
              description = "New article payload wrapped in an `article` root object",
              required = true,
              content =
                  @Content(
                      mediaType = "application/json",
                      schema = @Schema(implementation = OpenApiSchemas.CreateArticleRequest.class),
                      examples =
                          @ExampleObject(
                              value =
                                  """
                                  {
                                    "article": {
                                      "title": "How to train your dragon",
                                      "description": "Ever wonder how?",
                                      "body": "It takes a Jacobian",
                                      "tagList": ["dragons", "training"]
                                    }
                                  }
                                  """)))
          @Valid
          @RequestBody
          NewArticleParam newArticleParam,
      @Parameter(hidden = true) @AuthenticationPrincipal User user) {
    Article article = articleCommandService.createArticle(newArticleParam, user);
    ArticleData articleData =
        articleQueryService
            .findById(article.getId(), user)
            .orElseThrow(ResourceNotFoundException::new);
    return ResponseEntity.ok(Map.of("article", articleData));
  }

  @GetMapping(path = "feed")
  @Operation(
      summary = "Get personalized article feed",
      description =
          "Returns recent articles written by authors followed by the authenticated user, ordered "
              + "by most recent first.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Personalized article feed",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ArticleDataList.class),
                examples = @ExampleObject(value = ARTICLES_LIST_EXAMPLE))),
    @ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content)
  })
  public ResponseEntity<ArticleDataList> getFeed(
      @Parameter(description = "Number of articles to skip", example = "0")
          @RequestParam(value = "offset", defaultValue = "0")
          int offset,
      @Parameter(
              description = "Maximum number of articles to return (default 20, max 100)",
              example = "20")
          @RequestParam(value = "limit", required = false)
          Integer limit,
      @Parameter(hidden = true) @AuthenticationPrincipal User user) {
    return ResponseEntity.ok(articleQueryService.findUserFeed(user, newPage(offset, limit)));
  }

  @GetMapping(path = "bookmarked")
  @Operation(
      summary = "Get bookmarked articles",
      description = "Returns articles bookmarked by the authenticated user (REST-only).")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Bookmarked articles",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ArticleDataList.class),
                examples = @ExampleObject(value = ARTICLES_LIST_EXAMPLE))),
    @ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content)
  })
  public ResponseEntity<ArticleDataList> getBookmarkedArticles(
      @Parameter(description = "Number of articles to skip", example = "0")
          @RequestParam(value = "offset", defaultValue = "0")
          int offset,
      @Parameter(
              description = "Maximum number of articles to return (default 20, max 100)",
              example = "20")
          @RequestParam(value = "limit", required = false)
          Integer limit,
      @Parameter(hidden = true) @AuthenticationPrincipal User user) {
    return ResponseEntity.ok(
        articleQueryService.findBookmarkedArticles(user, newPage(offset, limit)));
  }

  @GetMapping
  @Operation(
      summary = "List articles",
      description =
          "Returns recent articles globally with optional filtering by tag, author, or favorited "
              + "username. Publicly accessible.")
  @SecurityRequirements({})
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "List of matching articles",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ArticleDataList.class),
                examples = @ExampleObject(value = ARTICLES_LIST_EXAMPLE)))
  })
  public ResponseEntity<ArticleDataList> getArticles(
      @Parameter(description = "Number of articles to skip", example = "0")
          @RequestParam(value = "offset", defaultValue = "0")
          int offset,
      @Parameter(
              description = "Maximum number of articles to return (default 20, max 100)",
              example = "20")
          @RequestParam(value = "limit", required = false)
          Integer limit,
      @Parameter(description = "Filter by tag name", example = "dragons")
          @RequestParam(value = "tag", required = false)
          String tag,
      @Parameter(description = "Filter by username who favorited the article", example = "jake")
          @RequestParam(value = "favorited", required = false)
          String favoritedBy,
      @Parameter(description = "Filter by author username", example = "jake")
          @RequestParam(value = "author", required = false)
          String author,
      @Parameter(hidden = true) @AuthenticationPrincipal User user) {
    return ResponseEntity.ok(
        articleQueryService.findRecentArticles(
            tag, author, favoritedBy, newPage(offset, limit), user));
  }

  private Page newPage(int offset, Integer limit) {
    AppProperties.Pagination pagination = appProperties.getPagination();
    int requestedLimit = limit == null ? pagination.getDefaultLimit() : limit;
    return new Page(offset, requestedLimit, pagination.getDefaultLimit(), pagination.getMaxLimit());
  }
}
