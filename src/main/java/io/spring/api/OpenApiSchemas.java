package io.spring.api;

import io.spring.application.article.NewArticleParam;
import io.spring.application.article.UpdateArticleParam;
import io.spring.application.data.ArticleData;
import io.spring.application.data.ArticleStatsData;
import io.spring.application.data.CommentData;
import io.spring.application.data.ProfileData;
import io.spring.application.data.UserWithToken;
import io.spring.application.user.RegisterParam;
import io.spring.application.user.UpdateUserParam;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.Map;

/**
 * OpenAPI schema models for RealWorld's root-wrapped JSON request and response envelopes (e.g.,
 * {@code {"article": {...}}}, {@code {"user": {...}}}).
 */
interface OpenApiSchemas {

  class CreateArticleRequest {
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    public NewArticleParam article;
  }

  class UpdateArticleRequest {
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    public UpdateArticleParam article;
  }

  class ArticleResponse {
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    public ArticleData article;
  }

  class CreateCommentRequest {
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    public NewCommentParam comment;
  }

  class CommentResponse {
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    public CommentData comment;
  }

  class CommentsResponse {
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    public List<CommentData> comments;
  }

  class RegisterUserRequest {
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    public RegisterParam user;
  }

  class LoginUserRequest {
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    public LoginParam user;
  }

  class UpdateUserRequest {
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    public UpdateUserParam user;
  }

  class UserResponse {
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    public UserWithToken user;
  }

  class ProfileResponse {
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    public ProfileData profile;
  }

  class TagsResponse {
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    public List<String> tags;
  }

  class ArticleStatsResponse {
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    public ArticleStatsData stats;
  }

  class ValidationErrorResponse {
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    public Map<String, List<String>> errors;
  }

  class AuthErrorResponse {
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    public String message;
  }
}
