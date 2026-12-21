package io.spring.loadtest;

import static io.gatling.javaapi.core.CoreDsl.*;
import static io.gatling.javaapi.http.HttpDsl.*;

import io.gatling.javaapi.core.ScenarioBuilder;
import io.gatling.javaapi.core.Simulation;
import io.gatling.javaapi.http.HttpProtocolBuilder;
import java.time.Duration;

public class RealWorldLoadSimulation extends Simulation {

  private static final String BASE_URL = System.getProperty("baseUrl", "http://localhost:8080");
  private static final double TARGET_USERS_PER_SEC =
      Double.parseDouble(System.getProperty("targetUsersPerSec", "10"));
  private static final long RAMP_UP_SECONDS =
      Long.parseLong(System.getProperty("rampUpSeconds", "30"));
  private static final long STEADY_STATE_SECONDS =
      Long.parseLong(System.getProperty("steadyStateSeconds", "60"));
  private static final long RAMP_DOWN_SECONDS =
      Long.parseLong(System.getProperty("rampDownSeconds", "30"));
  private static final String LOGIN_EMAIL = System.getProperty("loginEmail", "john@example.com");
  private static final String LOGIN_PASSWORD = System.getProperty("loginPassword", "password123");
  private static final String PROFILE_USERNAME = System.getProperty("profileUsername", "johndoe");

  private final HttpProtocolBuilder httpProtocol =
      http.baseUrl(BASE_URL).acceptHeader("application/json").contentTypeHeader("application/json");

  private final ScenarioBuilder userJourney =
      scenario("RealWorld Core API Load Profile")
          .exec(
              http("POST /users/login")
                  .post("/users/login")
                  .body(
                      StringBody(
                          "{\"user\":{\"email\":\""
                              + LOGIN_EMAIL
                              + "\",\"password\":\""
                              + LOGIN_PASSWORD
                              + "\"}}"))
                  .check(status().is(200))
                  .check(jsonPath("$.user.token").saveAs("authToken")))
          .pause(Duration.ofMillis(200))
          .exec(http("GET /articles").get("/articles").check(status().is(200)))
          .pause(Duration.ofMillis(200))
          .exec(
              http("GET /articles/feed")
                  .get("/articles/feed")
                  .header("Authorization", "Token #{authToken}")
                  .check(status().is(200)))
          .pause(Duration.ofMillis(200))
          .exec(http("GET /tags").get("/tags").check(status().is(200)))
          .pause(Duration.ofMillis(200))
          .exec(
              http("GET /profiles/{username}")
                  .get("/profiles/" + PROFILE_USERNAME)
                  .check(status().is(200)));

  {
    setUp(
            userJourney.injectOpen(
                // Stage 1: Ramp-up from 0 to target load
                rampUsersPerSec(0.0)
                    .to(TARGET_USERS_PER_SEC)
                    .during(Duration.ofSeconds(RAMP_UP_SECONDS)),
                // Stage 2: Steady state holding target load
                constantUsersPerSec(TARGET_USERS_PER_SEC)
                    .during(Duration.ofSeconds(STEADY_STATE_SECONDS)),
                // Stage 3: Ramp-down from target load back to 0
                rampUsersPerSec(TARGET_USERS_PER_SEC)
                    .to(0.0)
                    .during(Duration.ofSeconds(RAMP_DOWN_SECONDS))))
        .protocols(httpProtocol)
        .assertions(
            global().failedRequests().percent().lt(1.0),
            global().responseTime().percentile3().lt(1000));
  }
}
