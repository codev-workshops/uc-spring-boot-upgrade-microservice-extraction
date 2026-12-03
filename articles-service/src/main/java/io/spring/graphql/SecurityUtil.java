package io.spring.graphql;

import io.spring.core.user.CurrentUser;
import java.util.Optional;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

public class SecurityUtil {
  public static Optional<CurrentUser> getCurrentUser() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication == null
        || authentication instanceof AnonymousAuthenticationToken
        || !(authentication.getPrincipal() instanceof CurrentUser)) {
      return Optional.empty();
    }
    return Optional.of((CurrentUser) authentication.getPrincipal());
  }
}
