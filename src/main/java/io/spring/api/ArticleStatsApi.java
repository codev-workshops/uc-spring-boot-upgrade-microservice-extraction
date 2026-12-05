package io.spring.api;

import io.spring.api.exception.ResourceNotFoundException;
import io.spring.application.ArticleQueryService;
import io.spring.application.data.ArticleStatsData;
import java.util.HashMap;
import java.util.Map;
import lombok.AllArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/articles/{slug}/stats")
@AllArgsConstructor
public class ArticleStatsApi {
  private final ArticleQueryService articleQueryService;

  @GetMapping
  public ResponseEntity<Map<String, Object>> getArticleStats(@PathVariable("slug") String slug) {
    return articleQueryService
        .findStatsBySlug(slug)
        .map(stats -> ResponseEntity.ok(statsResponse(stats)))
        .orElseThrow(ResourceNotFoundException::new);
  }

  private Map<String, Object> statsResponse(ArticleStatsData stats) {
    Map<String, Object> response = new HashMap<>();
    response.put("stats", stats);
    return response;
  }
}
