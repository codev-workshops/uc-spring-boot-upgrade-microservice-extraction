package io.spring.application;

import io.spring.application.CursorPager.Direction;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class CursorPageParameter<T> {
  public static final int DEFAULT_LIMIT = 20;
  public static final int DEFAULT_MAX_LIMIT = 1000;
  private int limit = DEFAULT_LIMIT;
  private T cursor;
  private Direction direction;

  public CursorPageParameter(T cursor, int limit, Direction direction) {
    this(cursor, limit, direction, DEFAULT_LIMIT, DEFAULT_MAX_LIMIT);
  }

  public CursorPageParameter(
      T cursor, int limit, Direction direction, int defaultLimit, int maxLimit) {
    this.limit = Math.min(defaultLimit, maxLimit);
    setLimit(limit, maxLimit);
    setCursor(cursor);
    setDirection(direction);
  }

  public boolean isNext() {
    return direction == Direction.NEXT;
  }

  public int getQueryLimit() {
    return limit + 1;
  }

  private void setCursor(T cursor) {
    this.cursor = cursor;
  }

  private void setLimit(int limit, int maxLimit) {
    if (limit > maxLimit) {
      this.limit = maxLimit;
    } else if (limit > 0) {
      this.limit = limit;
    }
  }
}
