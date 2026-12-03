package io.spring.core.service;

import io.spring.core.comment.Comment;
import io.spring.core.user.User;

public class AuthorizationService {
  /** Comment authors and the author of the (remote) article may delete a comment. */
  public static boolean canWriteComment(User user, String articleAuthorId, Comment comment) {
    return user.getId().equals(articleAuthorId) || user.getId().equals(comment.getUserId());
  }
}
