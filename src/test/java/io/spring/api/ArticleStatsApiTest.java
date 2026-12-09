package io.spring.api;

import static io.restassured.module.mockmvc.RestAssuredMockMvc.given;
import static org.hamcrest.core.IsEqual.equalTo;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import io.restassured.module.mockmvc.RestAssuredMockMvc;
import io.spring.JacksonCustomizations;
import io.spring.api.security.WebSecurityConfig;
import io.spring.application.ArticleStatsQueryService;
import io.spring.application.data.ArticleStatsData;
import io.spring.core.article.Article;
import io.spring.core.article.ArticleRepository;
import java.util.Arrays;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ArticleStatsApi.class)
@Import({WebSecurityConfig.class, JacksonCustomizations.class})
public class ArticleStatsApiTest extends TestWithCurrentUser {
  @Autowired private MockMvc mvc;

  @MockBean private ArticleRepository articleRepository;

  @MockBean private ArticleStatsQueryService articleStatsQueryService;

  @Override
  @BeforeEach
  public void setUp() throws Exception {
    super.setUp();
    RestAssuredMockMvc.mockMvc(mvc);
  }

  @Test
  public void should_get_article_stats_success() {
    Article article = new Article("Stats Title", "desc", "body", Arrays.asList("java"), "user-1");
    ArticleStatsData statsData =
        new ArticleStatsData(article.getId(), article.getSlug(), article.getTitle(), 15, 4, 3, 5);

    when(articleRepository.findBySlug(eq(article.getSlug()))).thenReturn(Optional.of(article));
    when(articleStatsQueryService.getStatsForArticle(eq(article))).thenReturn(statsData);

    given()
        .when()
        .get("/articles/{slug}/stats", article.getSlug())
        .then()
        .statusCode(200)
        .body("stats.articleId", equalTo(article.getId()))
        .body("stats.slug", equalTo(article.getSlug()))
        .body("stats.viewCount", equalTo(15))
        .body("stats.favoriteCount", equalTo(4))
        .body("stats.commentCount", equalTo(3))
        .body("stats.daysSincePublished", equalTo(5));
  }

  @Test
  public void should_return_404_for_unknown_slug() {
    when(articleRepository.findBySlug(eq("unknown-slug"))).thenReturn(Optional.empty());

    given().when().get("/articles/{slug}/stats", "unknown-slug").then().statusCode(404);
  }
}
