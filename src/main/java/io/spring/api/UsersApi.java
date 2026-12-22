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
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "Users & Authentication", description = "User registration and login")
public class UsersApi {
  private static final String USER_RESPONSE_EXAMPLE =
      """
      {
        "user": {
          "email": "jake@jake.jake",
          "username": "jake",
          "bio": "",
          "image": "https://static.productionready.io/images/smiley-cyrus.jpg",
          "token": "eyJhbGciOiJIUzUxMiJ9.example.signature"
        }
      }
      """;

  private final UserQueryService userQueryService;
  private final JwtService jwtService;
  private final UserService userService;
  private final AuthService authService;

  @PostMapping(path = "/users")
  @Operation(
      summary = "Register a new user",
      description = "Creates a new user account and returns the user with a signed JWT token.")
  @SecurityRequirements({})
  @ApiResponses({
    @ApiResponse(
        responseCode = "201",
        description = "User registered",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = OpenApiSchemas.UserResponse.class),
                examples = @ExampleObject(value = USER_RESPONSE_EXAMPLE))),
    @ApiResponse(
        responseCode = "422",
        description = "Validation error (e.g. duplicate email or username)",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = OpenApiSchemas.ValidationErrorResponse.class),
                examples =
                    @ExampleObject(value = "{\"errors\": {\"email\": [\"duplicated email\"]}}")))
  })
  public ResponseEntity<Map<String, UserWithToken>> createUser(
      @io.swagger.v3.oas.annotations.parameters.RequestBody(
              description = "Registration payload wrapped in a `user` root object",
              required = true,
              content =
                  @Content(
                      mediaType = "application/json",
                      schema = @Schema(implementation = OpenApiSchemas.RegisterUserRequest.class),
                      examples =
                          @ExampleObject(
                              value =
                                  """
                                  {
                                    "user": {
                                      "username": "jake",
                                      "email": "jake@jake.jake",
                                      "password": "jakejake"
                                    }
                                  }
                                  """)))
          @Valid
          @RequestBody
          RegisterParam registerParam) {
    User user = userService.createUser(registerParam);
    return ResponseEntity.status(201).body(userResponse(user));
  }

  @PostMapping(path = "/users/login")
  @Operation(
      summary = "Authenticate an existing user",
      description = "Validates email and password and returns the user with a signed JWT token.")
  @SecurityRequirements({})
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Authentication succeeded",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = OpenApiSchemas.UserResponse.class),
                examples = @ExampleObject(value = USER_RESPONSE_EXAMPLE))),
    @ApiResponse(
        responseCode = "422",
        description = "Validation error or invalid email/password",
        content =
            @Content(
                mediaType = "application/json",
                schema =
                    @Schema(
                        oneOf = {
                          OpenApiSchemas.ValidationErrorResponse.class,
                          OpenApiSchemas.AuthErrorResponse.class
                        }),
                examples = {
                  @ExampleObject(
                      name = "invalidCredentials",
                      summary = "Invalid email or password",
                      value = "{\"message\": \"invalid email or password\"}"),
                  @ExampleObject(
                      name = "validationError",
                      summary = "Missing or malformed login field",
                      value = "{\"errors\": {\"password\": [\"can't be empty\"]}}")
                }))
  })
  public ResponseEntity<Map<String, UserWithToken>> login(
      @io.swagger.v3.oas.annotations.parameters.RequestBody(
              description = "Login credentials wrapped in a `user` root object",
              required = true,
              content =
                  @Content(
                      mediaType = "application/json",
                      schema = @Schema(implementation = OpenApiSchemas.LoginUserRequest.class),
                      examples =
                          @ExampleObject(
                              value =
                                  """
                                  {
                                    "user": {
                                      "email": "jake@jake.jake",
                                      "password": "jakejake"
                                    }
                                  }
                                  """)))
          @Valid
          @RequestBody
          LoginParam loginParam) {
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
