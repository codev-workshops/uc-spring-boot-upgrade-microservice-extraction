package io.spring.api;

import static io.restassured.module.mockmvc.RestAssuredMockMvc.given;
import static java.util.Arrays.asList;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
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
import io.spring.application.data.ArticleData;
import io.spring.application.data.ProfileData;
import io.spring.core.article.Article;
import io.spring.core.article.ArticleRepository;
import io.spring.core.article.Tag;
import io.spring.core.bookmark.ArticleBookmark;
import io.spring.core.bookmark.ArticleBookmarkRepository;
import io.spring.core.user.User;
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

@WebMvcTest(ArticleBookmarkApi.class)
@Import({WebSecurityConfig.class, JacksonCustomizations.class})
public class ArticleBookmarkApiTest extends TestWithCurrentUser {
  @Autowired private MockMvc mvc;

  @MockBean private ArticleBookmarkRepository articleBookmarkRepository;

  @MockBean private ArticleRepository articleRepository;

  @MockBean private ArticleQueryService articleQueryService;

  private Article article;
  private ArticleData articleData;
  private User anotherUser;

  @BeforeEach
  public void setUp() throws Exception {
    super.setUp();
    RestAssuredMockMvc.mockMvc(mvc);
    anotherUser = new User("other@test.com", "other", "123", "", "");
    article = new Article("title", "desc", "body", Arrays.asList("java"), anotherUser.getId());
    when(articleRepository.findBySlug(eq(article.getSlug()))).thenReturn(Optional.of(article));
    articleData = articleDataOf(article);
    when(articleQueryService.findBySlug(eq(articleData.getSlug()), eq(user)))
        .thenReturn(Optional.of(articleData));
    when(articleQueryService.findById(eq(article.getId()), eq(user)))
        .thenReturn(Optional.of(articleData));
  }

  private ArticleData articleDataOf(Article a) {
    return new ArticleData(
        a.getId(),
        a.getSlug(),
        a.getTitle(),
        a.getDescription(),
        a.getBody(),
        false,
        0,
        a.getCreatedAt(),
        a.getUpdatedAt(),
        a.getTags().stream().map(Tag::getName).collect(Collectors.toList()),
        new ProfileData(
            anotherUser.getId(),
            anotherUser.getUsername(),
            anotherUser.getBio(),
            anotherUser.getImage(),
            false));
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
  public void should_unbookmark_an_article_success() throws Exception {
    when(articleBookmarkRepository.find(eq(article.getId()), eq(user.getId())))
        .thenReturn(Optional.of(new ArticleBookmark(article.getId(), user.getId())));

    given()
        .header("Authorization", "Token " + token)
        .when()
        .delete("/articles/{slug}/bookmark", article.getSlug())
        .prettyPeek()
        .then()
        .statusCode(200)
        .body("article.id", equalTo(article.getId()));

    verify(articleBookmarkRepository).remove(new ArticleBookmark(article.getId(), user.getId()));
  }

  @Test
  public void should_list_bookmarked_articles_of_current_user() throws Exception {
    Article other =
        new Article("other title", "desc", "body", asList("spring"), anotherUser.getId());
    ArticleData otherData = articleDataOf(other);
    when(articleQueryService.findById(eq(other.getId()), eq(user)))
        .thenReturn(Optional.of(otherData));
    when(articleBookmarkRepository.findArticleIdsByUserId(eq(user.getId())))
        .thenReturn(asList(article.getId(), other.getId()));

    given()
        .header("Authorization", "Token " + token)
        .when()
        .get("/articles/bookmarked")
        .prettyPeek()
        .then()
        .statusCode(200)
        .body("articles", hasSize(2))
        .body("articles.id", containsInAnyOrder(article.getId(), other.getId()))
        .body("articlesCount", equalTo(2));
  }

  @Test
  public void should_get_401_when_bookmark_without_login() throws Exception {
    given().when().post("/articles/{slug}/bookmark", article.getSlug()).then().statusCode(401);
    verify(articleBookmarkRepository, never()).save(any());
  }

  @Test
  public void should_get_401_when_unbookmark_without_login() throws Exception {
    given().when().delete("/articles/{slug}/bookmark", article.getSlug()).then().statusCode(401);
    verify(articleBookmarkRepository, never()).remove(any());
  }

  // WebSecurityConfig permits GET /articles/** anonymously and only carves out
  // GET /articles/feed. GET /articles/bookmarked must be added to the authenticated
  // matchers *before* the GET /articles/** permitAll rule, otherwise this returns 200/500.
  @Test
  public void should_get_401_when_list_bookmarks_without_login() throws Exception {
    given().when().get("/articles/bookmarked").then().statusCode(401);
  }

  // Chosen behavior: bookmarking an already-bookmarked article is rejected with 422 and the
  // standard {"errors": {"<field>": ["<message>"]}} body produced by CustomizeExceptionHandler.
  @Test
  public void should_get_422_when_bookmark_already_bookmarked_article() throws Exception {
    when(articleBookmarkRepository.find(eq(article.getId()), eq(user.getId())))
        .thenReturn(Optional.of(new ArticleBookmark(article.getId(), user.getId())));

    given()
        .header("Authorization", "Token " + token)
        .when()
        .post("/articles/{slug}/bookmark", article.getSlug())
        .prettyPeek()
        .then()
        .statusCode(422)
        .body("errors.article[0]", equalTo("already bookmarked"));

    verify(articleBookmarkRepository, never()).save(any());
  }

  @Test
  public void should_get_404_when_bookmark_unknown_article() throws Exception {
    when(articleRepository.findBySlug(eq("unknown"))).thenReturn(Optional.empty());

    given()
        .header("Authorization", "Token " + token)
        .when()
        .post("/articles/{slug}/bookmark", "unknown")
        .then()
        .statusCode(404);

    // Ensures the 404 comes from ResourceNotFoundException, not from an unmapped route.
    verify(articleRepository).findBySlug(eq("unknown"));
    verify(articleBookmarkRepository, never()).save(any());
  }

  @Test
  public void should_get_404_when_unbookmark_unknown_article() throws Exception {
    when(articleRepository.findBySlug(eq("unknown"))).thenReturn(Optional.empty());

    given()
        .header("Authorization", "Token " + token)
        .when()
        .delete("/articles/{slug}/bookmark", "unknown")
        .then()
        .statusCode(404);

    // Ensures the 404 comes from ResourceNotFoundException, not from an unmapped route.
    verify(articleRepository).findBySlug(eq("unknown"));
    verify(articleBookmarkRepository, never()).remove(any());
  }
}
