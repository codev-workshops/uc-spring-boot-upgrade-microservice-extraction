package io.spring.api;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "articles/{slug}/bookmark")
public class ArticleBookmarkApi {
  // Bookmark endpoints are intentionally unimplemented; ArticleBookmarkApiTest defines the
  // contract for POST/DELETE /articles/{slug}/bookmark.
}
