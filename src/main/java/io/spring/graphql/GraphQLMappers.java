package io.spring.graphql;

import io.spring.application.data.ArticleData;
import io.spring.application.data.CommentData;
import io.spring.application.data.ProfileData;
import io.spring.graphql.types.Article;
import io.spring.graphql.types.Comment;
import io.spring.graphql.types.Profile;
import org.joda.time.DateTime;
import org.joda.time.format.ISODateTimeFormat;

/** Maps application read models to the generated GraphQL types. */
final class GraphQLMappers {
  private GraphQLMappers() {}

  static Article toArticle(ArticleData articleData) {
    return Article.newBuilder()
        .body(articleData.getBody())
        .createdAt(formatDateTime(articleData.getCreatedAt()))
        .description(articleData.getDescription())
        .favorited(articleData.isFavorited())
        .favoritesCount(articleData.getFavoritesCount())
        .slug(articleData.getSlug())
        .tagList(articleData.getTagList())
        .title(articleData.getTitle())
        .updatedAt(formatDateTime(articleData.getUpdatedAt()))
        .build();
  }

  static Comment toComment(CommentData commentData) {
    return Comment.newBuilder()
        .id(commentData.getId())
        .body(commentData.getBody())
        .updatedAt(formatDateTime(commentData.getUpdatedAt()))
        .createdAt(formatDateTime(commentData.getCreatedAt()))
        .build();
  }

  static Profile toProfile(ProfileData profileData) {
    return Profile.newBuilder()
        .username(profileData.getUsername())
        .bio(profileData.getBio())
        .image(profileData.getImage())
        .following(profileData.isFollowing())
        .build();
  }

  static String formatDateTime(DateTime dateTime) {
    return ISODateTimeFormat.dateTime().withZoneUTC().print(dateTime);
  }
}
