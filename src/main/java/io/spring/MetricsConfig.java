package io.spring;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingClass;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Fallback registry for when Spring Boot Actuator is not on the classpath to provide one. */
@Configuration
@ConditionalOnMissingClass(
    "org.springframework.boot.actuate.autoconfigure.metrics.MetricsAutoConfiguration")
public class MetricsConfig {
  @Bean
  public MeterRegistry meterRegistry() {
    return new SimpleMeterRegistry();
  }
}
