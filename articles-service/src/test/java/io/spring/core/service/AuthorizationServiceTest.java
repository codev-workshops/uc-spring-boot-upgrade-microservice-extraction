package io.spring.core.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.spring.core.article.Article;
import io.spring.core.user.CurrentUser;
import java.util.Collections;
import org.junit.jupiter.api.Test;

public class AuthorizationServiceTest {
  private final Article article =
      new Article("title", "desc", "body", Collections.emptyList(), "author-id");

  @Test
  public void author_can_write_article() {
    assertTrue(
        AuthorizationService.canWriteArticle(new CurrentUser("author-id", "author"), article));
  }

  @Test
  public void other_user_cannot_write_article() {
    assertFalse(AuthorizationService.canWriteArticle(new CurrentUser("other", "author"), article));
  }
}
