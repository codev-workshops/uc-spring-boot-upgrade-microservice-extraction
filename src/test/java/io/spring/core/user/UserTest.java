package io.spring.core.user;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

public class UserTest {

  private User user() {
    return new User("a@test.com", "alice", "secret", "bio", "image");
  }

  @Test
  public void should_update_every_non_blank_field() {
    User user = user();

    user.update("b@test.com", "bob", "new-secret", "new bio", "new image");

    Assertions.assertEquals("b@test.com", user.getEmail());
    Assertions.assertEquals("bob", user.getUsername());
    Assertions.assertEquals("new-secret", user.getPassword());
    Assertions.assertEquals("new bio", user.getBio());
    Assertions.assertEquals("new image", user.getImage());
  }

  @Test
  public void should_keep_fields_given_as_blank_or_null() {
    User user = user();

    user.update("", null, "", null, "");

    Assertions.assertEquals("a@test.com", user.getEmail());
    Assertions.assertEquals("alice", user.getUsername());
    Assertions.assertEquals("secret", user.getPassword());
    Assertions.assertEquals("bio", user.getBio());
    Assertions.assertEquals("image", user.getImage());
  }

  @Test
  public void should_update_each_field_independently() {
    User email = user();
    email.update("b@test.com", "", "", "", "");
    Assertions.assertEquals("b@test.com", email.getEmail());
    Assertions.assertEquals("alice", email.getUsername());

    User username = user();
    username.update("", "bob", "", "", "");
    Assertions.assertEquals("bob", username.getUsername());
    Assertions.assertEquals("secret", username.getPassword());

    User password = user();
    password.update("", "", "new-secret", "", "");
    Assertions.assertEquals("new-secret", password.getPassword());
    Assertions.assertEquals("bio", password.getBio());

    User bio = user();
    bio.update("", "", "", "new bio", "");
    Assertions.assertEquals("new bio", bio.getBio());
    Assertions.assertEquals("image", bio.getImage());

    User image = user();
    image.update("", "", "", "", "new image");
    Assertions.assertEquals("new image", image.getImage());
    Assertions.assertEquals("a@test.com", image.getEmail());
  }

  @Test
  public void should_compare_users_by_id_only() {
    User user = user();
    User other = user();

    Assertions.assertEquals(user, user);
    Assertions.assertNotEquals(user, other);
    Assertions.assertNotEquals(other, user);
    Assertions.assertNotEquals(user, null);
    Assertions.assertNotEquals(user, "alice");
    Assertions.assertNotEquals(user, new User());
    Assertions.assertNotEquals(new User(), user);
    Assertions.assertEquals(new User(), new User());
    Assertions.assertEquals(new User().hashCode(), new User().hashCode());

    int hashBeforeUpdate = user.hashCode();
    user.update("b@test.com", "bob", "", "", "");
    Assertions.assertEquals(hashBeforeUpdate, user.hashCode());

    ReflectionTestUtils.setField(other, "id", user.getId());
    Assertions.assertEquals(user, other);
    Assertions.assertEquals(user.hashCode(), other.hashCode());
  }

  @Test
  public void should_describe_follow_relation() {
    FollowRelation relation = new FollowRelation("u1", "u2");

    Assertions.assertEquals("u1", relation.getUserId());
    Assertions.assertEquals("u2", relation.getTargetId());
    Assertions.assertTrue(relation.toString().contains("userId=u1"));
    Assertions.assertTrue(relation.toString().contains("targetId=u2"));
  }
}
