package io.spring.graphql;

import static io.spring.graphql.Connections.requireFirstOrLast;
import static io.spring.graphql.GraphQLMappers.toArticle;

import com.netflix.graphql.dgs.DgsComponent;
import com.netflix.graphql.dgs.DgsData;
import com.netflix.graphql.dgs.DgsDataFetchingEnvironment;
import com.netflix.graphql.dgs.DgsQuery;
import com.netflix.graphql.dgs.InputArgument;
import graphql.execution.DataFetcherResult;
import graphql.schema.DataFetchingEnvironment;
import io.spring.api.exception.ResourceNotFoundException;
import io.spring.application.ArticleQueryService;
import io.spring.application.CursorPageParameter;
import io.spring.application.CursorPager;
import io.spring.application.data.ArticleData;
import io.spring.application.data.CommentData;
import io.spring.core.user.User;
import io.spring.core.user.UserRepository;
import io.spring.graphql.DgsConstants.ARTICLEPAYLOAD;
import io.spring.graphql.DgsConstants.COMMENT;
import io.spring.graphql.DgsConstants.PROFILE;
import io.spring.graphql.DgsConstants.QUERY;
import io.spring.graphql.exception.AuthenticationException;
import io.spring.graphql.types.Article;
import io.spring.graphql.types.ArticleEdge;
import io.spring.graphql.types.ArticlesConnection;
import io.spring.graphql.types.Comment;
import io.spring.graphql.types.Profile;
import io.spring.infrastructure.AppProperties;
import java.util.Map;
import lombok.AllArgsConstructor;
import org.joda.time.DateTime;

@DgsComponent
@AllArgsConstructor
public class ArticleDatafetcher {

  private final ArticleQueryService articleQueryService;
  private final UserRepository userRepository;
  private final AppProperties appProperties;

  @DgsQuery(field = QUERY.Feed)
  public DataFetcherResult<ArticlesConnection> getFeed(
      @InputArgument("first") Integer first,
      @InputArgument("after") String after,
      @InputArgument("last") Integer last,
      @InputArgument("before") String before,
      DgsDataFetchingEnvironment dfe) {
    requireFirstOrLast(first, last);
    User current = SecurityUtil.getCurrentUser().orElseThrow(AuthenticationException::new);
    return toConnection(
        articleQueryService.findUserFeedWithCursor(current, toPage(first, after, last, before)));
  }

  @DgsData(parentType = PROFILE.TYPE_NAME, field = PROFILE.Feed)
  public DataFetcherResult<ArticlesConnection> userFeed(
      @InputArgument("first") Integer first,
      @InputArgument("after") String after,
      @InputArgument("last") Integer last,
      @InputArgument("before") String before,
      DgsDataFetchingEnvironment dfe) {
    requireFirstOrLast(first, last);
    Profile profile = dfe.getSource();
    User target =
        userRepository
            .findByUsername(profile.getUsername())
            .orElseThrow(ResourceNotFoundException::new);
    return toConnection(
        articleQueryService.findUserFeedWithCursor(target, toPage(first, after, last, before)));
  }

  @DgsData(parentType = PROFILE.TYPE_NAME, field = PROFILE.Favorites)
  public DataFetcherResult<ArticlesConnection> userFavorites(
      @InputArgument("first") Integer first,
      @InputArgument("after") String after,
      @InputArgument("last") Integer last,
      @InputArgument("before") String before,
      DgsDataFetchingEnvironment dfe) {
    requireFirstOrLast(first, last);
    Profile profile = dfe.getSource();
    return findRecentArticles(
        null, null, profile.getUsername(), toPage(first, after, last, before));
  }

  @DgsData(parentType = PROFILE.TYPE_NAME, field = PROFILE.Articles)
  public DataFetcherResult<ArticlesConnection> userArticles(
      @InputArgument("first") Integer first,
      @InputArgument("after") String after,
      @InputArgument("last") Integer last,
      @InputArgument("before") String before,
      DgsDataFetchingEnvironment dfe) {
    requireFirstOrLast(first, last);
    Profile profile = dfe.getSource();
    return findRecentArticles(
        null, profile.getUsername(), null, toPage(first, after, last, before));
  }

  @DgsData(parentType = DgsConstants.QUERY_TYPE, field = QUERY.Articles)
  public DataFetcherResult<ArticlesConnection> getArticles(
      @InputArgument("first") Integer first,
      @InputArgument("after") String after,
      @InputArgument("last") Integer last,
      @InputArgument("before") String before,
      @InputArgument("authoredBy") String authoredBy,
      @InputArgument("favoritedBy") String favoritedBy,
      @InputArgument("withTag") String withTag,
      DgsDataFetchingEnvironment dfe) {
    requireFirstOrLast(first, last);
    return findRecentArticles(withTag, authoredBy, favoritedBy, toPage(first, after, last, before));
  }

  private CursorPageParameter<DateTime> toPage(
      Integer first, String after, Integer last, String before) {
    AppProperties.Pagination pagination = appProperties.getPagination();
    return Connections.toPage(
        first, after, last, before, pagination.getDefaultLimit(), pagination.getCursorMaxLimit());
  }

  @DgsQuery(field = QUERY.Article)
  public DataFetcherResult<Article> getArticle(@InputArgument("slug") String slug) {
    User current = SecurityUtil.getCurrentUser().orElse(null);
    return toArticleResult(
        articleQueryService.findBySlug(slug, current).orElseThrow(ResourceNotFoundException::new));
  }

  @DgsData(parentType = ARTICLEPAYLOAD.TYPE_NAME, field = ARTICLEPAYLOAD.Article)
  public DataFetcherResult<Article> getArticlePayloadArticle(DataFetchingEnvironment dfe) {
    io.spring.core.article.Article article = dfe.getLocalContext();
    return findArticleById(article.getId());
  }

  @DgsData(parentType = COMMENT.TYPE_NAME, field = COMMENT.Article)
  public DataFetcherResult<Article> getCommentArticle(DataFetchingEnvironment dfe) {
    Comment comment = dfe.getSource();
    Map<String, CommentData> commentsById = dfe.getLocalContext();
    return findArticleById(commentsById.get(comment.getId()).getArticleId());
  }

  private DataFetcherResult<ArticlesConnection> findRecentArticles(
      String tag, String author, String favoritedBy, CursorPageParameter<DateTime> page) {
    User current = SecurityUtil.getCurrentUser().orElse(null);
    return toConnection(
        articleQueryService.findRecentArticlesWithCursor(tag, author, favoritedBy, page, current));
  }

  private DataFetcherResult<Article> findArticleById(String id) {
    User current = SecurityUtil.getCurrentUser().orElse(null);
    return toArticleResult(
        articleQueryService.findById(id, current).orElseThrow(ResourceNotFoundException::new));
  }

  private static DataFetcherResult<ArticlesConnection> toConnection(
      CursorPager<ArticleData> articles) {
    return Connections.toConnection(
        articles,
        article ->
            ArticleEdge.newBuilder()
                .cursor(article.getCursor().toString())
                .node(toArticle(article))
                .build(),
        (pageInfo, edges) ->
            ArticlesConnection.newBuilder().pageInfo(pageInfo).edges(edges).build(),
        ArticleData::getSlug);
  }

  private static DataFetcherResult<Article> toArticleResult(ArticleData articleData) {
    return DataFetcherResult.<Article>newResult()
        .localContext(Map.of(articleData.getSlug(), articleData))
        .data(toArticle(articleData))
        .build();
  }
}
