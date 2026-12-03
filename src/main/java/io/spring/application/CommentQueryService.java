package io.spring.application;

import io.spring.application.data.CommentData;
import io.spring.application.data.ProfileData;
import io.spring.application.data.UserData;
import io.spring.core.user.User;
import io.spring.infrastructure.comments.CommentsServiceClient;
import io.spring.infrastructure.comments.RemoteComment;
import io.spring.infrastructure.mybatis.readservice.UserReadService;
import io.spring.infrastructure.mybatis.readservice.UserRelationshipQueryService;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.joda.time.DateTime;
import org.springframework.stereotype.Service;

/** Reads comments from comments-service and enriches them with author profiles owned here. */
@Service
public class CommentQueryService {
  private final CommentsServiceClient commentsServiceClient;
  private final UserReadService userReadService;
  private final UserRelationshipQueryService userRelationshipQueryService;

  public CommentQueryService(
      CommentsServiceClient commentsServiceClient,
      UserReadService userReadService,
      UserRelationshipQueryService userRelationshipQueryService) {
    this.commentsServiceClient = commentsServiceClient;
    this.userReadService = userReadService;
    this.userRelationshipQueryService = userRelationshipQueryService;
  }

  public Optional<CommentData> findById(String articleId, String id, User user) {
    return commentsServiceClient
        .findById(articleId, id)
        .map(comment -> toCommentData(Collections.singletonList(comment), user).get(0));
  }

  public List<CommentData> findByArticleId(String articleId, User user) {
    return toCommentData(commentsServiceClient.findByArticleId(articleId), user);
  }

  public CursorPager<CommentData> findByArticleIdWithCursor(
      String articleId, User user, CursorPageParameter<DateTime> page) {
    List<RemoteComment> remoteComments =
        commentsServiceClient.findByArticleIdWithCursor(
            articleId, page.getCursor(), page.getDirection(), page.getQueryLimit());
    if (remoteComments.isEmpty()) {
      return new CursorPager<>(new ArrayList<>(), page.getDirection(), false);
    }
    List<CommentData> comments = toCommentData(remoteComments, user);
    boolean hasExtra = comments.size() > page.getLimit();
    if (hasExtra) {
      comments.remove(page.getLimit());
    }
    if (!page.isNext()) {
      Collections.reverse(comments);
    }
    return new CursorPager<>(comments, page.getDirection(), hasExtra);
  }

  private List<CommentData> toCommentData(List<RemoteComment> remoteComments, User user) {
    if (remoteComments.isEmpty()) {
      return new ArrayList<>();
    }
    List<String> authorIds =
        remoteComments.stream()
            .map(RemoteComment::getAuthorId)
            .distinct()
            .collect(Collectors.toList());
    Map<String, UserData> authors =
        userReadService.findByIds(authorIds).stream()
            .collect(Collectors.toMap(UserData::getId, Function.identity()));
    Set<String> followingAuthors =
        user == null
            ? Collections.emptySet()
            : userRelationshipQueryService.followingAuthors(user.getId(), authorIds);
    return remoteComments.stream()
        .map(
            comment ->
                new CommentData(
                    comment.getId(),
                    comment.getBody(),
                    comment.getArticleId(),
                    comment.getCreatedAt(),
                    comment.getUpdatedAt(),
                    toProfile(
                        comment.getAuthorId(),
                        authors.get(comment.getAuthorId()),
                        followingAuthors.contains(comment.getAuthorId()))))
        .collect(Collectors.toCollection(ArrayList::new));
  }

  private static ProfileData toProfile(String authorId, UserData author, boolean following) {
    if (author == null) {
      return new ProfileData(authorId, null, null, null, following);
    }
    return new ProfileData(
        author.getId(), author.getUsername(), author.getBio(), author.getImage(), following);
  }
}
