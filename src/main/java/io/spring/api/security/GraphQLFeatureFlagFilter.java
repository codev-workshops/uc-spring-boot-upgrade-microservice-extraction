package io.spring.api.security;

import io.spring.infrastructure.config.Features;
import java.io.IOException;
import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;
import org.togglz.core.manager.FeatureManager;

/** Returns 404 for GraphQL endpoints while {@link Features#GRAPHQL_API} is inactive. */
public class GraphQLFeatureFlagFilter extends OncePerRequestFilter {
  private final FeatureManager featureManager;

  public GraphQLFeatureFlagFilter(FeatureManager featureManager) {
    this.featureManager = featureManager;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    if (featureManager.isActive(Features.GRAPHQL_API)) {
      filterChain.doFilter(request, response);
      return;
    }
    // setStatus, not sendError: an error dispatch to /error would be rejected by security as 401.
    response.setStatus(HttpStatus.NOT_FOUND.value());
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    response.getWriter().write("{\"message\":\"GraphQL API is disabled\"}");
  }
}
