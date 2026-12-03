package io.spring.api.internal;

import static io.restassured.module.mockmvc.RestAssuredMockMvc.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import io.restassured.module.mockmvc.RestAssuredMockMvc;
import io.spring.JacksonCustomizations;
import io.spring.api.security.InternalApiTokenFilter;
import io.spring.api.security.WebSecurityConfig;
import io.spring.application.article.ArticleLookupService;
import io.spring.core.article.Article;
import io.spring.core.service.JwtService;
import java.util.Collections;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(value = InternalArticlesApi.class, properties = "internal.token=secret-token")
@Import({WebSecurityConfig.class, JacksonCustomizations.class})
public class InternalArticlesApiTest {
  @Autowired private MockMvc mvc;

  @MockBean private ArticleLookupService articleLookupService;

  @MockBean private JwtService jwtService;

  @BeforeEach
  public void setUp() {
    RestAssuredMockMvc.mockMvc(mvc);
  }

  @Test
  public void should_report_existing_article() {
    Article article = new Article("Hello", "desc", "body", Collections.emptyList(), "u1");
    when(articleLookupService.findBySlug(eq("hello"))).thenReturn(Optional.of(article));

    given()
        .header(InternalApiTokenFilter.HEADER, "secret-token")
        .queryParam("slug", "hello")
        .when()
        .get("/internal/v1/articles/exists")
        .then()
        .statusCode(200)
        .body("exists", equalTo(true))
        .body("id", equalTo(article.getId()))
        .body("slug", equalTo("hello"));
  }

  @Test
  public void should_report_missing_article() {
    when(articleLookupService.findBySlug(eq("nope"))).thenReturn(Optional.empty());

    given()
        .header(InternalApiTokenFilter.HEADER, "secret-token")
        .queryParam("slug", "nope")
        .when()
        .get("/internal/v1/articles/exists")
        .then()
        .statusCode(200)
        .body("exists", equalTo(false))
        .body("id", nullValue());
  }

  @Test
  public void should_reject_missing_service_token() {
    given()
        .queryParam("slug", "hello")
        .when()
        .get("/internal/v1/articles/exists")
        .then()
        .statusCode(401);
  }

  @Test
  public void should_reject_wrong_service_token() {
    given()
        .header(InternalApiTokenFilter.HEADER, "secret-tokex")
        .queryParam("slug", "hello")
        .when()
        .get("/internal/v1/articles/exists")
        .then()
        .statusCode(401);
  }
}
