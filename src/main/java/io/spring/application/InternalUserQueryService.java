package io.spring.application;

import io.spring.api.internal.UserProfileResource;
import io.spring.application.data.UserData;
import io.spring.infrastructure.mybatis.readservice.UserReadService;
import io.spring.infrastructure.mybatis.readservice.UserRelationshipQueryService;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;

/** Backs the service-to-service user API consumed by articles-service. */
@Service
@AllArgsConstructor
public class InternalUserQueryService {
  private UserReadService userReadService;
  private UserRelationshipQueryService userRelationshipQueryService;

  public List<UserProfileResource> findProfiles(List<String> ids, String viewerId) {
    if (ids.isEmpty()) {
      return Collections.emptyList();
    }
    List<UserData> users = userReadService.findByIds(ids);
    Set<String> following =
        viewerId == null || users.isEmpty()
            ? Collections.emptySet()
            : userRelationshipQueryService.followingAuthors(
                viewerId, users.stream().map(UserData::getId).collect(Collectors.toList()));
    List<UserProfileResource> result = new ArrayList<>();
    for (UserData user : users) {
      result.add(toResource(user, following.contains(user.getId())));
    }
    return result;
  }

  public List<String> findFollowedUserIds(String userId) {
    return userRelationshipQueryService.followedUsers(userId);
  }

  public Optional<UserProfileResource> findByUsername(String username, String viewerId) {
    return Optional.ofNullable(userReadService.findByUsername(username))
        .map(
            user ->
                toResource(
                    user,
                    viewerId != null
                        && userRelationshipQueryService.isUserFollowing(viewerId, user.getId())));
  }

  private static UserProfileResource toResource(UserData user, boolean following) {
    return new UserProfileResource(
        user.getId(), user.getUsername(), user.getBio(), user.getImage(), following);
  }
}
