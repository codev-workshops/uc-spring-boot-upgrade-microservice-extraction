package io.spring.infrastructure.observability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.LoggingEvent;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import net.logstash.logback.encoder.LogstashEncoder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

public class CorrelationIdFilterTest {

  private final CorrelationIdFilter filter = new CorrelationIdFilter();

  @AfterEach
  public void tearDown() {
    MDC.clear();
  }

  @Test
  public void should_generate_correlation_id_when_header_missing() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/articles");
    MockHttpServletResponse response = new MockHttpServletResponse();
    AtomicReference<String> mdcCorrelationId = new AtomicReference<>();
    AtomicReference<String> mdcMethod = new AtomicReference<>();
    AtomicReference<String> mdcUri = new AtomicReference<>();

    FilterChain chain =
        (req, res) -> {
          mdcCorrelationId.set(MDC.get(CorrelationIdFilter.CORRELATION_ID_MDC_KEY));
          mdcMethod.set(MDC.get(CorrelationIdFilter.REQUEST_METHOD_MDC_KEY));
          mdcUri.set(MDC.get(CorrelationIdFilter.REQUEST_URI_MDC_KEY));
        };

    filter.doFilter(request, response, chain);

    assertNotNull(mdcCorrelationId.get());
    assertFalse(mdcCorrelationId.get().isEmpty());
    assertEquals(
        mdcCorrelationId.get(), response.getHeader(CorrelationIdFilter.CORRELATION_ID_HEADER));
    assertEquals("GET", mdcMethod.get());
    assertEquals("/articles", mdcUri.get());
    assertNull(MDC.get(CorrelationIdFilter.CORRELATION_ID_MDC_KEY));
  }

  @Test
  public void should_propagate_incoming_correlation_id_header() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/users");
    request.addHeader(CorrelationIdFilter.CORRELATION_ID_HEADER, "  req-trace-123  ");
    MockHttpServletResponse response = new MockHttpServletResponse();
    AtomicReference<String> mdcCorrelationId = new AtomicReference<>();

    FilterChain chain =
        (req, res) -> mdcCorrelationId.set(MDC.get(CorrelationIdFilter.CORRELATION_ID_MDC_KEY));

    filter.doFilter(request, response, chain);

    assertEquals("req-trace-123", mdcCorrelationId.get());
    assertEquals("req-trace-123", response.getHeader(CorrelationIdFilter.CORRELATION_ID_HEADER));
    assertNull(MDC.get(CorrelationIdFilter.CORRELATION_ID_MDC_KEY));
  }

  @Test
  public void should_clear_mdc_when_downstream_throws() {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/articles");
    MockHttpServletResponse response = new MockHttpServletResponse();

    FilterChain failingChain =
        (req, res) -> {
          throw new ServletException("boom");
        };

    assertThrows(ServletException.class, () -> filter.doFilter(request, response, failingChain));
    assertNull(MDC.get(CorrelationIdFilter.CORRELATION_ID_MDC_KEY));
    assertNull(MDC.get(CorrelationIdFilter.REQUEST_METHOD_MDC_KEY));
    assertNull(MDC.get(CorrelationIdFilter.REQUEST_URI_MDC_KEY));
  }

  @Test
  public void should_encode_structured_json_log_with_mdc_correlation_id() throws Exception {
    LoggerContext context = new LoggerContext();
    LogstashEncoder encoder = new LogstashEncoder();
    encoder.setContext(context);
    encoder.setCustomFields("{\"application\":\"realworld-conduit\"}");
    encoder.start();

    MDC.put(CorrelationIdFilter.CORRELATION_ID_MDC_KEY, "corr-json-456");
    Logger logger = context.getLogger("io.spring.test");
    LoggingEvent event =
        new LoggingEvent("io.spring.test", logger, Level.INFO, "test event", null, null);
    byte[] encoded = encoder.encode(event);
    encoder.stop();

    String json = new String(encoded, StandardCharsets.UTF_8);
    JsonNode node = new ObjectMapper().readTree(json);
    assertEquals("test event", node.get("message").asText());
    assertEquals("INFO", node.get("level").asText());
    assertEquals("corr-json-456", node.get("correlationId").asText());
    assertEquals("realworld-conduit", node.get("application").asText());
    assertTrue(node.has("@timestamp"));
  }
}
