package io.spring.application;

import lombok.Data;
import lombok.NoArgsConstructor;

@NoArgsConstructor
@Data
public class Page {
  public static final int DEFAULT_LIMIT = 20;
  public static final int DEFAULT_MAX_LIMIT = 100;
  private int offset = 0;
  private int limit = DEFAULT_LIMIT;

  public Page(int offset, int limit) {
    this(offset, limit, DEFAULT_LIMIT, DEFAULT_MAX_LIMIT);
  }

  public Page(int offset, int limit, int defaultLimit, int maxLimit) {
    this.limit = Math.min(defaultLimit, maxLimit);
    setOffset(offset);
    setLimit(limit, maxLimit);
  }

  private void setOffset(int offset) {
    if (offset > 0) {
      this.offset = offset;
    }
  }

  private void setLimit(int limit, int maxLimit) {
    if (limit > maxLimit) {
      this.limit = maxLimit;
    } else if (limit > 0) {
      this.limit = limit;
    }
  }
}
