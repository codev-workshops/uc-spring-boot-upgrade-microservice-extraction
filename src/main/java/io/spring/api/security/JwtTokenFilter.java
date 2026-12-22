package io.spring.api.security;

import io.spring.core.service.JwtService;
import io.spring.core.user.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Collections;
import java.util.Optional;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Authenticates requests that carry {@code Authorization: Token <jwt>}. The JWT is kept as the
 * authentication's credentials so handlers can echo it back without re-parsing the header.
 */
public class JwtTokenFilter extends OncePerRequestFilter {
  private static final String HEADER = "Authorization";

  private final UserRepository userRepository;
  private final JwtService jwtService;

  public JwtTokenFilter(UserRepository userRepository, JwtService jwtService) {
    this.userRepository = userRepository;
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
                    .getSubFromToken(token)
                    .ifPresent(id -> authenticate(request, id, token)));

    filterChain.doFilter(request, response);
  }

  private void authenticate(HttpServletRequest request, String userId, String token) {
    if (SecurityContextHolder.getContext().getAuthentication() != null) {
      return;
    }
    userRepository
        .findById(userId)
        .ifPresent(
            user -> {
              UsernamePasswordAuthenticationToken authenticationToken =
                  new UsernamePasswordAuthenticationToken(user, token, Collections.emptyList());
              authenticationToken.setDetails(
                  new WebAuthenticationDetailsSource().buildDetails(request));
              SecurityContextHolder.getContext().setAuthentication(authenticationToken);
            });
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
