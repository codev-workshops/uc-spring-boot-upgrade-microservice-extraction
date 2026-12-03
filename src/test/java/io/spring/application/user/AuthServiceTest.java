package io.spring.application.user;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.spring.api.exception.InvalidAuthenticationException;
import io.spring.core.user.User;
import io.spring.core.user.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

public class AuthServiceTest {
  private UserRepository userRepository;
  private PasswordEncoder passwordEncoder;
  private SimpleMeterRegistry meterRegistry;
  private AuthService authService;
  private User user;

  @BeforeEach
  public void setUp() {
    userRepository = mock(UserRepository.class);
    passwordEncoder = mock(PasswordEncoder.class);
    meterRegistry = new SimpleMeterRegistry();
    authService = new AuthService(userRepository, passwordEncoder, meterRegistry);
    user = new User("john@jacob.com", "johnjacob", "encoded", "", "");
  }

  private double logins(String outcome) {
    return meterRegistry.counter("users.login", "outcome", outcome).count();
  }

  @Test
  public void should_return_user_for_valid_credentials() {
    when(userRepository.findByEmail(eq("john@jacob.com"))).thenReturn(Optional.of(user));
    when(passwordEncoder.matches(eq("123"), eq("encoded"))).thenReturn(true);

    Assertions.assertEquals(user, authService.login("john@jacob.com", "123"));
    Assertions.assertEquals(1.0, logins("success"));
    Assertions.assertEquals(0.0, logins("failure"));
  }

  @Test
  public void should_reject_wrong_password() {
    when(userRepository.findByEmail(eq("john@jacob.com"))).thenReturn(Optional.of(user));
    when(passwordEncoder.matches(eq("wrong"), eq("encoded"))).thenReturn(false);

    Assertions.assertThrows(
        InvalidAuthenticationException.class, () -> authService.login("john@jacob.com", "wrong"));
    Assertions.assertEquals(1.0, logins("failure"));
    Assertions.assertEquals(0.0, logins("success"));
  }

  @Test
  public void should_reject_unknown_email() {
    when(userRepository.findByEmail(eq("missing@test.com"))).thenReturn(Optional.empty());

    Assertions.assertThrows(
        InvalidAuthenticationException.class, () -> authService.login("missing@test.com", "x"));
    Assertions.assertEquals(1.0, logins("failure"));
  }
}
