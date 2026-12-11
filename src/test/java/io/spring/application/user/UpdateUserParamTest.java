package io.spring.application.user;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class UpdateUserParamTest {

  @Test
  public void should_default_unset_builder_fields_to_empty() {
    UpdateUserParam param = UpdateUserParam.builder().build();

    Assertions.assertEquals("", param.getEmail());
    Assertions.assertEquals("", param.getPassword());
    Assertions.assertEquals("", param.getUsername());
    Assertions.assertEquals("", param.getBio());
    Assertions.assertEquals("", param.getImage());
  }

  @Test
  public void should_keep_builder_values() {
    UpdateUserParam param =
        UpdateUserParam.builder()
            .email("a@test.com")
            .password("secret")
            .username("alice")
            .bio("bio")
            .image("image")
            .build();

    Assertions.assertEquals("a@test.com", param.getEmail());
    Assertions.assertEquals("secret", param.getPassword());
    Assertions.assertEquals("alice", param.getUsername());
    Assertions.assertEquals("bio", param.getBio());
    Assertions.assertEquals("image", param.getImage());
  }
}
