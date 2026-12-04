package io.spring.core.article;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class TagTest {

  @Test
  public void should_compare_tags_by_name_only() {
    Tag java = new Tag("java");
    Tag otherJava = new Tag("java");

    Assertions.assertNotEquals(java.getId(), otherJava.getId());
    Assertions.assertEquals(java, otherJava);
    Assertions.assertEquals(java.hashCode(), otherJava.hashCode());
    Assertions.assertEquals(java, java);
    Assertions.assertNotEquals(java, new Tag("go"));
    Assertions.assertNotEquals(java, null);
    Assertions.assertNotEquals(java, "java");
    Assertions.assertNotEquals(java, new Tag());
    Assertions.assertNotEquals(new Tag(), java);
    Assertions.assertEquals(new Tag(), new Tag());
    Assertions.assertEquals(new Tag().hashCode(), new Tag().hashCode());
  }

  @Test
  public void should_expose_name_and_id() {
    Tag tag = new Tag("java");
    tag.setName("go");
    tag.setId("tag-id");

    Assertions.assertEquals("go", tag.getName());
    Assertions.assertEquals("tag-id", tag.getId());
    Assertions.assertTrue(tag.toString().contains("name=go"));
    Assertions.assertTrue(tag.toString().contains("id=tag-id"));
  }
}
