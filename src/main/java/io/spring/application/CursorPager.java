package io.spring.application;

import java.util.Collections;
import java.util.List;
import lombok.Getter;

@Getter
public class CursorPager<T extends Node> {
  private List<T> data;
  private boolean next;
  private boolean previous;

  public CursorPager(List<T> data, Direction direction, boolean hasExtra) {
    this.data = data;

    if (direction == Direction.NEXT) {
      this.previous = false;
      this.next = hasExtra;
    } else {
      this.next = false;
      this.previous = hasExtra;
    }
  }

  /** Builds a pager from rows queried with {@link CursorPageParameter#getQueryLimit()}. */
  public static <T extends Node> CursorPager<T> of(List<T> rows, CursorPageParameter<?> page) {
    boolean hasExtra = trimToPage(rows, page);
    return new CursorPager<>(rows, page.getDirection(), hasExtra);
  }

  /**
   * Drops the look-ahead row of a {@link CursorPageParameter#getQueryLimit()} query and puts {@link
   * Direction#PREV} pages back in ascending order. Returns whether a look-ahead row was found.
   */
  public static boolean trimToPage(List<?> rows, CursorPageParameter<?> page) {
    boolean hasExtra = rows.size() > page.getLimit();
    if (hasExtra) {
      rows.remove(page.getLimit());
    }
    if (!page.isNext()) {
      Collections.reverse(rows);
    }
    return hasExtra;
  }

  public boolean hasNext() {
    return next;
  }

  public boolean hasPrevious() {
    return previous;
  }

  public PageCursor getStartCursor() {
    return data.isEmpty() ? null : data.get(0).getCursor();
  }

  public PageCursor getEndCursor() {
    return data.isEmpty() ? null : data.get(data.size() - 1).getCursor();
  }

  public enum Direction {
    PREV,
    NEXT
  }
}
