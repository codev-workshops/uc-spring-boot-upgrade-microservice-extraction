package io.spring.perf;

import static io.gatling.javaapi.core.CoreDsl.details;
import static io.gatling.javaapi.core.CoreDsl.feed;
import static io.gatling.javaapi.core.CoreDsl.global;
import static io.gatling.javaapi.core.CoreDsl.percent;
import static io.gatling.javaapi.core.CoreDsl.randomSwitch;
import static io.gatling.javaapi.core.CoreDsl.scenario;
import static io.gatling.javaapi.core.CoreDsl.uniformRandomSwitch;
import static io.spring.perf.Requests.*;

import io.gatling.javaapi.core.ScenarioBuilder;
import io.gatling.javaapi.core.Simulation;

/**
 * Weighted traffic mix in which REST and GraphQL requests compete for the same Hikari pool: each
 * iteration a virtual user picks one operation (~70% REST reads, ~15% feed, ~10% GraphQL queries,
 * ~5% writes) and then thinks for {@code pause}. Every user first loads the home page (feed + tags)
 * and opens one article, so the per-endpoint assertions below always have samples, even in short
 * smoke runs.
 */
public class CombinedRealisticSimulation extends Simulation {

  private final ScenarioBuilder mixed =
      scenario("Combined realistic traffic")
          .exec(restRegisterAndLogin())
          .exec(restFollowSeedUsers())
          .exec(articleFeed(), tags(), getSeedArticle())
          .asLongAs(session -> PerfConfig.running())
          .on(
              randomSwitch()
                  .on(
                      // ~70% REST reads
                      percent(25.0).then(listArticles()),
                      percent(10.0)
                          .then(
                              uniformRandomSwitch()
                                  .on(
                                      listArticlesByTag(),
                                      listArticlesByAuthor(),
                                      listArticlesFavoritedBy(),
                                      listArticlesWithOffset())),
                      percent(25.0).then(getSeedArticle()),
                      percent(10.0).then(tags()),
                      // ~15% feed
                      percent(15.0).then(articleFeed()),
                      // ~10% GraphQL queries
                      percent(10.0)
                          .then(
                              uniformRandomSwitch()
                                  .on(
                                      gqlArticles(),
                                      gqlFeed(),
                                      gqlSeedArticle(),
                                      gqlTags(),
                                      gqlNestedProfileFeed(),
                                      gqlNestedArticleComments())),
                      // ~5% writes
                      percent(3.0).then(createArticle()),
                      percent(2.0).then(feed(SEED_ARTICLES).exec(commentOn("#{slug}"))))
                  .exec(think()));

  {
    setUp(mixed.injectOpen(PerfConfig.injection()))
        .protocols(PerfConfig.httpProtocol())
        .maxDuration(PerfConfig.MAX_DURATION)
        .assertions(
            global().successfulRequests().percent().gte(99.0),
            global().responseTime().percentile3().lte(2000),
            global().responseTime().percentile4().lte(5000),
            details("GET /tags").responseTime().percentile3().lte(500),
            details("GET /articles/{slug}").responseTime().percentile3().lte(1000),
            details("GET /articles/feed").responseTime().percentile3().lte(3000));
  }
}
