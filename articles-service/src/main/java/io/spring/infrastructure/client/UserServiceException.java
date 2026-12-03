package io.spring.infrastructure.client;

/** The monolith's user service failed or is unreachable. */
public class UserServiceException extends RuntimeException {
  public UserServiceException(String message) {
    super(message);
  }

  public UserServiceException(String message, Throwable cause) {
    super(message, cause);
  }
}
