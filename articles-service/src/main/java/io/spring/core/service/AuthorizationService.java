package io.spring.core.service;

import io.spring.core.article.Article;
import io.spring.core.user.CurrentUser;

public class AuthorizationService {
  public static boolean canWriteArticle(CurrentUser user, Article article) {
    return user.getId().equals(article.getUserId());
  }
}
