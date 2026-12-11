package io.spring.application.article;

import io.micrometer.core.instrument.MeterRegistry;
import io.spring.api.exception.NoAuthorizationException;
import io.spring.api.exception.ResourceNotFoundException;
import io.spring.core.article.Article;
import io.spring.core.article.ArticleRepository;
import io.spring.core.service.AuthorizationService;
import io.spring.core.user.User;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

@Service
@Validated
@AllArgsConstructor
public class ArticleCommandService {

  private final ArticleRepository articleRepository;
  private final MeterRegistry meterRegistry;

  public Article findBySlug(String slug) {
    return articleRepository.findBySlug(slug).orElseThrow(ResourceNotFoundException::new);
  }

  public Article createArticle(@Valid NewArticleParam newArticleParam, User creator) {
    Article article =
        new Article(
            newArticleParam.getTitle(),
            newArticleParam.getDescription(),
            newArticleParam.getBody(),
            newArticleParam.getTagList(),
            creator.getId());
    articleRepository.save(article);
    meterRegistry.counter("articles.created").increment();
    return article;
  }

  public Article updateArticle(
      String slug, @Valid UpdateArticleParam updateArticleParam, User editor) {
    return updateArticle(findBySlug(slug), updateArticleParam, editor);
  }

  public Article updateArticle(
      Article article, @Valid UpdateArticleParam updateArticleParam, User editor) {
    requireWriteAccess(article, editor);
    article.update(
        updateArticleParam.getTitle(),
        updateArticleParam.getDescription(),
        updateArticleParam.getBody());
    articleRepository.save(article);
    meterRegistry.counter("articles.updated").increment();
    return article;
  }

  public void deleteArticle(String slug, User user) {
    Article article = findBySlug(slug);
    requireWriteAccess(article, user);
    articleRepository.remove(article);
  }

  private static void requireWriteAccess(Article article, User user) {
    if (!AuthorizationService.canWriteArticle(user, article)) {
      throw new NoAuthorizationException();
    }
  }
}
