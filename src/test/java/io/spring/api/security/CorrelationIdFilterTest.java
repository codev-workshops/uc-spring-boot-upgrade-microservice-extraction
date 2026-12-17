package io.spring.api.security;

import static io.spring.api.security.CorrelationIdFilter.CORRELATION_ID_HEADER;
import static io.spring.api.security.CorrelationIdFilter.CORRELATION_ID_MDC_KEY;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

public class CorrelationIdFilterTest {
  private final CorrelationIdFilter filter = new CorrelationIdFilter();

  private String runWithHeader(String header, AtomicReference<String> mdcDuringChain)
      throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest();
    if (header != null) {
      request.addHeader(CORRELATION_ID_HEADER, header);
    }
    MockHttpServletResponse response = new MockHttpServletResponse();
    FilterChain chain = (req, res) -> mdcDuringChain.set(MDC.get(CORRELATION_ID_MDC_KEY));
    filter.doFilter(request, response, chain);
    return response.getHeader(CORRELATION_ID_HEADER);
  }

  @Test
  public void should_echo_valid_correlation_id() throws Exception {
    AtomicReference<String> mdc = new AtomicReference<>();
    assertEquals("abc-123", runWithHeader("abc-123", mdc));
    assertEquals("abc-123", mdc.get());
    assertNull(MDC.get(CORRELATION_ID_MDC_KEY));
  }

  @Test
  public void should_generate_uuid_when_header_missing() throws Exception {
    AtomicReference<String> mdc = new AtomicReference<>();
    String id = runWithHeader(null, mdc);
    assertDoesNotThrow(() -> UUID.fromString(id));
    assertEquals(id, mdc.get());
  }

  @Test
  public void should_replace_invalid_correlation_id() throws Exception {
    AtomicReference<String> mdc = new AtomicReference<>();
    String id = runWithHeader("bad value\r\ninjected", mdc);
    assertNotEquals("bad value\r\ninjected", id);
    assertDoesNotThrow(() -> UUID.fromString(id));
    assertEquals(id, mdc.get());
  }

  @Test
  public void should_clear_mdc_when_chain_throws() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader(CORRELATION_ID_HEADER, "abc-123");
    FilterChain chain =
        (req, res) -> {
          throw new ServletException("boom");
        };
    assertThrows(
        ServletException.class,
        () -> filter.doFilter(request, new MockHttpServletResponse(), chain));
    assertNull(MDC.get(CORRELATION_ID_MDC_KEY));
  }
}
