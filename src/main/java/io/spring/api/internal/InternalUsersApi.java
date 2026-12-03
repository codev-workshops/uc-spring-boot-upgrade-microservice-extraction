package io.spring.api.internal;

import io.spring.api.exception.ResourceNotFoundException;
import io.spring.application.InternalUserQueryService;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.AllArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Service-to-service user API consumed by articles-service; guarded by the internal token. */
@RestController
@RequestMapping(path = "/internal/v1/users")
@AllArgsConstructor
public class InternalUsersApi {
  private InternalUserQueryService internalUserQueryService;

  @GetMapping
  public Map<String, List<UserProfileResource>> findProfiles(
      @RequestParam(value = "ids", defaultValue = "") String ids,
      @RequestParam(value = "viewerId", required = false) String viewerId) {
    List<String> idList =
        Arrays.stream(ids.split(","))
            .map(String::trim)
            .filter(id -> !id.isEmpty())
            .distinct()
            .collect(Collectors.toList());
    return Collections.singletonMap(
        "users", internalUserQueryService.findProfiles(idList, viewerId));
  }

  @GetMapping("/{id}/followed-users")
  public Map<String, List<String>> followedUsers(@PathVariable("id") String id) {
    return Collections.singletonMap("userIds", internalUserQueryService.findFollowedUserIds(id));
  }

  @GetMapping("/by-username/{username}")
  public Map<String, UserProfileResource> findByUsername(
      @PathVariable("username") String username,
      @RequestParam(value = "viewerId", required = false) String viewerId) {
    return Collections.singletonMap(
        "user",
        internalUserQueryService
            .findByUsername(username, viewerId)
            .orElseThrow(ResourceNotFoundException::new));
  }
}
