package io.spring.infrastructure.client;

/** Article existence could not be verified; comment writes fail closed with HTTP 503. */
public class ArticleServiceUnavailableException extends RuntimeException {
  public ArticleServiceUnavailableException(String message, Throwable cause) {
    super(message, cause);
  }
}
