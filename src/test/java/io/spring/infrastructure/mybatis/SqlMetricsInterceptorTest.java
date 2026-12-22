package io.spring.infrastructure.mybatis;

import static org.mockito.Mockito.mock;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import org.apache.ibatis.builder.StaticSqlSource;
import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.mapping.SqlCommandType;
import org.apache.ibatis.plugin.Invocation;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class SqlMetricsInterceptorTest {

  @Test
  public void records_a_timer_per_statement_even_when_the_statement_fails() throws Throwable {
    SimpleMeterRegistry registry = new SimpleMeterRegistry();
    SqlMetricsInterceptor interceptor = new SqlMetricsInterceptor(registry, Duration.ZERO);
    Configuration configuration = new Configuration();
    MappedStatement statement =
        new MappedStatement.Builder(
                configuration,
                "io.spring.application.readservice.ArticleReadService.countArticle",
                new StaticSqlSource(configuration, "select 1"),
                SqlCommandType.SELECT)
            .build();
    Executor executor = mock(Executor.class);
    Invocation invocation =
        new Invocation(
            executor,
            Executor.class.getMethod("update", MappedStatement.class, Object.class),
            new Object[] {statement, null});

    interceptor.intercept(invocation);
    Invocation failing =
        new Invocation(
            new Object(),
            Executor.class.getMethod("update", MappedStatement.class, Object.class),
            new Object[] {statement, null});
    Assertions.assertThrows(Exception.class, () -> interceptor.intercept(failing));

    Assertions.assertEquals(
        2,
        registry
            .get(SqlMetricsInterceptor.METRIC_NAME)
            .tag("statement", "ArticleReadService.countArticle")
            .timer()
            .count());
  }

  @Test
  public void shortens_statement_ids_to_type_and_method() {
    Assertions.assertEquals(
        "ArticleReadService.findById",
        SqlMetricsInterceptor.statementName(
            "io.spring.application.readservice.ArticleReadService.findById"));
    Assertions.assertEquals("findById", SqlMetricsInterceptor.statementName("findById"));
  }
}
