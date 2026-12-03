package io.spring.api.internal;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Profile shape of {@code /internal/v1/users}; unlike the public profile it exposes the id. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserProfileResource {
  private String id;
  private String username;
  private String bio;
  private String image;
  private boolean following;
}
