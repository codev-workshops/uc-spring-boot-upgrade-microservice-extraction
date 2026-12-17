package io.spring.application;

import io.spring.application.readservice.TagReadService;
import java.util.List;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@AllArgsConstructor
public class TagsQueryService {
  private final TagReadService tagReadService;

  public List<String> allTags() {
    return tagReadService.all();
  }
}
