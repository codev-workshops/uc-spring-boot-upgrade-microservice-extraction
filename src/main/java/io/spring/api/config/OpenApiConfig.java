package io.spring.api.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {
  @Bean
  public OpenAPI conduitOpenApi() {
    return new OpenAPI()
        .info(
            new Info()
                .title("RealWorld Conduit API")
                .version("1.0.0")
                .description("REST API for the RealWorld Conduit application and article stats."));
  }
}
