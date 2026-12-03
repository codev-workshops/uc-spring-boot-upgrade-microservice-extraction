package io.spring.contract;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import io.spring.infrastructure.client.ArticleServiceClient;
import io.spring.infrastructure.client.ArticleServiceClientConfig;
import io.spring.infrastructure.client.ArticleSummary;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.contract.stubrunner.spring.AutoConfigureStubRunner;
import org.springframework.cloud.contract.stubrunner.spring.StubRunnerProperties;

/**
 * Consumer side: runs {@link ArticleServiceClient} against stubs generated on the fly from
 * articles-service's producer contracts, so drift on either side fails the build.
 */
@SpringBootTest(
    classes = ArticleServiceContractTest.Config.class,
    webEnvironment = SpringBootTest.WebEnvironment.NONE)
@AutoConfigureStubRunner(
    stubsMode = StubRunnerProperties.StubsMode.REMOTE,
    repositoryRoot = "stubs://file://${articles.contracts.dir}",
    ids = "io.spring:articles-service:+:stubs",
    generateStubs = true)
class ArticleServiceContractTest {
  @Value("${stubrunner.runningstubs.articles-service.port}")
  private int port;

  private ArticleServiceClient client;

  @BeforeEach
  void setUp() {
    client =
        new ArticleServiceClient(
            ArticleServiceClientConfig.buildWebClient(
                "http://localhost:" + port,
                Duration.ofSeconds(1),
                Duration.ofSeconds(2),
                "consumer-token"));
  }

  @Test
  void should_resolve_existing_article() {
    ArticleSummary summary = client.findBySlug("how-to-train-your-dragon").block();

    assertEquals("3f2c1d9e-8b7a-4c6d-9e5f-1a2b3c4d5e6f", summary.getId());
    assertEquals("author-1", summary.getAuthorId());
  }

  @Test
  void should_treat_missing_article_as_empty() {
    assertFalse(client.findBySlug("missing").blockOptional().isPresent());
  }

  // @AutoConfigureStubRunner imports the stub runner auto-configuration; nothing else is needed.
  static class Config {}
}
