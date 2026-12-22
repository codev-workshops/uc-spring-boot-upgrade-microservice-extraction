package io.spring.core.article;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;

import java.util.Arrays;
import org.joda.time.DateTime;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

public class ArticleTest {

  @Test
  public void should_trim_and_drop_blank_tags() {
    Article article =
        new Article(
            "title", "desc", "body", Arrays.asList(" java ", "java", "  ", "\t\u00a0"), "123");
    assertThat(article.getTags(), is(Arrays.asList(new Tag("java"))));
  }

  @Test
  public void should_get_right_slug() {
    Article article = new Article("a new   title", "desc", "body", Arrays.asList("java"), "123");
    assertThat(article.getSlug(), is("a-new-title"));
  }

  @Test
  public void should_get_right_slug_with_number_in_title() {
    Article article = new Article("a new title 2", "desc", "body", Arrays.asList("java"), "123");
    assertThat(article.getSlug(), is("a-new-title-2"));
  }

  @Test
  public void should_get_lower_case_slug() {
    Article article = new Article("A NEW TITLE", "desc", "body", Arrays.asList("java"), "123");
    assertThat(article.getSlug(), is("a-new-title"));
  }

  @Test
  public void should_handle_other_language() {
    Article article = new Article("中文：标题", "desc", "body", Arrays.asList("java"), "123");
    assertThat(article.getSlug(), is("中文-标题"));
  }

  @Test
  public void should_handle_commas() {
    Article article = new Article("what?the.hell,w", "desc", "body", Arrays.asList("java"), "123");
    assertThat(article.getSlug(), is("what-the-hell-w"));
  }

  @Test
  public void should_update_only_non_blank_fields() {
    Article article = new Article("title", "desc", "body", Arrays.asList("java"), "123");

    article.update("", null, "");

    assertThat(article.getTitle(), is("title"));
    assertThat(article.getSlug(), is("title"));
    assertThat(article.getDescription(), is("desc"));
    assertThat(article.getBody(), is("body"));
  }

  @Test
  public void should_update_title_and_slug() {
    Article article = new Article("title", "desc", "body", Arrays.asList("java"), "123");

    article.update("new title", "", "");

    assertThat(article.getTitle(), is("new title"));
    assertThat(article.getSlug(), is("new-title"));
    assertThat(article.getDescription(), is("desc"));
    assertThat(article.getBody(), is("body"));
  }

  @Test
  public void should_update_description_and_body_and_touch_updated_at() {
    DateTime createdAt = new DateTime(2020, 1, 1, 0, 0);
    Article described =
        new Article("title", "desc", "body", Arrays.asList("java"), "123", createdAt);
    described.update("", "new desc", "");
    assertThat(described.getDescription(), is("new desc"));
    assertThat(described.getBody(), is("body"));
    assertThat(described.getTitle(), is("title"));
    assertThat(described.getUpdatedAt().isAfter(createdAt), is(true));

    Article bodied = new Article("title", "desc", "body", Arrays.asList("java"), "123", createdAt);
    bodied.update(null, null, "new body");
    assertThat(bodied.getBody(), is("new body"));
    assertThat(bodied.getDescription(), is("desc"));
    assertThat(bodied.getUpdatedAt().isAfter(createdAt), is(true));
    assertThat(bodied.getCreatedAt(), is(createdAt));
  }

  @Test
  public void should_compare_articles_by_id_only() {
    Article article = new Article("title", "desc", "body", Arrays.asList("java"), "123");

    Assertions.assertEquals(article, article);
    Assertions.assertNotEquals(
        article, new Article("title", "desc", "body", Arrays.asList("java"), "123"));
    Assertions.assertNotEquals(article, null);
    Assertions.assertNotEquals(article, "title");
    Assertions.assertNotEquals(article, new Article());
    Assertions.assertNotEquals(new Article(), article);
    Assertions.assertEquals(new Article(), new Article());
    Assertions.assertEquals(new Article().hashCode(), new Article().hashCode());

    Article sameId = new Article("other", "other", "other", Arrays.asList("go"), "456");
    ReflectionTestUtils.setField(sameId, "id", article.getId());
    int hashBeforeUpdate = article.hashCode();
    article.update("new title", "new desc", "new body");
    Assertions.assertEquals(article, sameId);
    Assertions.assertEquals(hashBeforeUpdate, article.hashCode());
    Assertions.assertEquals(article.hashCode(), sameId.hashCode());
  }
}
