package io.spring.api;

import io.spring.application.ArticleQueryService;
import io.spring.application.data.ArticleDataList;
import io.spring.core.user.User;
import lombok.AllArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/stats")
@AllArgsConstructor
public class StatsApi {
  private final ArticleQueryService articleQueryService;

  @GetMapping(path = "/trending")
  public ResponseEntity<ArticleDataList> getTrendingArticles(@AuthenticationPrincipal User user) {
    return ResponseEntity.ok(articleQueryService.findTrendingArticles(user));
  }
}
