package io.spring.graphql;

import com.netflix.graphql.dgs.DgsComponent;
import com.netflix.graphql.dgs.DgsMutation;
import com.netflix.graphql.dgs.InputArgument;
import graphql.execution.DataFetcherResult;
import io.spring.application.article.ArticleCommandService;
import io.spring.application.article.NewArticleParam;
import io.spring.application.article.UpdateArticleParam;
import io.spring.application.favorite.FavoriteService;
import io.spring.core.article.Article;
import io.spring.core.user.User;
import io.spring.graphql.DgsConstants.MUTATION;
import io.spring.graphql.exception.AuthenticationException;
import io.spring.graphql.types.ArticlePayload;
import io.spring.graphql.types.CreateArticleInput;
import io.spring.graphql.types.DeletionStatus;
import io.spring.graphql.types.UpdateArticleInput;
import java.util.Collections;
import lombok.AllArgsConstructor;

@DgsComponent
@AllArgsConstructor
public class ArticleMutation {

  private final ArticleCommandService articleCommandService;
  private final FavoriteService favoriteService;

  @DgsMutation(field = MUTATION.CreateArticle)
  public DataFetcherResult<ArticlePayload> createArticle(
      @InputArgument("input") CreateArticleInput input) {
    User user = currentUser();
    NewArticleParam newArticleParam =
        NewArticleParam.builder()
            .title(input.getTitle())
            .description(input.getDescription())
            .body(input.getBody())
            .tagList(input.getTagList() == null ? Collections.emptyList() : input.getTagList())
            .build();
    return articlePayload(articleCommandService.createArticle(newArticleParam, user));
  }

  @DgsMutation(field = MUTATION.UpdateArticle)
  public DataFetcherResult<ArticlePayload> updateArticle(
      @InputArgument("slug") String slug, @InputArgument("changes") UpdateArticleInput params) {
    // An unknown slug is NOT_FOUND even for anonymous callers.
    Article article = articleCommandService.findBySlug(slug);
    User user = currentUser();
    UpdateArticleParam updateArticleParam =
        new UpdateArticleParam(params.getTitle(), params.getBody(), params.getDescription());
    return articlePayload(articleCommandService.updateArticle(article, updateArticleParam, user));
  }

  @DgsMutation(field = MUTATION.FavoriteArticle)
  public DataFetcherResult<ArticlePayload> favoriteArticle(@InputArgument("slug") String slug) {
    return articlePayload(favoriteService.favorite(slug, currentUser()));
  }

  @DgsMutation(field = MUTATION.UnfavoriteArticle)
  public DataFetcherResult<ArticlePayload> unfavoriteArticle(@InputArgument("slug") String slug) {
    return articlePayload(favoriteService.unfavorite(slug, currentUser()));
  }

  @DgsMutation(field = MUTATION.DeleteArticle)
  public DeletionStatus deleteArticle(@InputArgument("slug") String slug) {
    articleCommandService.deleteArticle(slug, currentUser());
    return DeletionStatus.newBuilder().success(true).build();
  }

  private static User currentUser() {
    return SecurityUtil.getCurrentUser().orElseThrow(AuthenticationException::new);
  }

  private static DataFetcherResult<ArticlePayload> articlePayload(Article article) {
    return DataFetcherResult.<ArticlePayload>newResult()
        .data(ArticlePayload.newBuilder().build())
        .localContext(article)
        .build();
  }
}
