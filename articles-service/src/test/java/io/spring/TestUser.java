package io.spring;

import io.spring.core.user.CurrentUser;
import io.spring.infrastructure.client.UserProfile;
import java.util.UUID;
import lombok.Getter;

/** Stand-in for a monolith user in articles-service tests. */
@Getter
public class TestUser {
  private final String id;
  private final String email;
  private final String username;
  private final String password;
  private final String bio;
  private final String image;

  public TestUser(String email, String username, String password, String bio, String image) {
    this.id = UUID.randomUUID().toString();
    this.email = email;
    this.username = username;
    this.password = password;
    this.bio = bio;
    this.image = image;
  }

  public CurrentUser toCurrentUser() {
    return new CurrentUser(id, username);
  }

  public UserProfile toProfile(boolean following) {
    return new UserProfile(id, username, bio, image, following);
  }
}
