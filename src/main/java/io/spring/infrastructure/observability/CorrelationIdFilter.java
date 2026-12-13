package io.spring.infrastructure.observability;

import java.io.IOException;
import java.util.UUID;
import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdFilter extends OncePerRequestFilter {

  public static final String CORRELATION_ID_HEADER = "X-Correlation-ID";
  public static final String CORRELATION_ID_MDC_KEY = "correlationId";
  public static final String REQUEST_METHOD_MDC_KEY = "requestMethod";
  public static final String REQUEST_URI_MDC_KEY = "requestUri";

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    String correlationId = resolveCorrelationId(request);
    MDC.put(CORRELATION_ID_MDC_KEY, correlationId);
    MDC.put(REQUEST_METHOD_MDC_KEY, request.getMethod());
    MDC.put(REQUEST_URI_MDC_KEY, request.getRequestURI());
    response.setHeader(CORRELATION_ID_HEADER, correlationId);
    try {
      filterChain.doFilter(request, response);
    } finally {
      MDC.remove(CORRELATION_ID_MDC_KEY);
      MDC.remove(REQUEST_METHOD_MDC_KEY);
      MDC.remove(REQUEST_URI_MDC_KEY);
    }
  }

  private String resolveCorrelationId(HttpServletRequest request) {
    String incoming = request.getHeader(CORRELATION_ID_HEADER);
    if (incoming != null && !incoming.trim().isEmpty()) {
      return incoming.trim();
    }
    return UUID.randomUUID().toString();
  }
}
