package io.spring;

import io.micrometer.core.instrument.MeterRegistry;
import io.spring.infrastructure.mybatis.SlowSqlLoggingInterceptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.annotation.EnableTransactionManagement;

@Configuration
@EnableTransactionManagement
public class MyBatisConfig {

  @Bean
  public SlowSqlLoggingInterceptor slowSqlLoggingInterceptor(
      @Value("${app.sql.slow-query-threshold-ms:100}") long slowQueryThresholdMs,
      ObjectProvider<MeterRegistry> meterRegistryProvider) {
    return new SlowSqlLoggingInterceptor(
        slowQueryThresholdMs, meterRegistryProvider.getIfAvailable());
  }
}
