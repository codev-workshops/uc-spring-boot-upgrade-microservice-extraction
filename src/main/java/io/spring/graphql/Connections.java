package io.spring.graphql;

import graphql.execution.DataFetcherResult;
import graphql.relay.DefaultConnectionCursor;
import graphql.relay.DefaultPageInfo;
import graphql.relay.PageInfo;
import io.spring.application.CursorPageParameter;
import io.spring.application.CursorPager;
import io.spring.application.CursorPager.Direction;
import io.spring.application.DateTimeCursor;
import io.spring.application.Node;
import io.spring.application.PageCursor;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.joda.time.DateTime;

/** Relay cursor-connection helpers shared by the connection datafetchers. */
final class Connections {
  private Connections() {}

  static void requireFirstOrLast(Integer first, Integer last) {
    if (first == null && last == null) {
      throw new IllegalArgumentException("first 和 last 必须只存在一个");
    }
  }

  /** {@code first}/{@code after} pages forward; otherwise {@code last}/{@code before} backward. */
  static CursorPageParameter<DateTime> toPage(
      Integer first, String after, Integer last, String before, int defaultLimit, int maxLimit) {
    requireFirstOrLast(first, last);
    if (first != null) {
      return new CursorPageParameter<>(
          DateTimeCursor.parse(after), first, Direction.NEXT, defaultLimit, maxLimit);
    }
    return new CursorPageParameter<>(
        DateTimeCursor.parse(before), last, Direction.PREV, defaultLimit, maxLimit);
  }

  static PageInfo pageInfo(CursorPager<?> pager) {
    return new DefaultPageInfo(
        toConnectionCursor(pager.getStartCursor()),
        toConnectionCursor(pager.getEndCursor()),
        pager.hasPrevious(),
        pager.hasNext());
  }

  /**
   * Builds a connection from {@code pager}. The local context maps each node's {@code key} to its
   * read model, for the nested datafetchers.
   */
  static <T extends Node, E, C> DataFetcherResult<C> toConnection(
      CursorPager<T> pager,
      Function<T, E> toEdge,
      BiFunction<PageInfo, List<E>, C> toConnection,
      Function<T, String> key) {
    List<E> edges = pager.getData().stream().map(toEdge).collect(Collectors.toList());
    return DataFetcherResult.<C>newResult()
        .data(toConnection.apply(pageInfo(pager), edges))
        .localContext(pager.getData().stream().collect(Collectors.toMap(key, node -> node)))
        .build();
  }

  private static DefaultConnectionCursor toConnectionCursor(PageCursor cursor) {
    return cursor == null ? null : new DefaultConnectionCursor(cursor.toString());
  }
}
