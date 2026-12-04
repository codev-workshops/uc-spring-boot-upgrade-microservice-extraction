package io.spring.api.security;

import static java.util.Arrays.asList;
import static org.junit.jupiter.api.Assertions.assertEquals;

import io.spring.infrastructure.config.CorsProperties;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.cors.CorsConfiguration;

public class WebSecurityConfigCorsTest {

  @Test
  public void should_build_cors_configuration_from_properties() {
    CorsProperties properties =
        new CorsProperties(
            asList("https://app.example.com"), asList("GET", "POST"), asList("Authorization"));

    CorsConfiguration configuration =
        new WebSecurityConfig(properties)
            .corsConfigurationSource()
            .getCorsConfiguration(new MockHttpServletRequest("GET", "/tags"));

    assertEquals(asList("https://app.example.com"), configuration.getAllowedOrigins());
    assertEquals(asList("GET", "POST"), configuration.getAllowedMethods());
    assertEquals(asList("Authorization"), configuration.getAllowedHeaders());
  }
}
