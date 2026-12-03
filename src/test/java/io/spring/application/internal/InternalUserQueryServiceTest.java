package io.spring.application.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.spring.api.internal.UserProfileResource;
import io.spring.application.InternalUserQueryService;
import io.spring.core.user.FollowRelation;
import io.spring.core.user.User;
import io.spring.core.user.UserRepository;
import io.spring.infrastructure.DbTestBase;
import io.spring.infrastructure.repository.MyBatisUserRepository;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

@Import({InternalUserQueryService.class, MyBatisUserRepository.class})
class InternalUserQueryServiceTest extends DbTestBase {
  @Autowired private InternalUserQueryService service;
  @Autowired private UserRepository userRepository;

  private User viewer;
  private User followed;
  private User other;

  @BeforeEach
  void setUp() {
    viewer = new User("viewer@test.com", "viewer", "123", "", "");
    followed = new User("followed@test.com", "followed", "123", "bio", "img");
    other = new User("other@test.com", "other", "123", "", "");
    userRepository.save(viewer);
    userRepository.save(followed);
    userRepository.save(other);
    userRepository.saveRelation(new FollowRelation(viewer.getId(), followed.getId()));
  }

  @Test
  void should_batch_lookup_profiles_with_following_flag() {
    List<UserProfileResource> profiles =
        service.findProfiles(
            Arrays.asList(followed.getId(), other.getId(), "unknown"), viewer.getId());

    Map<String, UserProfileResource> byId =
        profiles.stream()
            .collect(Collectors.toMap(UserProfileResource::getId, Function.identity()));
    assertEquals(2, byId.size());
    assertTrue(byId.get(followed.getId()).isFollowing());
    assertEquals("bio", byId.get(followed.getId()).getBio());
    assertFalse(byId.get(other.getId()).isFollowing());
  }

  @Test
  void should_not_mark_following_for_anonymous_viewer() {
    List<UserProfileResource> profiles =
        service.findProfiles(Collections.singletonList(followed.getId()), null);

    assertFalse(profiles.get(0).isFollowing());
  }

  @Test
  void should_return_empty_for_no_ids() {
    assertTrue(service.findProfiles(Collections.emptyList(), viewer.getId()).isEmpty());
    assertTrue(
        service.findProfiles(Collections.singletonList("unknown"), viewer.getId()).isEmpty());
  }

  @Test
  void should_list_followed_user_ids() {
    assertEquals(
        Collections.singletonList(followed.getId()), service.findFollowedUserIds(viewer.getId()));
    assertTrue(service.findFollowedUserIds(other.getId()).isEmpty());
  }

  @Test
  void should_find_by_username_with_following_flag() {
    assertTrue(service.findByUsername("followed", viewer.getId()).get().isFollowing());
    assertFalse(service.findByUsername("followed", other.getId()).get().isFollowing());
    assertFalse(service.findByUsername("followed", null).get().isFollowing());
    assertFalse(service.findByUsername("ghost", null).isPresent());
  }
}
