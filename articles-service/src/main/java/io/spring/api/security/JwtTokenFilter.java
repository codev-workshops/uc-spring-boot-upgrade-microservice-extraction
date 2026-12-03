package io.spring.api.security;

import io.spring.core.service.JwtService;
import java.io.IOException;
import java.util.Collections;
import java.util.Optional;
import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Authenticates requests from the shared-secret JWT alone; the principal is a {@link
 * io.spring.core.user.CurrentUser} and the raw token is kept as credentials so it can be propagated
 * to the monolith.
 */
public class JwtTokenFilter extends OncePerRequestFilter {
  private static final String HEADER = "Authorization";

  private final JwtService jwtService;

  public JwtTokenFilter(JwtService jwtService) {
    this.jwtService = jwtService;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    getTokenString(request.getHeader(HEADER))
        .ifPresent(
            token ->
                jwtService
                    .parseToken(token)
                    .ifPresent(
                        currentUser -> {
                          if (SecurityContextHolder.getContext().getAuthentication() == null) {
                            UsernamePasswordAuthenticationToken authenticationToken =
                                new UsernamePasswordAuthenticationToken(
                                    currentUser, token, Collections.emptyList());
                            authenticationToken.setDetails(
                                new WebAuthenticationDetailsSource().buildDetails(request));
                            SecurityContextHolder.getContext()
                                .setAuthentication(authenticationToken);
                          }
                        }));

    filterChain.doFilter(request, response);
  }

  private Optional<String> getTokenString(String header) {
    if (header == null) {
      return Optional.empty();
    }
    String[] split = header.split(" ");
    if (split.length < 2) {
      return Optional.empty();
    }
    return Optional.ofNullable(split[1]);
  }
}
