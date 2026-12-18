package io.spring.api.security;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.SpringDocUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

@Configuration
public class OpenApiConfig {

  public static final String BEARER_AUTH_SCHEME = "bearerAuth";

  static {
    SpringDocUtils.getConfig().addAnnotationsToIgnore(AuthenticationPrincipal.class);
  }

  @Bean
  public OpenAPI realWorldOpenAPI() {
    return new OpenAPI()
        .info(
            new Info()
                .title("RealWorld API")
                .version("1.0.0")
                .description(
                    "REST API adapter for the RealWorld (Conduit) blogging platform. "
                        + "This specification covers the REST endpoints only; the GraphQL (DGS) "
                        + "endpoint at /graphql is documented separately via its GraphQL schema."))
        .addSecurityItem(new SecurityRequirement().addList(BEARER_AUTH_SCHEME))
        .components(
            new Components()
                .addSecuritySchemes(
                    BEARER_AUTH_SCHEME,
                    new SecurityScheme()
                        .name(BEARER_AUTH_SCHEME)
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                        .description(
                            "Paste the raw JWT obtained from POST /users/login or POST /users. "
                                + "The API accepts both `Authorization: Token <jwt>` (RealWorld "
                                + "convention) and `Authorization: Bearer <jwt>` (sent by Swagger "
                                + "UI).")));
  }
}
