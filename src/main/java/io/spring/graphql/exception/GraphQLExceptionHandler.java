package io.spring.graphql.exception;

import static io.spring.api.exception.ConstraintViolationMapper.groupByField;
import static io.spring.api.exception.ConstraintViolationMapper.toFieldErrors;

import com.netflix.graphql.dgs.exceptions.DefaultDataFetcherExceptionHandler;
import com.netflix.graphql.types.errors.ErrorType;
import com.netflix.graphql.types.errors.TypedGraphQLError;
import graphql.GraphQLError;
import graphql.execution.DataFetcherExceptionHandler;
import graphql.execution.DataFetcherExceptionHandlerParameters;
import graphql.execution.DataFetcherExceptionHandlerResult;
import io.spring.api.exception.InvalidAuthenticationException;
import io.spring.graphql.types.Error;
import io.spring.graphql.types.ErrorItem;
import jakarta.validation.ConstraintViolationException;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class GraphQLExceptionHandler implements DataFetcherExceptionHandler {

  private final DefaultDataFetcherExceptionHandler defaultHandler =
      new DefaultDataFetcherExceptionHandler();

  @Override
  public CompletableFuture<DataFetcherExceptionHandlerResult> handleException(
      DataFetcherExceptionHandlerParameters handlerParameters) {
    Throwable exception = handlerParameters.getException();
    if (exception instanceof InvalidAuthenticationException
        || exception instanceof AuthenticationException) {
      return result(unauthenticated(exception, handlerParameters));
    }
    if (exception instanceof ConstraintViolationException cve) {
      return result(badRequest(cve, handlerParameters));
    }
    return defaultHandler.handleException(handlerParameters);
  }

  public static Error getErrorsAsData(ConstraintViolationException cve) {
    List<ErrorItem> errorItems =
        groupByField(toFieldErrors(cve)).entrySet().stream()
            .map(kv -> ErrorItem.newBuilder().key(kv.getKey()).value(kv.getValue()).build())
            .collect(Collectors.toList());
    return Error.newBuilder().message("BAD_REQUEST").errors(errorItems).build();
  }

  private static GraphQLError unauthenticated(
      Throwable exception, DataFetcherExceptionHandlerParameters handlerParameters) {
    return TypedGraphQLError.newBuilder()
        .errorType(ErrorType.UNAUTHENTICATED)
        .message(
            exception.getMessage() != null ? exception.getMessage() : "Authentication required")
        .path(handlerParameters.getPath())
        .build();
  }

  private static GraphQLError badRequest(
      ConstraintViolationException cve, DataFetcherExceptionHandlerParameters handlerParameters) {
    return TypedGraphQLError.newBadRequestBuilder()
        .message(cve.getMessage())
        .path(handlerParameters.getPath())
        .extensions(new HashMap<>(groupByField(toFieldErrors(cve))))
        .build();
  }

  private static CompletableFuture<DataFetcherExceptionHandlerResult> result(GraphQLError error) {
    return CompletableFuture.completedFuture(
        DataFetcherExceptionHandlerResult.newResult().error(error).build());
  }
}
