package io.spring.infrastructure;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest(classes = AppPropertiesTest.Config.class)
@TestPropertySource(
    locations = "classpath:application.properties",
    properties = {
      "JWT_SECRET=test-secret",
      "DB_PASSWORD=test-pass",
      "PAGINATION_DEFAULT_LIMIT=15",
      "PAGINATION_MAX_LIMIT=50",
      "PAGINATION_CURSOR_MAX_LIMIT=250",
      "BCRYPT_STRENGTH=12",
      "CORS_ALLOWED_ORIGINS=https://realworld.example.com,https://admin.example.com",
      "CORS_ALLOWED_METHODS=GET,POST",
      "CORS_ALLOWED_HEADERS=Authorization,Content-Type",
      "CORS_EXPOSED_HEADERS=X-Correlation-Id,X-Request-Id"
    })
public class AppPropertiesTest {

  @Configuration
  @EnableConfigurationProperties(AppProperties.class)
  static class Config {}

  @Autowired private AppProperties appProperties;

  @Test
  public void should_bind_overridden_env_var_placeholders() {
    assertEquals(15, appProperties.getPagination().getDefaultLimit());
    assertEquals(50, appProperties.getPagination().getMaxLimit());
    assertEquals(250, appProperties.getPagination().getCursorMaxLimit());
    assertEquals(12, appProperties.getSecurity().getBcryptStrength());
    assertEquals(
        List.of("https://realworld.example.com", "https://admin.example.com"),
        appProperties.getCors().getAllowedOrigins());
    assertEquals(List.of("GET", "POST"), appProperties.getCors().getAllowedMethods());
    assertEquals(
        List.of("Authorization", "Content-Type"), appProperties.getCors().getAllowedHeaders());
    assertEquals(
        List.of("X-Correlation-Id", "X-Request-Id"), appProperties.getCors().getExposedHeaders());
  }
}
