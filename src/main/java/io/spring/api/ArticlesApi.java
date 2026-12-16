package io.spring.api;

import io.spring.application.ArticleQueryService;
import io.spring.application.CursorPageParameter;
import io.spring.application.CursorPager;
import io.spring.application.CursorPager.Direction;
import io.spring.application.DateTimeCursor;
import io.spring.application.Page;
import io.spring.application.article.ArticleCommandService;
import io.spring.application.article.NewArticleParam;
import io.spring.application.data.ArticleData;
import io.spring.core.article.Article;
import io.spring.core.user.User;
import java.util.HashMap;
import java.util.Map;
import javax.validation.Valid;
import lombok.AllArgsConstructor;
import org.joda.time.DateTime;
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
  private ArticleCommandService articleCommandService;
  private ArticleQueryService articleQueryService;

  @PostMapping
  public ResponseEntity createArticle(
      @Valid @RequestBody NewArticleParam newArticleParam, @AuthenticationPrincipal User user) {
    Article article = articleCommandService.createArticle(newArticleParam, user);
    return ResponseEntity.ok(
        new HashMap<String, Object>() {
          {
            put("article", articleQueryService.findById(article.getId(), user).get());
          }
        });
  }

  @GetMapping(path = "feed")
  public ResponseEntity getFeed(
      @RequestParam(value = "offset", required = false) Integer offset,
      @RequestParam(value = "limit", defaultValue = "20") int limit,
      @RequestParam(value = "cursor", required = false) String cursor,
      @RequestParam(value = "direction", defaultValue = "NEXT") Direction direction,
      @AuthenticationPrincipal User user) {
    if (offset != null) {
      return ResponseEntity.ok(articleQueryService.findUserFeed(user, new Page(offset, limit)));
    }
    CursorPageParameter<DateTime> cursorPage =
        new CursorPageParameter<>(DateTimeCursor.parse(cursor), limit, direction);
    return ResponseEntity.ok(
        cursorResponse(articleQueryService.findUserFeedWithCursor(user, cursorPage)));
  }

  @GetMapping
  public ResponseEntity getArticles(
      @RequestParam(value = "offset", required = false) Integer offset,
      @RequestParam(value = "limit", defaultValue = "20") int limit,
      @RequestParam(value = "cursor", required = false) String cursor,
      @RequestParam(value = "direction", defaultValue = "NEXT") Direction direction,
      @RequestParam(value = "tag", required = false) String tag,
      @RequestParam(value = "favorited", required = false) String favoritedBy,
      @RequestParam(value = "author", required = false) String author,
      @AuthenticationPrincipal User user) {
    if (offset != null) {
      return ResponseEntity.ok(
          articleQueryService.findRecentArticles(
              tag, author, favoritedBy, new Page(offset, limit), user));
    }
    CursorPageParameter<DateTime> cursorPage =
        new CursorPageParameter<>(DateTimeCursor.parse(cursor), limit, direction);
    return ResponseEntity.ok(
        cursorResponse(
            articleQueryService.findRecentArticlesWithCursor(
                tag, author, favoritedBy, cursorPage, user)));
  }

  private Map<String, Object> cursorResponse(CursorPager<ArticleData> pager) {
    Map<String, Object> body = new HashMap<>();
    body.put("articles", pager.getData());
    body.put("articlesCount", pager.getData().size());
    body.put("hasNext", pager.hasNext());
    body.put("hasPrevious", pager.hasPrevious());
    body.put(
        "startCursor", pager.getStartCursor() == null ? null : pager.getStartCursor().toString());
    body.put("endCursor", pager.getEndCursor() == null ? null : pager.getEndCursor().toString());
    return body;
  }
}
