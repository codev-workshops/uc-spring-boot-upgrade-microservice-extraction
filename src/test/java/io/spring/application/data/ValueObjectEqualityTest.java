package io.spring.application.data;

import io.spring.core.bookmark.ArticleBookmark;
import io.spring.core.favorite.ArticleFavorite;
import io.spring.core.user.FollowRelation;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;
import org.joda.time.DateTime;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Read models and relation objects are compared by value (Mockito {@code eq(...)} matchers and
 * MyBatis results rely on it); check that every field takes part in equals and hashCode.
 */
public class ValueObjectEqualityTest {

  @ParameterizedTest
  @ValueSource(
      classes = {
        ArticleData.class,
        CommentData.class,
        UserData.class,
        ProfileData.class,
        ArticleStatsData.class,
        FollowRelation.class,
        ArticleBookmark.class,
        ArticleFavorite.class
      })
  public void should_compare_every_field(Class<?> type) throws Exception {
    Object value = instance(type, 0);
    Assertions.assertEquals(value, instance(type, 0));
    Assertions.assertEquals(value.hashCode(), instance(type, 0).hashCode());
    Assertions.assertEquals(value, value);
    Assertions.assertNotEquals(value, null);
    Assertions.assertNotEquals(value, new Object());
    Assertions.assertNotNull(value.toString());
    if (declaresToString(type)) {
      for (Field field : fields(type)) {
        Assertions.assertTrue(value.toString().contains(field.getName() + "="), field.getName());
      }
    }

    for (Field field : fields(type)) {
      Object other = instance(type, 0);
      field.set(other, sample(field.getType(), 1));
      Assertions.assertNotEquals(value, other, field.getName());
      Assertions.assertNotEquals(other, value, field.getName());

      if (!field.getType().isPrimitive()) {
        Object withNull = instance(type, 0);
        field.set(withNull, null);
        Assertions.assertNotEquals(value, withNull, field.getName());
        Assertions.assertNotEquals(withNull, value, field.getName());
        Object bothNull = instance(type, 0);
        field.set(bothNull, null);
        Assertions.assertEquals(withNull, bothNull, field.getName());
        Assertions.assertEquals(withNull.hashCode(), bothNull.hashCode(), field.getName());
      }
    }
  }

  @Test
  public void should_compare_favorite_counts_by_value() {
    ArticleFavoriteCount count = new ArticleFavoriteCount("a", 1);
    Assertions.assertEquals(count, new ArticleFavoriteCount("a", 1));
    Assertions.assertEquals(count.hashCode(), new ArticleFavoriteCount("a", 1).hashCode());
    Assertions.assertNotEquals(count, new ArticleFavoriteCount("b", 1));
    Assertions.assertNotEquals(count, new ArticleFavoriteCount("a", 2));
    Assertions.assertNotEquals(count, new ArticleFavoriteCount(null, 1));
    Assertions.assertNotEquals(new ArticleFavoriteCount("a", null), count);
    Assertions.assertEquals(
        new ArticleFavoriteCount(null, null), new ArticleFavoriteCount(null, null));
    Assertions.assertNotEquals(count, null);
    Assertions.assertTrue(count.toString().contains("id=a"));
    Assertions.assertTrue(count.toString().contains("count=1"));
  }

  private static boolean declaresToString(Class<?> type) {
    return Arrays.stream(type.getDeclaredMethods())
        .anyMatch(method -> method.getName().equals("toString") && method.getParameterCount() == 0);
  }

  private static List<Field> fields(Class<?> type) {
    return Arrays.stream(type.getDeclaredFields())
        .filter(field -> !Modifier.isStatic(field.getModifiers()))
        .peek(field -> field.setAccessible(true))
        .toList();
  }

  private static Object instance(Class<?> type, int variant) throws Exception {
    var constructor = type.getDeclaredConstructor();
    constructor.setAccessible(true);
    Object instance = constructor.newInstance();
    for (Field field : fields(type)) {
      field.set(instance, sample(field.getType(), variant));
    }
    return instance;
  }

  private static Object sample(Class<?> type, int variant) throws Exception {
    if (type == String.class) {
      return "value" + variant;
    }
    if (type == int.class || type == Integer.class) {
      return variant + 1;
    }
    if (type == boolean.class) {
      return variant == 1;
    }
    if (type == DateTime.class) {
      return new DateTime(1000L * (variant + 1));
    }
    if (type == List.class) {
      return Arrays.asList("tag" + variant);
    }
    if (type == ProfileData.class) {
      return instance(ProfileData.class, variant);
    }
    throw new IllegalArgumentException("no sample for " + type);
  }
}
