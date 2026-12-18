package io.spring.api;

import com.fasterxml.jackson.annotation.JsonRootName;
import io.spring.api.exception.ErrorResource;
import io.spring.api.exception.NoAuthorizationException;
import io.spring.api.exception.ResourceNotFoundException;
import io.spring.api.security.OpenApiConfig;
import io.spring.application.CommentQueryService;
import io.spring.application.data.CommentData;
import io.spring.core.article.Article;
import io.spring.core.article.ArticleRepository;
import io.spring.core.comment.Comment;
import io.spring.core.comment.CommentRepository;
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
import java.util.List;
import java.util.Map;
import javax.validation.Valid;
import javax.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/articles/{slug}/comments")
@AllArgsConstructor
@Tag(name = "Comments", description = "Manage comments on articles")
public class CommentsApi {
  private static final String COMMENT_RESPONSE_EXAMPLE =
      "{\"comment\":{\"id\":\"c1b2a3d4\","
          + "\"body\":\"His name was my name too.\","
          + "\"createdAt\":\"2026-01-01T12:00:00.000Z\","
          + "\"updatedAt\":\"2026-01-01T12:00:00.000Z\","
          + "\"author\":{\"username\":\"john\",\"bio\":\"Software engineer\","
          + "\"image\":\"https://static.productionready.io/images/smiley-cyrus.jpg\","
          + "\"following\":false}}}";

  private static final String COMMENTS_LIST_RESPONSE_EXAMPLE =
      "{\"comments\":[{\"id\":\"c1b2a3d4\","
          + "\"body\":\"His name was my name too.\","
          + "\"createdAt\":\"2026-01-01T12:00:00.000Z\","
          + "\"updatedAt\":\"2026-01-01T12:00:00.000Z\","
          + "\"author\":{\"username\":\"john\",\"bio\":\"Software engineer\","
          + "\"image\":\"https://static.productionready.io/images/smiley-cyrus.jpg\","
          + "\"following\":false}}]}";

  private ArticleRepository articleRepository;
  private CommentRepository commentRepository;
  private CommentQueryService commentQueryService;

  @Operation(
      summary = "Add a comment to an article",
      description = "Creates a new comment on the specified article.")
  @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
  @ApiResponses({
    @ApiResponse(
        responseCode = "201",
        description = "Comment created",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = OpenApiSchemas.CommentResponse.class),
                examples =
                    @ExampleObject(name = "CreatedComment", value = COMMENT_RESPONSE_EXAMPLE))),
    @ApiResponse(
        responseCode = "401",
        description = "Missing or invalid JWT token",
        content = @Content),
    @ApiResponse(responseCode = "404", description = "Article not found", content = @Content),
    @ApiResponse(
        responseCode = "422",
        description = "Validation error (e.g. empty comment body)",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = ErrorResource.class),
                examples =
                    @ExampleObject(
                        name = "ValidationError",
                        value = "{\"errors\":{\"body\":[\"can't be empty\"]}}")))
  })
  @PostMapping
  public ResponseEntity<?> createComment(
      @Parameter(description = "URL slug of the article", example = "how-to-train-your-dragon")
          @PathVariable("slug")
          String slug,
      @AuthenticationPrincipal User user,
      @io.swagger.v3.oas.annotations.parameters.RequestBody(
              description = "Comment payload wrapped in a `comment` object",
              required = true,
              content =
                  @Content(
                      mediaType = MediaType.APPLICATION_JSON_VALUE,
                      schema = @Schema(implementation = OpenApiSchemas.CreateCommentRequest.class),
                      examples =
                          @ExampleObject(
                              name = "CreateCommentRequest",
                              value = "{\"comment\":{\"body\":\"His name was my name too.\"}}")))
          @Valid
          @RequestBody
          NewCommentParam newCommentParam) {
    Article article =
        articleRepository.findBySlug(slug).orElseThrow(ResourceNotFoundException::new);
    Comment comment = new Comment(newCommentParam.getBody(), user.getId(), article.getId());
    commentRepository.save(comment);
    return ResponseEntity.status(201)
        .body(commentResponse(commentQueryService.findById(comment.getId(), user).get()));
  }

  @Operation(
      summary = "Get comments for an article",
      description = "Returns all comments for the specified article. Authentication is optional.")
  @SecurityRequirements
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Comments retrieved",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = OpenApiSchemas.CommentsResponse.class),
                examples =
                    @ExampleObject(name = "CommentsList", value = COMMENTS_LIST_RESPONSE_EXAMPLE))),
    @ApiResponse(responseCode = "404", description = "Article not found", content = @Content)
  })
  @GetMapping
  public ResponseEntity getComments(
      @Parameter(description = "URL slug of the article", example = "how-to-train-your-dragon")
          @PathVariable("slug")
          String slug,
      @AuthenticationPrincipal User user) {
    Article article =
        articleRepository.findBySlug(slug).orElseThrow(ResourceNotFoundException::new);
    List<CommentData> comments = commentQueryService.findByArticleId(article.getId(), user);
    return ResponseEntity.ok(
        new HashMap<String, Object>() {
          {
            put("comments", comments);
          }
        });
  }

  @Operation(
      summary = "Delete a comment",
      description =
          "Deletes a comment from an article. Only the comment author or article author can delete it.")
  @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
  @ApiResponses({
    @ApiResponse(responseCode = "204", description = "Comment deleted", content = @Content),
    @ApiResponse(
        responseCode = "401",
        description = "Missing or invalid JWT token",
        content = @Content),
    @ApiResponse(
        responseCode = "403",
        description = "Authenticated user is not authorized to delete this comment",
        content = @Content),
    @ApiResponse(
        responseCode = "404",
        description = "Article or comment not found",
        content = @Content)
  })
  @RequestMapping(path = "{id}", method = RequestMethod.DELETE)
  public ResponseEntity deleteComment(
      @Parameter(description = "URL slug of the article", example = "how-to-train-your-dragon")
          @PathVariable("slug")
          String slug,
      @Parameter(description = "Identifier of the comment to delete", example = "c1b2a3d4")
          @PathVariable("id")
          String commentId,
      @AuthenticationPrincipal User user) {
    Article article =
        articleRepository.findBySlug(slug).orElseThrow(ResourceNotFoundException::new);
    return commentRepository
        .findById(article.getId(), commentId)
        .map(
            comment -> {
              if (!AuthorizationService.canWriteComment(user, article, comment)) {
                throw new NoAuthorizationException();
              }
              commentRepository.remove(comment);
              return ResponseEntity.noContent().build();
            })
        .orElseThrow(ResourceNotFoundException::new);
  }

  private Map<String, Object> commentResponse(CommentData commentData) {
    return new HashMap<String, Object>() {
      {
        put("comment", commentData);
      }
    };
  }
}

@Getter
@NoArgsConstructor
@JsonRootName("comment")
@Schema(name = "NewCommentParam", description = "Payload for adding a comment to an article")
class NewCommentParam {
  @NotBlank(message = "can't be empty")
  private String body;
}
