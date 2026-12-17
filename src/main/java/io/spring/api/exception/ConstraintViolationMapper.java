package io.spring.api.exception;

import static java.util.stream.Collectors.toList;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Maps bean validation violations to the field errors returned by the REST and GraphQL APIs. */
public final class ConstraintViolationMapper {
  private ConstraintViolationMapper() {}

  public static List<FieldErrorResource> toFieldErrors(ConstraintViolationException e) {
    return e.getConstraintViolations().stream()
        .map(ConstraintViolationMapper::toFieldError)
        .collect(toList());
  }

  public static Map<String, List<String>> groupByField(List<FieldErrorResource> errors) {
    Map<String, List<String>> messagesByField = new HashMap<>();
    errors.forEach(
        error ->
            messagesByField
                .computeIfAbsent(error.getField(), field -> new ArrayList<>())
                .add(error.getMessage()));
    return messagesByField;
  }

  private static FieldErrorResource toFieldError(ConstraintViolation<?> violation) {
    return new FieldErrorResource(
        violation.getRootBeanClass().getName(),
        fieldName(violation.getPropertyPath().toString()),
        violation.getConstraintDescriptor().getAnnotation().annotationType().getSimpleName(),
        violation.getMessage());
  }

  // Method validation paths look like "createUser.registerParam.email"; drop the method and
  // parameter names.
  static String fieldName(String propertyPath) {
    String[] splits = propertyPath.split("\\.");
    if (splits.length == 1) {
      return propertyPath;
    }
    return String.join(".", Arrays.copyOfRange(splits, 2, splits.length));
  }
}
