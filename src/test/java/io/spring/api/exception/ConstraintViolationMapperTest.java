package io.spring.api.exception;

import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validation;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class ConstraintViolationMapperTest {

  static class Param {
    @NotBlank(message = "can't be empty")
    String title = "";

    @Email(message = "should be an email")
    String email = "nope";
  }

  @Test
  public void should_map_violations_to_field_errors() {
    ConstraintViolationException e =
        new ConstraintViolationException(
            Validation.buildDefaultValidatorFactory().getValidator().validate(new Param()));

    List<FieldErrorResource> errors = ConstraintViolationMapper.toFieldErrors(e);

    Assertions.assertEquals(2, errors.size());
    FieldErrorResource title =
        errors.stream().filter(error -> error.getField().equals("title")).findFirst().get();
    Assertions.assertEquals(Param.class.getName(), title.getResource());
    Assertions.assertEquals("NotBlank", title.getCode());
    Assertions.assertEquals("can't be empty", title.getMessage());
  }

  @Test
  public void should_group_messages_by_field() {
    Map<String, List<String>> grouped =
        ConstraintViolationMapper.groupByField(
            Arrays.asList(
                new FieldErrorResource("r", "email", "c", "taken"),
                new FieldErrorResource("r", "email", "c", "invalid"),
                new FieldErrorResource("r", "username", "c", "taken")));

    Assertions.assertEquals(Arrays.asList("taken", "invalid"), grouped.get("email"));
    Assertions.assertEquals(Arrays.asList("taken"), grouped.get("username"));
  }

  @Test
  public void should_strip_method_and_parameter_from_property_path() {
    Assertions.assertEquals("email", ConstraintViolationMapper.fieldName("email"));
    Assertions.assertEquals(
        "email", ConstraintViolationMapper.fieldName("createUser.registerParam.email"));
    Assertions.assertEquals(
        "param.email", ConstraintViolationMapper.fieldName("updateUser.command.param.email"));
  }
}
