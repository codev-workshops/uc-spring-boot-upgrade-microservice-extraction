package io.spring.infrastructure;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app")
public class AppProperties {

  @Valid private Pagination pagination = new Pagination();
  @Valid private Security security = new Security();
  @Valid private Cors cors = new Cors();

  @Getter
  @Setter
  public static class Pagination {
    @Min(1)
    private int defaultLimit = 20;

    @Min(1)
    private int maxLimit = 100;

    @Min(1)
    private int cursorMaxLimit = 1000;
  }

  @Getter
  @Setter
  public static class Security {
    @Min(4)
    @Max(31)
    private int bcryptStrength = 10;
  }

  @Getter
  @Setter
  public static class Cors {
    private List<String> allowedOrigins = new ArrayList<>(List.of("*"));
    private List<String> allowedMethods =
        new ArrayList<>(List.of("HEAD", "GET", "POST", "PUT", "DELETE", "PATCH"));
    private List<String> allowedHeaders =
        new ArrayList<>(
            List.of("Authorization", "Cache-Control", "Content-Type", "X-Correlation-Id"));
    private List<String> exposedHeaders = new ArrayList<>(List.of("X-Correlation-Id"));
  }
}
