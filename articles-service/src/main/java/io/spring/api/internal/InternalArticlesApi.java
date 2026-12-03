package io.spring.api.internal;

import io.spring.application.article.ArticleLookupService;
import lombok.AllArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Service-to-service API consumed by the monolith; guarded by the internal token filter. */
@RestController
@RequestMapping(path = "/internal/v1/articles")
@AllArgsConstructor
public class InternalArticlesApi {
  private ArticleLookupService articleLookupService;

  @GetMapping("/exists")
  public ArticleExistence exists(@RequestParam("slug") String slug) {
    return articleLookupService
        .findBySlug(slug)
        .map(ArticleExistence::of)
        .orElseGet(ArticleExistence::missing);
  }
}
