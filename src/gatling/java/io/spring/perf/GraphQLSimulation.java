package io.spring.perf;

import static io.gatling.javaapi.core.CoreDsl.details;
import static io.gatling.javaapi.core.CoreDsl.global;
import static io.gatling.javaapi.core.CoreDsl.scenario;
import static io.spring.perf.Requests.*;

import io.gatling.javaapi.core.ScenarioBuilder;
import io.gatling.javaapi.core.Simulation;

/**
 * GraphQL user journey against {@code /graphql}: createUser + login mutations, then loop over list,
 * feed and single-article queries, article/comment mutations, {@code tags}, and two nested queries
 * that exercise N+1 risk (Profile.feed and Comment.article).
 */
public class GraphQLSimulation extends Simulation {

  private final ScenarioBuilder graphql =
      scenario("GraphQL API")
          .exec(gqlRegisterAndLogin())
          .exec(gqlFollowSeedUsers())
          .asLongAs(session -> PerfConfig.running())
          .on(
              steps(
                      gqlArticles(),
                      gqlFeed(),
                      gqlSeedArticle(),
                      gqlCreateArticle(),
                      gqlUpdateArticle(),
                      gqlAddComment("#{newSlug}"),
                      gqlTags(),
                      gqlNestedProfileFeed(),
                      gqlNestedArticleComments(),
                      gqlDeleteArticle())
                  .exec(think()));

  {
    setUp(graphql.injectOpen(PerfConfig.injection()))
        .protocols(PerfConfig.httpProtocol())
        .maxDuration(PerfConfig.MAX_DURATION)
        .assertions(
            global().successfulRequests().percent().gte(99.0),
            global().responseTime().percentile3().lte(2000),
            global().responseTime().percentile4().lte(5000),
            details("gql tags").responseTime().percentile3().lte(500),
            details("gql article").responseTime().percentile3().lte(1000),
            details("gql feed").responseTime().percentile3().lte(3000),
            details("gql feed").responseTime().percentile4().lte(8000),
            details("gql profile.feed (nested)").responseTime().percentile3().lte(3000),
            details("gql article.comments (nested)").responseTime().percentile3().lte(3000));
  }
}
