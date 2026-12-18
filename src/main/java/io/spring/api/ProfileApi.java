package io.spring.api;

import io.spring.api.exception.ResourceNotFoundException;
import io.spring.api.security.OpenApiConfig;
import io.spring.application.ProfileQueryService;
import io.spring.application.data.ProfileData;
import io.spring.core.user.FollowRelation;
import io.spring.core.user.User;
import io.spring.core.user.UserRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.HashMap;
import java.util.Optional;
import lombok.AllArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "profiles/{username}")
@AllArgsConstructor
@Tag(name = "Profiles", description = "Public user profiles and follow relationships")
public class ProfileApi {
  private static final String PROFILE_RESPONSE_EXAMPLE =
      "{\"profile\":{\"username\":\"jane\",\"bio\":\"Tech writer\","
          + "\"image\":\"https://static.productionready.io/images/smiley-cyrus.jpg\","
          + "\"following\":false}}";

  private static final String FOLLOWING_PROFILE_RESPONSE_EXAMPLE =
      "{\"profile\":{\"username\":\"jane\",\"bio\":\"Tech writer\","
          + "\"image\":\"https://static.productionready.io/images/smiley-cyrus.jpg\","
          + "\"following\":true}}";

  private ProfileQueryService profileQueryService;
  private UserRepository userRepository;

  @Operation(
      summary = "Get user profile",
      description =
          "Returns the public profile of a user by username. Authentication is optional and determines the `following` flag.")
  @SecurityRequirements
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Profile retrieved",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = OpenApiSchemas.ProfileResponse.class),
                examples = @ExampleObject(name = "Profile", value = PROFILE_RESPONSE_EXAMPLE))),
    @ApiResponse(responseCode = "404", description = "User profile not found", content = @Content)
  })
  @GetMapping
  public ResponseEntity getProfile(
      @Parameter(description = "Username of the profile to retrieve", example = "jane")
          @PathVariable("username")
          String username,
      @AuthenticationPrincipal User user) {
    return profileQueryService
        .findByUsername(username, user)
        .map(this::profileResponse)
        .orElseThrow(ResourceNotFoundException::new);
  }

  @Operation(
      summary = "Follow a user",
      description = "Follows the specified user and returns their updated profile.")
  @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "User followed",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = OpenApiSchemas.ProfileResponse.class),
                examples =
                    @ExampleObject(
                        name = "FollowedProfile",
                        value = FOLLOWING_PROFILE_RESPONSE_EXAMPLE))),
    @ApiResponse(
        responseCode = "401",
        description = "Missing or invalid JWT token",
        content = @Content),
    @ApiResponse(responseCode = "404", description = "User not found", content = @Content)
  })
  @PostMapping(path = "follow")
  public ResponseEntity follow(
      @Parameter(description = "Username of the user to follow", example = "jane")
          @PathVariable("username")
          String username,
      @AuthenticationPrincipal User user) {
    return userRepository
        .findByUsername(username)
        .map(
            target -> {
              FollowRelation followRelation = new FollowRelation(user.getId(), target.getId());
              userRepository.saveRelation(followRelation);
              return profileResponse(profileQueryService.findByUsername(username, user).get());
            })
        .orElseThrow(ResourceNotFoundException::new);
  }

  @Operation(
      summary = "Unfollow a user",
      description = "Unfollows the specified user and returns their updated profile.")
  @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "User unfollowed",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = OpenApiSchemas.ProfileResponse.class),
                examples =
                    @ExampleObject(name = "UnfollowedProfile", value = PROFILE_RESPONSE_EXAMPLE))),
    @ApiResponse(
        responseCode = "401",
        description = "Missing or invalid JWT token",
        content = @Content),
    @ApiResponse(
        responseCode = "404",
        description = "User or follow relationship not found",
        content = @Content)
  })
  @DeleteMapping(path = "follow")
  public ResponseEntity unfollow(
      @Parameter(description = "Username of the user to unfollow", example = "jane")
          @PathVariable("username")
          String username,
      @AuthenticationPrincipal User user) {
    Optional<User> userOptional = userRepository.findByUsername(username);
    if (userOptional.isPresent()) {
      User target = userOptional.get();
      return userRepository
          .findRelation(user.getId(), target.getId())
          .map(
              relation -> {
                userRepository.removeRelation(relation);
                return profileResponse(profileQueryService.findByUsername(username, user).get());
              })
          .orElseThrow(ResourceNotFoundException::new);
    } else {
      throw new ResourceNotFoundException();
    }
  }

  private ResponseEntity profileResponse(ProfileData profile) {
    return ResponseEntity.ok(
        new HashMap<String, Object>() {
          {
            put("profile", profile);
          }
        });
  }
}
