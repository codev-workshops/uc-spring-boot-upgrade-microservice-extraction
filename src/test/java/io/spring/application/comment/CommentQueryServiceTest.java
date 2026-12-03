package io.spring.application.comment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.spring.application.CommentQueryService;
import io.spring.application.CursorPageParameter;
import io.spring.application.CursorPager;
import io.spring.application.CursorPager.Direction;
import io.spring.application.data.CommentData;
import io.spring.application.data.UserData;
import io.spring.core.user.User;
import io.spring.infrastructure.comments.CommentsServiceClient;
import io.spring.infrastructure.comments.RemoteComment;
import io.spring.infrastructure.mybatis.readservice.UserReadService;
import io.spring.infrastructure.mybatis.readservice.UserRelationshipQueryService;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.joda.time.DateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class CommentQueryServiceTest {
  private CommentsServiceClient client;
  private UserReadService userReadService;
  private UserRelationshipQueryService relationshipQueryService;
  private CommentQueryService commentQueryService;

  private User viewer;
  private UserData author;

  @BeforeEach
  public void setUp() {
    client = mock(CommentsServiceClient.class);
    userReadService = mock(UserReadService.class);
    relationshipQueryService = mock(UserRelationshipQueryService.class);
    commentQueryService =
        new CommentQueryService(client, userReadService, relationshipQueryService);
    viewer = new User("viewer@example.com", "viewer", "123", "", "");
    author = new UserData("author-id", "author@example.com", "author", "bio", "img");
    when(userReadService.findByIds(Collections.singletonList("author-id")))
        .thenReturn(Collections.singletonList(author));
  }

  private RemoteComment remote(String id, DateTime createdAt) {
    return new RemoteComment(id, "body " + id, "article-id", "author-id", createdAt, createdAt);
  }

  @Test
  public void should_find_comment_by_id_with_author_profile() {
    when(client.findById("article-id", "c1")).thenReturn(Optional.of(remote("c1", new DateTime())));
    when(relationshipQueryService.followingAuthors(
            viewer.getId(), Collections.singletonList("author-id")))
        .thenReturn(Collections.singleton("author-id"));

    Optional<CommentData> comment = commentQueryService.findById("article-id", "c1", viewer);

    assertTrue(comment.isPresent());
    assertEquals("body c1", comment.get().getBody());
    assertEquals("author", comment.get().getProfileData().getUsername());
    assertTrue(comment.get().getProfileData().isFollowing());
  }

  @Test
  public void should_return_empty_when_comment_missing() {
    when(client.findById(anyString(), anyString())).thenReturn(Optional.empty());

    assertFalse(commentQueryService.findById("article-id", "missing", viewer).isPresent());
  }

  @Test
  public void should_list_comments_for_anonymous_user() {
    when(client.findByArticleId("article-id"))
        .thenReturn(Arrays.asList(remote("c1", new DateTime()), remote("c2", new DateTime())));

    List<CommentData> comments = commentQueryService.findByArticleId("article-id", null);

    assertEquals(2, comments.size());
    assertFalse(comments.get(0).getProfileData().isFollowing());
    verify(relationshipQueryService, never()).followingAuthors(anyString(), anyList());
  }

  @Test
  public void should_keep_comment_when_author_is_unknown() {
    when(client.findByArticleId("article-id"))
        .thenReturn(
            Collections.singletonList(
                new RemoteComment("c1", "b", "article-id", "ghost", new DateTime(), null)));

    List<CommentData> comments = commentQueryService.findByArticleId("article-id", viewer);

    assertEquals(1, comments.size());
    assertEquals("ghost", comments.get(0).getProfileData().getId());
    assertNull(comments.get(0).getProfileData().getUsername());
  }

  @Test
  public void should_page_comments_with_cursor() {
    DateTime t1 = new DateTime().minusMinutes(2);
    DateTime t2 = new DateTime().minusMinutes(1);
    DateTime t3 = new DateTime();
    when(client.findByArticleIdWithCursor("article-id", null, Direction.NEXT, 3))
        .thenReturn(Arrays.asList(remote("c3", t3), remote("c2", t2), remote("c1", t1)));

    CursorPager<CommentData> page =
        commentQueryService.findByArticleIdWithCursor(
            "article-id", null, new CursorPageParameter<>(null, 2, Direction.NEXT));

    assertEquals(2, page.getData().size());
    assertEquals("c3", page.getData().get(0).getId());
    assertTrue(page.hasNext());
  }

  @Test
  public void should_reverse_previous_page() {
    DateTime t1 = new DateTime().minusMinutes(1);
    DateTime t2 = new DateTime();
    when(client.findByArticleIdWithCursor("article-id", t1, Direction.PREV, 3))
        .thenReturn(Collections.singletonList(remote("c2", t2)));

    CursorPager<CommentData> page =
        commentQueryService.findByArticleIdWithCursor(
            "article-id", viewer, new CursorPageParameter<>(t1, 2, Direction.PREV));

    assertEquals(1, page.getData().size());
    assertFalse(page.hasPrevious());
  }

  @Test
  public void should_return_empty_page() {
    when(client.findByArticleIdWithCursor("article-id", null, Direction.NEXT, 21))
        .thenReturn(Collections.emptyList());

    CursorPager<CommentData> page =
        commentQueryService.findByArticleIdWithCursor(
            "article-id", viewer, new CursorPageParameter<>(null, 20, Direction.NEXT));

    assertTrue(page.getData().isEmpty());
  }
}
