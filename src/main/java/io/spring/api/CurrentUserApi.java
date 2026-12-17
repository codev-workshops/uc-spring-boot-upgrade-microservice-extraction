package io.spring.api;

import io.spring.api.exception.ResourceNotFoundException;
import io.spring.application.UserQueryService;
import io.spring.application.data.UserData;
import io.spring.application.data.UserWithToken;
import io.spring.application.user.UpdateUserCommand;
import io.spring.application.user.UpdateUserParam;
import io.spring.application.user.UserService;
import io.spring.core.user.User;
import jakarta.validation.Valid;
import java.util.Map;
import lombok.AllArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.annotation.CurrentSecurityContext;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/user")
@AllArgsConstructor
public class CurrentUserApi {

  private final UserQueryService userQueryService;
  private final UserService userService;

  @GetMapping
  public ResponseEntity<Map<String, UserWithToken>> currentUser(
      @AuthenticationPrincipal User currentUser,
      @CurrentSecurityContext(expression = "authentication.credentials") String token) {
    return ResponseEntity.ok(userResponse(currentUser, token));
  }

  @PutMapping
  public ResponseEntity<Map<String, UserWithToken>> updateCurrentUser(
      @AuthenticationPrincipal User currentUser,
      @CurrentSecurityContext(expression = "authentication.credentials") String token,
      @Valid @RequestBody UpdateUserParam updateUserParam) {
    userService.updateUser(new UpdateUserCommand(currentUser, updateUserParam));
    return ResponseEntity.ok(userResponse(currentUser, token));
  }

  private Map<String, UserWithToken> userResponse(User currentUser, String token) {
    UserData userData =
        userQueryService.findById(currentUser.getId()).orElseThrow(ResourceNotFoundException::new);
    return Map.of("user", new UserWithToken(userData, token));
  }
}
