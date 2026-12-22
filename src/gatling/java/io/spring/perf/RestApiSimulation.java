package io.spring.perf;

import static io.gatling.javaapi.core.CoreDsl.details;
import static io.gatling.javaapi.core.CoreDsl.global;
import static io.gatling.javaapi.core.CoreDsl.scenario;
import static io.spring.perf.Requests.*;

import io.gatling.javaapi.core.ScenarioBuilder;
import io.gatling.javaapi.core.Simulation;

/**
 * REST user journey: register, log in, follow a few seeded authors, then loop over the article
 * list/feed/read endpoints and a create → read → update → comment → delete cycle on a fresh
 * article.
 */
public class RestApiSimulation extends Simulation {

  private final ScenarioBuilder rest =
      scenario("REST API")
          .exec(restRegisterAndLogin())
          .exec(restFollowSeedUsers())
          .asLongAs(session -> PerfConfig.running())
          .on(
              steps(
                      listArticles(),
                      listArticlesByTag(),
                      listArticlesByAuthor(),
                      listArticlesFavoritedBy(),
                      listArticlesWithOffset(),
                      articleFeed(),
                      getSeedArticle(),
                      createArticle(),
                      getNewArticle(),
                      updateArticle(),
                      commentOn("#{newSlug}"),
                      getComments("#{newSlug}"),
                      tags(),
                      deleteArticle())
                  .exec(think()));

  {
    setUp(rest.injectOpen(PerfConfig.injection()))
        .protocols(PerfConfig.httpProtocol())
        .maxDuration(PerfConfig.MAX_DURATION)
        .assertions(
            global().successfulRequests().percent().gte(99.0),
            global().responseTime().percentile3().lte(2000),
            global().responseTime().percentile4().lte(5000),
            details("GET /tags").responseTime().percentile3().lte(500),
            details("GET /articles/{slug}").responseTime().percentile3().lte(1000),
            details("GET /articles/feed").responseTime().percentile3().lte(3000),
            details("GET /articles/feed").responseTime().percentile4().lte(8000));
  }
}
