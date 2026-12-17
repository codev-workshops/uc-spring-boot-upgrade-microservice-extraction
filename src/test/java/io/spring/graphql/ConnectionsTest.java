package io.spring.graphql;

import graphql.relay.PageInfo;
import io.spring.application.CursorPageParameter;
import io.spring.application.CursorPager;
import io.spring.application.CursorPager.Direction;
import io.spring.application.DateTimeCursor;
import io.spring.application.Node;
import java.util.ArrayList;
import java.util.Arrays;
import org.joda.time.DateTime;
import org.joda.time.DateTimeZone;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class ConnectionsTest {

  @Test
  public void should_require_first_or_last() {
    IllegalArgumentException e =
        Assertions.assertThrows(
            IllegalArgumentException.class,
            () -> Connections.toPage(null, null, null, null, 20, 1000));
    Assertions.assertEquals("first 和 last 必须只存在一个", e.getMessage());
  }

  @Test
  public void should_page_forward_with_first_and_after() {
    CursorPageParameter<DateTime> page = Connections.toPage(5, "1000", 7, "2000", 20, 1000);

    Assertions.assertEquals(Direction.NEXT, page.getDirection());
    Assertions.assertEquals(5, page.getLimit());
    Assertions.assertEquals(1000L, page.getCursor().getMillis());
  }

  @Test
  public void should_page_backward_with_last_and_before() {
    CursorPageParameter<DateTime> page = Connections.toPage(null, "1000", 7, "2000", 20, 1000);

    Assertions.assertEquals(Direction.PREV, page.getDirection());
    Assertions.assertEquals(7, page.getLimit());
    Assertions.assertEquals(2000L, page.getCursor().getMillis());
  }

  @Test
  public void should_apply_configured_default_and_max_limits() {
    CursorPageParameter<DateTime> capped = Connections.toPage(500, null, null, null, 15, 50);
    Assertions.assertEquals(50, capped.getLimit());

    CursorPageParameter<DateTime> defaulted = Connections.toPage(0, null, null, null, 15, 50);
    Assertions.assertEquals(15, defaulted.getLimit());

    CursorPageParameter<DateTime> defaultCappedByMax =
        Connections.toPage(0, null, null, null, 80, 50);
    Assertions.assertEquals(50, defaultCappedByMax.getLimit());
  }

  @Test
  public void should_build_page_info_from_pager() {
    DateTime first = new DateTime(1000L, DateTimeZone.UTC);
    DateTime last = new DateTime(2000L, DateTimeZone.UTC);
    Node a = () -> new DateTimeCursor(first);
    Node b = () -> new DateTimeCursor(last);

    PageInfo pageInfo =
        Connections.pageInfo(
            new CursorPager<>(new ArrayList<>(Arrays.asList(a, b)), Direction.NEXT, true));

    Assertions.assertEquals("1000", pageInfo.getStartCursor().getValue());
    Assertions.assertEquals("2000", pageInfo.getEndCursor().getValue());
    Assertions.assertTrue(pageInfo.isHasNextPage());
    Assertions.assertFalse(pageInfo.isHasPreviousPage());
  }

  @Test
  public void should_build_empty_page_info() {
    PageInfo pageInfo =
        Connections.pageInfo(new CursorPager<>(new ArrayList<Node>(), Direction.PREV, false));

    Assertions.assertNull(pageInfo.getStartCursor());
    Assertions.assertNull(pageInfo.getEndCursor());
  }
}
