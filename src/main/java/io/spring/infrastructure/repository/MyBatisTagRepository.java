package io.spring.infrastructure.repository;

import io.spring.application.CacheNames;
import io.spring.core.article.Tag;
import io.spring.core.article.TagRepository;
import io.spring.infrastructure.mybatis.mapper.TagMapper;
import java.util.List;
import java.util.Optional;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class MyBatisTagRepository implements TagRepository {
  private final TagMapper tagMapper;

  public MyBatisTagRepository(TagMapper tagMapper) {
    this.tagMapper = tagMapper;
  }

  @Override
  @CacheEvict(cacheNames = CacheNames.TAGS, allEntries = true)
  public void save(Tag tag) {
    if (tagMapper.findById(tag.getId()) == null) {
      tagMapper.insert(tag);
    } else {
      tagMapper.update(tag);
    }
  }

  @Override
  public Optional<Tag> findById(String id) {
    return Optional.ofNullable(tagMapper.findById(id));
  }

  @Override
  public Optional<Tag> findByName(String name) {
    return Optional.ofNullable(tagMapper.findByName(name));
  }

  @Override
  public List<Tag> findAll() {
    return tagMapper.findAll();
  }

  @Override
  @Transactional
  @CacheEvict(
      cacheNames = {CacheNames.TAGS, CacheNames.ARTICLE_COUNTS},
      allEntries = true)
  public void remove(Tag tag) {
    tagMapper.deleteArticleRelations(tag.getId());
    tagMapper.delete(tag.getId());
  }
}
