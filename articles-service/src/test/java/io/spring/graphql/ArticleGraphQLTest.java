package io.spring.graphql;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.jayway.jsonpath.DocumentContext;
import com.netflix.graphql.dgs.DgsQueryExecutor;
import graphql.GraphQLError;
import io.spring.core.article.Article;
import io.spring.core.article.ArticleRepository;
import io.spring.core.favorite.ArticleFavoriteRepository;
import io.spring.core.user.CurrentUser;
import io.spring.infrastructure.client.UserProfile;
import io.spring.infrastructure.client.UserServiceClient;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import reactor.core.publisher.Mono;

@SpringBootTest
public class ArticleGraphQLTest {
  private static final String ARTICLE_FIELDS =
      "slug title description body tagList favorited favoritesCount createdAt updatedAt"
          + " author { username bio image following }";

  @Autowired private DgsQueryExecutor dgs;
  @Autowired private ArticleRepository articleRepository;
  @Autowired private ArticleFavoriteRepository articleFavoriteRepository;

  @MockBean private UserServiceClient userServiceClient;

  private CurrentUser author;
  private CurrentUser reader;

  @DynamicPropertySource
  static void properties(DynamicPropertyRegistry registry) {
    registry.add(
        "spring.datasource.url", () -> "jdbc:sqlite:build/graphql-" + UUID.randomUUID() + ".db");
  }

  @BeforeEach
  public void setUp() {
    author = new CurrentUser(UUID.randomUUID().toString(), "author" + System.nanoTime());
    reader = new CurrentUser(UUID.randomUUID().toString(), "reader" + System.nanoTime());
    when(userServiceClient.findProfiles(anyCollection(), any()))
        .thenAnswer(
            invocation -> {
              List<String> ids = new java.util.ArrayList<>(invocation.getArgument(0));
              List<UserProfile> profiles = new java.util.ArrayList<>();
              if (ids.contains(author.getId())) {
                profiles.add(
                    new UserProfile(
                        author.getId(),
                        author.getUsername(),
                        "bio",
                        "img",
                        reader.getId().equals(invocation.getArgument(1))));
              }
              return Mono.just(profiles);
            });
    when(userServiceClient.findFollowedUserIds(anyString()))
        .thenReturn(Mono.just(Collections.emptyList()));
    when(userServiceClient.findFollowedUserIds(eq(reader.getId())))
        .thenReturn(Mono.just(Collections.singletonList(author.getId())));
    when(userServiceClient.findByUsername(anyString())).thenReturn(Mono.empty());
    when(userServiceClient.findByUsername(eq(author.getUsername())))
        .thenReturn(
            Mono.just(new UserProfile(author.getId(), author.getUsername(), "", "", false)));
    when(userServiceClient.findByUsername(eq(reader.getUsername())))
        .thenReturn(
            Mono.just(new UserProfile(reader.getId(), reader.getUsername(), "", "", false)));
  }

  @AfterEach
  public void tearDown() {
    SecurityContextHolder.clearContext();
  }

  private void loginAs(CurrentUser user) {
    SecurityContextHolder.getContext()
        .setAuthentication(
            new UsernamePasswordAuthenticationToken(user, "jwt", Collections.emptyList()));
  }

  private Article saveArticle(String title, String... tags) {
    Article article = new Article(title, "desc", "body", Arrays.asList(tags), author.getId());
    articleRepository.save(article);
    return article;
  }

  private List<GraphQLError> errors(String query, Map<String, Object> variables) {
    return dgs.execute(query, variables).getErrors();
  }

  private DocumentContext execute(String query, Map<String, Object> variables) {
    return dgs.executeAndGetDocumentContext(query, variables);
  }

  @Test
  public void should_create_update_favorite_and_delete_article() {
    loginAs(author);
    Map<String, Object> input = new HashMap<>();
    input.put("title", "GraphQL " + UUID.randomUUID());
    input.put("description", "desc");
    input.put("body", "body");
    input.put("tagList", Arrays.asList("graphql", "dgs"));
    DocumentContext created =
        execute(
            "mutation($input: CreateArticleInput!) { createArticle(input: $input) { article { "
                + ARTICLE_FIELDS
                + " } } }",
            Collections.singletonMap("input", input));
    String slug = created.read("data.createArticle.article.slug");
    assertEquals(author.getUsername(), created.read("data.createArticle.article.author.username"));
    assertEquals(2, created.<List<String>>read("data.createArticle.article.tagList").size());

    Map<String, Object> updateVars = new HashMap<>();
    updateVars.put("slug", slug);
    updateVars.put("changes", Collections.singletonMap("body", "new body"));
    DocumentContext updated =
        execute(
            "mutation($slug: String!, $changes: UpdateArticleInput!) {"
                + " updateArticle(slug: $slug, changes: $changes) { article { body } } }",
            updateVars);
    assertEquals("new body", updated.read("data.updateArticle.article.body"));

    loginAs(reader);
    Map<String, Object> slugVar = Collections.singletonMap("slug", slug);
    DocumentContext favorited =
        execute(
            "mutation($slug: String!) { favoriteArticle(slug: $slug) { article {"
                + " favorited favoritesCount author { following } } } }",
            slugVar);
    assertTrue(favorited.<Boolean>read("data.favoriteArticle.article.favorited"));
    assertEquals(1, favorited.<Integer>read("data.favoriteArticle.article.favoritesCount"));
    assertTrue(favorited.<Boolean>read("data.favoriteArticle.article.author.following"));

    DocumentContext unfavorited =
        execute(
            "mutation($slug: String!) { unfavoriteArticle(slug: $slug) { article {"
                + " favorited favoritesCount } } }",
            slugVar);
    assertFalse(unfavorited.<Boolean>read("data.unfavoriteArticle.article.favorited"));

    assertFalse(
        errors("mutation($slug: String!) { deleteArticle(slug: $slug) { success } }", slugVar)
            .isEmpty());
    Map<String, Object> forbiddenUpdate = new HashMap<>(updateVars);
    assertFalse(
        errors(
                "mutation($slug: String!, $changes: UpdateArticleInput!) {"
                    + " updateArticle(slug: $slug, changes: $changes) { article { body } } }",
                forbiddenUpdate)
            .isEmpty());

    loginAs(author);
    DocumentContext deleted =
        execute("mutation($slug: String!) { deleteArticle(slug: $slug) { success } }", slugVar);
    assertTrue(deleted.<Boolean>read("data.deleteArticle.success"));
    assertFalse(articleRepository.findBySlug(slug).isPresent());
  }

  @Test
  public void should_reject_mutations_without_login() {
    Map<String, Object> input = new HashMap<>();
    input.put("title", "anon");
    input.put("description", "desc");
    input.put("body", "body");
    assertFalse(
        errors(
                "mutation($input: CreateArticleInput!) { createArticle(input: $input) { article {"
                    + " slug } } }",
                Collections.singletonMap("input", input))
            .isEmpty());
  }

  @Test
  public void should_reject_invalid_article_input() {
    loginAs(author);
    Map<String, Object> input = new HashMap<>();
    input.put("title", "");
    input.put("description", "desc");
    input.put("body", "body");
    assertFalse(
        errors(
                "mutation($input: CreateArticleInput!) { createArticle(input: $input) { article {"
                    + " slug } } }",
                Collections.singletonMap("input", input))
            .isEmpty());
  }

  @Test
  public void should_query_article_by_slug_and_tags() {
    Article article = saveArticle("Query " + UUID.randomUUID(), "querytag");

    DocumentContext result =
        execute(
            "query($slug: String!) { article(slug: $slug) { " + ARTICLE_FIELDS + " } tags }",
            Collections.singletonMap("slug", article.getSlug()));

    assertEquals(article.getTitle(), result.read("data.article.title"));
    assertEquals("bio", result.read("data.article.author.bio"));
    assertTrue(result.<List<String>>read("data.tags").contains("querytag"));
  }

  @Test
  public void should_page_articles_with_filters() {
    String tag = "page" + System.nanoTime();
    Article first = saveArticle("First " + UUID.randomUUID(), tag);
    saveArticle("Second " + UUID.randomUUID(), tag);
    articleFavoriteRepository.save(
        new io.spring.core.favorite.ArticleFavorite(first.getId(), reader.getId()));

    DocumentContext page =
        execute(
            "query($tag: String) { articles(first: 1, withTag: $tag) { edges { cursor node {"
                + " slug } } pageInfo { hasNextPage endCursor startCursor } } }",
            Collections.singletonMap("tag", tag));
    assertEquals(1, page.<List<?>>read("data.articles.edges").size());
    assertTrue(page.<Boolean>read("data.articles.pageInfo.hasNextPage"));

    Map<String, Object> nextVars = new HashMap<>();
    nextVars.put("tag", tag);
    nextVars.put("after", page.read("data.articles.pageInfo.endCursor"));
    DocumentContext next =
        execute(
            "query($tag: String, $after: String) { articles(first: 5, after: $after, withTag:"
                + " $tag) { edges { node { slug } } pageInfo { hasNextPage } } }",
            nextVars);
    assertEquals(1, next.<List<?>>read("data.articles.edges").size());

    DocumentContext last =
        execute(
            "query($tag: String) { articles(last: 5, withTag: $tag) { edges { node { slug } } }"
                + " }",
            Collections.singletonMap("tag", tag));
    assertEquals(2, last.<List<?>>read("data.articles.edges").size());

    DocumentContext byAuthor =
        execute(
            "query($author: String) { articles(first: 50, authoredBy: $author) { edges { node {"
                + " slug } } } }",
            Collections.singletonMap("author", author.getUsername()));
    assertTrue(byAuthor.<List<?>>read("data.articles.edges").size() >= 2);

    DocumentContext byFavorite =
        execute(
            "query($user: String) { articles(first: 10, favoritedBy: $user) { edges { node {"
                + " slug } } } }",
            Collections.singletonMap("user", reader.getUsername()));
    assertEquals(first.getSlug(), byFavorite.read("data.articles.edges[0].node.slug"));

    DocumentContext unknownAuthor =
        execute(
            "query { articles(first: 10, authoredBy: \"ghost\") { edges { node { slug } } } }",
            Collections.emptyMap());
    assertTrue(unknownAuthor.<List<?>>read("data.articles.edges").isEmpty());
  }

  @Test
  public void should_return_feed_for_followed_authors() {
    Article article = saveArticle("Feed " + UUID.randomUUID(), "feed");
    loginAs(reader);

    DocumentContext feed =
        execute(
            "query { feed(first: 50) { edges { node { slug author { following } } } pageInfo {"
                + " hasNextPage } } }",
            Collections.emptyMap());
    List<String> slugs = feed.read("data.feed.edges[*].node.slug");
    assertTrue(slugs.contains(article.getSlug()));
    assertTrue(feed.<Boolean>read("data.feed.edges[0].node.author.following"));

    DocumentContext previous =
        execute("query { feed(last: 50) { edges { node { slug } } } }", Collections.emptyMap());
    assertTrue(
        previous.<List<String>>read("data.feed.edges[*].node.slug").contains(article.getSlug()));
  }

  @Test
  public void should_require_login_for_feed() {
    assertFalse(
        errors("query { feed(first: 10) { edges { node { slug } } } }", Collections.emptyMap())
            .isEmpty());
    assertFalse(
        errors("query { articles { edges { cursor } } }", Collections.emptyMap()).isEmpty());
    assertFalse(errors("query { feed { edges { cursor } } }", Collections.emptyMap()).isEmpty());
  }
}
