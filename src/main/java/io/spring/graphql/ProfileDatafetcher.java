package io.spring.graphql;

import static io.spring.graphql.GraphQLMappers.toProfile;

import com.netflix.graphql.dgs.DgsComponent;
import com.netflix.graphql.dgs.DgsData;
import com.netflix.graphql.dgs.InputArgument;
import graphql.schema.DataFetchingEnvironment;
import io.spring.api.exception.ResourceNotFoundException;
import io.spring.application.ProfileQueryService;
import io.spring.application.data.ArticleData;
import io.spring.application.data.CommentData;
import io.spring.core.user.User;
import io.spring.graphql.DgsConstants.ARTICLE;
import io.spring.graphql.DgsConstants.COMMENT;
import io.spring.graphql.DgsConstants.QUERY;
import io.spring.graphql.DgsConstants.USER;
import io.spring.graphql.types.Article;
import io.spring.graphql.types.Comment;
import io.spring.graphql.types.Profile;
import io.spring.graphql.types.ProfilePayload;
import java.util.Map;
import lombok.AllArgsConstructor;

@DgsComponent
@AllArgsConstructor
public class ProfileDatafetcher {

  private final ProfileQueryService profileQueryService;

  @DgsData(parentType = USER.TYPE_NAME, field = USER.Profile)
  public Profile getUserProfile(DataFetchingEnvironment dfe) {
    User user = dfe.getLocalContext();
    return findProfile(user.getUsername());
  }

  @DgsData(parentType = ARTICLE.TYPE_NAME, field = ARTICLE.Author)
  public Profile getAuthor(DataFetchingEnvironment dfe) {
    Map<String, ArticleData> articlesBySlug = dfe.getLocalContext();
    Article article = dfe.getSource();
    return findProfile(articlesBySlug.get(article.getSlug()).getProfileData().getUsername());
  }

  @DgsData(parentType = COMMENT.TYPE_NAME, field = COMMENT.Author)
  public Profile getCommentAuthor(DataFetchingEnvironment dfe) {
    Comment comment = dfe.getSource();
    Map<String, CommentData> commentsById = dfe.getLocalContext();
    return findProfile(commentsById.get(comment.getId()).getProfileData().getUsername());
  }

  @DgsData(parentType = DgsConstants.QUERY_TYPE, field = QUERY.Profile)
  public ProfilePayload getProfile(@InputArgument("username") String username) {
    return ProfilePayload.newBuilder().profile(findProfile(username)).build();
  }

  private Profile findProfile(String username) {
    User current = SecurityUtil.getCurrentUser().orElse(null);
    return toProfile(
        profileQueryService
            .findByUsername(username, current)
            .orElseThrow(ResourceNotFoundException::new));
  }
}
