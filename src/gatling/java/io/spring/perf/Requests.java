package io.spring.perf;

import static io.gatling.javaapi.core.CoreDsl.StringBody;
import static io.gatling.javaapi.core.CoreDsl.csv;
import static io.gatling.javaapi.core.CoreDsl.exec;
import static io.gatling.javaapi.core.CoreDsl.feed;
import static io.gatling.javaapi.core.CoreDsl.jmesPath;
import static io.gatling.javaapi.core.CoreDsl.repeat;
import static io.gatling.javaapi.http.HttpDsl.http;
import static io.gatling.javaapi.http.HttpDsl.status;

import io.gatling.javaapi.core.ChainBuilder;
import io.gatling.javaapi.core.FeederBuilder;
import io.gatling.javaapi.http.HttpRequestActionBuilder;
import java.time.Duration;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import java.util.stream.Stream;

/** REST and GraphQL request builders shared by the simulations. */
final class Requests {

  static final String PASSWORD = "password123";
  static final String HEAVY_FEED_USER = "johndoe";
  static final int FOLLOWS_PER_USER = 5;

  // Rows from perf/seed-large-dataset.sql (perf-article-N, perfuserN, perftagN).
  static final FeederBuilder<String> SEED_ARTICLES = csv("data/seed-articles.csv").random();
  static final FeederBuilder<String> SEED_USERS = csv("data/seed-users.csv").random();
  static final FeederBuilder<String> SEED_TAGS = csv("data/seed-tags.csv").random();

  /** A fresh account per virtual user, so runs never collide with each other or the seed data. */
  static final Iterator<Map<String, Object>> NEW_USERS =
      Stream.generate(
              (Supplier<Map<String, Object>>)
                  () -> {
                    String id = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
                    return Map.of("newUsername", "gl" + id, "newEmail", "gl" + id + "@perf.test");
                  })
          .iterator();

  private Requests() {}

  // ---------------------------------------------------------------- think time

  static ChainBuilder think() {
    if (PerfConfig.PAUSE.isZero()) {
      return exec(session -> session);
    }
    Duration half = PerfConfig.PAUSE.dividedBy(2);
    return exec(session -> session).pause(half, PerfConfig.PAUSE.plus(half));
  }

  /** Runs the steps in order with think time between them. */
  static ChainBuilder steps(ChainBuilder... steps) {
    ChainBuilder chain = steps[0];
    for (int i = 1; i < steps.length; i++) {
      chain = chain.exec(think()).exec(steps[i]);
    }
    return chain;
  }

  static ChainBuilder newOffset() {
    return exec(session -> session.set("offset", ThreadLocalRandom.current().nextInt(0, 500) * 20));
  }

  static ChainBuilder newTitle() {
    return exec(session -> session.set("title", "Gatling " + UUID.randomUUID()));
  }

  // ---------------------------------------------------------------- REST

  static HttpRequestActionBuilder authed(HttpRequestActionBuilder request) {
    return request.header("Authorization", "Token #{token}");
  }

  /** POST /users with a unique account, then POST /users/login saving {@code user.token}. */
  static ChainBuilder restRegisterAndLogin() {
    return feed(NEW_USERS)
        .exec(
            http("POST /users")
                .post("/users")
                .body(
                    StringBody(
                        "{\"user\":{\"username\":\"#{newUsername}\",\"email\":\"#{newEmail}\","
                            + "\"password\":\""
                            + PASSWORD
                            + "\"}}"))
                .check(status().is(201)))
        .exec(
            http("POST /users/login")
                .post("/users/login")
                .body(
                    StringBody(
                        "{\"user\":{\"email\":\"#{newEmail}\",\"password\":\"" + PASSWORD + "\"}}"))
                .check(status().is(200), jmesPath("user.token").saveAs("token")));
  }

  /** Follows a few seeded authors so GET /articles/feed has rows to page through. */
  static ChainBuilder restFollowSeedUsers() {
    return repeat(FOLLOWS_PER_USER)
        .on(
            feed(SEED_USERS)
                .exec(
                    authed(
                        http("POST /profiles/{username}/follow")
                            .post("/profiles/#{username}/follow")
                            .check(status().is(200)))));
  }

  static ChainBuilder listArticles() {
    return exec(
        authed(
            http("GET /articles")
                .get("/articles")
                .queryParam("limit", 20)
                .check(status().is(200), jmesPath("articlesCount").exists())));
  }

  static ChainBuilder listArticlesByTag() {
    return feed(SEED_TAGS)
        .exec(
            authed(
                http("GET /articles?tag")
                    .get("/articles")
                    .queryParam("tag", "#{tag}")
                    .queryParam("limit", 20)
                    .check(status().is(200))));
  }

  static ChainBuilder listArticlesByAuthor() {
    return feed(SEED_USERS)
        .exec(
            authed(
                http("GET /articles?author")
                    .get("/articles")
                    .queryParam("author", "#{username}")
                    .queryParam("limit", 20)
                    .check(status().is(200))));
  }

  static ChainBuilder listArticlesFavoritedBy() {
    return feed(SEED_USERS)
        .exec(
            authed(
                http("GET /articles?favorited")
                    .get("/articles")
                    .queryParam("favorited", "#{username}")
                    .queryParam("limit", 20)
                    .check(status().is(200))));
  }

  static ChainBuilder listArticlesWithOffset() {
    return newOffset()
        .exec(
            authed(
                http("GET /articles?offset")
                    .get("/articles")
                    .queryParam("offset", "#{offset}")
                    .queryParam("limit", 20)
                    .check(status().is(200))));
  }

  static ChainBuilder articleFeed() {
    return exec(
        authed(
            http("GET /articles/feed")
                .get("/articles/feed")
                .queryParam("limit", 20)
                .check(status().is(200), jmesPath("articlesCount").exists())));
  }

  static ChainBuilder getSeedArticle() {
    return feed(SEED_ARTICLES)
        .exec(
            authed(
                http("GET /articles/{slug}")
                    .get("/articles/#{slug}")
                    .check(status().is(200), jmesPath("article.slug").isEL("#{slug}"))));
  }

  static ChainBuilder tags() {
    return exec(authed(http("GET /tags").get("/tags").check(status().is(200))));
  }

  static ChainBuilder createArticle() {
    return newTitle()
        .feed(SEED_TAGS)
        .exec(
            authed(
                http("POST /articles")
                    .post("/articles")
                    .body(
                        StringBody(
                            "{\"article\":{\"title\":\"#{title}\",\"description\":\"load test\","
                                + "\"body\":\"Created by Gatling.\",\"tagList\":[\"#{tag}\"]}}"))
                    .check(status().is(200), jmesPath("article.slug").saveAs("newSlug"))));
  }

  static ChainBuilder getNewArticle() {
    return exec(
        authed(
            http("GET /articles/{slug}")
                .get("/articles/#{newSlug}")
                .check(status().is(200), jmesPath("article.slug").isEL("#{newSlug}"))));
  }

  static ChainBuilder updateArticle() {
    return exec(
        authed(
            http("PUT /articles/{slug}")
                .put("/articles/#{newSlug}")
                .body(
                    StringBody(
                        "{\"article\":{\"description\":\"updated\",\"body\":\"Updated body.\"}}"))
                .check(status().is(200))));
  }

  static ChainBuilder commentOn(String slugExpression) {
    return exec(
        authed(
            http("POST /articles/{slug}/comments")
                .post("/articles/" + slugExpression + "/comments")
                .body(StringBody("{\"comment\":{\"body\":\"Gatling comment\"}}"))
                .check(status().is(201), jmesPath("comment.id").exists())));
  }

  static ChainBuilder getComments(String slugExpression) {
    return exec(
        authed(
            http("GET /articles/{slug}/comments")
                .get("/articles/" + slugExpression + "/comments")
                .check(status().is(200), jmesPath("comments").exists())));
  }

  static ChainBuilder deleteArticle() {
    return exec(
        authed(
            http("DELETE /articles/{slug}")
                .delete("/articles/#{newSlug}")
                .check(status().is(204))));
  }

  // ---------------------------------------------------------------- GraphQL

  /**
   * POST /graphql with a {@code {"query", "variables"}} body. {@code query} must not contain double
   * quotes; {@code variablesJson} is a JSON object that may use Gatling EL such as {@code #{slug}}.
   */
  static HttpRequestActionBuilder anonymousGraphql(
      String name, String query, String variablesJson) {
    return http(name)
        .post("/graphql")
        .body(StringBody("{\"query\":\"" + query + "\",\"variables\":" + variablesJson + "}"))
        .check(status().is(200), jmesPath("errors").notExists());
  }

  /** {@link #anonymousGraphql} with the virtual user's {@code Authorization: Token} header. */
  static HttpRequestActionBuilder graphql(String name, String query, String variablesJson) {
    return authed(anonymousGraphql(name, query, variablesJson));
  }

  static ChainBuilder gqlRegisterAndLogin() {
    return feed(NEW_USERS)
        .exec(
            anonymousGraphql(
                    "gql createUser",
                    "mutation CreateUser($input: CreateUserInput) { createUser(input: $input) {"
                        + " ... on UserPayload { user { username } } ... on Error { message } } }",
                    "{\"input\":{\"username\":\"#{newUsername}\",\"email\":\"#{newEmail}\","
                        + "\"password\":\""
                        + PASSWORD
                        + "\"}}")
                .check(jmesPath("data.createUser.user.username").isEL("#{newUsername}")))
        .exec(
            anonymousGraphql(
                    "gql login",
                    "mutation Login($email: String!, $password: String!) {"
                        + " login(email: $email, password: $password) { user { token } } }",
                    "{\"email\":\"#{newEmail}\",\"password\":\"" + PASSWORD + "\"}")
                .check(jmesPath("data.login.user.token").saveAs("token")));
  }

  static ChainBuilder gqlFollowSeedUsers() {
    return repeat(FOLLOWS_PER_USER)
        .on(
            feed(SEED_USERS)
                .exec(
                    graphql(
                        "gql followUser",
                        "mutation Follow($username: String!) { followUser(username: $username) {"
                            + " profile { username following } } }",
                        "{\"username\":\"#{username}\"}")));
  }

  static ChainBuilder gqlArticles() {
    return exec(
        graphql(
                "gql articles",
                "query Articles($first: Int) { articles(first: $first) { edges { node { slug title"
                    + " favoritesCount tagList author { username } } } pageInfo { hasNextPage"
                    + " endCursor } } }",
                "{\"first\":20}")
            .check(jmesPath("data.articles.edges[0].node.slug").exists()));
  }

  static ChainBuilder gqlFeed() {
    return exec(
        graphql(
                "gql feed",
                "query Feed($first: Int) { feed(first: $first) { edges { node { slug title author {"
                    + " username } } } pageInfo { hasNextPage } } }",
                "{\"first\":20}")
            .check(jmesPath("data.feed.edges").exists()));
  }

  static ChainBuilder gqlSeedArticle() {
    return feed(SEED_ARTICLES)
        .exec(
            graphql(
                    "gql article",
                    "query Article($slug: String!) { article(slug: $slug) { slug title body"
                        + " favorited favoritesCount tagList author { username following } } }",
                    "{\"slug\":\"#{slug}\"}")
                .check(jmesPath("data.article.slug").isEL("#{slug}")));
  }

  static ChainBuilder gqlCreateArticle() {
    return newTitle()
        .feed(SEED_TAGS)
        .exec(
            graphql(
                    "gql createArticle",
                    "mutation CreateArticle($input: CreateArticleInput!) {"
                        + " createArticle(input: $input) { article { slug } } }",
                    "{\"input\":{\"title\":\"#{title}\",\"description\":\"load test\","
                        + "\"body\":\"Created by Gatling.\",\"tagList\":[\"#{tag}\"]}}")
                .check(jmesPath("data.createArticle.article.slug").saveAs("newSlug")));
  }

  static ChainBuilder gqlUpdateArticle() {
    return exec(
        graphql(
                "gql updateArticle",
                "mutation UpdateArticle($slug: String!, $changes: UpdateArticleInput!) {"
                    + " updateArticle(slug: $slug, changes: $changes) { article { slug updatedAt"
                    + " } } }",
                "{\"slug\":\"#{newSlug}\",\"changes\":{\"description\":\"updated\","
                    + "\"body\":\"Updated body.\"}}")
            .check(jmesPath("data.updateArticle.article.slug").isEL("#{newSlug}")));
  }

  static ChainBuilder gqlAddComment(String slugExpression) {
    return exec(
        graphql(
                "gql addComment",
                "mutation AddComment($slug: String!, $body: String!) {"
                    + " addComment(slug: $slug, body: $body) { comment { id body } } }",
                "{\"slug\":\"" + slugExpression + "\",\"body\":\"Gatling comment\"}")
            .check(jmesPath("data.addComment.comment.id").exists()));
  }

  static ChainBuilder gqlTags() {
    return exec(
        graphql("gql tags", "query Tags { tags }", "{}").check(jmesPath("data.tags").exists()));
  }

  /** N+1 probe: a profile's feed resolved through the nested Profile.feed field. */
  static ChainBuilder gqlNestedProfileFeed() {
    return exec(
        graphql(
                "gql profile.feed (nested)",
                "query ProfileFeed($username: String!) { profile(username: $username) { profile {"
                    + " username feed(first: 10) { edges { node { slug } } } } } }",
                "{\"username\":\"" + HEAVY_FEED_USER + "\"}")
            .check(jmesPath("data.profile.profile.feed.edges[0].node.slug").exists()));
  }

  /** N+1 probe: comments of an article, each resolving its parent article again. */
  static ChainBuilder gqlNestedArticleComments() {
    return feed(SEED_ARTICLES)
        .exec(
            graphql(
                    "gql article.comments (nested)",
                    "query ArticleComments($slug: String!) { article(slug: $slug) { slug"
                        + " comments(first: 20) { edges { node { body article { slug } } } } } }",
                    "{\"slug\":\"#{slug}\"}")
                .check(jmesPath("data.article.comments.edges").exists()));
  }

  static ChainBuilder gqlDeleteArticle() {
    return exec(
        graphql(
                "gql deleteArticle",
                "mutation DeleteArticle($slug: String!) { deleteArticle(slug: $slug) { success } }",
                "{\"slug\":\"#{newSlug}\"}")
            .check(jmesPath("data.deleteArticle.success").is("true")));
  }
}
