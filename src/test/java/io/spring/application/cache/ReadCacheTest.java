package io.spring.application.cache;

import io.micrometer.core.instrument.MeterRegistry;
import io.spring.application.CacheNames;
import io.spring.application.TagsQueryService;
import io.spring.application.readservice.ArticleReadService;
import io.spring.core.article.Article;
import io.spring.core.article.ArticleRepository;
import io.spring.core.favorite.ArticleFavorite;
import io.spring.core.favorite.ArticleFavoriteRepository;
import io.spring.core.user.User;
import io.spring.core.user.UserRepository;
import java.util.Arrays;
import java.util.UUID;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.cache.interceptor.SimpleKey;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
public class ReadCacheTest {
  @Autowired private TagsQueryService tagsQueryService;
  @Autowired private ArticleReadService articleReadService;
  @Autowired private ArticleRepository articleRepository;
  @Autowired private ArticleFavoriteRepository articleFavoriteRepository;
  @Autowired private UserRepository userRepository;
  @Autowired private CacheManager cacheManager;
  @Autowired private MeterRegistry meterRegistry;

  @Test
  public void read_service_mappers_are_proxied_for_caching() {
    Assertions.assertTrue(AopUtils.isAopProxy(articleReadService));
  }

  @Test
  public void tags_are_cached_until_an_article_adds_a_tag() {
    User author = newUser();
    tagsQueryService.allTags();
    Assertions.assertNotNull(cacheManager.getCache(CacheNames.TAGS).get(SimpleKey.EMPTY));

    String tag = "cached-" + UUID.randomUUID();
    articleRepository.save(article(author, tag));

    Assertions.assertNull(cacheManager.getCache(CacheNames.TAGS).get(SimpleKey.EMPTY));
    Assertions.assertTrue(tagsQueryService.allTags().contains(tag));
  }

  @Test
  public void article_counts_are_cached_until_articles_or_favorites_change() {
    User author = newUser();
    User fan = newUser();
    int total = articleReadService.countArticle(null, null, null);
    Assertions.assertNotNull(
        cacheManager.getCache(CacheNames.ARTICLE_COUNTS).get(new SimpleKey(null, null, null)));

    Article article = article(author, "java");
    articleRepository.save(article);
    Assertions.assertEquals(total + 1, articleReadService.countArticle(null, null, null));

    Assertions.assertEquals(0, articleReadService.countArticle(null, null, fan.getUsername()));
    articleFavoriteRepository.save(new ArticleFavorite(article.getId(), fan.getId()));
    Assertions.assertEquals(1, articleReadService.countArticle(null, null, fan.getUsername()));

    articleRepository.remove(article);
    Assertions.assertEquals(total, articleReadService.countArticle(null, null, null));
  }

  @Test
  public void article_counts_are_evicted_when_a_username_changes() {
    User author = newUser();
    articleRepository.save(article(author, "java"));
    String oldName = author.getUsername();
    String newName = oldName + "x";
    Assertions.assertEquals(1, articleReadService.countArticle(null, oldName, null));
    Assertions.assertEquals(0, articleReadService.countArticle(null, newName, null));

    author.update(null, newName, null, null, null);
    userRepository.save(author);

    Assertions.assertEquals(0, articleReadService.countArticle(null, oldName, null));
    Assertions.assertEquals(1, articleReadService.countArticle(null, newName, null));
  }

  @Test
  public void statements_are_timed_in_actuator_metrics() {
    articleReadService.findBySlug("missing-" + UUID.randomUUID());

    Assertions.assertTrue(
        meterRegistry
                .get("mybatis.statement")
                .tag("statement", "ArticleReadService.findBySlug")
                .timer()
                .count()
            > 0);
  }

  private User newUser() {
    String name = "cache" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    User user = new User(name + "@example.com", name, "123", "", "");
    userRepository.save(user);
    return user;
  }

  private static Article article(User author, String tag) {
    return new Article(
        "cache " + UUID.randomUUID(), "desc", "body", Arrays.asList(tag), author.getId());
  }
}
