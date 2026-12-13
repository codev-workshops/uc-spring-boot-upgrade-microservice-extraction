package io.spring.infrastructure.observability;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Component;

@Component
public class UserMetrics {

  private final Counter registeredCounter;
  private final Counter updatedCounter;
  private final Counter loginSuccessCounter;
  private final Counter loginFailureCounter;
  private final Counter followedCounter;
  private final Counter unfollowedCounter;

  private final Timer registerTimer;
  private final Timer updateTimer;
  private final Timer loginTimer;

  public UserMetrics(MeterRegistry meterRegistry) {
    this.registeredCounter =
        Counter.builder("users.registered")
            .description("Total number of registered users")
            .register(meterRegistry);
    this.updatedCounter =
        Counter.builder("users.updated")
            .description("Total number of user profile updates")
            .register(meterRegistry);
    this.loginSuccessCounter =
        Counter.builder("users.login.attempts")
            .description("Total number of user login attempts")
            .tag("outcome", "success")
            .register(meterRegistry);
    this.loginFailureCounter =
        Counter.builder("users.login.attempts")
            .description("Total number of user login attempts")
            .tag("outcome", "failure")
            .register(meterRegistry);
    this.followedCounter =
        Counter.builder("users.followed")
            .description("Total number of user follow operations")
            .register(meterRegistry);
    this.unfollowedCounter =
        Counter.builder("users.unfollowed")
            .description("Total number of user unfollow operations")
            .register(meterRegistry);

    this.registerTimer =
        Timer.builder("users.operation.duration")
            .description("Duration of user operations")
            .tag("operation", "register")
            .register(meterRegistry);
    this.updateTimer =
        Timer.builder("users.operation.duration")
            .description("Duration of user operations")
            .tag("operation", "update")
            .register(meterRegistry);
    this.loginTimer =
        Timer.builder("users.operation.duration")
            .description("Duration of user operations")
            .tag("operation", "login")
            .register(meterRegistry);
  }

  public void recordUserRegistered(long durationNanos) {
    registeredCounter.increment();
    registerTimer.record(durationNanos, TimeUnit.NANOSECONDS);
  }

  public void recordUserUpdated(long durationNanos) {
    updatedCounter.increment();
    updateTimer.record(durationNanos, TimeUnit.NANOSECONDS);
  }

  public void recordLoginSuccess(long durationNanos) {
    loginSuccessCounter.increment();
    loginTimer.record(durationNanos, TimeUnit.NANOSECONDS);
  }

  public void recordLoginFailure(long durationNanos) {
    loginFailureCounter.increment();
    loginTimer.record(durationNanos, TimeUnit.NANOSECONDS);
  }

  public void recordUserFollowed() {
    followedCounter.increment();
  }

  public void recordUserUnfollowed() {
    unfollowedCounter.increment();
  }
}
