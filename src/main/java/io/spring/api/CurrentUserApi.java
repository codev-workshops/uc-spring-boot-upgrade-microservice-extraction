package io.spring.api;

import io.spring.api.exception.ErrorResource;
import io.spring.api.security.OpenApiConfig;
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
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.HashMap;
import java.util.Map;
import javax.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/user")
@AllArgsConstructor
@Tag(name = "Users", description = "User registration, authentication, and current user operations")
public class CurrentUserApi {
  private static final String USER_RESPONSE_EXAMPLE =
      "{\"user\":{\"email\":\"john@example.com\",\"username\":\"john\","
          + "\"bio\":\"Software engineer\",\"image\":\"https://static.productionready.io/images/smiley-cyrus.jpg\","
          + "\"token\":\"eyJhbGciOiJIUzUxMiJ9...\"}}";

  private UserQueryService userQueryService;
  private UserService userService;

  @Operation(
      summary = "Get current user",
      description = "Returns the currently authenticated user's profile and JWT token.")
  @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Current user retrieved",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = OpenApiSchemas.UserResponse.class),
                examples = @ExampleObject(name = "CurrentUser", value = USER_RESPONSE_EXAMPLE))),
    @ApiResponse(
        responseCode = "401",
        description = "Missing or invalid JWT token",
        content = @Content)
  })
  @GetMapping
  public ResponseEntity currentUser(
      @AuthenticationPrincipal User currentUser,
      @Parameter(hidden = true) @RequestHeader(value = "Authorization") String authorization) {
    UserData userData = userQueryService.findById(currentUser.getId()).get();
    return ResponseEntity.ok(
        userResponse(new UserWithToken(userData, authorization.split(" ")[1])));
  }

  @Operation(
      summary = "Update current user",
      description = "Updates one or more fields on the currently authenticated user's profile.")
  @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "User profile updated",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = OpenApiSchemas.UserResponse.class),
                examples = @ExampleObject(name = "UpdatedUser", value = USER_RESPONSE_EXAMPLE))),
    @ApiResponse(
        responseCode = "401",
        description = "Missing or invalid JWT token",
        content = @Content),
    @ApiResponse(
        responseCode = "422",
        description = "Validation error (e.g. invalid email or duplicate username)",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = ErrorResource.class),
                examples =
                    @ExampleObject(
                        name = "ValidationError",
                        value = "{\"errors\":{\"email\":[\"should be an email\"]}}")))
  })
  @PutMapping
  public ResponseEntity updateProfile(
      @AuthenticationPrincipal User currentUser,
      @Parameter(hidden = true) @RequestHeader("Authorization") String token,
      @io.swagger.v3.oas.annotations.parameters.RequestBody(
              description = "Fields to update wrapped in a `user` object",
              required = true,
              content =
                  @Content(
                      mediaType = MediaType.APPLICATION_JSON_VALUE,
                      schema = @Schema(implementation = OpenApiSchemas.UpdateUserRequest.class),
                      examples =
                          @ExampleObject(
                              name = "UpdateUserRequest",
                              value =
                                  "{\"user\":{\"email\":\"john@example.com\","
                                      + "\"username\":\"john\","
                                      + "\"bio\":\"Updated bio\","
                                      + "\"image\":\"https://static.productionready.io/images/smiley-cyrus.jpg\"}}")))
          @Valid
          @RequestBody
          UpdateUserParam updateUserParam) {

    userService.updateUser(new UpdateUserCommand(currentUser, updateUserParam));
    UserData userData = userQueryService.findById(currentUser.getId()).get();
    return ResponseEntity.ok(userResponse(new UserWithToken(userData, token.split(" ")[1])));
  }

  private Map<String, Object> userResponse(UserWithToken userWithToken) {
    return new HashMap<String, Object>() {
      {
        put("user", userWithToken);
      }
    };
  }
}
