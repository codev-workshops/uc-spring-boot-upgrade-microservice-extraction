package io.spring.core.service;

import io.spring.core.user.CurrentUser;
import java.util.Optional;

public interface JwtService {
  Optional<CurrentUser> parseToken(String token);
}
