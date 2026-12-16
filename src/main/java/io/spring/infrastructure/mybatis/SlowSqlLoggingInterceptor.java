package io.spring.infrastructure.mybatis;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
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
public class SlowSqlLoggingInterceptor implements Interceptor {
  private static final Logger log = LoggerFactory.getLogger(SlowSqlLoggingInterceptor.class);

  private final long slowQueryThresholdMs;
  private final MeterRegistry meterRegistry;

  public SlowSqlLoggingInterceptor(long slowQueryThresholdMs, MeterRegistry meterRegistry) {
    this.slowQueryThresholdMs = slowQueryThresholdMs;
    this.meterRegistry = meterRegistry;
  }

  @Override
  public Object intercept(Invocation invocation) throws Throwable {
    long startNanos = System.nanoTime();
    try {
      return invocation.proceed();
    } finally {
      long elapsedNanos = System.nanoTime() - startNanos;
      long elapsedMs = TimeUnit.NANOSECONDS.toMillis(elapsedNanos);
      MappedStatement mappedStatement = (MappedStatement) invocation.getArgs()[0];
      String statementId = mappedStatement.getId();
      boolean isSlow = elapsedMs >= slowQueryThresholdMs;

      if (meterRegistry != null) {
        Timer.builder("mybatis.sql.execution")
            .tag("statement", shortStatementId(statementId))
            .tag("slow", String.valueOf(isSlow))
            .register(meterRegistry)
            .record(elapsedNanos, TimeUnit.NANOSECONDS);
      }

      if (isSlow) {
        String sql = extractSql(mappedStatement, invocation.getArgs());
        log.warn("Slow SQL [{} ms] statement={} sql={}", elapsedMs, statementId, sql);
      } else if (log.isDebugEnabled()) {
        log.debug("SQL [{} ms] statement={}", elapsedMs, statementId);
      }
    }
  }

  private String shortStatementId(String statementId) {
    int lastDot = statementId.lastIndexOf('.');
    if (lastDot <= 0) {
      return statementId;
    }
    int prevDot = statementId.lastIndexOf('.', lastDot - 1);
    return prevDot > 0 ? statementId.substring(prevDot + 1) : statementId;
  }

  private String extractSql(MappedStatement mappedStatement, Object[] args) {
    try {
      BoundSql boundSql =
          args.length >= 6 && args[5] instanceof BoundSql
              ? (BoundSql) args[5]
              : mappedStatement.getBoundSql(args[1]);
      return boundSql.getSql().replaceAll("\\s+", " ").trim();
    } catch (Exception e) {
      return "<unavailable>";
    }
  }
}
