package io.spring.infrastructure.service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.spring.core.service.JwtService;
import io.spring.core.user.CurrentUser;
import java.util.Optional;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class DefaultJwtService implements JwtService {
  public static final String USERNAME_CLAIM = "username";

  private final SecretKey signingKey;

  public DefaultJwtService(@Value("${jwt.secret}") String secret) {
    this.signingKey = new SecretKeySpec(secret.getBytes(), SignatureAlgorithm.HS512.getJcaName());
  }

  @Override
  public Optional<CurrentUser> parseToken(String token) {
    try {
      Claims claims =
          Jwts.parserBuilder().setSigningKey(signingKey).build().parseClaimsJws(token).getBody();
      if (claims.getSubject() == null) {
        return Optional.empty();
      }
      return Optional.of(
          new CurrentUser(claims.getSubject(), claims.get(USERNAME_CLAIM, String.class)));
    } catch (Exception e) {
      return Optional.empty();
    }
  }
}
