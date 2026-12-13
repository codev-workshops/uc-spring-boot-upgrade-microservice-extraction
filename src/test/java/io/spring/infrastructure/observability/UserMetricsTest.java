package io.spring.infrastructure.observability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class UserMetricsTest {

  private SimpleMeterRegistry meterRegistry;
  private UserMetrics userMetrics;

  @BeforeEach
  public void setUp() {
    meterRegistry = new SimpleMeterRegistry();
    userMetrics = new UserMetrics(meterRegistry);
  }

  @Test
  public void should_record_user_operation_counters_and_timers() {
    userMetrics.recordUserRegistered(1_000_000L);
    userMetrics.recordUserUpdated(2_000_000L);
    userMetrics.recordLoginSuccess(3_000_000L);
    userMetrics.recordLoginFailure(4_000_000L);
    userMetrics.recordUserFollowed();
    userMetrics.recordUserUnfollowed();

    assertCounter("users.registered", 1.0);
    assertCounter("users.updated", 1.0);
    assertCounter("users.followed", 1.0);
    assertCounter("users.unfollowed", 1.0);

    Counter loginSuccess =
        meterRegistry.find("users.login.attempts").tag("outcome", "success").counter();
    assertNotNull(loginSuccess);
    assertEquals(1.0, loginSuccess.count());

    Counter loginFailure =
        meterRegistry.find("users.login.attempts").tag("outcome", "failure").counter();
    assertNotNull(loginFailure);
    assertEquals(1.0, loginFailure.count());

    assertTimerCount("register", 1L);
    assertTimerCount("update", 1L);
    assertTimerCount("login", 2L);
  }

  private void assertCounter(String name, double expected) {
    Counter counter = meterRegistry.find(name).counter();
    assertNotNull(counter, "Expected counter " + name);
    assertEquals(expected, counter.count());
  }

  private void assertTimerCount(String operation, long expectedCount) {
    Timer timer =
        meterRegistry.find("users.operation.duration").tag("operation", operation).timer();
    assertNotNull(timer, "Expected timer for operation " + operation);
    assertEquals(expectedCount, timer.count());
  }
}
