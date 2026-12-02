package io.spring.graphql;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** Pins the HTTP contract of the DGS 5.x GraphQL endpoint (see MIGRATION-NOTES.md, phase1). */
@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
public class GraphQLHttpContractTest {
  private static final String TAGS_QUERY = "{\"query\":\"{ tags }\"}";

  private final MockMvc mvc;

  @Autowired
  public GraphQLHttpContractTest(MockMvc mvc) {
    this.mvc = mvc;
  }

  @Test
  public void acceptsJsonAndRawGraphQLBodies() throws Exception {
    mvc.perform(post("/graphql").contentType(MediaType.APPLICATION_JSON).content(TAGS_QUERY))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.tags").isArray());
    mvc.perform(post("/graphql").contentType("application/graphql").content("{ tags }"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.tags").isArray());
  }

  @Test
  public void rejectsJsonSentAsTextPlainOrWithoutContentType() throws Exception {
    mvc.perform(post("/graphql").contentType(MediaType.TEXT_PLAIN).content(TAGS_QUERY))
        .andExpect(status().isUnsupportedMediaType());
    mvc.perform(post("/graphql").content(TAGS_QUERY)).andExpect(status().isUnsupportedMediaType());
  }

  @Test
  public void rejectsEmptyQueryWithBadRequest() throws Exception {
    mvc.perform(
            post("/graphql").contentType(MediaType.APPLICATION_JSON).content("{\"query\":\"\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].extensions.errorType").value("BAD_REQUEST"));
  }
}
