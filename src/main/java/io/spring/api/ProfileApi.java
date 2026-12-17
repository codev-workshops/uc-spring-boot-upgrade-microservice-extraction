package io.spring.api;

import io.spring.api.exception.ResourceNotFoundException;
import io.spring.application.ProfileQueryService;
import io.spring.application.data.ProfileData;
import io.spring.application.user.FollowService;
import io.spring.core.user.User;
import java.util.Map;
import lombok.AllArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/profiles/{username}")
@AllArgsConstructor
public class ProfileApi {
  private final ProfileQueryService profileQueryService;
  private final FollowService followService;

  @GetMapping
  public ResponseEntity<Map<String, ProfileData>> getProfile(
      @PathVariable("username") String username, @AuthenticationPrincipal User user) {
    return profileResponse(username, user);
  }

  @PostMapping(path = "follow")
  public ResponseEntity<Map<String, ProfileData>> follow(
      @PathVariable("username") String username, @AuthenticationPrincipal User user) {
    followService.follow(username, user);
    return profileResponse(username, user);
  }

  @DeleteMapping(path = "follow")
  public ResponseEntity<Map<String, ProfileData>> unfollow(
      @PathVariable("username") String username, @AuthenticationPrincipal User user) {
    followService.unfollow(username, user);
    return profileResponse(username, user);
  }

  private ResponseEntity<Map<String, ProfileData>> profileResponse(String username, User user) {
    ProfileData profile =
        profileQueryService
            .findByUsername(username, user)
            .orElseThrow(ResourceNotFoundException::new);
    return ResponseEntity.ok(Map.of("profile", profile));
  }
}
