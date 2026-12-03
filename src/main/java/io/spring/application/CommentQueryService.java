package io.spring.application;

import static java.util.stream.Collectors.toList;

import io.spring.application.data.CommentData;
import io.spring.application.readservice.CommentReadService;
import io.spring.application.readservice.UserRelationshipReadService;
import io.spring.core.user.User;
import java.util.List;
import java.util.Optional;
import lombok.AllArgsConstructor;
import org.joda.time.DateTime;
import org.springframework.stereotype.Service;

@Service
@AllArgsConstructor
public class CommentQueryService {
  private final CommentReadService commentReadService;
  private final UserRelationshipReadService userRelationshipReadService;

  public Optional<CommentData> findById(String id, User user) {
    CommentData commentData = commentReadService.findById(id);
    if (commentData != null && user != null) {
      commentData
          .getProfileData()
          .setFollowing(
              userRelationshipReadService.isUserFollowing(
                  user.getId(), commentData.getProfileData().getId()));
    }
    return Optional.ofNullable(commentData);
  }

  public List<CommentData> findByArticleId(String articleId, User user) {
    List<CommentData> comments = commentReadService.findByArticleId(articleId);
    markFollowedAuthors(comments, user);
    return comments;
  }

  public CursorPager<CommentData> findByArticleIdWithCursor(
      String articleId, User user, CursorPageParameter<DateTime> page) {
    CursorPager<CommentData> comments =
        CursorPager.of(commentReadService.findByArticleIdWithCursor(articleId, page), page);
    markFollowedAuthors(comments.getData(), user);
    return comments;
  }

  private void markFollowedAuthors(List<CommentData> comments, User user) {
    FollowedAuthors.mark(
        userRelationshipReadService,
        user,
        comments.stream().map(CommentData::getProfileData).collect(toList()));
  }
}
