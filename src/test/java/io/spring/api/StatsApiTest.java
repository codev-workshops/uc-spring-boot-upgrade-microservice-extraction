package io.spring.api;

import static io.restassured.module.mockmvc.RestAssuredMockMvc.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.lessThanOrEqualTo;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import io.restassured.module.mockmvc.RestAssuredMockMvc;
import io.spring.JacksonCustomizations;
import io.spring.api.security.WebSecurityConfig;
import io.spring.application.ArticleStatsQueryService;
import io.spring.application.data.TrendingArticleData;
import java.util.Arrays;
import java.util.List;
import org.joda.time.DateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(StatsApi.class)
@Import({WebSecurityConfig.class, JacksonCustomizations.class})
public class StatsApiTest extends TestWithCurrentUser {
  @Autowired private MockMvc mvc;

  @MockBean private ArticleStatsQueryService articleStatsQueryService;

  @Override
  @BeforeEach
  public void setUp() throws Exception {
    super.setUp();
    RestAssuredMockMvc.mockMvc(mvc);
  }

  @Test
  public void should_get_trending_articles_ordered_by_favorite_count_desc() {
    List<TrendingArticleData> trending =
        Arrays.asList(
            new TrendingArticleData("a1", "top-article", "Top Article", 10),
            new TrendingArticleData("a2", "second-article", "Second Article", 5),
            new TrendingArticleData("a3", "third-article", "Third Article", 2));

    when(articleStatsQueryService.findTrending(any(DateTime.class))).thenReturn(trending);

    given()
        .when()
        .get("/stats/trending")
        .then()
        .statusCode(200)
        .body("trending", hasSize(lessThanOrEqualTo(10)))
        .body("trending", hasSize(3))
        .body("trending[0].slug", equalTo("top-article"))
        .body("trending[0].favoriteCount", equalTo(10))
        .body("trending[0]", not(hasKey("viewCount")))
        .body("trending[0]", not(hasKey("commentCount")))
        .body("trending[0]", not(hasKey("daysSincePublished")))
        .body("trending[1].slug", equalTo("second-article"))
        .body("trending[1].favoriteCount", equalTo(5))
        .body("trending[2].slug", equalTo("third-article"))
        .body("trending[2].favoriteCount", equalTo(2));
  }
}
