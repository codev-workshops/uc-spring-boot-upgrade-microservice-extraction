package io.spring.api;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.actuate.health.HealthEndpointGroup;
import org.springframework.boot.actuate.health.HealthEndpointGroups;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
public class ActuatorHealthApiTest {

  private final MockMvc mockMvc;
  private final HealthEndpointGroups healthEndpointGroups;

  @Autowired
  public ActuatorHealthApiTest(MockMvc mockMvc, HealthEndpointGroups healthEndpointGroups) {
    this.mockMvc = mockMvc;
    this.healthEndpointGroups = healthEndpointGroups;
  }

  @Test
  public void should_return_up_for_health_endpoint_without_auth() throws Exception {
    mockMvc
        .perform(get("/actuator/health"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status", equalTo("UP")))
        .andExpect(jsonPath("$.components").doesNotExist());
  }

  @Test
  public void should_return_up_for_liveness_probe_without_auth() throws Exception {
    mockMvc
        .perform(get("/actuator/health/liveness"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status", equalTo("UP")));
  }

  @Test
  public void should_return_up_for_readiness_probe_without_auth() throws Exception {
    mockMvc
        .perform(get("/actuator/health/readiness"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status", equalTo("UP")));
  }

  @Test
  public void should_include_db_health_indicator_in_readiness_group() {
    HealthEndpointGroup readiness = healthEndpointGroups.get("readiness");
    assertTrue(readiness != null && readiness.isMember("db"));
    assertTrue(readiness.isMember("readinessState"));
  }

  @Test
  public void should_return_ok_for_info_endpoint_without_auth() throws Exception {
    mockMvc
        .perform(get("/actuator/info"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", notNullValue()));
  }
}
