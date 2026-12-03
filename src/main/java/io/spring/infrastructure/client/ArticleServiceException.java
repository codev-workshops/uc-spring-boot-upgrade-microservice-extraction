package io.spring.infrastructure.client;

/** Transient articles-service failure (5xx); retried and counted by the circuit breaker. */
public class ArticleServiceException extends RuntimeException {
  public ArticleServiceException(String message) {
    super(message);
  }
}
