package io.spring.contract;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.restassured.module.mockmvc.RestAssuredMockMvc;
import io.spring.api.exception.CustomizeExceptionHandler;
import io.spring.api.internal.InternalUsersApi;
import io.spring.api.internal.UserProfileResource;
import io.spring.api.security.InternalApiTokenFilter;
import io.spring.application.InternalUserQueryService;
import java.util.Arrays;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** Producer side of the {@code /internal/v1/users} contracts consumed by articles-service. */
public abstract class ContractVerifierBase {

  @BeforeEach
  public void setUp() {
    InternalUserQueryService service = mock(InternalUserQueryService.class);
    UserProfileResource jake =
        new UserProfileResource(
            "u1", "jake", "I work at statefarm", "https://i.stack.imgur.com/xHWG8.jpg", true);
    UserProfileResource jane =
        new UserProfileResource(
            "u2", "jane", "", "https://static.productionready.io/images/smiley-cyrus.jpg", false);
    when(service.findProfiles(eq(Arrays.asList("u1", "u2")), eq("v1")))
        .thenReturn(Arrays.asList(jake, jane));
    when(service.findFollowedUserIds("v1")).thenReturn(Arrays.asList("u1", "u2"));
    when(service.findByUsername(eq("jake"), any()))
        .thenReturn(
            Optional.of(
                new UserProfileResource(
                    "u1",
                    "jake",
                    "I work at statefarm",
                    "https://i.stack.imgur.com/xHWG8.jpg",
                    false)));
    when(service.findByUsername(eq("ghost"), any())).thenReturn(Optional.empty());

    RestAssuredMockMvc.mockMvc(
        MockMvcBuilders.standaloneSetup(new InternalUsersApi(service))
            .setControllerAdvice(new CustomizeExceptionHandler())
            .addFilters(new InternalApiTokenFilter("test-internal-token"))
            .build());
  }
}
