package io.spring.core.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.spring.core.comment.Comment;
import io.spring.core.user.User;
import org.junit.jupiter.api.Test;

class AuthorizationServiceTest {
  private final User articleAuthor = new User("a@test.com", "author", "123", "", "");
  private final User commenter = new User("c@test.com", "commenter", "123", "", "");
  private final User stranger = new User("s@test.com", "stranger", "123", "", "");
  private final Comment comment = new Comment("body", commenter.getId(), "article-id");

  @Test
  void article_author_can_delete_comment() {
    assertTrue(AuthorizationService.canWriteComment(articleAuthor, articleAuthor.getId(), comment));
  }

  @Test
  void comment_author_can_delete_comment() {
    assertTrue(AuthorizationService.canWriteComment(commenter, articleAuthor.getId(), comment));
  }

  @Test
  void others_cannot_delete_comment() {
    assertFalse(AuthorizationService.canWriteComment(stranger, articleAuthor.getId(), comment));
    assertFalse(AuthorizationService.canWriteComment(stranger, null, comment));
  }
}
