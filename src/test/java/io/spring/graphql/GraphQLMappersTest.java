package io.spring.graphql;

import io.spring.application.data.CommentData;
import io.spring.application.data.ProfileData;
import io.spring.graphql.types.Comment;
import io.spring.graphql.types.Profile;
import org.joda.time.DateTime;
import org.joda.time.DateTimeZone;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class GraphQLMappersTest {

  @Test
  public void should_map_comment_updated_at_from_its_own_timestamp() {
    DateTime createdAt = new DateTime(2020, 1, 1, 0, 0, DateTimeZone.UTC);
    DateTime updatedAt = new DateTime(2020, 1, 2, 0, 0, DateTimeZone.UTC);
    CommentData commentData =
        new CommentData(
            "c1", "body", "a1", createdAt, updatedAt, new ProfileData("u", "n", "", "", false));

    Comment comment = GraphQLMappers.toComment(commentData);

    Assertions.assertEquals("2020-01-01T00:00:00.000Z", comment.getCreatedAt());
    Assertions.assertEquals("2020-01-02T00:00:00.000Z", comment.getUpdatedAt());
  }

  @Test
  public void should_map_profile() {
    Profile profile = GraphQLMappers.toProfile(new ProfileData("id", "jake", "bio", "img", true));

    Assertions.assertEquals("jake", profile.getUsername());
    Assertions.assertEquals("bio", profile.getBio());
    Assertions.assertEquals("img", profile.getImage());
    Assertions.assertTrue(profile.getFollowing());
  }
}
