package io.spring.graphql;

import com.netflix.graphql.dgs.DgsComponent;
import com.netflix.graphql.dgs.DgsData;
import graphql.schema.DataFetchingEnvironment;
import io.spring.application.data.ArticleData;
import io.spring.application.data.ProfileData;
import io.spring.graphql.DgsConstants.ARTICLE;
import io.spring.graphql.types.Article;
import io.spring.graphql.types.Profile;
import java.util.Map;

/** Resolves {@code Article.author} from the profile already composed by the query service. */
@DgsComponent
public class ArticleAuthorDatafetcher {

  @DgsData(parentType = ARTICLE.TYPE_NAME, field = ARTICLE.Author)
  public Profile getAuthor(DataFetchingEnvironment dataFetchingEnvironment) {
    Map<String, ArticleData> map = dataFetchingEnvironment.getLocalContext();
    Article article = dataFetchingEnvironment.getSource();
    ProfileData profileData = map.get(article.getSlug()).getProfileData();
    return Profile.newBuilder()
        .username(profileData.getUsername())
        .bio(profileData.getBio())
        .image(profileData.getImage())
        .following(profileData.isFollowing())
        .build();
  }
}
