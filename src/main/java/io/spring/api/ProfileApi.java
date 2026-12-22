package io.spring.api;

import io.spring.api.exception.ResourceNotFoundException;
import io.spring.application.ProfileQueryService;
import io.spring.application.data.ProfileData;
import io.spring.application.user.FollowService;
import io.spring.core.user.User;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "Profiles", description = "View user profiles and follow or unfollow authors")
public class ProfileApi {
  private static final String PROFILE_NOT_FOLLOWING_EXAMPLE =
      """
      {
        "profile": {
          "username": "jake",
          "bio": "I work at statefarm",
          "image": "https://static.productionready.io/images/smiley-cyrus.jpg",
          "following": false
        }
      }
      """;

  private static final String PROFILE_FOLLOWING_EXAMPLE =
      """
      {
        "profile": {
          "username": "jake",
          "bio": "I work at statefarm",
          "image": "https://static.productionready.io/images/smiley-cyrus.jpg",
          "following": true
        }
      }
      """;

  private final ProfileQueryService profileQueryService;
  private final FollowService followService;

  @GetMapping
  @Operation(
      summary = "Get a user profile",
      description =
          "Returns a user's public profile. Publicly accessible; when authenticated, `following` "
              + "indicates whether the current user follows this profile.")
  @SecurityRequirements({})
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Profile found",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = OpenApiSchemas.ProfileResponse.class),
                examples = @ExampleObject(value = PROFILE_NOT_FOLLOWING_EXAMPLE))),
    @ApiResponse(responseCode = "404", description = "Profile not found", content = @Content)
  })
  public ResponseEntity<Map<String, ProfileData>> getProfile(
      @Parameter(description = "Target user's username", example = "jake") @PathVariable("username")
          String username,
      @Parameter(hidden = true) @AuthenticationPrincipal User user) {
    return profileResponse(username, user);
  }

  @PostMapping(path = "follow")
  @Operation(
      summary = "Follow a user",
      description = "Follows the specified user on behalf of the authenticated user.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "User followed",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = OpenApiSchemas.ProfileResponse.class),
                examples = @ExampleObject(value = PROFILE_FOLLOWING_EXAMPLE))),
    @ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content),
    @ApiResponse(responseCode = "404", description = "Profile not found", content = @Content)
  })
  public ResponseEntity<Map<String, ProfileData>> follow(
      @Parameter(description = "Username to follow", example = "jake") @PathVariable("username")
          String username,
      @Parameter(hidden = true) @AuthenticationPrincipal User user) {
    followService.follow(username, user);
    return profileResponse(username, user);
  }

  @DeleteMapping(path = "follow")
  @Operation(
      summary = "Unfollow a user",
      description = "Unfollows the specified user on behalf of the authenticated user.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "User unfollowed",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = OpenApiSchemas.ProfileResponse.class),
                examples = @ExampleObject(value = PROFILE_NOT_FOLLOWING_EXAMPLE))),
    @ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content),
    @ApiResponse(responseCode = "404", description = "Profile not found", content = @Content)
  })
  public ResponseEntity<Map<String, ProfileData>> unfollow(
      @Parameter(description = "Username to unfollow", example = "jake") @PathVariable("username")
          String username,
      @Parameter(hidden = true) @AuthenticationPrincipal User user) {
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
