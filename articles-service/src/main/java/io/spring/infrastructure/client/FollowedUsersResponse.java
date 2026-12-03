package io.spring.infrastructure.client;

import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class FollowedUsersResponse {
  private List<String> userIds = new ArrayList<>();
}
