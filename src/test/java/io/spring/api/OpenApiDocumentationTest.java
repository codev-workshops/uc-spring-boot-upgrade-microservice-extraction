package io.spring.api;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public class OpenApiDocumentationTest {

  @Autowired private MockMvc mockMvc;
  private final ObjectMapper objectMapper = new ObjectMapper();

  @Test
  public void should_expose_openapi_spec_with_bearer_auth_and_public_overrides() throws Exception {
    MvcResult result =
        mockMvc
            .perform(get("/v3/api-docs"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.info.title", is("RealWorld (Conduit) API")))
            .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.type", is("http")))
            .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme", is("bearer")))
            .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.bearerFormat", is("JWT")))
            .andExpect(jsonPath("$.security[*].bearerAuth", hasItem(empty())))
            .andExpect(jsonPath("$.paths['/articles']", notNullValue()))
            .andExpect(jsonPath("$.paths['/articles/{slug}']", notNullValue()))
            .andExpect(jsonPath("$.paths['/articles/{slug}/bookmark']", notNullValue()))
            .andExpect(jsonPath("$.paths['/articles/{slug}/favorite']", notNullValue()))
            .andExpect(jsonPath("$.paths['/articles/{slug}/stats']", notNullValue()))
            .andExpect(jsonPath("$.paths['/articles/{slug}/comments']", notNullValue()))
            .andExpect(jsonPath("$.paths['/articles/{slug}/comments/{id}']", notNullValue()))
            .andExpect(jsonPath("$.paths['/articles/feed']", notNullValue()))
            .andExpect(jsonPath("$.paths['/articles/bookmarked']", notNullValue()))
            .andExpect(jsonPath("$.paths['/user']", notNullValue()))
            .andExpect(jsonPath("$.paths['/users']", notNullValue()))
            .andExpect(jsonPath("$.paths['/users/login']", notNullValue()))
            .andExpect(jsonPath("$.paths['/profiles/{username}']", notNullValue()))
            .andExpect(jsonPath("$.paths['/profiles/{username}/follow']", notNullValue()))
            .andExpect(jsonPath("$.paths['/stats/trending']", notNullValue()))
            .andExpect(jsonPath("$.paths['/tags']", notNullValue()))
            .andReturn();

    JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
    JsonNode paths = root.get("paths");
    JsonNode schemas = root.get("components").get("schemas");
    Assertions.assertNull(
        paths.get("/graphql"), "Internal DGS /graphql should not be in REST spec");
    Assertions.assertNull(
        paths.get("/schema.json"), "Internal DGS /schema.json should not be in REST spec");

    // Verify RealWorld envelope request & response schemas are emitted in components.schemas.
    Assertions.assertNotNull(schemas.get("CreateArticleRequest").get("properties").get("article"));
    Assertions.assertNotNull(schemas.get("UpdateArticleRequest").get("properties").get("article"));
    Assertions.assertNotNull(schemas.get("ArticleResponse").get("properties").get("article"));
    Assertions.assertNotNull(schemas.get("CreateCommentRequest").get("properties").get("comment"));
    Assertions.assertNotNull(schemas.get("CommentResponse").get("properties").get("comment"));
    Assertions.assertNotNull(schemas.get("CommentsResponse").get("properties").get("comments"));
    Assertions.assertNotNull(schemas.get("RegisterUserRequest").get("properties").get("user"));
    Assertions.assertNotNull(schemas.get("LoginUserRequest").get("properties").get("user"));
    Assertions.assertNotNull(schemas.get("UpdateUserRequest").get("properties").get("user"));
    Assertions.assertNotNull(schemas.get("UserResponse").get("properties").get("user"));
    Assertions.assertNotNull(schemas.get("ProfileResponse").get("properties").get("profile"));
    Assertions.assertNotNull(schemas.get("TagsResponse").get("properties").get("tags"));
    Assertions.assertNotNull(schemas.get("ArticleStatsResponse").get("properties").get("stats"));
    JsonNode login422Schema =
        paths
            .get("/users/login")
            .get("post")
            .get("responses")
            .get("422")
            .get("content")
            .get("application/json")
            .get("schema");
    Assertions.assertEquals(2, login422Schema.get("oneOf").size());

    // Public endpoints must override the global security requirement with an empty list.
    List<String[]> publicOperations =
        List.of(
            new String[] {"/users", "post"},
            new String[] {"/users/login", "post"},
            new String[] {"/articles", "get"},
            new String[] {"/articles/{slug}", "get"},
            new String[] {"/articles/{slug}/comments", "get"},
            new String[] {"/articles/{slug}/stats", "get"},
            new String[] {"/profiles/{username}", "get"},
            new String[] {"/tags", "get"},
            new String[] {"/stats/trending", "get"});
    for (String[] op : publicOperations) {
      JsonNode security = paths.get(op[0]).get(op[1]).get("security");
      Assertions.assertNotNull(
          security, "Expected public override on " + op[1].toUpperCase() + " " + op[0]);
      Assertions.assertTrue(
          security.isArray() && security.isEmpty(),
          "Expected empty security array on " + op[1].toUpperCase() + " " + op[0]);
    }

    // Authenticated endpoints must inherit global bearerAuth (no empty security override).
    List<String[]> authenticatedOperations =
        List.of(
            new String[] {"/articles", "post"},
            new String[] {"/articles/feed", "get"},
            new String[] {"/articles/bookmarked", "get"},
            new String[] {"/articles/{slug}", "put"},
            new String[] {"/articles/{slug}", "delete"},
            new String[] {"/articles/{slug}/bookmark", "post"},
            new String[] {"/articles/{slug}/bookmark", "delete"},
            new String[] {"/articles/{slug}/favorite", "post"},
            new String[] {"/articles/{slug}/favorite", "delete"},
            new String[] {"/articles/{slug}/comments", "post"},
            new String[] {"/articles/{slug}/comments/{id}", "delete"},
            new String[] {"/user", "get"},
            new String[] {"/user", "put"},
            new String[] {"/profiles/{username}/follow", "post"},
            new String[] {"/profiles/{username}/follow", "delete"});
    for (String[] op : authenticatedOperations) {
      JsonNode security = paths.get(op[0]).get(op[1]).get("security");
      Assertions.assertNull(
          security,
          "Expected operation to inherit global bearerAuth: " + op[1].toUpperCase() + " " + op[0]);
    }
  }

  @Test
  public void should_permit_swagger_ui_and_voyager_without_authentication() throws Exception {
    mockMvc.perform(get("/swagger-ui.html")).andExpect(status().is3xxRedirection());
    mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    mockMvc
        .perform(get("/voyager"))
        .andExpect(status().isOk())
        .andExpect(
            result -> {
              String forwarded = result.getResponse().getForwardedUrl();
              Assertions.assertEquals("/voyager.html", forwarded);
            });
    mockMvc
        .perform(get("/voyager.html"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("GraphQLVoyager.renderVoyager")))
        .andExpect(content().string(containsString("integrity=\"sha384-")));
  }

  @Test
  public void should_honor_forwarded_prefix_for_swagger_ui_and_api_docs() throws Exception {
    mockMvc
        .perform(get("/swagger-ui.html").header("X-Forwarded-Prefix", "/api"))
        .andExpect(status().is3xxRedirection())
        .andExpect(
            result -> {
              String location = result.getResponse().getHeader("Location");
              Assertions.assertNotNull(location);
              Assertions.assertTrue(
                  location.startsWith("/api/swagger-ui/index.html"),
                  "Expected redirect under /api prefix, got: " + location);
            });

    mockMvc
        .perform(get("/v3/api-docs/swagger-config").header("X-Forwarded-Prefix", "/api"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.url", is("/api/v3/api-docs")))
        .andExpect(jsonPath("$.configUrl", is("/api/v3/api-docs/swagger-config")));

    mockMvc
        .perform(get("/v3/api-docs").header("X-Forwarded-Prefix", "/api"))
        .andExpect(status().isOk())
        .andExpect(
            result -> {
              JsonNode servers =
                  objectMapper.readTree(result.getResponse().getContentAsString()).get("servers");
              Assertions.assertNotNull(servers);
              Assertions.assertTrue(
                  servers.get(0).get("url").asText().endsWith("/api"),
                  "Expected OpenAPI server URL to end with /api, got: " + servers);
            });
  }
}
