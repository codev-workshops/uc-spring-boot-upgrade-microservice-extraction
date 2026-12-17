package io.spring.application;

import static java.util.stream.Collectors.toList;

import io.spring.application.data.ProfileData;
import io.spring.application.readservice.UserRelationshipReadService;
import io.spring.core.user.User;
import java.util.List;
import java.util.Set;

final class FollowedAuthors {
  private FollowedAuthors() {}

  /** Sets {@code following} on the authors that {@code currentUser} follows. */
  static void mark(
      UserRelationshipReadService userRelationshipReadService,
      User currentUser,
      List<ProfileData> authors) {
    if (currentUser == null || authors.isEmpty()) {
      return;
    }
    Set<String> followingAuthors =
        userRelationshipReadService.followingAuthors(
            currentUser.getId(), authors.stream().map(ProfileData::getId).collect(toList()));
    authors.forEach(
        author -> {
          if (followingAuthors.contains(author.getId())) {
            author.setFollowing(true);
          }
        });
  }
}
