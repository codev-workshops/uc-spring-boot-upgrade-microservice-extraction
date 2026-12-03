package io.spring.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.spring.infrastructure.client.ArticleServiceClient;
import io.spring.infrastructure.client.ArticleServiceUnavailableException;
import io.spring.infrastructure.client.ArticleSummary;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;

class ArticleLookupServiceTest {
  private final ArticleServiceClient client = mock(ArticleServiceClient.class);
  private final ArticleLookupService service = new ArticleLookupService(client);

  @Test
  void should_return_existing_article() {
    when(client.findBySlug("s")).thenReturn(Mono.just(new ArticleSummary(true, "a1", "s", "u1")));

    assertEquals("a1", service.findBySlug("s").get().getId());
  }

  @Test
  void should_return_empty_for_missing_article() {
    when(client.findBySlug("s")).thenReturn(Mono.empty());

    assertFalse(service.findBySlug("s").isPresent());
  }

  @Test
  void should_propagate_unavailability() {
    when(client.findBySlug("s"))
        .thenReturn(Mono.error(new ArticleServiceUnavailableException("down", null)));

    assertThrows(ArticleServiceUnavailableException.class, () -> service.findBySlug("s"));
  }
}
