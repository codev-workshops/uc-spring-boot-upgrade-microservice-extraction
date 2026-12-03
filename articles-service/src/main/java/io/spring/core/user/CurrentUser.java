package io.spring.core.user;

import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

/** Authenticated caller as asserted by the shared-secret JWT issued by the monolith. */
@Getter
@ToString
@EqualsAndHashCode
@AllArgsConstructor
public class CurrentUser {
  private final String id;
  private final String username;
}
