package io.spring.api;

import static io.restassured.module.mockmvc.RestAssuredMockMvc.given;
import static io.spring.TestHelper.articleDataFixture;
import static java.util.Arrays.asList;
import static org.hamcrest.core.IsEqual.equalTo;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.restassured.module.mockmvc.RestAssuredMockMvc;
import io.spring.JacksonCustomizations;
import io.spring.api.security.WebSecurityConfig;
import io.spring.application.ArticleQueryService;
import io.spring.application.Page;
import io.spring.application.article.ArticleCommandService;
import io.spring.application.data.ArticleData;
import io.spring.application.data.ArticleDataList;
import io.spring.application.data.ProfileData;
import io.spring.core.article.Article;
import io.spring.core.article.ArticleRepository;
import io.spring.core.article.Tag;
import io.spring.core.bookmark.ArticleBookmark;
import io.spring.core.bookmark.ArticleBookmarkRepository;
import io.spring.core.user.User;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Optional;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest({ArticleBookmarkApi.class, ArticlesApi.class})
@Import({WebSecurityConfig.class, JacksonCustomizations.class})
public class ArticleBookmarkApiTest extends TestWithCurrentUser {
  @Autowired private MockMvc mvc;

  @MockBean private ArticleBookmarkRepository articleBookmarkRepository;

  @MockBean private ArticleRepository articleRepository;

  @MockBean private ArticleQueryService articleQueryService;

  @MockBean private ArticleCommandService articleCommandService;

  private Article article;

  @BeforeEach
  public void setUp() throws Exception {
    super.setUp();
    RestAssuredMockMvc.mockMvc(mvc);
    User anotherUser = new User("other@test.com", "other", "123", "", "");
    article = new Article("title", "desc", "body", Arrays.asList("java"), anotherUser.getId());
    when(articleRepository.findBySlug(eq(article.getSlug()))).thenReturn(Optional.of(article));
    ArticleData articleData =
        new ArticleData(
            article.getId(),
            article.getSlug(),
            article.getTitle(),
            article.getDescription(),
            article.getBody(),
            true,
            1,
            article.getCreatedAt(),
            article.getUpdatedAt(),
            article.getTags().stream().map(Tag::getName).collect(Collectors.toList()),
            new ProfileData(
                anotherUser.getId(),
                anotherUser.getUsername(),
                anotherUser.getBio(),
                anotherUser.getImage(),
                false));
    when(articleQueryService.findBySlug(eq(articleData.getSlug()), eq(user)))
        .thenReturn(Optional.of(articleData));
  }

  @Test
  public void should_bookmark_an_article_success() throws Exception {
    given()
        .header("Authorization", "Token " + token)
        .when()
        .post("/articles/{slug}/bookmark", article.getSlug())
        .prettyPeek()
        .then()
        .statusCode(200)
        .body("article.id", equalTo(article.getId()));

    verify(articleBookmarkRepository).save(any());
  }

  @Test
  public void should_get_401_when_bookmark_without_login() throws Exception {
    RestAssuredMockMvc.when()
        .post("/articles/{slug}/bookmark", article.getSlug())
        .prettyPeek()
        .then()
        .statusCode(401);
  }

  @Test
  public void should_return_404_when_bookmark_nonexistent_article() throws Exception {
    given()
        .header("Authorization", "Token " + token)
        .when()
        .post("/articles/{slug}/bookmark", "no-such-article")
        .prettyPeek()
        .then()
        .statusCode(404);

    verify(articleRepository).findBySlug(eq("no-such-article"));
  }

  @Test
  public void should_leave_duplicate_bookmarks_to_the_repository() throws Exception {
    when(articleBookmarkRepository.find(eq(article.getId()), eq(user.getId())))
        .thenReturn(Optional.of(new ArticleBookmark(article.getId(), user.getId())));
    given()
        .header("Authorization", "Token " + token)
        .when()
        .post("/articles/{slug}/bookmark", article.getSlug())
        .prettyPeek()
        .then()
        .statusCode(200)
        .body("article.id", equalTo(article.getId()));

    verify(articleBookmarkRepository).save(any());
  }

  @Test
  public void should_unbookmark_an_article_success() throws Exception {
    ArticleBookmark bookmark = new ArticleBookmark(article.getId(), user.getId());
    when(articleBookmarkRepository.find(eq(article.getId()), eq(user.getId())))
        .thenReturn(Optional.of(bookmark));
    given()
        .header("Authorization", "Token " + token)
        .when()
        .delete("/articles/{slug}/bookmark", article.getSlug())
        .prettyPeek()
        .then()
        .statusCode(200)
        .body("article.id", equalTo(article.getId()));

    verify(articleBookmarkRepository).remove(bookmark);
  }

  @Test
  public void should_get_401_when_unbookmark_without_login() throws Exception {
    RestAssuredMockMvc.when()
        .delete("/articles/{slug}/bookmark", article.getSlug())
        .prettyPeek()
        .then()
        .statusCode(401);
  }

  @Test
  public void should_return_404_when_unbookmark_nonexistent_article() throws Exception {
    given()
        .header("Authorization", "Token " + token)
        .when()
        .delete("/articles/{slug}/bookmark", "no-such-article")
        .prettyPeek()
        .then()
        .statusCode(404);

    verify(articleRepository).findBySlug(eq("no-such-article"));
  }

  @Test
  public void should_unbookmark_idempotently_when_article_is_not_bookmarked() throws Exception {
    given()
        .header("Authorization", "Token " + token)
        .when()
        .delete("/articles/{slug}/bookmark", article.getSlug())
        .prettyPeek()
        .then()
        .statusCode(200)
        .body("article.id", equalTo(article.getId()));

    verify(articleBookmarkRepository, never()).remove(any());
  }

  @Test
  public void should_get_bookmarked_articles_success() throws Exception {
    ArticleDataList articleDataList =
        new ArticleDataList(
            asList(articleDataFixture("1", user), articleDataFixture("2", user)), 2);
    when(articleQueryService.findBookmarkedArticles(eq(user), eq(new Page(0, 20))))
        .thenReturn(articleDataList);

    given()
        .header("Authorization", "Token " + token)
        .when()
        .get("/articles/bookmarked")
        .prettyPeek()
        .then()
        .statusCode(200)
        .body("articlesCount", equalTo(2))
        .body("articles.size()", equalTo(2))
        .body("articles[0].slug", equalTo("title-1"));
  }

  @Test
  public void should_get_bookmarked_articles_with_pagination() throws Exception {
    ArticleDataList articleDataList = new ArticleDataList(asList(articleDataFixture("1", user)), 1);
    when(articleQueryService.findBookmarkedArticles(eq(user), eq(new Page(10, 5))))
        .thenReturn(articleDataList);

    given()
        .header("Authorization", "Token " + token)
        .when()
        .get("/articles/bookmarked?offset=10&limit=5")
        .prettyPeek()
        .then()
        .statusCode(200)
        .body("articlesCount", equalTo(1));
  }

  @Test
  public void should_get_empty_list_when_no_bookmarked_articles() throws Exception {
    when(articleQueryService.findBookmarkedArticles(eq(user), eq(new Page(0, 20))))
        .thenReturn(new ArticleDataList(new ArrayList<>(), 0));

    given()
        .header("Authorization", "Token " + token)
        .when()
        .get("/articles/bookmarked")
        .prettyPeek()
        .then()
        .statusCode(200)
        .body("articlesCount", equalTo(0))
        .body("articles.size()", equalTo(0));
  }

  @Test
  public void should_get_401_when_list_bookmarked_without_login() throws Exception {
    RestAssuredMockMvc.when().get("/articles/bookmarked").prettyPeek().then().statusCode(401);
  }
}
