package io.spring.api.internal;

import static io.restassured.module.mockmvc.RestAssuredMockMvc.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.restassured.module.mockmvc.RestAssuredMockMvc;
import io.spring.JacksonCustomizations;
import io.spring.api.security.WebSecurityConfig;
import io.spring.application.InternalUserQueryService;
import io.spring.core.service.JwtService;
import io.spring.core.user.UserRepository;
import java.util.Arrays;
import java.util.Collections;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(InternalUsersApi.class)
@Import({WebSecurityConfig.class, JacksonCustomizations.class})
@TestPropertySource(properties = "internal.token=" + InternalUsersApiTest.TOKEN)
class InternalUsersApiTest {
  static final String TOKEN = "test-internal-token";
  private static final String HEADER = "X-Internal-Token";

  @MockBean private InternalUserQueryService internalUserQueryService;
  @MockBean private UserRepository userRepository;
  @MockBean private JwtService jwtService;
  @Autowired private MockMvc mvc;

  private final UserProfileResource jake =
      new UserProfileResource("u1", "jake", "bio", "img", true);

  @BeforeEach
  void setUp() {
    RestAssuredMockMvc.mockMvc(mvc);
  }

  @Test
  void should_batch_lookup_profiles_with_viewer() {
    when(internalUserQueryService.findProfiles(eq(Arrays.asList("u1", "u2")), eq("v1")))
        .thenReturn(Collections.singletonList(jake));

    given()
        .header(HEADER, TOKEN)
        .queryParam("ids", "u1, u2,u1,")
        .queryParam("viewerId", "v1")
        .when()
        .get("/internal/v1/users")
        .then()
        .statusCode(200)
        .body("users", hasSize(1))
        .body("users[0].id", equalTo("u1"))
        .body("users[0].username", equalTo("jake"))
        .body("users[0].following", equalTo(true));
  }

  @Test
  void should_return_empty_list_without_ids() {
    when(internalUserQueryService.findProfiles(eq(Collections.emptyList()), eq(null)))
        .thenReturn(Collections.emptyList());

    given()
        .header(HEADER, TOKEN)
        .when()
        .get("/internal/v1/users")
        .then()
        .statusCode(200)
        .body("users", hasSize(0));
    verify(internalUserQueryService).findProfiles(Collections.emptyList(), null);
  }

  @Test
  void should_list_followed_user_ids() {
    when(internalUserQueryService.findFollowedUserIds("u1")).thenReturn(Arrays.asList("u2", "u3"));

    given()
        .header(HEADER, TOKEN)
        .when()
        .get("/internal/v1/users/u1/followed-users")
        .then()
        .statusCode(200)
        .body("userIds", contains("u2", "u3"));
  }

  @Test
  void should_find_by_username() {
    when(internalUserQueryService.findByUsername("jake", null)).thenReturn(Optional.of(jake));

    given()
        .header(HEADER, TOKEN)
        .when()
        .get("/internal/v1/users/by-username/jake")
        .then()
        .statusCode(200)
        .body("user.id", equalTo("u1"))
        .body("user.bio", equalTo("bio"));
  }

  @Test
  void should_return_404_for_unknown_username() {
    when(internalUserQueryService.findByUsername("ghost", "v1")).thenReturn(Optional.empty());

    given()
        .header(HEADER, TOKEN)
        .queryParam("viewerId", "v1")
        .when()
        .get("/internal/v1/users/by-username/ghost")
        .then()
        .statusCode(404);
  }

  @Test
  void should_reject_missing_internal_token() {
    given().when().get("/internal/v1/users/u1/followed-users").then().statusCode(401);
  }

  @Test
  void should_reject_wrong_internal_token() {
    given()
        .header(HEADER, "nope")
        .when()
        .get("/internal/v1/users/u1/followed-users")
        .then()
        .statusCode(401);
  }
}
