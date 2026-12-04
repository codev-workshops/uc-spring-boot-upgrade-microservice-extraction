package io.spring.infrastructure.config;

import java.util.List;
import lombok.Getter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.ConstructorBinding;

@Getter
@ConstructorBinding
@ConfigurationProperties(prefix = "cors")
public class CorsProperties {
  private final List<String> allowedOrigins;
  private final List<String> allowedMethods;
  private final List<String> allowedHeaders;

  public CorsProperties(
      List<String> allowedOrigins, List<String> allowedMethods, List<String> allowedHeaders) {
    this.allowedOrigins = allowedOrigins == null ? List.of() : List.copyOf(allowedOrigins);
    this.allowedMethods = allowedMethods == null ? List.of() : List.copyOf(allowedMethods);
    this.allowedHeaders = allowedHeaders == null ? List.of() : List.copyOf(allowedHeaders);
  }
}
