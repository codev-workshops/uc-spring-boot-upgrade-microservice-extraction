package io.spring.application.article;

import io.spring.core.article.Article;
import io.spring.core.article.ArticleRepository;
import java.util.Optional;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@AllArgsConstructor
public class ArticleLookupService {
  private ArticleRepository articleRepository;

  public Optional<Article> findBySlug(String slug) {
    return articleRepository.findBySlug(slug);
  }
}
