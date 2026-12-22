package io.spring.api;

import io.spring.application.TagsQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import lombok.AllArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/tags")
@AllArgsConstructor
@Tag(name = "Tags", description = "List all article tags")
public class TagsApi {
  private final TagsQueryService tagsQueryService;

  @GetMapping
  @Operation(
      summary = "Get all tags",
      description =
          "Returns the list of all tags used across published articles. Publicly accessible.")
  @SecurityRequirements({})
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "List of tags",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = OpenApiSchemas.TagsResponse.class),
                examples =
                    @ExampleObject(
                        value = "{\"tags\": [\"reactjs\", \"angularjs\", \"dragons\"]}")))
  })
  public ResponseEntity<Map<String, List<String>>> getTags() {
    return ResponseEntity.ok(Map.of("tags", tagsQueryService.allTags()));
  }
}
