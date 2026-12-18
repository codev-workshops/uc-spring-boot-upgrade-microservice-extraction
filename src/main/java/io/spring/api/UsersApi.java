package io.spring.api;

import static org.springframework.web.bind.annotation.RequestMethod.POST;

import com.fasterxml.jackson.annotation.JsonRootName;
import io.spring.api.exception.ErrorResource;
import io.spring.api.exception.InvalidAuthenticationException;
import io.spring.application.UserQueryService;
import io.spring.application.data.UserData;
import io.spring.application.data.UserWithToken;
import io.spring.application.user.RegisterParam;
import io.spring.application.user.UserService;
import io.spring.core.service.JwtService;
import io.spring.core.user.User;
import io.spring.core.user.UserRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import javax.validation.Valid;
import javax.validation.constraints.Email;
import javax.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@AllArgsConstructor
@Tag(name = "Users", description = "User registration, authentication, and current user operations")
public class UsersApi {
  private static final String USER_RESPONSE_EXAMPLE =
      "{\"user\":{\"email\":\"john@example.com\",\"username\":\"john\","
          + "\"bio\":\"Software engineer\",\"image\":\"https://static.productionready.io/images/smiley-cyrus.jpg\","
          + "\"token\":\"eyJhbGciOiJIUzUxMiJ9...\"}}";

  private UserRepository userRepository;
  private UserQueryService userQueryService;
  private PasswordEncoder passwordEncoder;
  private JwtService jwtService;
  private UserService userService;

  @Operation(
      summary = "Register a new user",
      description = "Creates a new user account and returns the user profile with a JWT token.")
  @SecurityRequirements
  @ApiResponses({
    @ApiResponse(
        responseCode = "201",
        description = "User registered successfully",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = OpenApiSchemas.UserResponse.class),
                examples = @ExampleObject(name = "RegisteredUser", value = USER_RESPONSE_EXAMPLE))),
    @ApiResponse(
        responseCode = "422",
        description = "Validation error (e.g. duplicate email/username or invalid input)",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = ErrorResource.class),
                examples =
                    @ExampleObject(
                        name = "ValidationError",
                        value = "{\"errors\":{\"email\":[\"duplicated email\"]}}")))
  })
  @RequestMapping(path = "/users", method = POST)
  public ResponseEntity createUser(
      @io.swagger.v3.oas.annotations.parameters.RequestBody(
              description = "Registration details wrapped in a `user` object",
              required = true,
              content =
                  @Content(
                      mediaType = MediaType.APPLICATION_JSON_VALUE,
                      schema = @Schema(implementation = OpenApiSchemas.RegisterUserRequest.class),
                      examples =
                          @ExampleObject(
                              name = "RegisterRequest",
                              value =
                                  "{\"user\":{\"username\":\"johndoe\","
                                      + "\"email\":\"johndoe@example.com\","
                                      + "\"password\":\"password123\"}}")))
          @Valid
          @RequestBody
          RegisterParam registerParam) {
    User user = userService.createUser(registerParam);
    UserData userData = userQueryService.findById(user.getId()).get();
    return ResponseEntity.status(201)
        .body(userResponse(new UserWithToken(userData, jwtService.toToken(user))));
  }

  @Operation(
      summary = "Login an existing user",
      description =
          "Authenticates a user by email and password and returns the user profile with a JWT token.")
  @SecurityRequirements
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Authentication succeeded",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = OpenApiSchemas.UserResponse.class),
                examples =
                    @ExampleObject(name = "AuthenticatedUser", value = USER_RESPONSE_EXAMPLE))),
    @ApiResponse(
        responseCode = "422",
        description = "Invalid email/password or validation error",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                examples =
                    @ExampleObject(
                        name = "InvalidCredentials",
                        value = "{\"message\":\"invalid email or password\"}")))
  })
  @RequestMapping(path = "/users/login", method = POST)
  public ResponseEntity userLogin(
      @io.swagger.v3.oas.annotations.parameters.RequestBody(
              description = "Login credentials wrapped in a `user` object",
              required = true,
              content =
                  @Content(
                      mediaType = MediaType.APPLICATION_JSON_VALUE,
                      schema = @Schema(implementation = OpenApiSchemas.LoginUserRequest.class),
                      examples =
                          @ExampleObject(
                              name = "LoginRequest",
                              value =
                                  "{\"user\":{\"email\":\"user@example.com\","
                                      + "\"password\":\"your-password\"}}")))
          @Valid
          @RequestBody
          LoginParam loginParam) {
    Optional<User> optional = userRepository.findByEmail(loginParam.getEmail());
    if (optional.isPresent()
        && passwordEncoder.matches(loginParam.getPassword(), optional.get().getPassword())) {
      UserData userData = userQueryService.findById(optional.get().getId()).get();
      return ResponseEntity.ok(
          userResponse(new UserWithToken(userData, jwtService.toToken(optional.get()))));
    } else {
      throw new InvalidAuthenticationException();
    }
  }

  private Map<String, Object> userResponse(UserWithToken userWithToken) {
    return new HashMap<String, Object>() {
      {
        put("user", userWithToken);
      }
    };
  }
}

@Getter
@JsonRootName("user")
@NoArgsConstructor
@Schema(name = "LoginParam", description = "Payload for authenticating a user")
class LoginParam {
  @NotBlank(message = "can't be empty")
  @Email(message = "should be an email")
  private String email;

  @NotBlank(message = "can't be empty")
  private String password;
}
