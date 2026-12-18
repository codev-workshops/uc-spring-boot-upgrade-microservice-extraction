package io.spring.api;

import io.spring.application.article.NewArticleParam;
import io.spring.application.article.UpdateArticleParam;
import io.spring.application.data.ArticleData;
import io.spring.application.data.CommentData;
import io.spring.application.data.ProfileData;
import io.spring.application.data.UserWithToken;
import io.spring.application.user.RegisterParam;
import io.spring.application.user.UpdateUserParam;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import lombok.Getter;

final class OpenApiSchemas {
  private OpenApiSchemas() {}

  @Getter
  @Schema(
      name = "RegisterUserRequest",
      description = "Wrapped user registration payload",
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  static class RegisterUserRequest {
    @Schema(implementation = RegisterParam.class, requiredMode = Schema.RequiredMode.REQUIRED)
    private RegisterParam user;
  }

  @Getter
  @Schema(
      name = "LoginUserRequest",
      description = "Wrapped user login payload",
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  static class LoginUserRequest {
    @Schema(implementation = LoginParam.class, requiredMode = Schema.RequiredMode.REQUIRED)
    private LoginParam user;
  }

  @Getter
  @Schema(
      name = "UpdateUserRequest",
      description = "Wrapped current user update payload",
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  static class UpdateUserRequest {
    @Schema(implementation = UpdateUserParam.class, requiredMode = Schema.RequiredMode.REQUIRED)
    private UpdateUserParam user;
  }

  @Getter
  @Schema(
      name = "CreateArticleRequest",
      description = "Wrapped article creation payload",
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  static class CreateArticleRequest {
    @Schema(implementation = NewArticleParam.class, requiredMode = Schema.RequiredMode.REQUIRED)
    private NewArticleParam article;
  }

  @Getter
  @Schema(
      name = "UpdateArticleRequest",
      description = "Wrapped article update payload",
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  static class UpdateArticleRequest {
    @Schema(implementation = UpdateArticleParam.class, requiredMode = Schema.RequiredMode.REQUIRED)
    private UpdateArticleParam article;
  }

  @Getter
  @Schema(
      name = "CreateCommentRequest",
      description = "Wrapped comment creation payload",
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  static class CreateCommentRequest {
    @Schema(implementation = NewCommentParam.class, requiredMode = Schema.RequiredMode.REQUIRED)
    private NewCommentParam comment;
  }

  @Getter
  @Schema(name = "UserResponse", description = "Wrapped user response envelope")
  static class UserResponse {
    private UserWithToken user;
  }

  @Getter
  @Schema(name = "ArticleResponse", description = "Wrapped single article response envelope")
  static class ArticleResponse {
    private ArticleData article;
  }

  @Getter
  @Schema(name = "ProfileResponse", description = "Wrapped user profile response envelope")
  static class ProfileResponse {
    private ProfileData profile;
  }

  @Getter
  @Schema(name = "CommentResponse", description = "Wrapped single comment response envelope")
  static class CommentResponse {
    private CommentData comment;
  }

  @Getter
  @Schema(name = "CommentsResponse", description = "Wrapped comments list response envelope")
  static class CommentsResponse {
    private List<CommentData> comments;
  }

  @Getter
  @Schema(name = "TagsResponse", description = "Wrapped tags list response envelope")
  static class TagsResponse {
    private List<String> tags;
  }
}
