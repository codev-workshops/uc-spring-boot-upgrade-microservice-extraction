package io.spring.application.user;

import io.micrometer.core.instrument.MeterRegistry;
import io.spring.api.exception.InvalidAuthenticationException;
import io.spring.core.user.User;
import io.spring.core.user.UserRepository;
import java.util.Optional;
import lombok.AllArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@AllArgsConstructor
public class AuthService {
  private final UserRepository userRepository;
  private final PasswordEncoder passwordEncoder;
  private final MeterRegistry meterRegistry;

  public User login(String email, String password) {
    Optional<User> user =
        userRepository
            .findByEmail(email)
            .filter(candidate -> passwordEncoder.matches(password, candidate.getPassword()));
    meterRegistry
        .counter("users.login", "outcome", user.isPresent() ? "success" : "failure")
        .increment();
    return user.orElseThrow(InvalidAuthenticationException::new);
  }
}
