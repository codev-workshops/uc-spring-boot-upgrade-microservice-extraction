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
  public void should_accept_tokens_issued_before_jjwt_0_12_upgrade_with_default_secret() {
    // Signed by the jjwt 0.11.2 DefaultJwtService with the default jwt.secret (HS512).
    JwtService defaultSecretService =
        new DefaultJwtService(
            "nRvyYC4soFxBdZ-F-5Nnzz5USXstR1YylsTd-mA0aKtI9HUlriGrtkf-TiuDapkLiUCogO3JOK7kwZisrHp6wA",
            3600);
    String token =
        "eyJhbGciOiJIUzUxMiJ9.eyJzdWIiOiJpc3N1ZWQtYnktamp3dC0wLjExIiwiZXhwIjo0MTAyNDQ0ODAwfQ.iksGVbetiR-eHRhDtgFzuNqlGBKY5yZ_Suzgy-nsCGMQBmMYm1yq1Oq_a1SHHUBSBdQ5t6FaQVsaYHcKpQsuSw";
    Assertions.assertEquals(
        Optional.of("issued-by-jjwt-0.11"), defaultSecretService.getSubFromToken(token));
  }
}
