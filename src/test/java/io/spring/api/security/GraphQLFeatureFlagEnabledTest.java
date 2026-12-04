package io.spring.api.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.spring.infrastructure.config.Features;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.togglz.core.manager.FeatureManager;
import org.togglz.core.repository.FeatureState;

@SpringBootTest(
    properties = {
      "togglz.features.GRAPHQL_API.enabled=true",
      "spring.datasource.hikari.maximum-pool-size=1"
    })
@AutoConfigureMockMvc
@ActiveProfiles("test")
public class GraphQLFeatureFlagEnabledTest {
  static final String TAGS_QUERY = "{\"query\":\"{ tags }\"}";

  @Autowired private MockMvc mvc;

  @Autowired private FeatureManager featureManager;

  @Test
  public void should_serve_graphql_when_flag_is_on() throws Exception {
    mvc.perform(post("/graphql").contentType(MediaType.APPLICATION_JSON).content(TAGS_QUERY))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.tags").isArray());
  }

  @Test
  public void should_serve_rest_when_flag_is_on() throws Exception {
    mvc.perform(get("/tags")).andExpect(status().isOk()).andExpect(jsonPath("$.tags").isArray());
  }

  @Test
  public void should_return_404_after_flag_is_switched_off_at_runtime() throws Exception {
    featureManager.setFeatureState(new FeatureState(Features.GRAPHQL_API, false));
    try {
      mvc.perform(post("/graphql").contentType(MediaType.APPLICATION_JSON).content(TAGS_QUERY))
          .andExpect(status().isNotFound());
      mvc.perform(get("/tags")).andExpect(status().isOk());
    } finally {
      featureManager.setFeatureState(new FeatureState(Features.GRAPHQL_API, true));
    }
  }
}
