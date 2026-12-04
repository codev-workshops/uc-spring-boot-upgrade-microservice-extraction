package io.spring.infrastructure.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

public class ProfileConfigurationTest {

  private PropertySource<?> load(String profile) throws IOException {
    String name = "application-" + profile + ".yml";
    List<PropertySource<?>> sources =
        new YamlPropertySourceLoader().load(name, new ClassPathResource(name));
    return sources.get(0);
  }

  private String value(PropertySource<?> source, String key) {
    Object value = source.getProperty(key);
    return value == null ? null : value.toString();
  }

  @Test
  public void dev_profile_uses_local_sqlite_and_enables_graphql() throws IOException {
    PropertySource<?> dev = load("dev");
    assertEquals("jdbc:sqlite:dev.db", value(dev, "spring.datasource.url"));
    assertEquals("DEBUG", value(dev, "logging.level.io.spring.infrastructure.mybatis"));
    assertEquals("true", value(dev, "features.graphql.enabled"));
    assertEquals("*", value(dev, "cors.allowed-origins"));
  }

  @Test
  public void staging_profile_reads_environment_and_enables_graphql() throws IOException {
    PropertySource<?> staging = load("staging");
    assertEquals("${DB_URL}", value(staging, "spring.datasource.url"));
    assertEquals("INFO", value(staging, "logging.level.root"));
    assertEquals("true", value(staging, "features.graphql.enabled"));
    assertEquals("${CORS_ALLOWED_ORIGINS}", value(staging, "cors.allowed-origins"));
  }

  @Test
  public void prod_profile_reads_secrets_from_environment_and_is_rest_only() throws IOException {
    PropertySource<?> prod = load("prod");
    assertEquals("${DB_URL}", value(prod, "spring.datasource.url"));
    assertEquals("${JWT_SECRET}", value(prod, "jwt.secret"));
    assertEquals("WARN", value(prod, "logging.level.root"));
    assertEquals("${FEATURES_GRAPHQL_ENABLED:false}", value(prod, "features.graphql.enabled"));
    assertEquals("${CORS_ALLOWED_ORIGINS}", value(prod, "cors.allowed-origins"));
  }
}
