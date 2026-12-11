package io.spring.infrastructure.mybatis;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.apache.ibatis.cache.CacheKey;
import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.plugin.Interceptor;
import org.apache.ibatis.plugin.Intercepts;
import org.apache.ibatis.plugin.Invocation;
import org.apache.ibatis.plugin.Signature;
import org.apache.ibatis.session.ResultHandler;
import org.apache.ibatis.session.RowBounds;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Times every MyBatis statement as {@code mybatis.statement} and logs slow ones at WARN. */
@Component
@Intercepts({
  @Signature(
      type = Executor.class,
      method = "query",
      args = {MappedStatement.class, Object.class, RowBounds.class, ResultHandler.class}),
  @Signature(
      type = Executor.class,
      method = "query",
      args = {
        MappedStatement.class,
        Object.class,
        RowBounds.class,
        ResultHandler.class,
        CacheKey.class,
        BoundSql.class
      }),
  @Signature(
      type = Executor.class,
      method = "update",
      args = {MappedStatement.class, Object.class})
})
public class SqlMetricsInterceptor implements Interceptor {
  static final String METRIC_NAME = "mybatis.statement";
  private static final Logger log = LoggerFactory.getLogger(SqlMetricsInterceptor.class);

  private final MeterRegistry meterRegistry;
  private final Duration slowQueryThreshold;

  public SqlMetricsInterceptor(
      MeterRegistry meterRegistry,
      @Value("${sql.slow-query-threshold:200ms}") Duration slowQueryThreshold) {
    this.meterRegistry = meterRegistry;
    this.slowQueryThreshold = slowQueryThreshold;
  }

  @Override
  public Object intercept(Invocation invocation) throws Throwable {
    MappedStatement statement = (MappedStatement) invocation.getArgs()[0];
    long start = System.nanoTime();
    try {
      return invocation.proceed();
    } finally {
      long elapsed = System.nanoTime() - start;
      String statementName = statementName(statement.getId());
      Timer.builder(METRIC_NAME)
          .description("MyBatis statement execution time")
          .tag("statement", statementName)
          .register(meterRegistry)
          .record(elapsed, TimeUnit.NANOSECONDS);
      if (elapsed >= slowQueryThreshold.toNanos()) {
        log.warn(
            "Slow SQL statement {} took {} ms",
            statementName,
            TimeUnit.NANOSECONDS.toMillis(elapsed));
      }
    }
  }

  /**
   * {@code io.spring.application.readservice.ArticleReadService.findById} -> {@code
   * ArticleReadService.findById}.
   */
  static String statementName(String statementId) {
    int methodDot = statementId.lastIndexOf('.');
    int typeDot = methodDot > 0 ? statementId.lastIndexOf('.', methodDot - 1) : -1;
    return statementId.substring(typeDot + 1);
  }
}
