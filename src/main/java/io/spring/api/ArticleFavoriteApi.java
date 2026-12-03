package io.spring.api;

import io.spring.api.exception.ResourceNotFoundException;
import io.spring.application.ArticleQueryService;
import io.spring.application.data.ArticleData;
import io.spring.application.favorite.FavoriteService;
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
@RequestMapping(path = "/articles/{slug}/favorite")
@AllArgsConstructor
public class ArticleFavoriteApi {
  private final FavoriteService favoriteService;
  private final ArticleQueryService articleQueryService;

  @PostMapping
  public ResponseEntity<Map<String, ArticleData>> favoriteArticle(
      @PathVariable("slug") String slug, @AuthenticationPrincipal User user) {
    favoriteService.favorite(slug, user);
    return articleResponse(slug, user);
  }

  @DeleteMapping
  public ResponseEntity<Map<String, ArticleData>> unfavoriteArticle(
      @PathVariable("slug") String slug, @AuthenticationPrincipal User user) {
    favoriteService.unfavorite(slug, user);
    return articleResponse(slug, user);
  }

  private ResponseEntity<Map<String, ArticleData>> articleResponse(String slug, User user) {
    ArticleData articleData =
        articleQueryService.findBySlug(slug, user).orElseThrow(ResourceNotFoundException::new);
    return ResponseEntity.ok(Map.of("article", articleData));
  }
}
