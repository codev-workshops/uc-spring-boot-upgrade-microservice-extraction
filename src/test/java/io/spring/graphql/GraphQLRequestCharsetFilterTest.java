package io.spring.graphql;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import javax.servlet.ServletRequest;
import javax.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.util.StreamUtils;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
public class GraphQLRequestCharsetFilterTest {
  private static final String LATIN1_GRAPHQL = "application/graphql;charset=ISO-8859-1";

  @Autowired private MockMvc mvc;

  private final GraphQLRequestCharsetFilter filter = new GraphQLRequestCharsetFilter("/graphql");

  private ServletRequest filter(MockHttpServletRequest request) throws Exception {
    AtomicReference<ServletRequest> seen = new AtomicReference<>();
    filter.doFilter(request, new MockHttpServletResponse(), (req, res) -> seen.set(req));
    return seen.get();
  }

  @Test
  public void should_reencode_non_utf8_graphql_body_as_utf8() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/graphql");
    request.setContentType(LATIN1_GRAPHQL);
    request.setContent(
        "{ profile(username: \"jos\u00e9\") }".getBytes(StandardCharsets.ISO_8859_1));

    HttpServletRequest filtered = (HttpServletRequest) filter(request);

    byte[] expected = "{ profile(username: \"jos\u00e9\") }".getBytes(StandardCharsets.UTF_8);
    assertEquals(
        "{ profile(username: \"jos\u00e9\") }",
        StreamUtils.copyToString(filtered.getInputStream(), StandardCharsets.UTF_8));
    assertEquals("application/graphql;charset=UTF-8", filtered.getContentType());
    assertEquals("application/graphql;charset=UTF-8", filtered.getHeader("Content-Type"));
    assertEquals(String.valueOf(expected.length), filtered.getHeader("Content-Length"));
    assertEquals(expected.length, filtered.getContentLength());
    assertEquals("UTF-8", filtered.getCharacterEncoding());
  }

  @Test
  public void should_pass_through_utf8_json_and_charsetless_requests() throws Exception {
    for (String contentType :
        new String[] {
          "application/graphql;charset=UTF-8",
          "application/graphql",
          "application/json;charset=ISO-8859-1",
          "not a media type",
          null
        }) {
      MockHttpServletRequest request = new MockHttpServletRequest("POST", "/graphql");
      request.setContentType(contentType);
      request.setContent("{}".getBytes(StandardCharsets.UTF_8));
      assertSame(request, filter(request), String.valueOf(contentType));
    }
  }

  @Test
  public void should_not_buffer_requests_outside_the_graphql_endpoint() throws Exception {
    String[][] cases = {{"POST", "/users"}, {"POST", "/graphiql"}, {"PUT", "/graphql-x"}};
    for (String[] c : cases) {
      MockHttpServletRequest request = new MockHttpServletRequest(c[0], c[1]);
      request.setContentType(LATIN1_GRAPHQL);
      request.setContent("{ tags }".getBytes(StandardCharsets.ISO_8859_1));
      assertSame(request, filter(request), c[0] + " " + c[1]);
    }
  }

  @Test
  public void should_reencode_any_method_and_servlet_mapped_graphql_endpoint() throws Exception {
    MockHttpServletRequest put = new MockHttpServletRequest("PUT", "/graphql");
    put.setContentType(LATIN1_GRAPHQL);
    put.setContent("{ tags }".getBytes(StandardCharsets.ISO_8859_1));
    assertEquals("UTF-8", filter(put).getCharacterEncoding());

    MockHttpServletRequest prefixed = new MockHttpServletRequest("POST", "/api/graphql");
    prefixed.setServletPath("/api");
    prefixed.setPathInfo("/graphql");
    prefixed.setContentType(LATIN1_GRAPHQL);
    prefixed.setContent("{ tags }".getBytes(StandardCharsets.ISO_8859_1));
    assertEquals("UTF-8", filter(prefixed).getCharacterEncoding());
  }

  @Test
  public void should_store_latin1_graphql_mutation_text_unchanged() throws Exception {
    String mutation =
        "mutation { createUser(input: {email: \"charset-filter@example.com\","
            + " username: \"jos\u00e9-caf\u00e9\", password: \"secret123\"})"
            + " { ... on UserPayload { user { username } } } }";
    mvc.perform(
            post("/graphql")
                .contentType(LATIN1_GRAPHQL)
                .content(mutation.getBytes(StandardCharsets.ISO_8859_1)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.createUser.user.username").value("jos\u00e9-caf\u00e9"));
  }
}
