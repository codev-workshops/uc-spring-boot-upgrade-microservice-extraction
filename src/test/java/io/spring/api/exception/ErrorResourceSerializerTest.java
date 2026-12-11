package io.spring.api.exception;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Arrays;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class ErrorResourceSerializerTest {

  private final ErrorResource errors =
      new ErrorResource(
          Arrays.asList(
              new FieldErrorResource("user", "email", "Email", "should be an email"),
              new FieldErrorResource("user", "email", "Duplicated", "email already exist")));

  @Test
  public void should_group_messages_of_the_same_field() throws Exception {
    String json = new ObjectMapper().writeValueAsString(errors);

    Assertions.assertEquals(
        "{\"errors\":{\"email\":[\"should be an email\",\"email already exist\"]}}", json);
  }

  @Test
  public void should_close_the_json_objects_itself() throws Exception {
    ObjectMapper mapper = new ObjectMapper();
    mapper.getFactory().disable(JsonGenerator.Feature.AUTO_CLOSE_JSON_CONTENT);

    Assertions.assertEquals(
        "{\"errors\":{\"email\":[\"should be an email\",\"email already exist\"]}}",
        mapper.writeValueAsString(errors));
  }
}
