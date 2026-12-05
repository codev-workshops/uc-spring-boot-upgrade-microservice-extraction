package io.spring.application.readservice;

import io.spring.application.CacheNames;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.springframework.cache.annotation.Cacheable;

@Mapper
public interface TagReadService {
  @Cacheable(CacheNames.TAGS)
  List<String> all();
}
