package io.spring.perf;

import static io.gatling.javaapi.core.CoreDsl.atOnceUsers;
import static io.gatling.javaapi.core.CoreDsl.rampUsers;
import static io.gatling.javaapi.http.HttpDsl.http;

import io.gatling.javaapi.core.OpenInjectionStep;
import io.gatling.javaapi.http.HttpProtocolBuilder;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Load profile and target shared by every simulation, overridable with system properties passed to
 * Gradle, e.g. {@code ./gradlew gatlingRun -DbaseUrl=http://host:8080 -Dusers=20 -Dduration=1m}.
 *
 * <p>Profile: {@code warmupUsers} virtual users arrive over {@code warmupDuration}, the remaining
 * {@code users - warmupUsers} over {@code rampDuration}; each user then keeps looping its scenario
 * (with {@code pause} think time between requests) until {@code duration} of sustained load at the
 * full user count has elapsed, so the test holds a closed population of {@code users} concurrent
 * users for the steady-state window.
 */
final class PerfConfig {

  static final String BASE_URL = System.getProperty("baseUrl", "http://localhost:8080");
  static final int USERS = Integer.getInteger("users", 100);
  static final int WARMUP_USERS = Math.min(Integer.getInteger("warmupUsers", 10), USERS);
  static final Duration WARMUP_DURATION = duration("warmupDuration", "30s");
  static final Duration RAMP_DURATION = duration("rampDuration", "2m");
  static final Duration STEADY_DURATION = duration("duration", "5m");
  static final Duration PAUSE = duration("pause", "1s");

  static final Duration TOTAL_DURATION = WARMUP_DURATION.plus(RAMP_DURATION).plus(STEADY_DURATION);
  static final Duration MAX_DURATION = TOTAL_DURATION.plus(Duration.ofMinutes(2));

  private static final AtomicLong END_NANOS = new AtomicLong();

  private PerfConfig() {}

  static HttpProtocolBuilder httpProtocol() {
    return http.baseUrl(BASE_URL)
        .acceptHeader("application/json")
        .contentTypeHeader("application/json")
        .userAgentHeader("gatling-perf");
  }

  static List<OpenInjectionStep> injection() {
    List<OpenInjectionStep> steps = new ArrayList<>();
    steps.add(ramp(WARMUP_USERS, WARMUP_DURATION));
    if (USERS > WARMUP_USERS) {
      steps.add(ramp(USERS - WARMUP_USERS, RAMP_DURATION));
    }
    return steps;
  }

  /** Gatling's ramp starts no users over a sub-second duration, so start those all at once. */
  private static OpenInjectionStep ramp(int users, Duration duration) {
    return duration.compareTo(Duration.ofSeconds(1)) < 0
        ? atOnceUsers(users)
        : rampUsers(users).during(duration);
  }

  /**
   * Time left until the end of the steady-state window, counted from the first virtual user's first
   * call (i.e. injection start, not class loading); virtual users loop until then.
   */
  /** True until warmup + ramp + steady duration has elapsed since the first virtual user asked. */
  static boolean running() {
    long now = System.nanoTime();
    END_NANOS.compareAndSet(0, now + TOTAL_DURATION.toNanos());
    return now - END_NANOS.get() < 0;
  }

  /**
   * Accepts {@code 300} (seconds), {@code 30s}, {@code 2m}, {@code 1h}, {@code 500ms} or ISO-8601.
   */
  static Duration duration(String property, String defaultValue) {
    String value = System.getProperty(property, defaultValue).trim().toLowerCase(Locale.ROOT);
    if (value.startsWith("pt")) {
      return Duration.parse(value);
    }
    if (value.endsWith("ms")) {
      return Duration.ofMillis(Long.parseLong(value.substring(0, value.length() - 2)));
    }
    long amount = Long.parseLong(value.replaceAll("[smh]$", ""));
    return switch (value.charAt(value.length() - 1)) {
      case 'm' -> Duration.ofMinutes(amount);
      case 'h' -> Duration.ofHours(amount);
      default -> Duration.ofSeconds(amount);
    };
  }
}
