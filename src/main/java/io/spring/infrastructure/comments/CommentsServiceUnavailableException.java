package io.spring.infrastructure.comments;

public class CommentsServiceUnavailableException extends RuntimeException {
  public CommentsServiceUnavailableException(String message, Throwable cause) {
    super(message, cause);
  }
}
