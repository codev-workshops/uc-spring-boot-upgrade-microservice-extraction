package io.spring.infrastructure.mybatis.readservice;

import io.spring.CacheConfig;
import java.util.List;
import java.util.Set;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.cache.annotation.Cacheable;

@Mapper
public interface UserRelationshipQueryService {
  boolean isUserFollowing(
      @Param("userId") String userId, @Param("anotherUserId") String anotherUserId);

  Set<String> followingAuthors(@Param("userId") String userId, @Param("ids") List<String> ids);

  @Cacheable(cacheNames = CacheConfig.FOLLOWED_USERS, key = "#userId")
  List<String> followedUsers(@Param("userId") String userId);
}
