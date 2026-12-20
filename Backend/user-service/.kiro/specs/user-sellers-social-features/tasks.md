# Implementation Plan: User&Sellers Social Features (user-service)

## Overview

Implement LinkedIn/Facebook-style social features (posts with visibility, likes, shares, follows, personalized feed) inside the existing `user-service` Spring Boot module (base package `tn.esprit.userservice`, Java 17, Boot 4.0.9). The plan follows the design's layering: configuration → entities → repositories → DTOs → exceptions → config/client/mapper/guard → services → controllers → tests → verification → delivery notes. Every class name, package, signature, and property below is taken directly from the approved design document. No new dependencies beyond `spring-boot-starter-validation`; `UserServiceApplication.java` stays unchanged; JPQL only; constructor injection only; no Spring Security, Docker, Gateway, or realm files; no seeded data.

## Tasks

- [x] 1. Build and configuration foundation
  - [x] 1.1 Add validation dependency to `pom.xml`
    - Add exactly one new dependency: `org.springframework.boot:spring-boot-starter-validation` (no version tag — managed by the Boot parent) alongside the existing dependencies.
    - Do not remove, re-version, or reorder-scope any existing dependency; keep Lombok annotation-processor paths, springdoc, MySQL connector, Eureka client, and both test starters untouched.
    - _Requirements: 1.1, 17.4_
  - [x] 1.2 Rewrite `src/main/resources/application.properties` to the design's exact target content
    - Keep the existing `spring.application.name=user-service` line and the four `eureka.*` lines verbatim.
    - Add: `server.port=8081`; `spring.datasource.url=jdbc:mysql://localhost:3306/user_service_db?createDatabaseIfNotExist=true`; `spring.datasource.username=${DB_USER:root}`; `spring.datasource.password=${DB_PASSWORD:}`; `spring.jpa.hibernate.ddl-auto=update`; `spring.jpa.open-in-view=false`; `spring.jpa.show-sql=true`; `springdoc.swagger-ui.path=/swagger-ui.html`; `keycloak.enabled=false`; `keycloak.base-url=http://localhost:8080`; `keycloak.realm=localcart`; `keycloak.client-id=user-service`; `keycloak.client-secret=change-me`.
    - Do NOT add a Hibernate dialect property (auto-detected) and do not add any other property.
    - _Requirements: 1.2, 1.3, 1.4, 1.5, 12.1_

- [~] 2. Persistence entities (package `tn.esprit.userservice.entity`)
  - [x] 2.1 Create `Visibility` enum
    - `public enum Visibility { PUBLIC, FOLLOWERS }` — stored as STRING on the `Post` entity.
    - _Requirements: 3.1_
  - [x] 2.2 Create `Post` entity mapped to table `posts`
    - Fields per design: `id Long` (`@Id @GeneratedValue(IDENTITY)`), `authorId String` (`@Column(name="authorId", nullable=false)`), `content String` (`columnDefinition="TEXT"`, nullable=false — DTO-layer validation only, no `@NotBlank` here), `imageUrl String` (nullable), `visibility Visibility` (`@Enumerated(EnumType.STRING)`, column length 16, nullable=false), `originalPostId Long` (nullable), `likesCount long` and `sharesCount long` (`@Builder.Default` 0L, nullable=false), `createdAt Instant` (nullable=false, `updatable=false`) set in `@PrePersist onCreate()` when null.
    - `@Table(name="posts", indexes=@Index(name="idx_posts_author_id", columnList="authorId, id"))`.
    - Lombok `@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder` (all four). Plain columns only — no `@ManyToOne`, no FK to users or posts.
    - _Requirements: 3.1, 3.2, 3.5, 17.8_
  - [x] 2.3 Create `Like` entity mapped to table `likes`
    - Fields: `id Long` (IDENTITY), `postId Long` (plain value column, nullable=false), `userId String` (nullable=false), `createdAt Instant` via `@PrePersist`.
    - `@Table(name="likes", uniqueConstraints=@UniqueConstraint(name="uk_likes_post_user", columnNames={"postId","userId"}), indexes=@Index(name="idx_likes_post", columnList="postId"))`.
    - Same four Lombok annotations; no relationship mappings.
    - _Requirements: 3.3, 3.5_
  - [x] 2.4 Create `Follow` entity mapped to table `follows`
    - Fields: `id Long` (IDENTITY), `followerId String`, `followedId String` (both nullable=false plain columns), `createdAt Instant` via `@PrePersist`.
    - `@Table(name="follows", uniqueConstraints=@UniqueConstraint(name="uk_follows_follower_followed", columnNames={"followerId","followedId"}), indexes={ @Index(name="idx_follows_follower", columnList="followerId"), @Index(name="idx_follows_followed", columnList="followedId") })`.
    - Same four Lombok annotations.
    - _Requirements: 3.4, 3.5, 17.8_

- [~] 3. Repository layer (package `tn.esprit.userservice.repository`)
  - [x] 3.1 Create `PostRepository extends JpaRepository<Post, Long>`
    - JPQL feed query exactly as in the design: `select p from Post p where (p.authorId = :viewer or p.authorId in :followedIds) and (:cursor is null or p.id < :cursor) order by p.id desc`, method `List<Post> findFeedPage(@Param("viewer") String viewer, @Param("followedIds") Collection<String> followedIds, @Param("cursor") Long cursor, Pageable pageable)` — Pageable supplies LIMIT only; offset always 0.
    - If a given Hibernate build mishandles the nullable `:cursor` parameter, split into two variants (`findFeedPage` / `findFeedPageBefore`) — allowed implementation detail from the design.
    - `@Modifying` atomic counters: `int incrementLikesCount(Long postId)` (`update Post p set p.likesCount = p.likesCount + 1 where p.id = :postId`), `int decrementLikesCount(Long postId)` with the `case when p.likesCount > 0 then p.likesCount - 1 else 0 end` clamp, `int incrementSharesCount(Long postId)`.
    - `long countByOriginalPostId(Long originalPostId)`.
    - JPQL only — no native SQL.
    - _Requirements: 4.1, 4.2, 4.3, 17.2_
  - [x] 3.2 Create `LikeRepository extends JpaRepository<Like, Long>`
    - `boolean existsByPostIdAndUserId(Long postId, String userId)`, `boolean existsByPostId(Long postId)`, `long deleteByPostIdAndUserId(Long postId, String userId)` (derived `@Modifying` delete returning deleted-row count), `@Modifying long deleteByPostId(Long postId)`, `long countByPostId(Long postId)`.
    - _Requirements: 4.4_
  - [x] 3.3 Create `FollowRepository extends JpaRepository<Follow, Long>`
    - `boolean existsByFollowerIdAndFollowedId(String followerId, String followedId)`, `long deleteByFollowerIdAndFollowedId(String followerId, String followedId)` (returns deleted rows), `Page<Follow> findByFollowedId(String followedId, Pageable pageable)`, JPQL `@Query("select f.followedId from Follow f where f.followerId = :followerId") List<String> findFollowedIds(@Param("followerId") String followerId)`.
    - _Requirements: 4.5_

- [~] 4. DTO records (package `tn.esprit.userservice.dto`)
  - [x] 4.1 Create request records `CreatePostRequest` and `SharePostRequest`
    - `CreatePostRequest(@NotBlank @Size(max=5000) String content, String imageUrl, Visibility visibility)` — null visibility defaults to PUBLIC at the service layer.
    - `SharePostRequest(@Size(max=5000) String comment, Visibility visibility)` — comment optional/empty allowed.
    - _Requirements: 5.1, 5.2, 5.7_
  - [x] 4.2 Create response records `PostResponse`, `FeedResponse`, `FollowerResponse`, `LikeResultResponse`
    - `PostResponse(Long id, String authorId, String content, String imageUrl, Visibility visibility, Long originalPostId, long likesCount, long sharesCount, Instant createdAt, boolean likedByMe)`.
    - `FeedResponse(List<PostResponse> items, Long nextCursor)`, `FollowerResponse(String userId, Instant followedAt)`, `LikeResultResponse(Long postId, long likesCount)`.
    - Records only; no JPA entity appears in any response body.
    - _Requirements: 5.3, 5.4, 5.5, 13.5_

- [~] 5. Exception layer (package `tn.esprit.userservice.exception`)
  - [x] 5.1 Create the exception family
    - `BadRequestException`, `MissingCurrentUserException extends BadRequestException`, `ResourceNotFoundException`, `ForbiddenOperationException`, `ConflictException`, `ServiceUnavailableException` — all `RuntimeException` subclasses with message-bearing constructors.
    - _Requirements: 14.1_
  - [x] 5.2 Create `GlobalExceptionHandler` (`@RestControllerAdvice`)
    - Handlers returning `ProblemDetail.forStatusAndDetail(...)`: `ResourceNotFoundException` → 404, `ForbiddenOperationException` → 403, `ConflictException` → 409, `BadRequestException` (covers `MissingCurrentUserException`, detail "X-User-Id header is required") → 400, `ServiceUnavailableException` → 503.
    - `MethodArgumentNotValidException` → 400 with `ProblemDetail.setProperty("errors", List<"field: message">)` naming offending fields.
    - `MethodArgumentTypeMismatchException`, `HttpMessageNotReadableException`, `MissingServletRequestParameterException` → 400.
    - Fallback `Exception` → 500: log server-side at ERROR, return generic detail "Unexpected error" with no message/cause/stack-trace content in the body.
    - Set a human `title` on each ProblemDetail (e.g. "Post not found", "Already liked").
    - _Requirements: 14.2, 14.3, 14.4, 14.5, 14.6_

- [~] 6. Configuration components (package `tn.esprit.userservice.config`)
  - [x] 6.1 Create `KeycloakProperties` record and register it
    - `@ConfigurationProperties(prefix = "keycloak") public record KeycloakProperties(boolean enabled, String baseUrl, String realm, String clientId, String clientSecret)`; register via `@EnableConfigurationProperties(KeycloakProperties.class)` (on `OpenApiConfig` or a small `PropertiesConfig`).
    - _Requirements: 12.1, 12.2_
  - [x] 6.2 Create `OpenApiConfig`
    - `@Configuration` class exposing an `OpenAPI` bean: title `LocalCart - User&Sellers API`, version `1.0`, short description, server `http://localhost:8081`, and a reusable `X-User-Id` header parameter component (`Components().addParameters("XUserId", HeaderParameter named "X-User-Id", required=true, description "Keycloak sub of the acting user")`).
    - _Requirements: 15.1, 2.3_
  - [x] 6.3 Create current-user resolution: `CurrentUser` record, `@CurrentUserId` annotation, `CurrentUserArgumentResolver`
    - `public record CurrentUser(String id) {}`; `@Target(ElementType.PARAMETER) @Retention(RetentionPolicy.RUNTIME) public @interface CurrentUserId {}`.
    - `@Component CurrentUserArgumentResolver implements HandlerMethodArgumentResolver, WebMvcConfigurer` per the design: `supportsParameter` requires the `@CurrentUserId` annotation on a `String` parameter; `resolveArgument` reads the `X-User-Id` header and throws `MissingCurrentUserException` when absent/blank; `addArgumentResolvers` registers itself — the single registration point (no separate `WebMvcConfig` needed).
    - Controllers obtain the caller id only via `@CurrentUserId String currentUserId`; no controller touches `HttpServletRequest`.
    - _Requirements: 2.1, 2.2, 2.4_

- [~] 7. Keycloak client (package `tn.esprit.userservice.client`)
  - [x] 7.1 Create `KeycloakClient`
    - `@Component @RequiredArgsConstructor`; depends on `KeycloakProperties`; builds a Spring `RestClient` lazily with `ClientHttpRequestFactorySettings`-based timeouts (2 s connect / 3 s read) — no extra HTTP-client dependency.
    - `userExists(String userId)`: when `props.enabled()` is false, return `true` immediately with zero HTTP calls; otherwise obtain a cached admin token (client_credentials POST to `{base-url}/realms/{realm}/protocol/openid-connect/token`, parse `access_token`/`expires_in`, `volatile` holder with synchronized refresh, 30 s expiry margin), then `GET {base-url}/admin/realms/{realm}/users/{userId}` with Bearer token: 2xx → `true`, 404 → `false`, connect/read errors or other RestClient failures → `throw new ServiceUnavailableException("Keycloak")`.
    - `userExists` is the only I/O method; invoked exclusively from `FollowService.follow(...)`.
    - _Requirements: 12.1, 12.2, 12.3, 12.4, 12.5, 17.7_

- [~] 8. Shared domain components (packages `tn.esprit.userservice.mapper`, `tn.esprit.userservice.service`)
  - [x] 8.1 Create `PostMapper`
    - Component (or static utility) with `PostResponse toResponse(Post p, boolean likedByMe)` — the single entity→DTO translation point mapping every `PostResponse` field including counters and `createdAt`.
    - _Requirements: 5.5, 8.5_
  - [x] 8.2 Create `VisibilityGuard` shared closure component
    - `@Component @RequiredArgsConstructor class VisibilityGuard` depending on `FollowRepository`, exposing `void ensureVisible(Post post, String requesterId)`: PUBLIC → pass; FOLLOWERS → pass iff `requesterId.equals(post.getAuthorId())` or `followRepository.existsByFollowerIdAndFollowedId(requesterId, post.getAuthorId())`; otherwise throw `ForbiddenOperationException`. Missing-post checks stay with the callers (404 branch).
    - Used by `PostService` (getById, share) and `LikeService` (like); the closure exists in exactly one place so it cannot drift between endpoints.
    - _Requirements: 6.2, 6.3, 8.2, 9.3_

- [~] 9. Service layer (package `tn.esprit.userservice.service`)
  - [x] 9.1 Implement `PostService`
    - Constructor injection of `PostRepository`, `LikeRepository`, `FollowRepository` (for feed via followed ids), `VisibilityGuard`, `PostMapper`.
    - `@Transactional create(String authorId, CreatePostRequest req)`: apply `visibility == null ? PUBLIC` default, build `Post` (counters 0, `originalPostId` null, content from request), save via repository (createdAt from `@PrePersist`), return `toResponse(post, false)`.
    - `@Transactional(readOnly=true) getById(String requesterId, Long id)`: `findById` else `ResourceNotFoundException` (404); `visibilityGuard.ensureVisible(post, requesterId)` (403); return `toResponse(post, likeRepository.existsByPostIdAndUserId(id, requesterId))`.
    - `@Transactional(readOnly=true) feed(String viewerId, Long cursor, Integer size)`: resolve size with `DEFAULT_FEED_SIZE = 20` / `MAX_FEED_SIZE = 50` (`size == null ? 20 : min(max(size,1),50)`); load `findFollowedIds(viewerId)`; call `findFeedPage(viewerId, followed, cursor, PageRequest.of(0, resolved + 1))`; `hasMore = page.size() > resolved`; trim to `resolved`; `nextCursor = hasMore ? last id of trimmed page : null`; map each item with `likedByMe = likeRepository.existsByPostIdAndUserId(p.getId(), viewerId)`; never re-sort in Java and never call Keycloak.
    - `@Transactional share(String sharerId, Long postId, SharePostRequest req)`: load post else 404; `ensureVisible` (403); flatten `originalId = post.getOriginalPostId() != null ? post.getOriginalPostId() : post.getId()`; save new Post (`authorId=sharerId`, `content = req.comment() == null ? "" : req.comment()`, `imageUrl=null`, visibility default PUBLIC, `originalPostId=originalId`, counters 0); `postRepository.incrementSharesCount(originalId)` — increments the original post's counter only; return mapped new post.
    - `@Transactional delete(String requesterId, Long postId)`: load post else 404; `if (!post.getAuthorId().equals(requesterId)) throw ForbiddenOperationException` (403); `likeRepository.deleteByPostId(postId)` then `postRepository.delete(post)` — shares referencing `originalPostId` untouched (no cascade).
    - _Requirements: 6.1, 6.2, 6.3, 6.4, 6.5, 7.1, 7.2, 7.3, 7.4, 7.5, 7.6, 9.1, 9.2, 9.3, 9.4, 9.5, 10.1, 10.2, 10.3, 10.4_
  - [x] 9.2 Implement `LikeService`
    - Constructor injection of `PostRepository`, `LikeRepository`, `VisibilityGuard`.
    - `@Transactional like(String userId, Long postId)`: load post else `ResourceNotFoundException`; `ensureVisible` — an invisible FOLLOWERS post is surfaced as 404 (per Req 8.2, not 403); if `existsByPostIdAndUserId(postId, userId)` throw `ConflictException` (409, no insert); save `Like.builder().postId(postId).userId(userId).build()`; `postRepository.incrementLikesCount(postId)`; return `new LikeResultResponse(postId, re-read likesCount from repository after the atomic update)`.
    - `@Transactional unlike(String userId, Long postId)`: `long deleted = likeRepository.deleteByPostIdAndUserId(postId, userId)`; `if (deleted > 0) postRepository.decrementLikesCount(postId)`; always complete normally (controller 204) including when nothing was deleted or the post no longer exists — idempotent, never below 0 thanks to the clamped JPQL decrement.
    - _Requirements: 8.1, 8.2, 8.3, 8.4, 8.5_
  - [x] 9.3 Implement `FollowService`
    - Constructor injection of `FollowRepository`, `KeycloakClient`.
    - `@Transactional follow(String followerId, String targetId)`: self-follow → `BadRequestException("Cannot follow yourself")` (400, before any external call); existing edge → `ConflictException` (409, before Keycloak); `if (!keycloakClient.userExists(targetId)) throw ResourceNotFoundException("User", targetId)` (404); then `followRepository.save(Follow.builder().followerId(followerId).followedId(targetId).build())`.
    - `@Transactional unfollow(String followerId, String targetId)`: `deleteByFollowerIdAndFollowedId(...)`, ignore return value, always complete (204 idempotent).
    - `@Transactional(readOnly=true) followers(String userId, int page, int size)`: `followRepository.findByFollowedId(userId, PageRequest.of(clamp(page, >=0), clamp(size, 1..100)))` mapped to `List<FollowerResponse>(followerId, createdAt)`; zero Keycloak calls.
    - _Requirements: 11.1, 11.2, 11.3, 11.4, 11.5, 11.6, 11.7, 11.8_

- [~] 10. REST controllers (package `tn.esprit.userservice.controller`)
  - [x] 10.1 Implement `PostController` (`@RequestMapping("/api/posts")`)
    - `@RequiredArgsConstructor`, no field `@Autowired`, no business logic; delegate to `PostService`/`LikeService` and set status/headers only.
    - `POST /api/posts` with `@Valid @RequestBody CreatePostRequest` → `ResponseEntity.created(URI.create("/api/posts/" + response.id())).body(response)` (201 + Location).
    - Declare `@GetMapping("/feed")` for `GET /api/posts/feed?cursor=&size=` BEFORE the id mapping; return `FeedResponse` 200. Cursor/size are optional `Long`/`Integer` query params (bad types surface as 400 via the advice).
    - `GET /{id:\\d+}` → 200 `PostResponse` (404/403/400 per service/advice); `DELETE /{id:\\d+}` → 204; `POST /{id:\\d+}/likes` → 201 `LikeResultResponse`; `DELETE /{id:\\d+}/likes` → 204 (idempotent); `POST /{id:\\d+}/shares` with `@Valid SharePostRequest` → 201 `PostResponse` of the new share (+Location).
    - Every current-user endpoint takes `@CurrentUserId String currentUserId`; annotate the class/methods with `@Tag(name="Posts")`, `@Operation(summary=...)`, `@ApiResponses` for the documented codes, and reference the reusable `X-User-Id` header parameter (`@Parameter(ref = "XUserId")`).
    - _Requirements: 13.1, 13.2, 13.3, 13.4, 13.5, 13.6, 13.8, 13.9, 2.3_
  - [x] 10.2 Implement `FollowController` (`@RequestMapping("/api/users")`)
    - Same hygiene rules (`@RequiredArgsConstructor`, `@Valid` bodies, no logic, `@CurrentUserId`).
    - `POST /{id:\\d+}/follow` → 201; `DELETE /{id:\\d+}/follow` → 204; `GET /{id:\\d+}/followers?page=&size=` → 200 list of `FollowerResponse`. The target user id is a path `String` variable passed to the service; `@Tag(name="Users")`, `@Operation`, `@ApiResponses`, and the `X-User-Id` header parameter reference on all three endpoints.
    - _Requirements: 13.7, 13.8, 13.9, 13.10, 2.3_

- [~] 11. Checkpoint — compile the full vertical slice
  - Run `mvn clean compile` and fix every compilation error before starting the test phase; confirm no class outside the allowed packages was modified and `UserServiceApplication.java` is untouched.
  - Ensure all tests written so far (if any) still compile; ask the user if questions arise.

- [ ] 12. Test suites (optional, skippable for a faster MVP — no MySQL, no Eureka, no new dependencies)
  - [ ] 12.1 Build the randomized test harness under `src/test/java/tn/esprit/userservice/support`
    - `TestData` (seeded `Random` user ids, post ids, contents covering blank/whitespace/lengths 0,1,4999,5000,5001/unicode/null visibility), `FeedModel` (in-memory eligible/expectedPage oracle), `LikeStateModel` / `FollowStateModel` (pair sets + projected counters), `MockRepoHarness` (Mockito mocks plus an oracle-backed in-memory `PostRepository` double honoring `findFeedPage`, increment/decrement, `countByOriginalPostId`). Each property test runs ≥ 100 seeded iterations and prints its seed on failure.
    - _Requirements: 17.5, 17.4_
  - [ ] 12.2 Write property tests for like counter protocol and uniqueness
    - **Property 1: Counter protocol preserves like-row/count equivalence** — random like/unlike op traces over `MockRepoHarness`; exactly one atomic increment per accepted like, decrement only when a like row was actually deleted, projected `likesCount` equals surviving distinct rows, floor 0, no read-modify-write counter arithmetic. **Validates: Requirements 4.2, 4.4, 8.1, 8.4 (design P1/P2)** — class `service.LikeServiceCounterPropertyTest`.
    - **Property 2: Like uniqueness under arbitrary sequences** — duplicate likes yield `ConflictException` with no `save` and unchanged model state. **Validates: Requirements 3.3, 8.3, 4.4, 22 partial (design P3)** — class `service.LikeServiceUniquenessPropertyTest`.
  - [ ] 12.3 Write property tests for visibility closure and create-read round trip
    - **Property 3: Visibility closure** — random author/requester/visibility/follow-edge combinations; `getById` returns the post exactly when PUBLIC or requester==author or follow edge requester→author exists, else 403; missing id → 404; invisible like → 404 and invisible share → 403 branches included. **Validates: Requirements 6.2, 6.3, 6.4, 8.2, 9.3 (design P4)** — classes `service.VisibilityGuardPropertyTest`, `service.PostServiceGetByIdPropertyTest`.
    - **Property 4: Create-read round trip with defaults** — random valid payloads (content lengths 1..5000, optional image, null/either visibility); saved entity fields equal request with defaults (PUBLIC, counters 0, `originalPostId` null, `likedByMe` false, `createdAt != null`); blank/5001-char contents fail validation naming "content". **Validates: Requirements 5.1, 5.6, 5.7, 6.1, 6.5 (design P5)** — classes `service.PostServiceCreatePropertyTest`, `dto.DtoValidationPropertyTest`.
  - [ ] 12.4 Write property tests for feed membership, ordering, pagination, idempotence
    - **Property 5: Feed membership and read-path isolation** — random datasets/follow edges; every returned item satisfies `authorId == viewer OR follow(viewer→author)`, every eligible post in the cursor window appears, unfollowed authors absent, both visibilities of followed authors present, no-follows case returns only own posts, mocked `KeycloakClient` has zero interactions on every read. **Validates: Requirements 7.1, 7.2, 7.3, 7.6, 4.1, 4.5 (design P6)** — class `service.PostServiceFeedPropertyTest`.
    - **Property 6: Feed ordering, cursor bounds, page completeness, idempotence** — random cursor/size combos including null/0/negative/51; strict id descent, `< cursor` when present, length ≤ clamped size (default 20 / max 50), `nextCursor` null iff exhausted, page concatenation over `nextCursor` yields every eligible post exactly once in id-DESC order, identical repeat request returns identical results. **Validates: Requirements 7.4, 7.5 (design P7/P8)** — classes `service.PostServiceFeedPaginationPropertyTest`, `service.FeedPaginationLogicPropertyTest`.
  - [ ] 12.5 Write property tests for like lifecycle projection
    - **Property 7: Like lifecycle — round trip, idempotence, likedByMe projection** — like-then-unlike restores the pre-like counter and removes the row; double unlike mutates nothing further; `PostResponse.likedByMe == existsLike(postId, requester)` for arbitrary states/requesters. **Validates: Requirements 8.1, 8.4, 8.5 (design P9/P10/P11)** — class `service.LikeServiceLifecyclePropertyTest`.
  - [ ] 12.6 Write property tests for share validity and share counters
    - **Property 8: Share validity — flattening, attribution, bounded comment** — random chains of shares-of-shares; each saved share has `authorId == sharer`, `originalPostId == original post id` (never a share's id), `content.length() <= 5000` with empty allowed; invisible/missing originals raise 403/404 with no save. **Validates: Requirements 9.1, 9.4, 9.5 (design P12/P14)** — class `service.PostServiceSharePropertyTest`.
    - **Property 9: Share counter correctness** — exactly one `incrementSharesCount(originalId)` per accepted share; projected `sharesCount == countByOriginalPostId(originalId)`. **Validates: Requirements 4.3, 9.1 (design P13)** — class `service.PostServiceShareCounterPropertyTest`.
  - [ ] 12.7 Write property tests for delete semantics
    - **Property 10: Delete semantics — authorization closure and likes-only cascade** — 204 iff requester == author else `ForbiddenOperationException`; after delete no Like rows remain while share rows keep unchanged `originalPostId`/`content`/`authorId`; missing id → 404. **Validates: Requirements 10.1, 10.2, 10.3, 10.4 (design P15/P16)** — class `service.PostServiceDeletePropertyTest`.
  - [ ] 12.8 Write property tests for follow lifecycle
    - **Property 11: Follow lifecycle — round trip, idempotence, uniqueness, follower completeness** — with mocked `KeycloakClient` (true/false/throwing): follow-then-unfollow leaves no row and subsequent feeds exclude the target's posts; double unfollow stable; duplicate follow → 409 without save; arbitrary sequences keep at most one row per pair; follower-page iteration over all pages yields exactly the follower set once; zero Keycloak interactions on unfollow/followers reads. **Validates: Requirements 11.1, 11.3, 11.6, 11.7, 11.8, 4.5, 3.4 (design P17–P20)** — class `service.FollowServicePropertyTest`.
  - [ ] 12.9 Write property tests for the error contract
    - **Property 12: Error-contract closure and no partial state** — randomized failure families (missing header, blank/oversized content, non-numeric ids, unknown ids, duplicate likes/follows, forbidden visibility, self-follow, Keycloak 503): responses are ProblemDetail with the semantically correct status, field names where applicable, no stack traces, and mocked repositories record no saving mutations for rejected requests. **Validates: Requirements 2.2, 5.6, 11.2, 11.4, 11.5, 14.1–14.6 (design P21/P22)** — classes `exception.GlobalExceptionHandlerPropertyTest`, `controller.ApiErrorContractWebMvcPropertyTest`.
  - [ ] 12.10 Write example/smoke tests
    - `controller.WebRoutingTest` (`@WebMvcTest`): `GET /api/posts/feed` routes to the feed operation (never parsed as an id); digit-constrained `{id}` yields 400 for `feed`/`abc`; exactly the ten documented method+path pairs are exposed. _Requirements: 13.3, 13.10_
    - `controller.PostControllerWebMvcTest` / `controller.FollowControllerWebMvcTest`: status codes (201 + Location on create/share/follow, 200 shapes on feed/get/followers, 204 on delete/unlike/unfollow), `@Valid` rejection naming the offending field, missing `X-User-Id` → 400 ProblemDetail. _Requirements: 13.1–13.7, 14.3, 14.4_
    - `config.OpenApiConfigTest`: OpenAPI bean title `LocalCart - User&Sellers API`, version `1.0`, non-empty description, server `http://localhost:8081`. _Requirements: 15.1_
    - `config.CurrentUserArgumentResolverTest`: header value returned; absent/blank header throws `MissingCurrentUserException`; single registration point verified. _Requirements: 2.1, 2.2_
    - `client.KeycloakClientTest`: `enabled=false` returns true with zero HTTP interactions; stubbed RestClient 200 → true, 404 → false, connect/read error → `ServiceUnavailableException`; repeated lookups within token validity issue exactly one token request. _Requirements: 12.1–12.4_
    - `entity.EntityMappingSmokeTest`: reflection assertions on table names, the four Lombok annotations, `@Enumerated(STRING)` visibility, index/unique-constraint metadata, and `@PrePersist` createdAt assignment. _Requirements: 3.1–3.5_
    - Keep `UserServiceApplicationTests` compiling but not required to run (context-load needs MySQL/Eureka); the structural tests above act as the gate. _Requirements: 17.5_

- [~] 13. Final verification checkpoint
  - Run `mvn clean compile` once more and fix all errors (zero-error build is the acceptance gate).
  - If tests from task 12 were implemented, run only the suites that need neither MySQL nor Eureka (e.g. `mvn test -Dtest='!*UserServiceApplicationTests'` or equivalent) and fix failures; ask the user if questions arise.

- [x] 14. Delivery notes (final chat-report checklist to compile and print)
  - Append/refresh a delivery-notes section in `HELP.md` and prepare the identical content to print in the final chat report, covering: (a) startup prerequisites — XAMPP MySQL running, Eureka on 8761, then run `UserServiceApplication`; (b) Swagger UI URL `http://localhost:8081/swagger-ui.html`; (c) the two-user Swagger scenario with `X-User-Id` values `user-A` and `user-B`: A creates a public post and a followers-only post; B's feed shows only B's own posts (follows nobody); B reads A's public post (200) and gets 403 on A's followers-only post; B follows A; B's feed now shows both of A's posts; B likes then unlikes; B shares; A lists followers; A deletes a post; error cases — duplicate like → 409, follow self → 400, delete another author's post → 403; (d) the exact route table for gateway configuration: POST `/api/posts`, GET `/api/posts/feed`, GET `/api/posts/{id}`, DELETE `/api/posts/{id}`, POST `/api/posts/{id}/likes`, DELETE `/api/posts/{id}/likes`, POST `/api/posts/{id}/shares`, POST `/api/users/{id}/follow`, DELETE `/api/users/{id}/follow`, GET `/api/users/{id}/followers`.
  - _Requirements: 16.1, 16.2, 16.3, 16.4, 16.5_

## Notes

- Tasks marked with `*` (all of task 12's suites) are optional and can be skipped for a faster MVP; every other task is mandatory.
- Each task references specific requirement clauses for traceability back to requirements.md and design.md.
- Design-mandated constraints hold throughout: constructor injection only, JPQL over native SQL, no new dependencies beyond `spring-boot-starter-validation`, `UserServiceApplication.java` unchanged, no Spring Security/Docker/Gateway/realm artifacts, no seeded data, plain-String user ids with no User entity.
- Property test sub-tasks each map one consolidated design property (Properties 1–12, consolidating design P1–P22) and run on the seeded randomized harness in `tn.esprit.userservice.support`, never against MySQL or Eureka.
- After this file is finalized the workflow is complete: open tasks.md and use "Start task" on each item to begin implementation.
