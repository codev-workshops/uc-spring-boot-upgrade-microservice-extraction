package io.spring.api;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.DateTimeSchema;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.joda.time.DateTime;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI 3 configuration for the RealWorld (Conduit) REST API.
 *
 * <p>Registers a global JWT bearer security requirement ({@code bearerAuth}). Public endpoints
 * (such as {@code POST /users}, {@code POST /users/login}, and public {@code GET} endpoints under
 * {@code /articles/**}, {@code /profiles/**}, {@code /tags}, and {@code /stats/**}) override this
 * per-operation with {@code @SecurityRequirements({})}, mirroring {@link
 * io.spring.api.security.WebSecurityConfig}.
 */
@Configuration
public class OpenApiConfig {

  public static final String BEARER_AUTH_SCHEME = "bearerAuth";

  static {
    SpringDocUtils.getConfig().replaceWithSchema(DateTime.class, new DateTimeSchema());
  }

  @Bean
  public OpenAPI realWorldOpenAPI() {
    return new OpenAPI()
        .info(
            new Info()
                .title("RealWorld (Conduit) API")
                .version("1.0.0")
                .description(
                    "Spring Boot 3.2 implementation of the RealWorld blogging platform (Conduit) "
                        + "REST API. Authenticated endpoints expect a JWT in the Authorization "
                        + "header (both `Authorization: Bearer <jwt>` and RealWorld's "
                        + "`Authorization: Token <jwt>` are accepted by `JwtTokenFilter`). Public "
                        + "GET and auth endpoints override the global security requirement "
                        + "per-operation. For the GraphQL API, explore the schema interactively "
                        + "at `/voyager` or `/graphiql` (source schema: "
                        + "`src/main/resources/schema/schema.graphqls`)."))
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
                            "JWT obtained from `POST /users` or `POST /users/login`. "
                                + "Sent as `Authorization: Bearer <token>` (or `Token <token>`).")));
  }
}
