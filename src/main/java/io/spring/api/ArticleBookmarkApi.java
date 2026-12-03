package io.spring.api;

import io.spring.api.exception.InvalidRequestException;
import io.spring.api.exception.ResourceNotFoundException;
import io.spring.application.ArticleQueryService;
import io.spring.application.data.ArticleData;
import io.spring.application.data.ArticleDataList;
import io.spring.core.article.Article;
import io.spring.core.article.ArticleRepository;
import io.spring.core.bookmark.ArticleBookmark;
import io.spring.core.bookmark.ArticleBookmarkRepository;
import io.spring.core.user.User;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.AllArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.FieldError;
import org.springframework.validation.MapBindingResult;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "articles")
@AllArgsConstructor
public class ArticleBookmarkApi {
  private ArticleBookmarkRepository articleBookmarkRepository;
  private ArticleRepository articleRepository;
  private ArticleQueryService articleQueryService;

  @PostMapping(path = "{slug}/bookmark")
  public ResponseEntity bookmarkArticle(
      @PathVariable("slug") String slug, @AuthenticationPrincipal User user) {
    Article article =
        articleRepository.findBySlug(slug).orElseThrow(ResourceNotFoundException::new);
    if (articleBookmarkRepository.find(article.getId(), user.getId()).isPresent()) {
      MapBindingResult errors = new MapBindingResult(new HashMap<>(), "bookmark");
      errors.addError(new FieldError("bookmark", "article", "already bookmarked"));
      throw new InvalidRequestException(errors);
    }
    articleBookmarkRepository.save(new ArticleBookmark(article.getId(), user.getId()));
    return responseArticleData(articleQueryService.findBySlug(slug, user).get());
  }

  @DeleteMapping(path = "{slug}/bookmark")
  public ResponseEntity unbookmarkArticle(
      @PathVariable("slug") String slug, @AuthenticationPrincipal User user) {
    Article article =
        articleRepository.findBySlug(slug).orElseThrow(ResourceNotFoundException::new);
    articleBookmarkRepository
        .find(article.getId(), user.getId())
        .ifPresent(articleBookmarkRepository::remove);
    return responseArticleData(articleQueryService.findBySlug(slug, user).get());
  }

  @GetMapping(path = "bookmarked")
  public ResponseEntity getBookmarkedArticles(
      @RequestParam(value = "offset", defaultValue = "0") int offset,
      @RequestParam(value = "limit", defaultValue = "20") int limit,
      @AuthenticationPrincipal User user) {
    List<String> articleIds = articleBookmarkRepository.findArticleIdsByUserId(user.getId());
    List<ArticleData> articles =
        articleIds.stream()
            .skip(Math.max(offset, 0))
            .limit(Math.max(limit, 0))
            .map(id -> articleQueryService.findById(id, user))
            .flatMap(Optional::stream)
            .collect(Collectors.toList());
    return ResponseEntity.ok(new ArticleDataList(articles, articleIds.size()));
  }

  private ResponseEntity<HashMap<String, Object>> responseArticleData(
      final ArticleData articleData) {
    return ResponseEntity.ok(
        new HashMap<String, Object>() {
          {
            put("article", articleData);
          }
        });
  }
}
