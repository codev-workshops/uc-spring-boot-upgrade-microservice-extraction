package io.spring.api;

import io.spring.application.TagsQueryService;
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
public class TagsApi {
  private final TagsQueryService tagsQueryService;

  @GetMapping
  public ResponseEntity<Map<String, List<String>>> getTags() {
    return ResponseEntity.ok(Map.of("tags", tagsQueryService.allTags()));
  }
}
