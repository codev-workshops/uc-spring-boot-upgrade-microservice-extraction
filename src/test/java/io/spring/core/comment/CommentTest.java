package io.spring.core.comment;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

public class CommentTest {

  @Test
  public void should_create_comment_with_new_id_and_creation_time() {
    Comment comment = new Comment("body", "user", "article");

    Assertions.assertNotNull(comment.getId());
    Assertions.assertEquals("body", comment.getBody());
    Assertions.assertEquals("user", comment.getUserId());
    Assertions.assertEquals("article", comment.getArticleId());
    Assertions.assertNotNull(comment.getCreatedAt());
    Assertions.assertNotEquals(comment.getId(), new Comment("body", "user", "article").getId());
  }

  @Test
  public void should_compare_comments_by_id_only() {
    Comment comment = new Comment("body", "user", "article");

    Assertions.assertEquals(comment, comment);
    Assertions.assertNotEquals(comment, new Comment("body", "user", "article"));
    Assertions.assertNotEquals(comment, null);
    Assertions.assertNotEquals(comment, "body");
    Assertions.assertNotEquals(comment, new Comment());
    Assertions.assertNotEquals(new Comment(), comment);
    Assertions.assertEquals(new Comment(), new Comment());
    Assertions.assertEquals(new Comment().hashCode(), new Comment().hashCode());

    Comment sameId = new Comment("other", "other-user", "other-article");
    ReflectionTestUtils.setField(sameId, "id", comment.getId());
    Assertions.assertEquals(comment, sameId);
    Assertions.assertEquals(comment.hashCode(), sameId.hashCode());
  }
}
