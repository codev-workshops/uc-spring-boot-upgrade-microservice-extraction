package io.spring.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
public class OpenApiDocumentationTest {
  @Autowired private MockMvc mockMvc;

  @Test
  public void should_expose_openapi_docs_for_stats_endpoints() throws Exception {
    mockMvc
        .perform(get("/v3/api-docs"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.info.title").value("RealWorld Conduit API"))
        .andExpect(jsonPath("$.paths['/articles/{slug}/stats'].get.summary").exists())
        .andExpect(jsonPath("$.paths['/stats/trending'].get.summary").exists());
  }
}
