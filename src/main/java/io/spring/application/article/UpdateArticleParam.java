package io.spring.application.article;

import com.fasterxml.jackson.annotation.JsonRootName;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@JsonRootName("article")
@Schema(name = "UpdateArticleParam", description = "Payload for updating an existing article")
public class UpdateArticleParam {
  private String title = "";
  private String body = "";
  private String description = "";
}
