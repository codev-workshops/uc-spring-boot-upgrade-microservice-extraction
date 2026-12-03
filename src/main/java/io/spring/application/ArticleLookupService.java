package io.spring.application;

import io.spring.infrastructure.client.ArticleServiceClient;
import io.spring.infrastructure.client.ArticleSummary;
import java.util.Optional;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;

/** Resolves article slugs owned by articles-service for the comments context. */
@Service
@AllArgsConstructor
public class ArticleLookupService {
  private ArticleServiceClient articleServiceClient;

  /**
   * @throws io.spring.infrastructure.client.ArticleServiceUnavailableException when
   *     articles-service cannot confirm whether the article exists
   */
  public Optional<ArticleSummary> findBySlug(String slug) {
    return articleServiceClient.findBySlug(slug).blockOptional();
  }
}
