package io.spring.api;

import io.spring.api.exception.ResourceNotFoundException;
import io.spring.application.UserQueryService;
import io.spring.application.data.UserData;
import io.spring.application.data.UserWithToken;
import io.spring.application.user.UpdateUserCommand;
import io.spring.application.user.UpdateUserParam;
import io.spring.application.user.UserService;
import io.spring.core.user.User;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "User", description = "Retrieve and update the authenticated user")
public class CurrentUserApi {
  private static final String USER_RESPONSE_EXAMPLE =
      """
      {
        "user": {
          "email": "jake@jake.jake",
          "username": "jake",
          "bio": "I work at statefarm",
          "image": "https://static.productionready.io/images/smiley-cyrus.jpg",
          "token": "eyJhbGciOiJIUzUxMiJ9.example.signature"
        }
      }
      """;

  private final UserQueryService userQueryService;
  private final UserService userService;

  @GetMapping
  @Operation(
      summary = "Get current user",
      description = "Returns the currently authenticated user along with their active JWT token.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Authenticated user",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = OpenApiSchemas.UserResponse.class),
                examples = @ExampleObject(value = USER_RESPONSE_EXAMPLE))),
    @ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content)
  })
  public ResponseEntity<Map<String, UserWithToken>> currentUser(
      @Parameter(hidden = true) @AuthenticationPrincipal User currentUser,
      @Parameter(hidden = true) @CurrentSecurityContext(expression = "authentication.credentials")
          String token) {
    return ResponseEntity.ok(userResponse(currentUser, token));
  }

  @PutMapping
  @Operation(
      summary = "Update current user",
      description = "Updates profile fields or credentials of the currently authenticated user.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "User updated",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = OpenApiSchemas.UserResponse.class),
                examples = @ExampleObject(value = USER_RESPONSE_EXAMPLE))),
    @ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content),
    @ApiResponse(
        responseCode = "422",
        description = "Validation error",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = OpenApiSchemas.ValidationErrorResponse.class),
                examples =
                    @ExampleObject(value = "{\"errors\": {\"email\": [\"should be an email\"]}}")))
  })
  public ResponseEntity<Map<String, UserWithToken>> updateCurrentUser(
      @Parameter(hidden = true) @AuthenticationPrincipal User currentUser,
      @Parameter(hidden = true) @CurrentSecurityContext(expression = "authentication.credentials")
          String token,
      @io.swagger.v3.oas.annotations.parameters.RequestBody(
              description = "User fields to update wrapped in a `user` root object",
              required = true,
              content =
                  @Content(
                      mediaType = "application/json",
                      schema = @Schema(implementation = OpenApiSchemas.UpdateUserRequest.class),
                      examples =
                          @ExampleObject(
                              value =
                                  """
                                  {
                                    "user": {
                                      "email": "jake@jake.jake",
                                      "username": "jake",
                                      "bio": "I like to skateboard",
                                      "image": "https://i.stack.imgur.com/xHWG8.jpg"
                                    }
                                  }
                                  """)))
          @Valid
          @RequestBody
          UpdateUserParam updateUserParam) {
    userService.updateUser(new UpdateUserCommand(currentUser, updateUserParam));
    return ResponseEntity.ok(userResponse(currentUser, token));
  }

  private Map<String, UserWithToken> userResponse(User currentUser, String token) {
    UserData userData =
        userQueryService.findById(currentUser.getId()).orElseThrow(ResourceNotFoundException::new);
    return Map.of("user", new UserWithToken(userData, token));
  }
}
