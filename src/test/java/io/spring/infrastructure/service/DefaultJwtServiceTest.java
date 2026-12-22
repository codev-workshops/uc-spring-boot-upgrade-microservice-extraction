package io.spring.infrastructure.service;

import io.spring.core.service.JwtService;
import io.spring.core.user.User;
import java.util.Optional;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class DefaultJwtServiceTest {

  private JwtService jwtService;

  @BeforeEach
  public void setUp() {
    jwtService =
        new DefaultJwtService("123123123123123123123123123123123123123123123123123123123123", 3600);
  }

  @Test
  public void should_generate_and_parse_token() {
    User user = new User("email@email.com", "username", "123", "", "");
    String token = jwtService.toToken(user);
    Assertions.assertNotNull(token);
    Optional<String> optional = jwtService.getSubFromToken(token);
    Assertions.assertTrue(optional.isPresent());
    Assertions.assertEquals(optional.get(), user.getId());
  }

  @Test
  public void should_get_null_with_wrong_jwt() {
    Optional<String> optional = jwtService.getSubFromToken("123");
    Assertions.assertFalse(optional.isPresent());
  }

  @Test
  public void should_get_null_with_expired_jwt() {
    String token =
        "eyJhbGciOiJIUzUxMiJ9.eyJzdWIiOiJhaXNlbnNpeSIsImV4cCI6MTUwMjE2MTIwNH0.SJB-U60WzxLYNomqLo4G3v3LzFxJKuVrIud8D8Lz3-mgpo9pN1i7C8ikU_jQPJGm8HsC1CquGMI-rSuM7j6LDA";
    Assertions.assertFalse(jwtService.getSubFromToken(token).isPresent());
  }

  @Test
  public void should_accept_tokens_issued_before_jjwt_0_12_upgrade() {
    // Signed by the jjwt 0.11.2 DefaultJwtService (HS384 for this 60-byte secret); expires 2100.
    String token =
        "eyJhbGciOiJIUzM4NCJ9.eyJzdWIiOiJpc3N1ZWQtYnktamp3dC0wLjExIiwiZXhwIjo0MTAyNDQ0ODAwfQ.LiT6oCBg7oiDZA8osGvShAB5YShYY0KVLKqFsBSnz35I1m_MU9Gm1s_fk9SY11IB";
    Assertions.assertEquals(Optional.of("issued-by-jjwt-0.11"), jwtService.getSubFromToken(token));
  }

  @Test
  public void should_accept_hs512_tokens_issued_before_jjwt_0_12_upgrade() {
    // Same header/payload as a jjwt 0.11.2 HS512 token (HMAC is deterministic, so the bytes match
    // what 0.11.2 emits for a 64+ byte secret); signed with an obviously fake test key.
    JwtService hs512Service =
        new DefaultJwtService(
            "test-secret-do-not-use-0123456789abcdefghijklmnopqrstuvwxyz-012345", 3600);
    String token =
        "eyJhbGciOiJIUzUxMiJ9.eyJzdWIiOiJpc3N1ZWQtYnktamp3dC0wLjExIiwiZXhwIjo0MTAyNDQ0ODAwfQ.KK9MerI5XwdZnML6_I-QdUEiKMOhKoVXDmq7GB9Z0h5zJFGtqbMM_eH26Z1db1CdMzyj5U8rlaqrF7K2ZG81ZQ";
    Assertions.assertEquals(
        Optional.of("issued-by-jjwt-0.11"), hs512Service.getSubFromToken(token));
  }
}
