package io.spring.api;

import io.spring.api.exception.ResourceNotFoundException;
import io.spring.application.ArticleQueryService;
import io.spring.application.article.ArticleCommandService;
import io.spring.application.article.UpdateArticleParam;
import io.spring.application.data.ArticleData;
import io.spring.core.article.Article;
import io.spring.core.user.User;
import jakarta.validation.Valid;
import java.util.Map;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/articles/{slug}")
@AllArgsConstructor
public class ArticleApi {
  private final ArticleQueryService articleQueryService;
  private final ArticleCommandService articleCommandService;

  @GetMapping
  public ResponseEntity<Map<String, ArticleData>> article(
      @PathVariable("slug") String slug, @AuthenticationPrincipal User user, HttpMethod method) {
    ArticleData articleData =
        articleQueryService.findBySlug(slug, user).orElseThrow(ResourceNotFoundException::new);
    if (HttpMethod.GET.equals(method)) {
      articleQueryService.recordView(articleData.getId(), user);
    }
    return ResponseEntity.ok(Map.of("article", articleData));
  }

  @PutMapping
  public ResponseEntity<Map<String, ArticleData>> updateArticle(
      @PathVariable("slug") String slug,
      @AuthenticationPrincipal User user,
      @Valid @RequestBody UpdateArticleParam updateArticleParam) {
    Article updatedArticle = articleCommandService.updateArticle(slug, updateArticleParam, user);
    ArticleData articleData =
        articleQueryService
            .findBySlug(updatedArticle.getSlug(), user)
            .orElseThrow(ResourceNotFoundException::new);
    return ResponseEntity.ok(Map.of("article", articleData));
  }

  @DeleteMapping
  public ResponseEntity<Void> deleteArticle(
      @PathVariable("slug") String slug, @AuthenticationPrincipal User user) {
    articleCommandService.deleteArticle(slug, user);
    return ResponseEntity.noContent().build();
  }
}
