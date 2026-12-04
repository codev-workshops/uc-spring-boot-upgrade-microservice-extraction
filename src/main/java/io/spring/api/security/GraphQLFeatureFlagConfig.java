package io.spring.api.security;

import org.springframework.boot.autoconfigure.security.SecurityProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.togglz.core.manager.FeatureManager;

@Configuration
public class GraphQLFeatureFlagConfig {

  @Bean
  public FilterRegistrationBean<GraphQLFeatureFlagFilter> graphQLFeatureFlagFilter(
      FeatureManager featureManager) {
    FilterRegistrationBean<GraphQLFeatureFlagFilter> registration =
        new FilterRegistrationBean<>(new GraphQLFeatureFlagFilter(featureManager));
    registration.addUrlPatterns("/graphql", "/graphql/*", "/graphiql", "/graphiql/*");
    // Run before the Spring Security filter chain so a disabled API is a 404, not a 401.
    registration.setOrder(SecurityProperties.DEFAULT_FILTER_ORDER - 1);
    return registration;
  }
}
