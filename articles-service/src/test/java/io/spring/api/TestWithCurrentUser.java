package io.spring.api;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import io.spring.TestUser;
import io.spring.core.service.JwtService;
import io.spring.core.user.CurrentUser;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.boot.test.mock.mockito.MockBean;

abstract class TestWithCurrentUser {
  protected TestUser user;
  protected CurrentUser currentUser;
  protected String token;
  protected String email;
  protected String username;
  protected String defaultAvatar;

  @MockBean protected JwtService jwtService;

  protected void userFixture() {
    email = "john@jacob.com";
    username = "johnjacob";
    defaultAvatar = "https://static.productionready.io/images/smiley-cyrus.jpg";

    user = new TestUser(email, username, "123", "", defaultAvatar);
    currentUser = user.toCurrentUser();

    token = "token";
    when(jwtService.parseToken(eq(token))).thenReturn(Optional.of(currentUser));
  }

  @BeforeEach
  public void setUp() throws Exception {
    userFixture();
  }
}
