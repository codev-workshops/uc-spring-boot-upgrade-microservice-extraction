package io.spring.api.security;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.spring.core.service.JwtService;
import io.spring.core.user.User;
import io.spring.core.user.UserRepository;
import java.util.Collections;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetails;

public class JwtTokenFilterTest {
  private UserRepository userRepository;
  private JwtService jwtService;
  private JwtTokenFilter filter;
  private User user;

  @BeforeEach
  public void setUp() {
    userRepository = mock(UserRepository.class);
    jwtService = mock(JwtService.class);
    filter = new JwtTokenFilter(userRepository, jwtService);
    user = new User("a@test.com", "alice", "123", "", "");
    when(jwtService.getSubFromToken("jwt")).thenReturn(Optional.of(user.getId()));
    when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
    SecurityContextHolder.clearContext();
  }

  @AfterEach
  public void tearDown() {
    SecurityContextHolder.clearContext();
  }

  private MockFilterChain filter(MockHttpServletRequest request) throws Exception {
    MockFilterChain chain = new MockFilterChain();
    filter.doFilter(request, new MockHttpServletResponse(), chain);
    return chain;
  }

  @Test
  public void should_authenticate_user_with_token_as_credentials_and_request_details()
      throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setRemoteAddr("10.0.0.7");
    request.addHeader("Authorization", "Token jwt");

    MockFilterChain chain = filter(request);

    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    Assertions.assertSame(user, authentication.getPrincipal());
    Assertions.assertEquals("jwt", authentication.getCredentials());
    WebAuthenticationDetails details = (WebAuthenticationDetails) authentication.getDetails();
    Assertions.assertEquals("10.0.0.7", details.getRemoteAddress());
    Assertions.assertSame(request, chain.getRequest());
  }

  @Test
  public void should_keep_existing_authentication() throws Exception {
    Authentication existing =
        new UsernamePasswordAuthenticationToken("someone", "other", Collections.emptyList());
    SecurityContextHolder.getContext().setAuthentication(existing);
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader("Authorization", "Token jwt");

    filter(request);

    Assertions.assertSame(existing, SecurityContextHolder.getContext().getAuthentication());
    verify(userRepository, never()).findById(user.getId());
  }

  @Test
  public void should_not_authenticate_without_valid_header() throws Exception {
    filter(new MockHttpServletRequest());
    MockHttpServletRequest noToken = new MockHttpServletRequest();
    noToken.addHeader("Authorization", "Token");
    MockFilterChain chain = filter(noToken);

    Assertions.assertNull(SecurityContextHolder.getContext().getAuthentication());
    Assertions.assertSame(noToken, chain.getRequest());
  }
}
