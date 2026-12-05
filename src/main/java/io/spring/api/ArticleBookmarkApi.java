package io.spring.api;

import io.spring.api.exception.ResourceNotFoundException;
import io.spring.application.ArticleQueryService;
import io.spring.application.data.ArticleData;
import io.spring.core.article.Article;
import io.spring.core.article.ArticleRepository;
import io.spring.core.bookmark.ArticleBookmark;
import io.spring.core.bookmark.ArticleBookmarkRepository;
import io.spring.core.user.User;
import java.util.Map;
import lombok.AllArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/articles/{slug}/bookmark")
@AllArgsConstructor
public class ArticleBookmarkApi {
  private final ArticleBookmarkRepository articleBookmarkRepository;
  private final ArticleRepository articleRepository;
  private final ArticleQueryService articleQueryService;

  @PostMapping
  public ResponseEntity<Map<String, ArticleData>> bookmarkArticle(
      @PathVariable("slug") String slug, @AuthenticationPrincipal User user) {
    Article article = findArticle(slug);
    // The repository ignores bookmarks that already exist.
    articleBookmarkRepository.save(new ArticleBookmark(article.getId(), user.getId()));
    return articleResponse(slug, user);
  }

  @DeleteMapping
  public ResponseEntity<Map<String, ArticleData>> unbookmarkArticle(
      @PathVariable("slug") String slug, @AuthenticationPrincipal User user) {
    Article article = findArticle(slug);
    articleBookmarkRepository
        .find(article.getId(), user.getId())
        .ifPresent(articleBookmarkRepository::remove);
    return articleResponse(slug, user);
  }

  private Article findArticle(String slug) {
    return articleRepository.findBySlug(slug).orElseThrow(ResourceNotFoundException::new);
  }

  private ResponseEntity<Map<String, ArticleData>> articleResponse(String slug, User user) {
    ArticleData articleData =
        articleQueryService.findBySlug(slug, user).orElseThrow(ResourceNotFoundException::new);
    return ResponseEntity.ok(Map.of("article", articleData));
  }
}
