package io.spring.contract;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.restassured.module.mockmvc.RestAssuredMockMvc;
import io.spring.api.internal.InternalArticlesApi;
import io.spring.api.security.InternalApiTokenFilter;
import io.spring.application.article.ArticleLookupService;
import io.spring.core.article.Article;
import java.util.Collections;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** Producer side of the {@code /internal/v1/articles} contracts consumed by the monolith. */
public abstract class ContractVerifierBase {

  @BeforeEach
  public void setUp() {
    ArticleLookupService service = mock(ArticleLookupService.class);
    Article article =
        new Article(
            "How to train your dragon",
            "Ever wonder how?",
            "It takes a Jacobian",
            Collections.singletonList("dragons"),
            "author-1");
    when(service.findBySlug("how-to-train-your-dragon")).thenReturn(Optional.of(article));
    when(service.findBySlug("missing")).thenReturn(Optional.empty());

    RestAssuredMockMvc.mockMvc(
        MockMvcBuilders.standaloneSetup(new InternalArticlesApi(service))
            .addFilters(new InternalApiTokenFilter("test-internal-token"))
            .build());
  }
}
