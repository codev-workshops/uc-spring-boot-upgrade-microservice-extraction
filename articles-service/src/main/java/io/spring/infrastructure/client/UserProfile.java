package io.spring.infrastructure.client;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Profile of a monolith user as returned by {@code /internal/v1/users}. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserProfile {
  private String id;
  private String username;
  private String bio;
  private String image;
  private boolean following;
}
