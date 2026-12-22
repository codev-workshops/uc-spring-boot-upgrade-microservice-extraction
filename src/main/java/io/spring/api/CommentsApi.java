package io.spring.api;

import com.fasterxml.jackson.annotation.JsonRootName;
import io.spring.api.exception.ResourceNotFoundException;
import io.spring.application.CommentQueryService;
import io.spring.application.comment.CommentCommandService;
import io.spring.application.data.CommentData;
import io.spring.core.article.Article;
import io.spring.core.article.ArticleRepository;
import io.spring.core.comment.Comment;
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
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/articles/{slug}/comments")
@AllArgsConstructor
@Tag(name = "Comments", description = "Add, list, and delete comments on articles")
public class CommentsApi {
  private static final String COMMENT_RESPONSE_EXAMPLE =
      """
      {
        "comment": {
          "id": "c1a2b3d4-e5f6-4789-a012-3456789abcde",
          "body": "His name was my name too.",
          "createdAt": "2026-01-15T11:00:00.000Z",
          "updatedAt": "2026-01-15T11:00:00.000Z",
          "author": {
            "username": "jake",
            "bio": "I work at statefarm",
            "image": "https://static.productionready.io/images/smiley-cyrus.jpg",
            "following": false
          }
        }
      }
      """;

  private final ArticleRepository articleRepository;
  private final CommentCommandService commentCommandService;
  private final CommentQueryService commentQueryService;

  @PostMapping
  @Operation(
      summary = "Add a comment to an article",
      description = "Creates a new comment on the specified article.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "201",
        description = "Comment created",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = OpenApiSchemas.CommentResponse.class),
                examples = @ExampleObject(value = COMMENT_RESPONSE_EXAMPLE))),
    @ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content),
    @ApiResponse(responseCode = "404", description = "Article not found", content = @Content),
    @ApiResponse(
        responseCode = "422",
        description = "Validation error",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = OpenApiSchemas.ValidationErrorResponse.class),
                examples =
                    @ExampleObject(value = "{\"errors\": {\"body\": [\"can't be empty\"]}}")))
  })
  public ResponseEntity<Map<String, CommentData>> createComment(
      @Parameter(description = "URL-friendly article slug", example = "how-to-train-your-dragon")
          @PathVariable("slug")
          String slug,
      @Parameter(hidden = true) @AuthenticationPrincipal User user,
      @io.swagger.v3.oas.annotations.parameters.RequestBody(
              description = "Comment payload wrapped in a `comment` root object",
              required = true,
              content =
                  @Content(
                      mediaType = "application/json",
                      schema = @Schema(implementation = OpenApiSchemas.CreateCommentRequest.class),
                      examples =
                          @ExampleObject(
                              value =
                                  """
                                  {
                                    "comment": {
                                      "body": "His name was my name too."
                                    }
                                  }
                                  """)))
          @Valid
          @RequestBody
          NewCommentParam newCommentParam) {
    Comment comment = commentCommandService.createComment(slug, newCommentParam.getBody(), user);
    CommentData commentData =
        commentQueryService
            .findById(comment.getId(), user)
            .orElseThrow(ResourceNotFoundException::new);
    return ResponseEntity.status(201).body(Map.of("comment", commentData));
  }

  @GetMapping
  @Operation(
      summary = "List comments for an article",
      description = "Returns all comments for the specified article. Publicly accessible.")
  @SecurityRequirements({})
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Article comments",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = OpenApiSchemas.CommentsResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            """
                            {
                              "comments": [
                                {
                                  "id": "c1a2b3d4-e5f6-4789-a012-3456789abcde",
                                  "body": "His name was my name too.",
                                  "createdAt": "2026-01-15T11:00:00.000Z",
                                  "updatedAt": "2026-01-15T11:00:00.000Z",
                                  "author": {
                                    "username": "jake",
                                    "bio": "I work at statefarm",
                                    "image": "https://static.productionready.io/images/smiley-cyrus.jpg",
                                    "following": false
                                  }
                                }
                              ]
                            }
                            """))),
    @ApiResponse(responseCode = "404", description = "Article not found", content = @Content)
  })
  public ResponseEntity<Map<String, List<CommentData>>> getComments(
      @Parameter(description = "URL-friendly article slug", example = "how-to-train-your-dragon")
          @PathVariable("slug")
          String slug,
      @Parameter(hidden = true) @AuthenticationPrincipal User user) {
    Article article =
        articleRepository.findBySlug(slug).orElseThrow(ResourceNotFoundException::new);
    List<CommentData> comments = commentQueryService.findByArticleId(article.getId(), user);
    return ResponseEntity.ok(Map.of("comments", comments));
  }

  @DeleteMapping(path = "{id}")
  @Operation(
      summary = "Delete a comment",
      description =
          "Deletes a comment by ID. Only the comment author or the article author may delete it.")
  @ApiResponses({
    @ApiResponse(responseCode = "204", description = "Comment deleted", content = @Content),
    @ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content),
    @ApiResponse(
        responseCode = "403",
        description = "Forbidden — caller is neither comment nor article author",
        content = @Content),
    @ApiResponse(
        responseCode = "404",
        description = "Article or comment not found",
        content = @Content)
  })
  public ResponseEntity<Void> deleteComment(
      @Parameter(description = "URL-friendly article slug", example = "how-to-train-your-dragon")
          @PathVariable("slug")
          String slug,
      @Parameter(
              description = "Comment identifier",
              example = "c1a2b3d4-e5f6-4789-a012-3456789abcde")
          @PathVariable("id")
          String commentId,
      @Parameter(hidden = true) @AuthenticationPrincipal User user) {
    commentCommandService.deleteComment(slug, commentId, user);
    return ResponseEntity.noContent().build();
  }
}

@Getter
@NoArgsConstructor
@JsonRootName("comment")
class NewCommentParam {
  @NotBlank(message = "can't be empty")
  private String body;
}
