package io.spring.api.security;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.spring.graphql.TagDatafetcher;
import io.spring.infrastructure.config.Features;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.togglz.core.manager.FeatureManager;

@SpringBootTest(
    properties = {"features.graphql.enabled=false", "spring.datasource.hikari.maximum-pool-size=1"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
public class GraphQLFeatureFlagDisabledTest {
  @Autowired private MockMvc mvc;

  @Autowired private FeatureManager featureManager;

  @Autowired private ApplicationContext context;

  @Test
  public void should_bind_togglz_feature_to_features_graphql_enabled() {
    assertFalse(featureManager.isActive(Features.GRAPHQL_API));
  }

  @Test
  public void should_not_create_graphql_datafetchers() {
    assertTrue(context.getBeansOfType(TagDatafetcher.class).isEmpty());
  }

  @Test
  public void should_return_404_for_graphql() throws Exception {
    mvc.perform(
            post("/graphql")
                .contentType(MediaType.APPLICATION_JSON)
                .content(GraphQLFeatureFlagEnabledTest.TAGS_QUERY))
        .andExpect(status().isNotFound());
  }

  @Test
  public void should_return_404_for_graphiql() throws Exception {
    mvc.perform(get("/graphiql")).andExpect(status().isNotFound());
  }

  @Test
  public void should_still_serve_rest_endpoints() throws Exception {
    mvc.perform(get("/tags")).andExpect(status().isOk()).andExpect(jsonPath("$.tags").isArray());
  }
}
