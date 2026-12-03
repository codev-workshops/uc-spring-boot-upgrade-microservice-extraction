package io.spring.application.user;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.spring.api.exception.ResourceNotFoundException;
import io.spring.core.user.FollowRelation;
import io.spring.core.user.User;
import io.spring.core.user.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

public class FollowServiceTest {
  private UserRepository userRepository;
  private FollowService followService;
  private User user;
  private User target;

  @BeforeEach
  public void setUp() {
    userRepository = mock(UserRepository.class);
    followService = new FollowService(userRepository);
    user = new User("john@jacob.com", "johnjacob", "123", "", "");
    target = new User("target@test.com", "target", "123", "", "");
  }

  @Test
  public void should_follow_existing_user() {
    when(userRepository.findByUsername(eq("target"))).thenReturn(Optional.of(target));

    followService.follow("target", user);

    ArgumentCaptor<FollowRelation> captor = ArgumentCaptor.forClass(FollowRelation.class);
    verify(userRepository).saveRelation(captor.capture());
    Assertions.assertEquals(user.getId(), captor.getValue().getUserId());
    Assertions.assertEquals(target.getId(), captor.getValue().getTargetId());
  }

  @Test
  public void should_throw_not_found_when_following_unknown_user() {
    when(userRepository.findByUsername(eq("missing"))).thenReturn(Optional.empty());

    Assertions.assertThrows(
        ResourceNotFoundException.class, () -> followService.follow("missing", user));
    verify(userRepository, never()).saveRelation(any());
  }

  @Test
  public void should_unfollow_followed_user() {
    FollowRelation relation = new FollowRelation(user.getId(), target.getId());
    when(userRepository.findByUsername(eq("target"))).thenReturn(Optional.of(target));
    when(userRepository.findRelation(eq(user.getId()), eq(target.getId())))
        .thenReturn(Optional.of(relation));

    followService.unfollow("target", user);

    verify(userRepository).removeRelation(eq(relation));
  }

  @Test
  public void should_throw_not_found_when_not_following() {
    when(userRepository.findByUsername(eq("target"))).thenReturn(Optional.of(target));
    when(userRepository.findRelation(eq(user.getId()), eq(target.getId())))
        .thenReturn(Optional.empty());

    Assertions.assertThrows(
        ResourceNotFoundException.class, () -> followService.unfollow("target", user));
    verify(userRepository, never()).removeRelation(any());
  }

  @Test
  public void should_throw_not_found_when_unfollowing_unknown_user() {
    when(userRepository.findByUsername(eq("missing"))).thenReturn(Optional.empty());

    Assertions.assertThrows(
        ResourceNotFoundException.class, () -> followService.unfollow("missing", user));
  }
}
