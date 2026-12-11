package io.spring.application;

import io.spring.application.CursorPager.Direction;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.joda.time.DateTime;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class CursorPagerTest {

  @Test
  public void should_drop_look_ahead_row_of_next_page() {
    List<String> rows = new ArrayList<>(Arrays.asList("a", "b", "c"));

    boolean hasExtra =
        CursorPager.trimToPage(rows, new CursorPageParameter<DateTime>(null, 2, Direction.NEXT));

    Assertions.assertTrue(hasExtra);
    Assertions.assertEquals(Arrays.asList("a", "b"), rows);
  }

  @Test
  public void should_reverse_previous_page() {
    List<String> rows = new ArrayList<>(Arrays.asList("c", "b", "a"));

    boolean hasExtra =
        CursorPager.trimToPage(rows, new CursorPageParameter<DateTime>(null, 2, Direction.PREV));

    Assertions.assertTrue(hasExtra);
    Assertions.assertEquals(Arrays.asList("b", "c"), rows);
  }

  @Test
  public void should_report_no_extra_row_for_short_page() {
    List<String> rows = new ArrayList<>(Arrays.asList("a"));

    Assertions.assertFalse(
        CursorPager.trimToPage(rows, new CursorPageParameter<DateTime>(null, 2, Direction.NEXT)));
    Assertions.assertEquals(Arrays.asList("a"), rows);
  }

  @Test
  public void should_build_pager_with_direction_flags() {
    DateTime now = new DateTime();
    List<Node> rows =
        new ArrayList<>(
            Arrays.asList(
                () -> new DateTimeCursor(now),
                () -> new DateTimeCursor(now.plusSeconds(1)),
                () -> new DateTimeCursor(now.plusSeconds(2))));

    CursorPager<Node> next =
        CursorPager.of(
            new ArrayList<>(rows), new CursorPageParameter<DateTime>(null, 2, Direction.NEXT));
    CursorPager<Node> prev =
        CursorPager.of(
            new ArrayList<>(rows), new CursorPageParameter<DateTime>(null, 2, Direction.PREV));

    Assertions.assertEquals(2, next.getData().size());
    Assertions.assertTrue(next.hasNext());
    Assertions.assertFalse(next.hasPrevious());
    Assertions.assertTrue(prev.hasPrevious());
    Assertions.assertFalse(prev.hasNext());
    Assertions.assertTrue(next.isNext());
    Assertions.assertFalse(next.isPrevious());
    Assertions.assertTrue(prev.isPrevious());
    Assertions.assertFalse(prev.isNext());
  }
}
