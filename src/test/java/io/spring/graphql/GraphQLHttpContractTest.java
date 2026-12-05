package io.spring.graphql;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.spring.core.article.Article;
import io.spring.core.article.ArticleRepository;
import io.spring.core.comment.Comment;
import io.spring.core.comment.CommentRepository;
import io.spring.core.user.User;
import io.spring.core.user.UserRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** Pins the HTTP contract of the DGS 5.x GraphQL endpoint (see MIGRATION-NOTES.md, phase1). */
@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
public class GraphQLHttpContractTest {
  private static final String TAGS_QUERY = "{\"query\":\"{ tags }\"}";

  private final MockMvc mvc;
  private final UserRepository userRepository;
  private final ArticleRepository articleRepository;
  private final CommentRepository commentRepository;

  @Autowired
  public GraphQLHttpContractTest(
      MockMvc mvc,
      UserRepository userRepository,
      ArticleRepository articleRepository,
      CommentRepository commentRepository) {
    this.mvc = mvc;
    this.userRepository = userRepository;
    this.articleRepository = articleRepository;
    this.commentRepository = commentRepository;
  }

  @Test
  public void acceptsJsonAndRawGraphQLBodies() throws Exception {
    mvc.perform(post("/graphql").contentType(MediaType.APPLICATION_JSON).content(TAGS_QUERY))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.tags").isArray());
    mvc.perform(post("/graphql").contentType("application/graphql").content("{ tags }"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.tags").isArray());
  }

  @Test
  public void rejectsJsonSentAsTextPlainOrWithoutContentType() throws Exception {
    mvc.perform(post("/graphql").contentType(MediaType.TEXT_PLAIN).content(TAGS_QUERY))
        .andExpect(status().isUnsupportedMediaType());
    mvc.perform(post("/graphql").content(TAGS_QUERY)).andExpect(status().isUnsupportedMediaType());
  }

  @Test
  public void rejectsEmptyQueryWithBadRequest() throws Exception {
    mvc.perform(
            post("/graphql").contentType(MediaType.APPLICATION_JSON).content("{\"query\":\"\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].extensions.errorType").value("BAD_REQUEST"));
  }

  @Test
  public void resolvesArticleOfEachCommentInAConnection() throws Exception {
    User user = new User("nested@example.com", "nested", "123", "", "");
    userRepository.save(user);
    Article article = new Article("Nested comments", "desc", "body", List.of(), user.getId());
    articleRepository.save(article);
    commentRepository.save(new Comment("first", user.getId(), article.getId()));
    commentRepository.save(new Comment("second", user.getId(), article.getId()));

    String query =
        "{\"query\":\"{ article(slug: \\\""
            + article.getSlug()
            + "\\\") {"
            + " comments(first: 10) { edges { node { body article { slug } } } } } }\"}";
    mvc.perform(post("/graphql").contentType(MediaType.APPLICATION_JSON).content(query))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.errors").doesNotExist())
        .andExpect(jsonPath("$.data.article.comments.edges.length()").value(2))
        .andExpect(
            jsonPath("$.data.article.comments.edges[*].node.article.slug")
                .value(contains(article.getSlug(), article.getSlug())));
  }
}
