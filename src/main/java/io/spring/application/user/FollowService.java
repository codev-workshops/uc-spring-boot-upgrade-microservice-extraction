package io.spring.application.user;

import io.spring.api.exception.ResourceNotFoundException;
import io.spring.core.user.FollowRelation;
import io.spring.core.user.User;
import io.spring.core.user.UserRepository;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@AllArgsConstructor
public class FollowService {
  private final UserRepository userRepository;

  public void follow(String username, User follower) {
    User target = findUser(username);
    userRepository.saveRelation(new FollowRelation(follower.getId(), target.getId()));
  }

  public void unfollow(String username, User follower) {
    User target = findUser(username);
    FollowRelation relation =
        userRepository
            .findRelation(follower.getId(), target.getId())
            .orElseThrow(ResourceNotFoundException::new);
    userRepository.removeRelation(relation);
  }

  private User findUser(String username) {
    return userRepository.findByUsername(username).orElseThrow(ResourceNotFoundException::new);
  }
}
