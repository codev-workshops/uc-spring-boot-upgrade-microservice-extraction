package io.spring.graphql;

import static io.spring.graphql.Connections.requireFirstOrLast;
import static io.spring.graphql.GraphQLMappers.toComment;

import com.netflix.graphql.dgs.DgsComponent;
import com.netflix.graphql.dgs.DgsData;
import com.netflix.graphql.dgs.DgsDataFetchingEnvironment;
import com.netflix.graphql.dgs.InputArgument;
import graphql.execution.DataFetcherResult;
import io.spring.application.CommentQueryService;
import io.spring.application.CursorPager;
import io.spring.application.data.ArticleData;
import io.spring.application.data.CommentData;
import io.spring.core.user.User;
import io.spring.graphql.DgsConstants.ARTICLE;
import io.spring.graphql.DgsConstants.COMMENTPAYLOAD;
import io.spring.graphql.types.Article;
import io.spring.graphql.types.Comment;
import io.spring.graphql.types.CommentEdge;
import io.spring.graphql.types.CommentsConnection;
import io.spring.infrastructure.AppProperties;
import java.util.Map;
import lombok.AllArgsConstructor;

@DgsComponent
@AllArgsConstructor
public class CommentDatafetcher {
  private final CommentQueryService commentQueryService;
  private final AppProperties appProperties;

  @DgsData(parentType = COMMENTPAYLOAD.TYPE_NAME, field = COMMENTPAYLOAD.Comment)
  public DataFetcherResult<Comment> getComment(DgsDataFetchingEnvironment dfe) {
    CommentData comment = dfe.getLocalContext();
    return DataFetcherResult.<Comment>newResult()
        .data(toComment(comment))
        .localContext(Map.of(comment.getId(), comment))
        .build();
  }

  @DgsData(parentType = ARTICLE.TYPE_NAME, field = ARTICLE.Comments)
  public DataFetcherResult<CommentsConnection> articleComments(
      @InputArgument("first") Integer first,
      @InputArgument("after") String after,
      @InputArgument("last") Integer last,
      @InputArgument("before") String before,
      DgsDataFetchingEnvironment dfe) {
    requireFirstOrLast(first, last);
    User current = SecurityUtil.getCurrentUser().orElse(null);
    Article article = dfe.getSource();
    Map<String, ArticleData> articlesBySlug = dfe.getLocalContext();
    ArticleData articleData = articlesBySlug.get(article.getSlug());
    AppProperties.Pagination pagination = appProperties.getPagination();
    return toConnection(
        commentQueryService.findByArticleIdWithCursor(
            articleData.getId(),
            current,
            Connections.toPage(
                first,
                after,
                last,
                before,
                pagination.getDefaultLimit(),
                pagination.getCursorMaxLimit())));
  }

  private static DataFetcherResult<CommentsConnection> toConnection(
      CursorPager<CommentData> comments) {
    return Connections.toConnection(
        comments,
        comment ->
            CommentEdge.newBuilder()
                .cursor(comment.getCursor().toString())
                .node(toComment(comment))
                .build(),
        (pageInfo, edges) ->
            CommentsConnection.newBuilder().pageInfo(pageInfo).edges(edges).build(),
        CommentData::getId);
  }
}
