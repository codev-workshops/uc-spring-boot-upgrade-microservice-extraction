package io.spring.application.data;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProfileData {
  public static final String UNAVAILABLE_USERNAME = "unavailable";

  @JsonIgnore private String id;
  private String username;
  private String bio;
  private String image;
  private boolean following;

  /** Placeholder author used when the user service cannot provide the profile. */
  public static ProfileData unavailable(String id) {
    return new ProfileData(id, UNAVAILABLE_USERNAME, "", null, false);
  }
}
