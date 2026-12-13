package io.spring.application.article;

import io.spring.core.article.Article;
import io.spring.core.article.ArticleRepository;
import io.spring.core.user.User;
import io.spring.infrastructure.observability.ArticleMetrics;
import javax.validation.Valid;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

@Service
@Validated
@AllArgsConstructor
@Slf4j
public class ArticleCommandService {

  private ArticleRepository articleRepository;
  private ArticleMetrics articleMetrics;

  public Article createArticle(@Valid NewArticleParam newArticleParam, User creator) {
    long startTime = System.nanoTime();
    Article article =
        new Article(
            newArticleParam.getTitle(),
            newArticleParam.getDescription(),
            newArticleParam.getBody(),
            newArticleParam.getTagList(),
            creator.getId());
    articleRepository.save(article);
    articleMetrics.recordArticleCreated(System.nanoTime() - startTime);
    log.info("Article created: slug={}, authorId={}", article.getSlug(), creator.getId());
    return article;
  }

  public Article updateArticle(Article article, @Valid UpdateArticleParam updateArticleParam) {
    long startTime = System.nanoTime();
    article.update(
        updateArticleParam.getTitle(),
        updateArticleParam.getDescription(),
        updateArticleParam.getBody());
    articleRepository.save(article);
    articleMetrics.recordArticleUpdated(System.nanoTime() - startTime);
    log.info("Article updated: slug={}", article.getSlug());
    return article;
  }
}
