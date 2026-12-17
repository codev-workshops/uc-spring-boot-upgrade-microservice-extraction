package io.spring.api.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.spring.infrastructure.AppProperties;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

public class WebSecurityConfigTest {

  @Test
  public void should_use_default_cors_and_bcrypt_settings() {
    AppProperties props = new AppProperties();
    WebSecurityConfig config = new WebSecurityConfig(new CorrelationIdFilter(), props);

    CorsConfigurationSource source = config.corsConfigurationSource();
    CorsConfiguration cors =
        source.getCorsConfiguration(new MockHttpServletRequest("GET", "/tags"));
    assertNotNull(cors);
    assertEquals(List.of("*"), cors.getAllowedOrigins());
    assertEquals(
        List.of("HEAD", "GET", "POST", "PUT", "DELETE", "PATCH"), cors.getAllowedMethods());
    assertEquals(
        List.of(
            "Authorization",
            "Cache-Control",
            "Content-Type",
            CorrelationIdFilter.CORRELATION_ID_HEADER),
        cors.getAllowedHeaders());
    assertEquals(List.of(CorrelationIdFilter.CORRELATION_ID_HEADER), cors.getExposedHeaders());
    assertFalse(Boolean.TRUE.equals(cors.getAllowCredentials()));

    PasswordEncoder encoder = config.passwordEncoder();
    String hash = encoder.encode("secret");
    assertTrue(hash.startsWith("$2a$10$"));
    assertTrue(encoder.matches("secret", hash));
  }

  @Test
  public void should_apply_custom_cors_and_always_include_correlation_id_header() {
    AppProperties props = new AppProperties();
    props
        .getCors()
        .setAllowedOrigins(List.of("https://app.example.com", " https://admin.example.com "));
    props.getCors().setAllowedMethods(List.of("GET", "POST"));
    props.getCors().setAllowedHeaders(List.of("Authorization", "Content-Type"));
    props.getCors().setExposedHeaders(List.of("X-Total-Count"));
    props.getSecurity().setBcryptStrength(4);

    WebSecurityConfig config = new WebSecurityConfig(new CorrelationIdFilter(), props);
    CorsConfiguration cors =
        config
            .corsConfigurationSource()
            .getCorsConfiguration(new MockHttpServletRequest("GET", "/articles"));

    assertNotNull(cors);
    assertEquals(
        List.of("https://app.example.com", "https://admin.example.com"), cors.getAllowedOrigins());
    assertEquals(List.of("GET", "POST"), cors.getAllowedMethods());
    assertEquals(
        List.of("Authorization", "Content-Type", CorrelationIdFilter.CORRELATION_ID_HEADER),
        cors.getAllowedHeaders());
    assertEquals(
        List.of("X-Total-Count", CorrelationIdFilter.CORRELATION_ID_HEADER),
        cors.getExposedHeaders());

    PasswordEncoder encoder = config.passwordEncoder();
    assertTrue(encoder.encode("secret").startsWith("$2a$04$"));
  }
}
