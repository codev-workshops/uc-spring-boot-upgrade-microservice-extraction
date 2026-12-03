package io.spring.infrastructure.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.spring.core.user.CurrentUser;
import java.util.Date;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;

public class DefaultJwtServiceTest {
  static final String SECRET =
      "123123123123123123123123123123123123123123123123123123123123123123123123123123123123123123";

  private final DefaultJwtService jwtService = new DefaultJwtService(SECRET);

  public static String sign(String secret, String subject, String username, Date expiration) {
    return Jwts.builder()
        .setSubject(subject)
        .claim(DefaultJwtService.USERNAME_CLAIM, username)
        .setExpiration(expiration)
        .signWith(new SecretKeySpec(secret.getBytes(), SignatureAlgorithm.HS512.getJcaName()))
        .compact();
  }

  private static Date inOneHour() {
    return new Date(System.currentTimeMillis() + 3600_000);
  }

  @Test
  public void should_accept_token_signed_with_shared_secret() {
    CurrentUser user = jwtService.parseToken(sign(SECRET, "u1", "jake", inOneHour())).get();
    assertEquals("u1", user.getId());
    assertEquals("jake", user.getUsername());
  }

  @Test
  public void should_accept_monolith_token_without_username_claim() {
    String token =
        Jwts.builder()
            .setSubject("u1")
            .setExpiration(inOneHour())
            .signWith(new SecretKeySpec(SECRET.getBytes(), SignatureAlgorithm.HS512.getJcaName()))
            .compact();
    CurrentUser user = jwtService.parseToken(token).get();
    assertEquals("u1", user.getId());
    assertNull(user.getUsername());
  }

  @Test
  public void should_reject_expired_token() {
    String token = sign(SECRET, "u1", "jake", new Date(System.currentTimeMillis() - 1000));
    assertFalse(jwtService.parseToken(token).isPresent());
  }

  @Test
  public void should_reject_token_signed_with_other_secret() {
    String token = sign(SECRET.replace('1', '9'), "u1", "jake", inOneHour());
    assertFalse(jwtService.parseToken(token).isPresent());
  }

  @Test
  public void should_reject_tampered_token() {
    String token = sign(SECRET, "u1", "jake", inOneHour());
    String[] parts = token.split("\\.");
    String forged =
        Jwts.builder().setSubject("attacker").setExpiration(inOneHour()).compact().split("\\.")[1];
    assertFalse(jwtService.parseToken(parts[0] + "." + forged + "." + parts[2]).isPresent());
  }

  @Test
  public void should_reject_token_without_subject() {
    String token = sign(SECRET, null, "jake", inOneHour());
    assertFalse(jwtService.parseToken(token).isPresent());
  }

  @Test
  public void should_reject_garbage() {
    assertFalse(jwtService.parseToken("not-a-jwt").isPresent());
  }
}
