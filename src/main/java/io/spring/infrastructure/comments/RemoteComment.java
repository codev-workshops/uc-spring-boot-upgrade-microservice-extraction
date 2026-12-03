package io.spring.infrastructure.comments;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.joda.time.DateTime;

/** A comment as returned by comments-service. */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class RemoteComment {
  private String id;
  private String body;
  private String articleId;
  private String authorId;
  private DateTime createdAt;
  private DateTime updatedAt;
}
