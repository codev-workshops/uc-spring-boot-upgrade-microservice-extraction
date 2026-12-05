package io.spring.graphql;

import static io.spring.graphql.GraphQLMappers.toProfile;

import com.netflix.graphql.dgs.DgsComponent;
import com.netflix.graphql.dgs.DgsData;
import com.netflix.graphql.dgs.InputArgument;
import io.spring.api.exception.ResourceNotFoundException;
import io.spring.application.ProfileQueryService;
import io.spring.application.user.FollowService;
import io.spring.core.user.User;
import io.spring.graphql.DgsConstants.MUTATION;
import io.spring.graphql.exception.AuthenticationException;
import io.spring.graphql.types.ProfilePayload;
import lombok.AllArgsConstructor;

@DgsComponent
@AllArgsConstructor
public class RelationMutation {

  private final FollowService followService;
  private final ProfileQueryService profileQueryService;

  @DgsData(parentType = MUTATION.TYPE_NAME, field = MUTATION.FollowUser)
  public ProfilePayload follow(@InputArgument("username") String username) {
    User user = SecurityUtil.getCurrentUser().orElseThrow(AuthenticationException::new);
    followService.follow(username, user);
    return profilePayload(username, user);
  }

  @DgsData(parentType = MUTATION.TYPE_NAME, field = MUTATION.UnfollowUser)
  public ProfilePayload unfollow(@InputArgument("username") String username) {
    User user = SecurityUtil.getCurrentUser().orElseThrow(AuthenticationException::new);
    followService.unfollow(username, user);
    return profilePayload(username, user);
  }

  private ProfilePayload profilePayload(String username, User current) {
    return ProfilePayload.newBuilder()
        .profile(
            toProfile(
                profileQueryService
                    .findByUsername(username, current)
                    .orElseThrow(ResourceNotFoundException::new)))
        .build();
  }
}
