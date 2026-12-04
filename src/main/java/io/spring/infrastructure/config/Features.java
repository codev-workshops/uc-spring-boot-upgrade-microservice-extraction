package io.spring.infrastructure.config;

import org.togglz.core.Feature;
import org.togglz.core.annotation.Label;

public enum Features implements Feature {
  @Label("GraphQL API (/graphql, /graphiql)")
  GRAPHQL_API
}
