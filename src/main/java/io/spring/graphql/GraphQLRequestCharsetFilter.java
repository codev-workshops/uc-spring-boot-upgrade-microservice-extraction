package io.spring.graphql;

import com.netflix.graphql.dgs.webmvc.autoconfigure.DgsWebMvcConfigurationProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Enumeration;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.UrlPathHelper;

/**
 * DGS 5+ decodes raw {@code application/graphql} bodies as UTF-8 regardless of the declared
 * charset. Re-encode bodies sent to the GraphQL endpoint that are declared in another charset to
 * UTF-8 so they are read as the client sent them. Other routes are never buffered.
 */
@Component
public class GraphQLRequestCharsetFilter extends OncePerRequestFilter {
  static final MediaType APPLICATION_GRAPHQL = MediaType.parseMediaType("application/graphql");
  private static final UrlPathHelper URL_PATH_HELPER = new UrlPathHelper();

  private final String graphqlPath;

  @Autowired
  public GraphQLRequestCharsetFilter(
      ObjectProvider<DgsWebMvcConfigurationProperties> dgsProperties) {
    this(dgsProperties.getIfAvailable(DgsWebMvcConfigurationProperties::new));
  }

  GraphQLRequestCharsetFilter(DgsWebMvcConfigurationProperties dgsProperties) {
    this.graphqlPath = dgsProperties.getPath();
  }

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    String path = URL_PATH_HELPER.getLookupPathForRequest(request);
    return !path.equals(graphqlPath) && !path.equals(graphqlPath + "/");
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    Charset charset = nonUtf8GraphQLCharset(request.getContentType());
    if (charset == null) {
      filterChain.doFilter(request, response);
      return;
    }
    String body = StreamUtils.copyToString(request.getInputStream(), charset);
    MediaType utf8Type =
        new MediaType(MediaType.parseMediaType(request.getContentType()), StandardCharsets.UTF_8);
    filterChain.doFilter(
        new Utf8BodyRequest(request, body.getBytes(StandardCharsets.UTF_8), utf8Type.toString()),
        response);
  }

  private static Charset nonUtf8GraphQLCharset(String contentType) {
    if (contentType == null) {
      return null;
    }
    try {
      MediaType mediaType = MediaType.parseMediaType(contentType);
      Charset charset = mediaType.getCharset();
      if (!APPLICATION_GRAPHQL.includes(mediaType)
          || charset == null
          || StandardCharsets.UTF_8.equals(charset)) {
        return null;
      }
      return charset;
    } catch (IllegalArgumentException e) {
      return null;
    }
  }

  private static class Utf8BodyRequest extends HttpServletRequestWrapper {
    private final byte[] body;
    private final String contentType;

    Utf8BodyRequest(HttpServletRequest request, byte[] body, String contentType) {
      super(request);
      this.body = body;
      this.contentType = contentType;
    }

    @Override
    public ServletInputStream getInputStream() {
      ByteArrayInputStream in = new ByteArrayInputStream(body);
      return new ServletInputStream() {
        @Override
        public boolean isFinished() {
          return in.available() == 0;
        }

        @Override
        public boolean isReady() {
          return true;
        }

        @Override
        public void setReadListener(ReadListener readListener) {
          throw new UnsupportedOperationException();
        }

        @Override
        public int read() {
          return in.read();
        }

        @Override
        public int read(byte[] b, int off, int len) {
          return in.read(b, off, len);
        }
      };
    }

    @Override
    public BufferedReader getReader() {
      return new BufferedReader(
          new InputStreamReader(new ByteArrayInputStream(body), StandardCharsets.UTF_8));
    }

    @Override
    public String getCharacterEncoding() {
      return StandardCharsets.UTF_8.name();
    }

    @Override
    public String getContentType() {
      return contentType;
    }

    @Override
    public int getContentLength() {
      return body.length;
    }

    @Override
    public long getContentLengthLong() {
      return body.length;
    }

    @Override
    public String getHeader(String name) {
      if (HttpHeaders.CONTENT_TYPE.equalsIgnoreCase(name)) {
        return contentType;
      }
      if (HttpHeaders.CONTENT_LENGTH.equalsIgnoreCase(name)) {
        return String.valueOf(body.length);
      }
      return super.getHeader(name);
    }

    @Override
    public Enumeration<String> getHeaders(String name) {
      if (HttpHeaders.CONTENT_TYPE.equalsIgnoreCase(name)
          || HttpHeaders.CONTENT_LENGTH.equalsIgnoreCase(name)) {
        return Collections.enumeration(Collections.singletonList(getHeader(name)));
      }
      return super.getHeaders(name);
    }
  }
}
