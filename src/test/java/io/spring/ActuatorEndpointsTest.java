package io.spring;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class ActuatorEndpointsTest {

  private final TestRestTemplate restTemplate;

  @Autowired
  public ActuatorEndpointsTest(TestRestTemplate restTemplate) {
    this.restTemplate = restTemplate;
  }

  @Test
  public void health_endpoint_is_accessible_without_jwt_and_hides_details() {
    ResponseEntity<String> response = restTemplate.getForEntity("/actuator/health", String.class);

    assertThat(response.getStatusCode(), is(HttpStatus.OK));
    assertThat(response.getBody(), containsString("\"status\":\"UP\""));
    assertThat(response.getBody(), not(containsString("components")));
  }

  @Test
  public void liveness_probe_is_accessible_without_jwt() {
    ResponseEntity<String> response =
        restTemplate.getForEntity("/actuator/health/liveness", String.class);

    assertThat(response.getStatusCode(), is(HttpStatus.OK));
    assertThat(response.getBody(), containsString("\"status\":\"UP\""));
  }

  @Test
  public void readiness_probe_is_accessible_without_jwt() {
    ResponseEntity<String> response =
        restTemplate.getForEntity("/actuator/health/readiness", String.class);

    assertThat(response.getStatusCode(), is(HttpStatus.OK));
    assertThat(response.getBody(), containsString("\"status\":\"UP\""));
  }

  @Test
  public void info_endpoint_is_accessible_without_jwt() {
    ResponseEntity<String> response = restTemplate.getForEntity("/actuator/info", String.class);

    assertThat(response.getStatusCode(), is(HttpStatus.OK));
  }
}
