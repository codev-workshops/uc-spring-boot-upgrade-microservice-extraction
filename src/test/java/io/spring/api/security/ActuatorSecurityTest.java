package io.spring.api.security;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
public class ActuatorSecurityTest {

  @Autowired private MockMvc mvc;

  @Test
  public void health_is_public_and_hides_details() throws Exception {
    mvc.perform(get("/actuator/health"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("UP"))
        .andExpect(jsonPath("$.components").doesNotExist());
    mvc.perform(get("/actuator/health/liveness")).andExpect(status().isOk());
  }

  @Test
  public void info_is_public() throws Exception {
    mvc.perform(get("/actuator/info")).andExpect(status().isOk());
  }

  @Test
  public void metrics_and_prometheus_require_authentication() throws Exception {
    mvc.perform(get("/actuator/metrics")).andExpect(status().isUnauthorized());
    mvc.perform(get("/actuator/prometheus")).andExpect(status().isUnauthorized());
  }

  @Test
  public void metrics_are_available_when_authenticated() throws Exception {
    mvc.perform(get("/actuator/metrics").with(user("someone"))).andExpect(status().isOk());
  }

  @Test
  public void unauthorized_cross_origin_response_carries_and_exposes_correlation_id()
      throws Exception {
    mvc.perform(
            get("/actuator/metrics")
                .header("Origin", "http://example.com")
                .header(CorrelationIdFilter.CORRELATION_ID_HEADER, "req-401-abc"))
        .andExpect(status().isUnauthorized())
        .andExpect(header().string(CorrelationIdFilter.CORRELATION_ID_HEADER, "req-401-abc"))
        .andExpect(
            header()
                .string(
                    "Access-Control-Expose-Headers",
                    containsString(CorrelationIdFilter.CORRELATION_ID_HEADER)));
  }
}
