package io.spring.graphql;

import com.netflix.graphql.dgs.DgsComponent;
import com.netflix.graphql.dgs.DgsData;
import graphql.execution.DataFetcherResult;
import graphql.schema.DataFetchingEnvironment;
import io.spring.api.exception.ResourceNotFoundException;
import io.spring.application.UserQueryService;
import io.spring.application.data.UserData;
import io.spring.core.service.JwtService;
import io.spring.graphql.DgsConstants.QUERY;
import io.spring.graphql.DgsConstants.USERPAYLOAD;
import io.spring.graphql.exception.AuthenticationException;
import io.spring.graphql.types.User;
import java.util.Optional;
import lombok.AllArgsConstructor;
import org.springframework.web.bind.annotation.RequestHeader;

@DgsComponent
@AllArgsConstructor
public class MeDatafetcher {
  private final UserQueryService userQueryService;
  private final JwtService jwtService;

  /**
   * The token comes from the authentication that {@code JwtTokenFilter} built from the header. The
   * header stays a required argument so that {@code me} without one still fails as before.
   */
  @DgsData(parentType = DgsConstants.QUERY_TYPE, field = QUERY.Me)
  public DataFetcherResult<User> getMe(
      @RequestHeader(value = "Authorization") String authorization, DataFetchingEnvironment dfe) {
    Optional<io.spring.core.user.User> current = SecurityUtil.getCurrentUser();
    if (current.isEmpty()) {
      return null;
    }
    io.spring.core.user.User user = current.get();
    UserData userData =
        userQueryService.findById(user.getId()).orElseThrow(ResourceNotFoundException::new);
    String token = SecurityUtil.getCurrentToken().orElseThrow(AuthenticationException::new);
    User result =
        User.newBuilder()
            .email(userData.getEmail())
            .username(userData.getUsername())
            .token(token)
            .build();
    return DataFetcherResult.<User>newResult().data(result).localContext(user).build();
  }

  @DgsData(parentType = USERPAYLOAD.TYPE_NAME, field = USERPAYLOAD.User)
  public DataFetcherResult<User> getUserPayloadUser(DataFetchingEnvironment dfe) {
    io.spring.core.user.User user = dfe.getLocalContext();
    User result =
        User.newBuilder()
            .email(user.getEmail())
            .username(user.getUsername())
            .token(jwtService.toToken(user))
            .build();
    return DataFetcherResult.<User>newResult().data(result).localContext(user).build();
  }
}
