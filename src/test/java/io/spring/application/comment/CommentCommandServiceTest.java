package io.spring.application.comment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.spring.application.CommentQueryService;
import io.spring.application.comment.CommentCommandService.DeleteResult;
import io.spring.application.data.CommentData;
import io.spring.application.data.ProfileData;
import io.spring.core.article.Article;
import io.spring.core.user.User;
import io.spring.infrastructure.comments.CommentsServiceClient;
import io.spring.infrastructure.comments.RemoteComment;
import java.util.Arrays;
import java.util.Optional;
import org.joda.time.DateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class CommentCommandServiceTest {
  private CommentsServiceClient client;
  private CommentQueryService commentQueryService;
  private CommentCommandService commentCommandService;

  private User articleAuthor;
  private User commentAuthor;
  private User stranger;
  private Article article;
  private RemoteComment remoteComment;

  @BeforeEach
  public void setUp() {
    client = mock(CommentsServiceClient.class);
    commentQueryService = mock(CommentQueryService.class);
    commentCommandService = new CommentCommandService(client, commentQueryService);
    articleAuthor = new User("a@example.com", "a", "123", "", "");
    commentAuthor = new User("c@example.com", "c", "123", "", "");
    stranger = new User("s@example.com", "s", "123", "", "");
    article = new Article("title", "desc", "body", Arrays.asList("java"), articleAuthor.getId());
    remoteComment =
        new RemoteComment(
            "c1", "hi", article.getId(), commentAuthor.getId(), new DateTime(), new DateTime());
  }

  @Test
  public void should_create_comment_via_service_and_return_enriched_data() {
    CommentData data =
        new CommentData(
            "c1",
            "hi",
            article.getId(),
            new DateTime(),
            new DateTime(),
            new ProfileData(commentAuthor.getId(), "c", "", "", false));
    when(client.createComment(article.getId(), commentAuthor.getId(), "hi"))
        .thenReturn(remoteComment);
    when(commentQueryService.findById(article.getId(), "c1", commentAuthor))
        .thenReturn(Optional.of(data));

    assertEquals(data, commentCommandService.createComment(article, commentAuthor, "hi"));
  }

  @Test
  public void should_fail_when_created_comment_cannot_be_read_back() {
    when(client.createComment(article.getId(), commentAuthor.getId(), "hi"))
        .thenReturn(remoteComment);
    when(commentQueryService.findById(article.getId(), "c1", commentAuthor))
        .thenReturn(Optional.empty());

    assertThrows(
        IllegalStateException.class,
        () -> commentCommandService.createComment(article, commentAuthor, "hi"));
  }

  @Test
  public void should_let_comment_author_and_article_author_delete() {
    when(client.findById(article.getId(), "c1")).thenReturn(Optional.of(remoteComment));
    when(client.deleteComment(article.getId(), "c1")).thenReturn(true);

    assertEquals(
        DeleteResult.DELETED, commentCommandService.deleteComment(article, "c1", commentAuthor));
    assertEquals(
        DeleteResult.DELETED, commentCommandService.deleteComment(article, "c1", articleAuthor));
  }

  @Test
  public void should_forbid_other_users_to_delete() {
    when(client.findById(article.getId(), "c1")).thenReturn(Optional.of(remoteComment));

    assertEquals(
        DeleteResult.FORBIDDEN, commentCommandService.deleteComment(article, "c1", stranger));
    verify(client, never()).deleteComment(anyString(), anyString());
  }

  @Test
  public void should_report_missing_comment() {
    when(client.findById(article.getId(), "missing")).thenReturn(Optional.empty());

    assertEquals(
        DeleteResult.NOT_FOUND,
        commentCommandService.deleteComment(article, "missing", commentAuthor));
  }

  @Test
  public void should_report_comment_deleted_concurrently() {
    when(client.findById(article.getId(), "c1")).thenReturn(Optional.of(remoteComment));
    when(client.deleteComment(article.getId(), "c1")).thenReturn(false);

    assertEquals(
        DeleteResult.NOT_FOUND, commentCommandService.deleteComment(article, "c1", commentAuthor));
  }
}
