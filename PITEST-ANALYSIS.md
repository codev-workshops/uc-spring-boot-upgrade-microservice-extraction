# PIT mutation testing analysis

Mutation testing with [PIT](https://pitest.org) measures whether the test suite *detects* changes to the
production code, not just whether it executes it (JaCoCo line coverage of the mutated classes is already 98%).

## Setup

- Plugin: `info.solidsoft.pitest` 1.19.0 (PIT 1.22.1, `pitest-junit5-plugin` 1.2.3), configured in `build.gradle`.
- Run: `./gradlew pitest` (JDK 17). Reports: `build/reports/pitest/index.html` and `build/reports/pitest/mutations.xml`.
- Mutators: `STRONGER`. In PIT 1.22.1 the generated mutants come from `CONDITIONALS_BOUNDARY`, `MATH`, `VOID_METHOD_CALLS`,
  `REMOVE_CONDITIONALS` (`EQUAL_IF`/`EQUAL_ELSE`/`ORDER_IF`/`ORDER_ELSE`) and the return-value mutators
  (`TRUE_RETURNS`, `FALSE_RETURNS`, `EMPTY_RETURNS`, `NULL_RETURNS`, `PRIMITIVE_RETURNS`). `NEGATE_CONDITIONALS` is not
  part of the group in this PIT version; `REMOVE_CONDITIONALS_EQUAL_IF/ELSE` cover the same `==`/`!=` branches.
- Target classes: `io.spring.core.*`, `io.spring.application.*`, `io.spring.api.*`.
  `io.spring.infrastructure.*` (MyBatis) and `io.spring.graphql.*` (incl. generated DGS types/client) are out of scope.
  `io.spring.api.security.WebSecurityConfig` is excluded: it only builds the Spring Security filter chain.
- Target tests: `io.spring.*Test`, excluding `io.spring.selenium.*` (TestNG, not part of `test`).
- Lombok: `lombok.config` disables `@lombok.Generated`, so Lombok-generated `equals`/`hashCode`/`toString`/builders
  are mutated, consistent with the JaCoCo gate. They are reported separately below.
- `threads` = available processors (speed only; results are the same). No `mutationThreshold`: measurement only.
  PIT's default `avoidCallsTo` already covers SLF4J/commons-logging/log4j/JUL.

## Baseline (Phase 1)

**Mutation score: 864 / 1169 = 73.9%** (test strength 78%, 66 mutants with no coverage, 239 survived).
Runtime ~4 minutes on 8 threads.

| Package | Mutants | Killed | Survived | No coverage | Score | Alive in hand-written code |
|---|---:|---:|---:|---:|---:|---:|
| `io.spring.api` | 45 | 40 | 5 | 0 | 88.9% | 5 |
| `io.spring.api.exception` | 37 | 33 | 3 | 1 | 89.2% | 4 |
| `io.spring.api.security` | 21 | 19 | 2 | 0 | 90.5% | 2 |
| `io.spring.application` | 218 | 165 | 35 | 18 | 75.7% | 12 |
| `io.spring.application.article` | 31 | 30 | 0 | 1 | 96.8% | 0 |
| `io.spring.application.comment` | 6 | 6 | 0 | 0 | 100.0% | 0 |
| `io.spring.application.data` | 458 | 325 | 127 | 6 | 71.0% | 3 |
| `io.spring.application.favorite` | 5 | 5 | 0 | 0 | 100.0% | 0 |
| `io.spring.application.user` | 74 | 68 | 5 | 1 | 91.9% | 0 |
| `io.spring.core.article` | 91 | 54 | 16 | 21 | 59.3% | 3 |
| `io.spring.core.bookmark` | 36 | 26 | 9 | 1 | 72.2% | 0 |
| `io.spring.core.comment` | 28 | 11 | 6 | 11 | 39.3% | 0 |
| `io.spring.core.favorite` | 36 | 26 | 9 | 1 | 72.2% | 0 |
| `io.spring.core.service` | 7 | 7 | 0 | 0 | 100.0% | 0 |
| `io.spring.core.user` | 76 | 49 | 22 | 5 | 64.5% | 3 |
| **Total** | **1169** | **864** | **239** | **66** | **73.9%** | **32** |


### Where the survivors are

Of the 305 live mutants (survived + no coverage), **273 (90%) are in Lombok-generated methods** and only
**32 are in hand-written code**:

| Method kind | Live mutants | Assessment |
|---|---:|---|
| `hashCode` | 164 | Equivalent: changing the hash arithmetic (`MathMutator`, `PrimitiveReturns`, `field == null ? 43 : ...`) still yields a hash consistent with `equals`, so no test can observe it. |
| `equals` | 79 | Mostly killable: null-field branches and `canEqual` of id-based entities (`User`, `Article`, `Comment`, `Tag`), and `Page`/`CursorPageParameter` which have no equality test. One per class (`o == this` shortcut replaced with false) is equivalent. |
| `canEqual` | 14 | Equivalent: no subclass exists, so `canEqual` always returns true. |
| `toString` | 11 | Killable but low value (assert the field values appear). |
| `UpdateUserParam` builder | 5 | Killable: `@Builder.Default` not applied when a field is not set. |

Live mutants by mutator: `MathMutator` 98 (all `hashCode`), `REMOVE_CONDITIONALS_EQUAL_ELSE` 59,
`REMOVE_CONDITIONALS_EQUAL_IF` 58, `BooleanTrueReturnVals` 42, `PrimitiveReturns` 15, `EmptyObjectReturnVals` 13,
`BooleanFalseReturnVals` 7, `VOID_METHOD_CALLS` 5, `CONDITIONALS_BOUNDARY` 4, `NULL_RETURNS` 4.

### Prioritized surviving mutants (hand-written code)

| # | Class.method:line | Mutator | Why it survived |
|---:|---|---|---|
| 1 | `api.security.JwtTokenFilter.authenticate:47` | REMOVE_CONDITIONALS_EQUAL_ELSE | No test sends a token while an `Authentication` is already set, so replacing an existing authentication goes unnoticed. |
| 2 | `api.security.JwtTokenFilter.authenticate:56` | VOID_METHOD_CALLS (`setDetails`) | No test inspects the authentication's details (remote address / session). |
| 3 | `application.ArticleQueryService.findBookmarkedArticles:99` | VOID_METHOD_CALLS (`fillExtraInfo`) | Bookmark test only checks ids and count, not `favorited`/`favoritesCount`/`following`. |
| 4 | `application.ProfileQueryService.findByUsername:30` | REMOVE_CONDITIONALS_EQUAL_IF | Only the "is following" case is tested with a logged-in user, so `following` hard-wired to true survives. |
| 5 | `application.CommentQueryService.findById:23` | REMOVE_CONDITIONALS_EQUAL_IF | `findById` with an anonymous user (`user == null`) is never tested. |
| 6 | `api.ProfileApi.follow:36` | NULL_RETURNS | `follow` test only asserts status 200; a null `ResponseEntity` also yields 200 with an empty body. |
| 7 | `api.ProfileApi.unfollow:43` | NULL_RETURNS | Same as #6 for `DELETE .../follow`. |
| 8 | `api.ArticlesApi.getFeed:47` | NULL_RETURNS | `/articles/feed` response body is not asserted. |
| 9 | `api.CurrentUserApi.updateCurrentUser:44` | NULL_RETURNS | `PUT /user` test only asserts status 200. |
| 10 | `api.NewCommentParam.getBody:74` | EmptyObjectReturnVals | `CommentQueryService` is mocked, so the body passed to `createComment` (and saved) is never checked. |
| 11 | `core.user.User.update:38,42,46` (3) | REMOVE_CONDITIONALS | No unit test for `User.update`: partial updates with blank fields are not checked per field. |
| 12 | `core.article.Article.update:57,62,66` (3) | REMOVE_CONDITIONALS | No test for `Article.update` with some fields blank. |
| 13 | `application.data.ArticleStatsData.computeDaysSincePublished:30` (2) | REMOVE_CONDITIONALS_EQUAL_IF | Null `createdAt` / null `now` guards untested (Joda treats null as "now", so the mutant silently resets the value). |
| 14 | `api.exception.ErrorResourceSerializer.serialize:21` | REMOVE_CONDITIONALS_EQUAL_IF | No test with two errors on the same field; the mutant keeps only the last message. |
| 15 | `api.exception.ErrorResourceSerializer.serialize:39,40` (2) | VOID_METHOD_CALLS (`writeEndObject`) | Jackson's `AUTO_CLOSE_JSON_CONTENT` closes open objects, so the JSON stays valid under `ObjectMapper`; only visible with a raw generator. |
| 16 | `application.Page.setLimit:27` | CONDITIONALS_BOUNDARY | `limit = 0` is never tested (the mutant accepts 0 instead of the default 20). |
| 17 | `application.ArticleQueryService.findUserFeedWithCursor:59` | REMOVE_CONDITIONALS_EQUAL_ELSE | Without the "follows nobody" shortcut the mocked read service also returns an empty list; the test doesn't check the query is skipped. |
| 18 | `application.CursorPager.isNext/isPrevious:10,11` (4) | Boolean returns, no coverage | Lombok `@Getter` accessors are never called (tests use `hasNext()`/`hasPrevious()`); Jackson/GraphQL don't use them either. |
| 19 | `application.data.UserWithToken.getBio:9` | EmptyObjectReturnVals | Tests use `bio = ""`, so returning `""` is indistinguishable. |

### Equivalent / not worth killing (hand-written)

- `application.CursorPageParameter.setLimit:34` and `application.Page.setLimit:25` (`>` to `>=` on `MAX_LIMIT`): at the
  boundary both branches assign the same value (1000 / 100). Equivalent.
- `application.Page.setOffset:19` (`offset > 0` to `>= 0`): assigning 0 to a field that already defaults to 0. Equivalent.
- `api.exception.ErrorResourceSerializer` `printStackTrace` in the `IOException` catch (no coverage): unreachable when
  writing to an in-memory generator; not worth a test.
