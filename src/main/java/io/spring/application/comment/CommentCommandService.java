package io.spring.application.comment;

import io.spring.api.exception.NoAuthorizationException;
import io.spring.api.exception.ResourceNotFoundException;
import io.spring.core.article.Article;
import io.spring.core.article.ArticleRepository;
import io.spring.core.comment.Comment;
import io.spring.core.comment.CommentRepository;
import io.spring.core.service.AuthorizationService;
import io.spring.core.user.User;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@AllArgsConstructor
public class CommentCommandService {
  private final ArticleRepository articleRepository;
  private final CommentRepository commentRepository;

  public Comment createComment(String slug, String body, User author) {
    Article article = findArticle(slug);
    Comment comment = new Comment(body, author.getId(), article.getId());
    commentRepository.save(comment);
    return comment;
  }

  public void deleteComment(String slug, String commentId, User user) {
    Article article = findArticle(slug);
    Comment comment =
        commentRepository
            .findById(article.getId(), commentId)
            .orElseThrow(ResourceNotFoundException::new);
    if (!AuthorizationService.canWriteComment(user, article, comment)) {
      throw new NoAuthorizationException();
    }
    commentRepository.remove(comment);
  }

  private Article findArticle(String slug) {
    return articleRepository.findBySlug(slug).orElseThrow(ResourceNotFoundException::new);
  }
}
