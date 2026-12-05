package io.spring.graphql;

import io.spring.core.user.User;
import java.util.Optional;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

public class SecurityUtil {
  public static Optional<User> getCurrentUser() {
    return currentAuthentication().map(authentication -> (User) authentication.getPrincipal());
  }

  /** The JWT that {@code JwtTokenFilter} authenticated the current request with. */
  public static Optional<String> getCurrentToken() {
    return currentAuthentication()
        .map(Authentication::getCredentials)
        .filter(String.class::isInstance)
        .map(String.class::cast);
  }

  private static Optional<Authentication> currentAuthentication() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication == null
        || authentication instanceof AnonymousAuthenticationToken
        || authentication.getPrincipal() == null) {
      return Optional.empty();
    }
    return Optional.of(authentication);
  }
}
