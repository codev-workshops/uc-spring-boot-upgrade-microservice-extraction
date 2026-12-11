package io.spring.api;

import com.fasterxml.jackson.annotation.JsonRootName;
import io.spring.api.exception.ResourceNotFoundException;
import io.spring.application.UserQueryService;
import io.spring.application.data.UserData;
import io.spring.application.data.UserWithToken;
import io.spring.application.user.AuthService;
import io.spring.application.user.RegisterParam;
import io.spring.application.user.UserService;
import io.spring.core.service.JwtService;
import io.spring.core.user.User;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@AllArgsConstructor
public class UsersApi {
  private final UserQueryService userQueryService;
  private final JwtService jwtService;
  private final UserService userService;
  private final AuthService authService;

  @PostMapping(path = "/users")
  public ResponseEntity<Map<String, UserWithToken>> createUser(
      @Valid @RequestBody RegisterParam registerParam) {
    User user = userService.createUser(registerParam);
    return ResponseEntity.status(201).body(userResponse(user));
  }

  @PostMapping(path = "/users/login")
  public ResponseEntity<Map<String, UserWithToken>> login(
      @Valid @RequestBody LoginParam loginParam) {
    User user = authService.login(loginParam.getEmail(), loginParam.getPassword());
    return ResponseEntity.ok(userResponse(user));
  }

  private Map<String, UserWithToken> userResponse(User user) {
    UserData userData =
        userQueryService.findById(user.getId()).orElseThrow(ResourceNotFoundException::new);
    return Map.of("user", new UserWithToken(userData, jwtService.toToken(user)));
  }
}

@Getter
@JsonRootName("user")
@NoArgsConstructor
class LoginParam {
  @NotBlank(message = "can't be empty")
  @Email(message = "should be an email")
  private String email;

  @NotBlank(message = "can't be empty")
  private String password;
}
