package io.spring.api;

import static io.restassured.module.mockmvc.RestAssuredMockMvc.given;
import static io.spring.TestHelper.articleDataFixture;
import static org.hamcrest.core.IsEqual.equalTo;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;

import io.restassured.module.mockmvc.RestAssuredMockMvc;
import io.spring.JacksonCustomizations;
import io.spring.api.security.WebSecurityConfig;
import io.spring.application.ArticleQueryService;
import io.spring.application.data.ArticleData;
import io.spring.application.data.ArticleDataList;
import io.spring.application.data.ArticleStatsData;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest({ArticleStatsApi.class, StatsApi.class})
@Import({WebSecurityConfig.class, JacksonCustomizations.class})
public class ArticleStatsApiTest extends TestWithCurrentUser {
  @Autowired private MockMvc mvc;

  @MockBean private ArticleQueryService articleQueryService;

  @Override
  @BeforeEach
  public void setUp() throws Exception {
    super.setUp();
    RestAssuredMockMvc.mockMvc(mvc);
  }

  @Test
  public void should_get_article_stats_without_token() throws Exception {
    String slug = "test-article";
    ArticleStatsData stats = new ArticleStatsData(42, 10, 3, 5);
    when(articleQueryService.findStatsBySlug(eq(slug))).thenReturn(Optional.of(stats));

    RestAssuredMockMvc.when()
        .get("/articles/{slug}/stats", slug)
        .prettyPeek()
        .then()
        .statusCode(200)
        .body("stats.viewCount", equalTo(42))
        .body("stats.favoritesCount", equalTo(10))
        .body("stats.commentCount", equalTo(3))
        .body("stats.daysSincePublished", equalTo(5));
  }

  @Test
  public void should_get_article_stats_with_token() throws Exception {
    String slug = "test-article";
    ArticleStatsData stats = new ArticleStatsData(7, 2, 1, 0);
    when(articleQueryService.findStatsBySlug(eq(slug))).thenReturn(Optional.of(stats));

    given()
        .header("Authorization", "Token " + token)
        .when()
        .get("/articles/{slug}/stats", slug)
        .prettyPeek()
        .then()
        .statusCode(200)
        .body("stats.viewCount", equalTo(7))
        .body("stats.favoritesCount", equalTo(2))
        .body("stats.commentCount", equalTo(1))
        .body("stats.daysSincePublished", equalTo(0));
  }

  @Test
  public void should_return_404_when_article_stats_not_found() throws Exception {
    when(articleQueryService.findStatsBySlug(eq("no-such-article"))).thenReturn(Optional.empty());

    RestAssuredMockMvc.when()
        .get("/articles/{slug}/stats", "no-such-article")
        .prettyPeek()
        .then()
        .statusCode(404);
  }

  @Test
  public void should_get_trending_articles_without_token() throws Exception {
    List<ArticleData> trending = new ArrayList<>();
    for (int i = 1; i <= 10; i++) {
      trending.add(articleDataFixture(String.valueOf(i), user));
    }
    when(articleQueryService.findTrendingArticles(isNull()))
        .thenReturn(new ArticleDataList(trending, trending.size()));

    RestAssuredMockMvc.when()
        .get("/stats/trending")
        .prettyPeek()
        .then()
        .statusCode(200)
        .body("articlesCount", equalTo(10))
        .body("articles.size()", equalTo(10))
        .body("articles[0].slug", equalTo("title-1"))
        .body("articles[9].slug", equalTo("title-10"));
  }

  @Test
  public void should_get_trending_articles_with_token() throws Exception {
    List<ArticleData> trending = new ArrayList<>();
    trending.add(articleDataFixture("2", user));
    trending.add(articleDataFixture("1", user));
    when(articleQueryService.findTrendingArticles(eq(user)))
        .thenReturn(new ArticleDataList(trending, trending.size()));

    given()
        .header("Authorization", "Token " + token)
        .when()
        .get("/stats/trending")
        .prettyPeek()
        .then()
        .statusCode(200)
        .body("articlesCount", equalTo(2))
        .body("articles.size()", equalTo(2))
        .body("articles[0].slug", equalTo("title-2"))
        .body("articles[1].slug", equalTo("title-1"));
  }

  @Test
  public void should_get_empty_trending_articles_when_no_favorites() throws Exception {
    when(articleQueryService.findTrendingArticles(isNull()))
        .thenReturn(new ArticleDataList(new ArrayList<>(), 0));

    RestAssuredMockMvc.when()
        .get("/stats/trending")
        .prettyPeek()
        .then()
        .statusCode(200)
        .body("articlesCount", equalTo(0))
        .body("articles.size()", equalTo(0));
  }
}
