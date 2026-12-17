package io.spring.api;

import io.spring.api.exception.ResourceNotFoundException;
import io.spring.application.ArticleQueryService;
import io.spring.application.Page;
import io.spring.application.article.ArticleCommandService;
import io.spring.application.article.NewArticleParam;
import io.spring.application.data.ArticleData;
import io.spring.application.data.ArticleDataList;
import io.spring.core.article.Article;
import io.spring.core.user.User;
import io.spring.infrastructure.AppProperties;
import jakarta.validation.Valid;
import java.util.Map;
import lombok.AllArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/articles")
@AllArgsConstructor
public class ArticlesApi {
  private final ArticleCommandService articleCommandService;
  private final ArticleQueryService articleQueryService;
  private final AppProperties appProperties;

  @PostMapping
  public ResponseEntity<Map<String, ArticleData>> createArticle(
      @Valid @RequestBody NewArticleParam newArticleParam, @AuthenticationPrincipal User user) {
    Article article = articleCommandService.createArticle(newArticleParam, user);
    ArticleData articleData =
        articleQueryService
            .findById(article.getId(), user)
            .orElseThrow(ResourceNotFoundException::new);
    return ResponseEntity.ok(Map.of("article", articleData));
  }

  @GetMapping(path = "feed")
  public ResponseEntity<ArticleDataList> getFeed(
      @RequestParam(value = "offset", defaultValue = "0") int offset,
      @RequestParam(value = "limit", required = false) Integer limit,
      @AuthenticationPrincipal User user) {
    return ResponseEntity.ok(articleQueryService.findUserFeed(user, newPage(offset, limit)));
  }

  @GetMapping(path = "bookmarked")
  public ResponseEntity<ArticleDataList> getBookmarkedArticles(
      @RequestParam(value = "offset", defaultValue = "0") int offset,
      @RequestParam(value = "limit", required = false) Integer limit,
      @AuthenticationPrincipal User user) {
    return ResponseEntity.ok(
        articleQueryService.findBookmarkedArticles(user, newPage(offset, limit)));
  }

  @GetMapping
  public ResponseEntity<ArticleDataList> getArticles(
      @RequestParam(value = "offset", defaultValue = "0") int offset,
      @RequestParam(value = "limit", required = false) Integer limit,
      @RequestParam(value = "tag", required = false) String tag,
      @RequestParam(value = "favorited", required = false) String favoritedBy,
      @RequestParam(value = "author", required = false) String author,
      @AuthenticationPrincipal User user) {
    return ResponseEntity.ok(
        articleQueryService.findRecentArticles(
            tag, author, favoritedBy, newPage(offset, limit), user));
  }

  private Page newPage(int offset, Integer limit) {
    AppProperties.Pagination pagination = appProperties.getPagination();
    int requestedLimit = limit == null ? pagination.getDefaultLimit() : limit;
    return new Page(offset, requestedLimit, pagination.getDefaultLimit(), pagination.getMaxLimit());
  }
}
