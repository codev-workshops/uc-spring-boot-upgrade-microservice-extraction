package io.spring.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.togglz.core.user.NoOpUserProvider;
import org.togglz.core.user.UserProvider;

/**
 * The Togglz starter only provides a {@link UserProvider} when Spring Security is absent (or
 * togglz-spring-security is present). Features here are global, so no user is needed.
 */
@Configuration
public class TogglzConfig {

  @Bean
  public UserProvider togglzUserProvider() {
    return new NoOpUserProvider();
  }
}
