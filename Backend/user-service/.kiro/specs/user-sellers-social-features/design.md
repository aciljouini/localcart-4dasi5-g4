# Design Document — User&Sellers Social Features (`user-service`)

## Overview

This design specifies the implementation of LinkedIn/Facebook-style social features (posts with visibility, likes, shares, follows, personalized feed) inside the existing Spring Boot microservice `user-service` (base package `tn.esprit.userservice`, Java 17, Spring Boot 4.0.9, Spring Cloud 2025.1.5, springdoc-openapi 3.0.0, Lombok, MySQL, Eureka client).

Key design positions:

- **No user table, no User entity.** Users are Keycloak `sub` values stored as plain `String` columns (`authorId`, `userId`, `followerId`, `followedId`) with no foreign keys and no cross-service joins.
- **Single point of current-user resolution.** A `@Configuration`-registered `HandlerMethodArgumentResolver` plus a `CurrentUser` record annotation (`@CurrentUserId`) feed controllers the caller's id from the `X-User-Id` header. Swapping the header for a JWT `sub` later means changing one resolver class; no controller changes.
- **Denormalized counters with atomic SQL updates.** `posts.likesCount` and `posts.sharesCount` are maintained exclusively by `@Modifying` JPQL `UPDATE` statements (never Java read-modify-write), paired with unique constraints on `likes` and `follows` so counters can always be reconciled with row existence.
- **One synchronous external dependency, one call site.** A `KeycloakClient` (Spring `RestClient`) performs an admin-token + user-existence check, invoked only by follow creation. Every read path (feed, get post, followers list) performs zero external calls.
- **Records-only API surface.** Request/response DTOs are Java records with Bean Validation; JPA entities never cross the controller boundary.
- **ProblemDetail everywhere.** A small exception family plus one `@RestControllerAdvice` produce consistent RFC-9457 error bodies with no stack traces.

## Technology Summary

| Concern | Choice | Notes |
|---|---|---|
| Runtime | Java 17, Spring Boot 4.0.9 webmvc | Existing starter `spring-boot-starter-webmvc` (Boot 4 module name) |
| Persistence | Spring Data JPA + Hibernate, MySQL (`mysql-connector-j`) | `ddl-auto=update`, no dialect (auto-detected) |
| Validation | `spring-boot-starter-validation` | Only new dependency added to `pom.xml` |
| HTTP client | Spring `RestClient` (sync) | For the Keycloak existence check; 2 s connect / 3 s read timeouts |
| API docs | springdoc-openapi-starter-webmvc-ui 3.0.0 | Swagger UI at `/swagger-ui.html` |
| Boilerplate | Lombok (`@Getter/@Setter/@Builder/...`) | Already wired into the compiler plugin's annotation processor paths |
| Tests | JUnit 5 (modular starters present), Mockito, jqwik property-based testing | See Testing Strategy; property tests must be added as a dependency decision at task time **only if** property tests are included — see note below |

Research notes (current Spring documentation and community references):
- Spring Boot 4 renames the classic starters to modular artifacts; this project already uses `spring-boot-starter-webmvc`, `spring-boot-starter-data-jpa`, `spring-boot-starter-data-jpa-test`, `spring-boot-starter-webmvc-test` — the design keeps those names.
- `RestClient` (Spring Framework 6.1+, standard in Boot 4) is the recommended synchronous client and supports `ClientHttpRequestFactory` timeout settings (connect/read) directly.
- springdoc 3.0.0 aligns with Boot 4 / Framework 7 and exposes Swagger UI at `/swagger-ui.html` when `springdoc.swagger-ui.path=/swagger-ui.html` is set.
- RFC-9457 `ProblemDetail` is natively supported by Spring MVC; a `@RestControllerAdvice` returning `ProblemDetail` gets correct `Content-Type: application/problem+json` handling automatically.

**Property-based testing dependency decision:** Requirement 17.4 states the build SHALL add no dependency other than `spring-boot-starter-validation`. To honor that strictly, property-based tests (P1–P22 mapping below) are written with **plain JUnit 5 randomized generators** (a small deterministic `Random`-seeded harness that generates arbitrary datasets/states/inputs and asserts the same universal laws) rather than adding jqwik. The harness is described in the Testing Strategy; if the team later prefers jqwik, only the generator layer changes, not the properties. `mvn clean compile` remains dependency-neutral.

## Architecture

```mermaid
flowchart TD
  C1[PostController /api/posts*]
  C2[FollowController /api/users*]
  CUR[CurrentUserArgumentResolver<br/>X-User-Id -> @CurrentUserId String]
  SVC1[PostService]
  SVC2[LikeService]
  SVC3[FollowService]
  MAP[PostMapper + likedByMe]
  R1[(PostRepository)]
  R2[(LikeRepository)]
  R3[(FollowRepository)]
  KC[KeycloakClient<br/>RestClient + token cache]
  DB[(MySQL user_service_db)]
  EH[GlobalExceptionHandler<br/>ProblemDetail]
  OA[OpenApiConfig]
  CFG[KeycloakProperties]

  subgraph REST
    C1 --> CUR
    C2 --> CUR
    C1 --> SVC1
    C1 --> SVC2
    C2 --> SVC3
  end
  subgraph Domain
    SVC1 --> R1
    SVC1 --> R2
    SVC1 --> R3
    SVC2 --> R1
    SVC2 --> R2
    SVC3 --> R3
    SVC3 --> KC
    SVC1 --> MAP
    SVC2 --> MAP
  end
  R1 --- DB
  R2 --- DB
  R3 --- DB
  CUR -.400 on missing header.-> EH
  SVC1 -.throws custom exceptions.-> EH
  SVC2 -.throws.-> EH
  SVC3 -.throws.-> EH
  KC -.503 ServiceUnavailableException.-> EH
  OA --- C1
  OA --- C2
  CFG --- KC
```

Layering rules:

1. Controllers only: parse/validate input, resolve `@CurrentUserId`, delegate to one service method, map result to DTO, set HTTP status/headers. No `if`-based business branching beyond null/status selection.
2. Services own all business rules (visibility closure, feed pagination decisions, counter protocol, share flattening, follow preconditions) and transactions; they throw domain exceptions, never `ResponseEntity`.
3. Repositories own persistence contracts: the cursor feed query and atomic counter updates live in `PostRepository`; existence checks, counted deletes, and paging queries live in `LikeRepository`/`FollowRepository`.
4. The single external client (`KeycloakClient`) is called from exactly one place: `FollowService.follow(...)`.

## Package / Module Structure

```
tn.esprit.userservice
├── UserServiceApplication            (unchanged — @SpringBootApplication + @EnableDiscoveryClient)
├── config
│   ├── OpenApiConfig                 (OpenAPI bean + X-User-Id HeaderDescriptor)
│   ├── CurrentUserArgumentResolver   (@Component, WebMvcConfigurer registration)
│   ├── WebMvcConfig                  (registers resolver) — may be merged into CurrentUserArgumentResolver config
│   ├── CurrentUser                   (record CurrentUser(String id) + @CurrentUserId param annotation)
│   └── KeycloakProperties            (@ConfigurationProperties("keycloak"))
├── client
│   └── KeycloakClient                (RestClient; enabled short-circuit; token cache)
├── controller
│   ├── PostController                (/api/posts/**)
│   └── FollowController               (/api/users/**)
├── dto
│   ├── CreatePostRequest              (record, Bean Validation)
│   ├── SharePostRequest               (record, Bean Validation)
│   ├── PostResponse                   (record)
│   ├── FeedResponse                   (record)
│   ├── FollowerResponse               (record)
│   └── LikeResultResponse             (record: postId, likesCount)
├── entity
│   ├── Post                           (@Table posts)
│   ├── Like                           (@Table likes)
│   ├── Follow                         (@Table follows)
│   └── Visibility                     (enum PUBLIC/FOLLOWERS)
├── exception
│   ├── BadRequestException
│   ├── ResourceNotFoundException
│   ├── ForbiddenOperationException
│   ├── ConflictException
│   ├── ServiceUnavailableException
│   ├── MissingCurrentUserException   (subclass of BadRequestException)
│   └── GlobalExceptionHandler         (@RestControllerAdvice)
├── mapper
│   └── PostMapper                     (static/component Post -> PostResponse (+likedByMe))
├── repository
│   ├── PostRepository
│   ├── LikeRepository
│   └── FollowRepository
└── service
    ├── PostService                    (create, getById, feed, share, delete)
    ├── LikeService                    (like, unlike)
    └── FollowService                  (follow, unfollow, followers)
```

No sub-module boundaries are introduced; the service remains a single deployable Spring Boot module registered with Eureka as `user-service`.

## Data Models

### Entities (package `tn.esprit.userservice.entity`)

All entities carry Lombok `@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder` (all four, per Req 3.5) and explicit `@Table` names. `createdAt` is set on insert via `@PrePersist` **and** defensively defaulted in the builder/service (`Instant.now()`), so neither the client nor tests can supply it.

#### Post — table `posts`

```java
@Entity
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
@Table(name = "posts", indexes = @Index(name = "idx_posts_author_id", columnList = "authorId, id"))
public class Post {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "authorId", nullable = false)
    private String authorId;                       // Keycloak sub; no FK, no User entity

    @Column(name = "content", columnDefinition = "TEXT", nullable = false)
    private String content;                         // max 5000 enforced by DTO; empty allowed when originalPostId != null

    @Column(name = "imageUrl")
    private String imageUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "visibility", nullable = false, length = 16)
    private Visibility visibility;                  // default PUBLIC

    @Column(name = "originalPostId")
    private Long originalPostId;                    // non-null iff this Post is a Share

    @Builder.Default
    @Column(name = "likesCount", nullable = false)
    private long likesCount = 0L;

    @Builder.Default
    @Column(name = "sharesCount", nullable = false)
    private long sharesCount = 0L;

    @Column(name = "createdAt", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() { if (createdAt == null) createdAt = Instant.now(); }
}
```

`enum Visibility { PUBLIC, FOLLOWERS }` — stored `STRING`.

#### Like — table `likes`

```java
@Entity
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
@Table(name = "likes",
       uniqueConstraints = @UniqueConstraint(name = "uk_likes_post_user", columnNames = {"postId", "userId"}),
       indexes = @Index(name = "idx_likes_post", columnList = "postId"))
public class Like {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "postId", nullable = false)
    private Long postId;                            // plain value; no FK cascade (deletion is service-driven)

    @Column(name = "userId", nullable = false)
    private String userId;

    @Column(name = "createdAt", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist void onCreate() { if (createdAt == null) createdAt = Instant.now(); }
}
```

#### Follow — table `follows`

```java
@Entity
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
@Table(name = "follows",
       uniqueConstraints = @UniqueConstraint(name = "uk_follows_follower_followed", columnNames = {"followerId", "followedId"}),
       indexes = {
           @Index(name = "idx_follows_follower", columnList = "followerId"),
           @Index(name = "idx_follows_followed", columnList = "followedId")
       })
public class Follow {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "followerId", nullable = false)
    private String followerId;

    @Column(name = "followedId", nullable = false)
    private String followedId;

    @Column(name = "createdAt", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist void onCreate() { if (createdAt == null) createdAt = Instant.now(); }
}
```

Rationale: `likes.postId` / `posts.originalPostId` / `follows.*Id` stay plain columns (no `@ManyToOne`) because the referenced rows may be deleted independently (shares survive original deletion; likes are cleaned by the service). This matches the "UserId as plain String" philosophy and keeps JPQL simple.

### Repositories (package `tn.esprit.userservice.repository`)

#### PostRepository

```java
public interface PostRepository extends JpaRepository<Post, Long> {

    // Feed: viewer's own posts + posts of followed authors, cursor-paginated.
    // If cursor != null, an extra OR-ed predicate (p.id < :cursor) is applied via the
    // two-variant method pair below (Spring Data derives the query from method names;
    // JPQL variant is given for clarity and performance).
    @Query("""
        select p from Post p
        where (p.authorId = :viewer or p.authorId in :followedIds)
          and (:cursor is null or p.id < :cursor)
        order by p.id desc
        """)
    List<Post> findFeedPage(@Param("viewer") String viewer,
                            @Param("followedIds") Collection<String> followedIds,
                            @Param("cursor") Long cursor,
                            Pageable pageable);   // Pageable supplies LIMIT; ORDER BY is explicit above

    @Modifying
    @Query("update Post p set p.likesCount = p.likesCount + 1 where p.id = :postId")
    int incrementLikesCount(@Param("postId") Long postId);

    @Modifying
    @Query("update Post p set p.likesCount = case when p.likesCount > 0 then p.likesCount - 1 else 0 end where p.id = :postId")
    int decrementLikesCount(@Param("postId") Long postId);

    @Modifying
    @Query("update Post p set p.sharesCount = p.sharesCount + 1 where p.id = :postId")
    int incrementSharesCount(@Param("postId") Long postId);

    long countByOriginalPostId(Long originalPostId);
}
```

Notes:
- The feed query uses JPQL (Req 17.2). `Pageable` is `PageRequest.of(0, size)` — offset is always 0 because the cursor carries the position; page index is unused.
- `:cursor is null or p.id < :cursor` keeps one method; Hibernate renders the nullable parameter fine in JPQL for MySQL. If a given Boot/Hibernate build renders a strict-type issue, the fallback is two derived variants (`findFeedPage` / `findFeedPageBefore`), documented in the task list as an allowed implementation detail.
- Counter updates are single-statement database-side increments/decrements (atomicity per P1/P2). The decrement is clamped at 0 (`case when`) so the floor invariant holds even under anomalies; the service additionally only calls decrement when a like row was actually deleted.

#### LikeRepository

```java
public interface LikeRepository extends JpaRepository<Like, Long> {
    boolean existsByPostIdAndUserId(Long postId, String userId);
    boolean existsByPostId(Long postId);                 // used implicitly by delete-cascade checks
    long deleteByPostIdAndUserId(Long postId, String userId); // @Modifying derived delete; returns deleted rows
    @Modifying long deleteByPostId(Long postId);          // post-deletion cleanup
    long countByPostId(Long postId);                      // reconciliation support (tests/diagnostics)
}
```

#### FollowRepository

```java
public interface FollowRepository extends JpaRepository<Follow, Long> {
    boolean existsByFollowerIdAndFollowedId(String followerId, String followedId);
    long deleteByFollowerIdAndFollowedId(String followerId, String followedId); // returns deleted rows
    Page<Follow> findByFollowedId(String followedId, Pageable pageable);
    @Query("select f.followedId from Follow f where f.followerId = :followerId")
    List<String> findFollowedIds(@Param("followerId") String followerId);
}
```

Derived `deleteBy...` methods are annotated `@Modifying` and executed inside the caller's transaction; both return the deleted-row count that drives decrement/204 decisions (P2, P10, P18).

### DTOs (package `tn.esprit.userservice.dto`)

```java
public record CreatePostRequest(
        @NotBlank @Size(max = 5000) String content,
        String imageUrl,
        Visibility visibility) {}          // null -> PUBLIC

public record SharePostRequest(
        @Size(max = 5000) String comment,  // optional; may be empty because originalPostId is set
        Visibility visibility) {}          // null -> PUBLIC

public record PostResponse(Long id, String authorId, String content, String imageUrl,
                           Visibility visibility, Long originalPostId,
                           long likesCount, long sharesCount, Instant createdAt,
                           boolean likedByMe) {}

public record FeedResponse(List<PostResponse> items, Long nextCursor) {}

public record FollowerResponse(String userId, Instant followedAt) {}

public record LikeResultResponse(Long postId, long likesCount) {}
```

`PostMapper.toResponse(Post p, boolean likedByMe)` is the only entity→DTO translation point; `likedByMe` is computed per requester with `likeRepository.existsByPostIdAndUserId(post.getId(), viewer)`.

## API Design

Base path: controllers declare `@RequestMapping("/api/posts")` and `@RequestMapping("/api/users")`. Status codes and headers follow the contract below; all error responses are `ProblemDetail`.

| Method | Route | Body / Params | Success | Errors | Semantics |
|---|---|---|---|---|---|
| POST | `/api/posts` | `CreatePostRequest` (`@Valid`) | 201, `Location: /api/posts/{id}`, `PostResponse` | 400 (validation / missing header) | Create post authored by current user |
| GET | `/api/posts/feed` | `?cursor=<Long>&size=<Integer>` | 200, `FeedResponse` | 400 (bad cursor/size types, missing header) | Personalized feed; declare this route **before** the `{id}` mapping in the controller, and constrain `{id}` to digits |
| GET | `/api/posts/{id}` | path id (digits) | 200, `PostResponse` | 404 / 403 / 400 (type mismatch) | Visibility-checked fetch |
| DELETE | `/api/posts/{id}` | path id (digits) | 204 | 404 / 403 | Author-only delete |
| POST | `/api/posts/{id}/likes` | none | 201, `LikeResultResponse(postId, likesCount)` | 404 / 409 / 400 | Like visible post |
| DELETE | `/api/posts/{id}/likes` | none | 204 (idempotent) | 404? No — post existence is not required for idempotent unlike; returns 204 regardless | Unlike |
| POST | `/api/posts/{id}/shares` | `SharePostRequest` (`@Valid`) | 201, `PostResponse` of the new share | 404 / 403 / 400 | Share visible post (flatten) |
| POST | `/api/users/{id}/follow` | path target id | 201 | 400 self / 404 unknown user / 409 duplicate / 503 Keycloak | Follow target |
| DELETE | `/api/users/{id}/follow` | path target id | 204 (idempotent) | — | Unfollow |
| GET | `/api/users/{id}/followers` | `?page=<Integer>&size=<Integer>` | 200, `List<FollowerResponse>` (page-aware) | 400 | Followers list |

Decisions:
- **Route precedence.** In `PostController`, `@GetMapping("/feed")` is declared before `@GetMapping("/{id}")` and the id route is declared as `@GetMapping("/{id:\\d+}")` (regex-constrained). Both mechanisms together guarantee `/api/posts/feed` is never routed as `id="feed"`; the type-mismatch path is then genuinely impossible for this collision (a non-numeric id still yields 400 via the constraint failure handled by the advice). Same digit constraint applies to `{id:\\d+}` on delete/like/share/follow routes.
- **Location header** uses `URI.create("/api/posts/" + response.id())` returned via `ResponseEntity.created(...).body(...)`.
- **Like response** returns the updated `likesCount` (Req 13.5) — hence the `LikeResultResponse` record rather than reusing `PostResponse`.
- **Pagination** for followers uses classic `page`/`size` (offset paging) since it is a bounded listing; the feed uses cursor paging only.

## Components and Interfaces

### Current-user resolution (single component)

```java
// tn.esprit.userservice.config.CurrentUser
public record CurrentUser(String id) {}

@Target(ElementType.PARAMETER) @Retention(RetentionPolicy.RUNTIME)
public @interface CurrentUserId {}

@Component
@RequiredArgsConstructor
public class CurrentUserArgumentResolver implements HandlerMethodArgumentResolver, WebMvcConfigurer {
    private static final String HEADER = "X-User-Id";

    @Override public boolean supportsParameter(MethodParameter p) {
        return p.hasParameterAnnotation(CurrentUserId.class)
            && p.getParameterType().equals(String.class);
    }

    @Override public Object resolveArgument(MethodParameter p, ...) {
        String id = request.getHeader(HEADER);
        if (id == null || id.isBlank()) throw new MissingCurrentUserException(HEADER);
        return id;   // controllers declare: @CurrentUserId String currentUserId
    }

    @Override public void addArgumentResolvers(List<HandlerMethodArgumentResolver> list) {
        list.add(this);   // WebMvcConfigurer registration — single registration point
    }
}
```

- `MissingCurrentUserException extends BadRequestException`; the advice renders it as 400 ProblemDetail with `"X-User-Id header is required"`.
- Controllers never touch `HttpServletRequest`; future JWT swap touches only this class (Req 2.1/2.4).
- Swagger: `OpenApiConfig` registers a reusable `HeaderDescriptor`/`@Parameter(in = ParameterIn.HEADER, name = "X-User-Id", required = true)`-style component; controllers reference `parameters = { @Parameter(ref = "XUserId") }` on `@Operation`s that act as the current user (all mutating endpoints, feed, GET post, followers list is per-target but still uses it for visibility-free listing; GET followers still requires the header per the centralized policy for acting-user endpoints).

### PostService

```java
@Service
@RequiredArgsConstructor
public class PostService {
    private final PostRepository postRepository;
    private final LikeRepository likeRepository;
    private final PostMapper postMapper;

    @Transactional
    public PostResponse create(String authorId, CreatePostRequest req) { ... }

    @Transactional(readOnly = true)
    public PostResponse getById(String requesterId, Long id) { ... }

    @Transactional(readOnly = true)
    public FeedResponse feed(String viewerId, Long cursor, Integer size) { ... }

    @Transactional
    public PostResponse share(String sharerId, Long postId, SharePostRequest req) { ... }

    @Transactional
    public void delete(String requesterId, Long postId) { ... }
}
```

**Visibility closure (P4).** `getById`:

1. `post = postRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Post", id))` → 404.
2. If `post.getVisibility() == PUBLIC` → visible to everyone.
3. Else (`FOLLOWERS`) → visible iff `requesterId.equals(post.getAuthorId())` or `followRepository.existsByFollowerIdAndFollowedId(requesterId, post.getAuthorId())` (note: the follow edge is follower=requester → followed=author).
4. Not visible → `throw new ForbiddenOperationException(...)`.
5. Map with `likedByMe = likeRepository.existsByPostIdAndUserId(id, requesterId)`.

The same three-step check is factored into a private `ensureVisible(Post, String requester)` reused by `like`, `share`, and `getById` so the closure cannot drift between endpoints.

**Create (P5).** Apply defaults (`visibility == null ? PUBLIC`), set `createdAt` via `@PrePersist`, save, return mapped response with `likedByMe=false`, counters 0. The controller wraps 201 + `Location`.

**Feed algorithm (P6/P7/P8).**

```java
int resolved = (size == null) ? DEFAULT_FEED_SIZE(20)
              : Math.min(Math.max(size, 1), MAX_FEED_SIZE(50));
List<String> followed = followRepository.findFollowedIds(viewerId);
List<Post> page = postRepository.findFeedPage(viewerId, followed, cursor,
        PageRequest.of(0, resolved + 1));          // fetch one extra row
boolean hasMore = page.size() > resolved;
List<Post> pageItems = hasMore ? page.subList(0, resolved) : page;
Long nextCursor = pageItems.isEmpty() ? null : pageItems.get(pageItems.size() - 1).getId();
// nextCursor emitted only when hasMore; when !hasMore -> null
if (!hasMore) nextCursor = null;
List<PostResponse> items = pageItems.stream()
        .map(p -> postMapper.toResponse(p, likeRepository.existsByPostIdAndUserId(p.getId(), viewerId)))
        .toList();
return new FeedResponse(items, nextCursor);
```

- Fetching `size + 1` rows makes `hasMore`/`nextCursor` a pure function of the page contents, satisfying P7's "null exactly when no further posts remain".
- Order comes from the repository (`order by p.id desc`), never re-sorted in Java; ids in a page are therefore strictly decreasing and every id is `< cursor` when a cursor was supplied.
- Calling the service twice with identical inputs and unchanged data returns byte-identical results (P8) because no randomness, clock reads, or mutable filters participate in the computation.
- No Keycloak interaction occurs anywhere in the read path (P6 interaction half).

**Share (P12/P13/P14).**

1. Load post; missing → 404.
2. `ensureVisible(post, sharerId)` → 403 branch.
3. Flatten: `Long originalId = post.getOriginalPostId() != null ? post.getOriginalPostId() : post.getId();`
4. Save `Post.builder().authorId(sharerId).content(req.comment() == null ? "" : req.comment())
   .imageUrl(null).visibility(req.visibility() == null ? PUBLIC : req.visibility())
   .originalPostId(originalId).likesCount(0).sharesCount(0).build()`.
5. `postRepository.incrementSharesCount(originalId)` — increments the **original** post's counter (shares of shares never increment a share's counter).
6. Return mapped new post (201 + Location by controller).

Content may be empty for shares because `originalPostId` is set (Req 9.5); the entity carries no `@NotBlank`, and validation lives only on `CreatePostRequest`.

**Delete (P15/P16).**

1. Load post; missing → 404.
2. `if (!post.getAuthorId().equals(requesterId)) throw new ForbiddenOperationException(...)` → 403.
3. `likeRepository.deleteByPostId(id)` (cleanup of likes only).
4. `postRepository.delete(post)` — shares referencing `originalPostId = id` are untouched by design (no FK, no cascade), satisfying P15.
5. Controller returns 204.

### LikeService

```java
@Service
@RequiredArgsConstructor
public class LikeService {
    private final PostRepository postRepository;
    private final LikeRepository likeRepository;
    private final PostMapper postMapper;

    @Transactional
    public LikeResultResponse like(String userId, Long postId) { ... }

    @Transactional
    public void unlike(String userId, Long postId) { ... }
}
```

**Like flow (P1/P3/P9/P11).**

1. Load post → 404 if missing.
2. `ensureVisible(post, userId)` (same closure as PostService; injected via a shared `VisibilityGuard` component — see below) → 404 semantics for invisible posts per Req 8.2.
3. `if (likeRepository.existsByPostIdAndUserId(postId, userId)) throw new ConflictException(...)` → 409, no row inserted (P3, no partial state).
4. `likeRepository.save(Like.builder().postId(postId).userId(userId).build())`.
5. `postRepository.incrementLikesCount(postId)` — single atomic UPDATE (P1).
6. Return `new LikeResultResponse(postId, postRepository.findById(postId).likesCount)` (re-read after increment inside the transaction; alternatively compute `post.getLikesCount() + 1` — the re-read is preferred since the atomic UPDATE is the source of truth). → 201.

**Unlike flow (P2/P10).**

1. `long deleted = likeRepository.deleteByPostIdAndUserId(postId, userId);`
2. `if (deleted > 0) postRepository.decrementLikesCount(postId);` — decrement only when a row was actually deleted; the JPQL `case when` clamp also guarantees the 0 floor.
3. Always 204, including when nothing was deleted and when the post no longer exists (idempotence per P10/P18 analogy). No exception path on the happy/forgiving routes.

**VisibilityGuard (shared component).** To keep the visibility closure in exactly one place while honoring "one service per aggregate", a small `@Component VisibilityGuard { void ensureVisible(Post p, String requester) }` is used by `PostService`, `LikeService` (and indirectly `PostService.share`). `VisibilityGuard` depends on `FollowRepository`. `likedByMe` projection is provided by `PostMapper` + `LikeRepository.existsByPostIdAndUserId` (P11).

### FollowService

```java
@Service
@RequiredArgsConstructor
public class FollowService {
    private final FollowRepository followRepository;
    private final KeycloakClient keycloakClient;

    @Transactional
    public void follow(String followerId, String targetId) { ... }

    @Transactional
    public void unfollow(String followerId, String targetId) { ... }

    @Transactional(readOnly = true)
    public List<FollowerResponse> followers(String userId, int page, int size) { ... }
}
```

**Follow flow (P17/P19 + Req 11).**

1. `if (targetId.equals(followerId)) throw new BadRequestException("cannot follow yourself")` → 400 (checked **before** any Keycloak call).
2. `if (followRepository.existsByFollowerIdAndFollowedId(followerId, targetId)) throw new ConflictException(...)` → 409 (also before Keycloak, avoiding an external call for a locally-decidable duplicate).
3. `if (!keycloakClient.userExists(targetId)) throw new ResourceNotFoundException("User", targetId)` → 404.
4. `followRepository.save(Follow.builder().followerId(followerId).followedId(targetId).build())` → controller returns 201.

Ordering note: local checks first, single external call last — no partial state on any rejection (P22) and Keycloak is never called for duplicates/self-follow.

**Unfollow (P18).** `followRepository.deleteByFollowerIdAndFollowedId(followerId, targetId);` ignore return value; always 204.

**Followers (P20).**

```java
Page<Follow> p = followRepository.findByFollowedId(userId, PageRequest.of(clamp(page,0), clamp(size,1..100)));
return p.map(f -> new FollowerResponse(f.getFollowerId(), f.getCreatedAt())).getContent();
```

Iterating all pages yields each follower exactly once (offset paging over an immutable snapshot of ids; page size defaults 20). The controller returns the list body with 200. No Keycloak calls (P20 interaction half).

### KeycloakClient

```java
@Component
@RequiredArgsConstructor
public class KeycloakClient {
    private final KeycloakProperties props;   // enabled, baseUrl, realm, clientId, clientSecret
    private RestClient restClient;            // lazily built with timeouts (2s connect / 3s read)

    private volatile CachedToken token;      // accessToken, expiresAt; refresh when now > expiresAt - 30s

    public boolean userExists(String userId) {
        if (!props.enabled()) return true;                    // P: zero HTTP calls when disabled
        try {
            String accessToken = token();
            var response = restClient.get()
                .uri(props.baseUrl() + "/admin/realms/{r}/users/{id}", props.realm(), userId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .retrieve().toBodilessEntity();               // 2xx -> here
            return true;
        } catch (HttpClientErrorException.NotFound e) {       // 404 -> user unknown
            return false;
        } catch (RestClientException | IOException e) {       // timeouts, connect errors -> 503
            throw new ServiceUnavailableException("Keycloak");
        }
    }

    private String token() { /* client_credentials POST to /realms/{r}/protocol/openid-connect/token;
                                parse access_token/expires_in; cache until expiresAt - 30s */ }
}
```

- Timeouts: build the `RestClient` from a request factory with `connectTimeout(Duration.ofSeconds(2))` / `readTimeout(Duration.ofSeconds(3))` (Boot 4 `ClientHttpRequestFactorySettings`-based builder); no Apache HttpClient dependency is added.
- Token cache: plain in-memory `volatile` holder; thread-safe refresh with synchronized re-check; expiry margin 30 s before the token's `expires_in`.
- Only `userExists` performs I/O and it is invoked exclusively from `FollowService.follow` (Req 12.5, Req 17.7).

### Exception layer

```java
public class BadRequestException extends RuntimeException {}
public class MissingCurrentUserException extends BadRequestException {}
public class ResourceNotFoundException extends RuntimeException {}
public class ForbiddenOperationException extends RuntimeException {}
public class ConflictException extends RuntimeException {}
public class ServiceUnavailableException extends RuntimeException {}

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(ResourceNotFoundException.class)        // -> 404
    @ExceptionHandler(ForbiddenOperationException.class)     // -> 403
    @ExceptionHandler(ConflictException.class)                 // -> 409
    @ExceptionHandler(BadRequestException.class)              // -> 400 (covers missing header)
    @ExceptionHandler(ServiceUnavailableException.class)      // -> 503
    ProblemDetail handle(...);                                 // title/detail strings; no stack traces

    @ExceptionHandler(MethodArgumentNotValidException.class)   // -> 400 + field error list in properties
    ProblemDetail handleValidation(MethodArgumentNotValidException e);

    @ExceptionHandler({MethodArgumentTypeMismatchException.class,
                       HttpMessageNotReadableException.class,
                       MissingServletRequestParameterException.class}) // -> 400

    @ExceptionHandler(Exception.class)                          // -> 500 generic ProblemDetail
}
```

Each handler returns `ProblemDetail.forStatusAndDetail(status, message)` with `title` set to the failure class (e.g. "Post not found"). The 500 handler logs the exception server-side at ERROR and returns only `"Unexpected error"` — never the message, cause, or stack trace (P21 leakage invariant). Validation errors populate `ProblemDetail.setProperty("errors", List<"field: message">)` naming the offending fields (Req 5.6, Req 14.3).

## Correctness Properties

*A property is a characteristic or behavior that should hold true across all valid executions of a system — essentially, a formal statement about what the system should do. Properties serve as the bridge between human-readable specifications and machine-verifiable correctness guarantees.*

PBT applicability: the feature's core logic (visibility closure, pagination decisions, like/follow/share transitions over generated datasets, error mapping) is pure or mock-backed state logic, so property-based testing applies. The sections below map the approved requirements' properties P1–P22 to concrete universal statements implemented as randomized tests per the Testing Strategy. Consolidation decisions from the prework reflection: P1+P2 share one counter-protocol property suite; P7 absorbs P8 as a corollary check inside its harness; P9/P10/P11 and P17/P18/P19/P20 form two lifecycle suites; P12+P14 merge into one share-validity property; P21+P22 form the error-contract suite.

### Property 1: Counter protocol preserves like-row/count equivalence

*For any* post and any sequence of like/unlike operations (including duplicates and unlikes of non-liked posts), the service applies exactly one atomic `incrementLikesCount` per accepted like, one atomic `decrementLikesCount` only when a like row was actually deleted, never performs read-modify-write counter arithmetic, and the resulting projected `likesCount` equals the number of distinct surviving `(postId, userId)` rows for that post (floor 0).

**Validates: Requirements P1, P2 (4.2, 4.4, 8.1, 8.4)**

### Property 2: Like uniqueness holds under arbitrary sequences

*For any* interleaved sequence of like attempts on arbitrary `(postId, userId)` pairs, at most one Like row ever exists per pair: duplicate attempts return 409 and perform no insert, so no partial state change occurs.

**Validates: Requirements P3 (3.3, 8.3, 4.4), P22 partially**

### Property 3: Visibility closure

*For any* post (either visibility), requester, and follow-graph state, `getById` returns the post exactly when the post is `PUBLIC` or `requester == author` or a follow edge `requester -> author` exists; otherwise the outcome is 403; a missing id yields 404 under all generated inputs. The same closure governs like and share visibility branches (invisible like -> 404, invisible share -> 403).

**Validates: Requirements P4 (6.2, 6.3, 6.4, 8.2, 9.3)**

### Property 4: Create-read round trip with defaults

*For any* valid `CreatePostRequest` payload (non-blank content of length ≤ 5000, optional image URL, either visibility or none), create-then-fetch returns a `PostResponse` equal to the request fields with defaults applied (`visibility` null -> PUBLIC, counters 0, `originalPostId` null, `likedByMe` false) and `createdAt` non-null and set by the service, never the client.

**Validates: Requirements P5 (5.1, 5.7, 6.1, 6.5)**

### Property 5: Feed membership and read-path isolation

*For any* set of posts, authors, and follow edges around a viewer, every returned feed item satisfies `authorId == viewer OR exists follow(viewer -> authorId)`, every feed-eligible post in the cursor window appears, posts of unfollowed authors never appear, both visibilities of followed authors appear, the no-follows case yields only the viewer's own posts, and the entire read path performs zero `KeycloakClient` invocations.

**Validates: Requirements P6 (7.1, 7.2, 7.3, 7.6, 4.1, 4.5)**

### Property 6: Feed ordering, cursor bounds, and page completeness

*For any* dataset, cursor, and size (including absent cursor/size and out-of-range sizes), returned ids are strictly decreasing, each id is strictly less than the supplied cursor when present, page length is at most the clamped size (default 20, max 50), `nextCursor` is null exactly when no further feed-eligible posts remain, concatenating all pages by iterating `nextCursor` yields every eligible post exactly once in id-DESC order, and re-requesting the same page twice yields identical results.

**Validates: Requirements P7, P8 (7.4, 7.5)**

### Property 7: Like lifecycle — round trip, idempotence, projection

*For any* visible post and user, like-then-unlike leaves no Like row and restores the pre-like counter; unliking twice returns 204 both times with no further state change (`f(x) = f(f(x))`); and for arbitrary like states and requesters, `PostResponse.likedByMe == existsLike(postId, requester)`.

**Validates: Requirements P9, P10, P11 (8.1, 8.4, 8.5)**

### Property 8: Share validity — flattening, attribution, and bounded comment

*For any* chain of share operations on any original post reachable through shares, each created share satisfies `authorId == sharer`, `originalPostId == original post's id` (never another share's id), `content.length() <= 5000` (empty allowed), and the share never targets a share's own counter.

**Validates: Requirements P12, P14 (9.1, 9.4, 9.5)**

### Property 9: Share counter correctness

*For any* sequence of share operations, the original post's `sharesCount` equals the number of Post rows whose `originalPostId` equals the original post's id, maintained via one atomic `incrementSharesCount` per accepted share.

**Validates: Requirements P13 (4.3, 9.1)**

### Property 10: Delete semantics — authorization closure and likes-only cascade

*For any* post and requester, deletion succeeds with 204 exactly when `requester == author` (all others get 403); after a successful delete no Like rows for that post remain while every Share referencing it persists with unchanged `originalPostId`, `content`, and `authorId`; deletion of a missing post yields 404.

**Validates: Requirements P15, P16 (10.1, 10.2, 10.3, 10.4)**

### Property 11: Follow lifecycle — round trip, idempotence, uniqueness, completeness

*For any* existing target user, follow-then-unfollow leaves no Follow row for the pair and subsequent feeds exclude that target's posts; unfollowing twice returns 204 both times with unchanged table state; under arbitrary follow/unfollow sequences at most one Follow row exists per `(followerId, followedId)` (duplicates yield 409 with no insert); and iterating the paginated followers listing over all pages yields exactly the set of followers of the requested user, each once, with zero Keycloak calls during reads.

**Validates: Requirements P17, P18, P19, P20 (11.1, 11.3, 11.6, 11.7, 11.8, 4.5, 3.4)**

### Property 12: Error-contract closure and no partial state

*For any* failing request drawn from the generated failure families (missing `X-User-Id`, blank/oversized content, non-numeric path ids, nonexistent ids, duplicate likes/follows, forbidden visibility, self-follow, Keycloak unavailability), the response is a `ProblemDetail` whose status matches the failure semantics (400/403/404/409/503 respectively), names the offending field where applicable, contains no stack trace or internal detail, and the underlying tables contain no rows created by the rejected request.

**Validates: Requirements P21, P22 (2.2, 5.6, 11.2, 11.4, 11.5, 14.1–14.6)**

Non-property architectural criteria (single current-user component, controller hygiene, Lombok/entity structure, dependency and configuration constraints, delivery notes) are covered by the review checklist and example/smoke tests listed in the Testing Strategy, not by properties.

## Error Handling Design

Failure families and mapping (all bodies are RFC-9457 `ProblemDetail` with `application/problem+json`):

| Failure | Exception | Status | Detail |
|---|---|---|---|
| Missing/blank `X-User-Id` | `MissingCurrentUserException` | 400 | "X-User-Id header is required" |
| Blank/oversized content, malformed body | `MethodArgumentNotValidException` / `HttpMessageNotReadableException` | 400 | field list ("content: must not be blank" etc.) |
| Non-numeric path variable / bad query types | `MethodArgumentTypeMismatchException` / conversion failure | 400 | "Invalid value for parameter" |
| Unknown post/user id | `ResourceNotFoundException` | 404 | "Post {id} not found" / "User {id} not found" |
| Non-visible FOLLOWERS post (GET/share/delete-non-author) | `ForbiddenOperationException` | 403 | "You cannot access this post" / "Only the author can delete this post" |
| Duplicate like/follow | `ConflictException` | 409 | "Already liked" / "Already following" |
| Self-follow | `BadRequestException` | 400 | "Cannot follow yourself" |
| Keycloak connect/read error, non-2xx other than 404 | `ServiceUnavailableException` | 503 | "Keycloak is unavailable" |
| Invisible post on like | mapped 404 semantics per Req 8.2 (post treated as not retrievable) | 404 | "Post {id} not found" |
| Unexpected exception | logged, generic body | 500 | "Unexpected error", no stack trace |

Transactional integrity: all mutating service methods are `@Transactional`; every validation throw happens before any repository mutation in that method, so rejected requests leave zero partial rows (P22). Counter updates are atomic single statements; a failed like insert cannot strand a counter increment because the increment follows the successful insert inside the same transaction.

## OpenAPI / Configuration Design

`OpenApiConfig` (package `tn.esprit.userservice.config`):

```java
@Configuration
public class OpenApiConfig {
    @Bean
    OpenAPI localCartUserSellersOpenApi() {
        return new OpenAPI()
            .info(new Info().title("LocalCart - User&Sellers API")
                .version("1.0")
                .description("Posts, likes, shares, follows and the personalized feed of the LocalCart user-service."))
            .servers(List.of(new Server().url("http://localhost:8081")))
            .components(new Components().addParameters("XUserId",
                new HeaderParameter().name("X-User-Id").required(true)
                    .description("Keycloak sub of the acting user")));
    }
}
```

Controllers carry `@Tag(name = "Posts")` / `@Tag(name = "Users")`, `@Operation(summary = ...)` per endpoint, and `@ApiResponses({@ApiResponse(responseCode = "201", ...), ...})` for the documented codes; current-user endpoints reference the shared `X-User-Id` parameter so Swagger UI can send it.

`KeycloakProperties`:

```java
@ConfigurationProperties(prefix = "keycloak")
public record KeycloakProperties(boolean enabled, String baseUrl, String realm, String clientId, String clientSecret) {}
```

registered via `@EnableConfigurationProperties(KeycloakProperties.class)` on `OpenApiConfig` (or a dedicated `PropertiesConfig`).

`application.properties` (exact target content):

```properties
spring.application.name=user-service

# eureka registration
eureka.client.service-url.defaultZone=http://localhost:8761/eureka
eureka.client.register-with-eureka=true
eureka.client.fetch-registry=true
eureka.instance.prefer-ip-address=true

# server
server.port=8081

# mysql datasource
spring.datasource.url=jdbc:mysql://localhost:3306/user_service_db?createDatabaseIfNotExist=true
spring.datasource.username=${DB_USER:root}
spring.datasource.password=${DB_PASSWORD:}

# jpa / hibernate
spring.jpa.hibernate.ddl-auto=update
spring.jpa.open-in-view=false
spring.jpa.show-sql=true

# springdoc
springdoc.swagger-ui.path=/swagger-ui.html

# keycloak user-existence client (disabled by default for local runs)
keycloak.enabled=false
keycloak.base-url=http://localhost:8080
keycloak.realm=localcart
keycloak.client-id=user-service
keycloak.client-secret=change-me
```

`pom.xml`: add only

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-validation</artifactId>
</dependency>
```

No dialect property (auto-detected), no Spring Security, no Docker files, no Gateway config, no realm files, no seeded data (`CommandLineRunner` seeders are prohibited), no changes to `UserServiceApplication`.

## Testing Strategy

Constraint framing: tests must run without MySQL or Eureka, must not add dependencies beyond validation (per Req 17.4 — hence a JUnit-based randomized harness rather than jqwik), and must still exercise the universal laws P1–P22. The strategy is therefore split into (a) property-driven unit tests over services with Mockito-mocked repositories and a tiny in-memory state model, (b) example-based WebMvc slice tests with `@WebMvcTest` + mocks for status/header/routing/documentation assertions, and (c) reflection-based structural smoke tests.

### Randomized harness (in `src/test/java/tn/esprit/userservice/support`)

- `TestData.randomUserId()` / `randomPostId()` / `randomContent(int maxLen)` — seeded `Random` generators covering blank strings, whitespace-only strings, boundary lengths (0, 1, 4999, 5000, 5001), unicode content, and null visibilities.
- `FeedModel` — an in-memory oracle: a `Map<Long, Post>` snapshot plus a follow-edge set, exposing `eligible(viewer)` (own + followed authors) and `expectedPage(cursor, size)` computing ids strictly descending below the cursor, clamped size, expected `nextCursor`, and page-concatenation. Service outputs are compared against this model rather than hand-written expectations.
- `LikeStateModel` / `FollowStateModel` — sets of `(postId,userId)` / `(follower,followed)` pairs plus counters, updated by the same transitions the service is asked to perform; after each step, projected state (counter values, `exists` results, `likedByMe`) must equal the model.
- `MockRepoHarness` — wires Mockito mocks/stubbed state (e.g. a fake `PostRepository` implemented as an in-memory map honoring `findFeedPage`, increment/decrement, and `countByOriginalPostId`), so property tests execute real service logic against an oracle-backed repository double instead of a database. Each property test loops ≥ 100 randomized iterations (seeded and reproducible; seed printed on failure).

Every property test class/method carries the tag comment `**Feature: user-sellers-social-features, Property {n}: {property text}**` referencing the property above.

### Property → concrete test mapping

| Design property | Test class (under `tn.esprit.userservice`) | Approach (≥100 seeded iterations each) |
|---|---|---|
| Property 1 (P1/P2 counter protocol) | `service.LikeServiceCounterPropertyTest` | Random like/unlike/op-sequence traces over `MockRepoHarness`; assert one atomic update call per transition, decrement-only-if-deleted, projected count == model distinct rows, floor 0; verify no getter/setter counter arithmetic (interaction assertions on repository mocks). |
| Property 2 (P3 uniqueness) | `service.LikeServiceUniquenessPropertyTest` | Random duplicate-like traces; second like on an existing pair -> `ConflictException`, repository `save` never called for the rejected pair, model row count unchanged. |
| Property 3 (P4 visibility closure) | `service.VisibilityGuardPropertyTest` + `service.PostServiceGetByIdPropertyTest` | Random author/requester/visibility/follow-edge combinations; assert returned-vs-403/404 exactly matches the closure definition; include invisible like -> 404 and invisible share -> 403 branches. |
| Property 4 (P5 create-read round trip) | `service.PostServiceCreatePropertyTest` + `dto.DtoValidationPropertyTest` | Random valid requests (lengths 1..5000, optional image, null/either visibility); capture saved entity, map back, assert field equality with defaults and `createdAt != null`; blank/whitespace-only and length-5001 contents fail validation naming "content". |
| Property 5 (P6 membership + read isolation) | `service.PostServiceFeedPropertyTest` | Random datasets/authors/follow edges; assert each returned item satisfies membership, each eligible post in-window appears, unfollowed authors absent, both visibilities present for followed authors, no-follows case returns only own posts, and `KeycloakClient` mock has zero interactions for every read. |
| Property 6 (P7/P8 ordering/pagination) | `service.PostServiceFeedPaginationPropertyTest` + `service.FeedPaginationLogicPropertyTest` | Random cursor/size combos incl. null/0/negative/51; assert strict descent, `< cursor` when present, length ≤ clamped size (20 default / 50 max), `nextCursor` null iff exhausted, full page-concatenation equals model enumeration exactly once in id-DESC order; second identical call returns equal results. |
| Property 7 (P9/P10/P11 lifecycle) | `service.LikeServiceLifecyclePropertyTest` | Round trip restores pre-like counter and removes the row; double unlike is stable (204 both, no further mutation); `likedByMe` projection equals model `exists` for arbitrary states/requesters. |
| Property 8 (P12/P14 share validity) | `service.PostServiceSharePropertyTest` | Random chains of shares-of-shares; assert each saved share has `authorId == sharer`, `originalPostId == original id`, content length ≤ 5000 with empty allowed; invisible/missing originals raise 403/404 with no save. |
| Property 9 (P13 share counter) | `service.PostServiceShareCounterPropertyTest` | Random share sequences; assert exactly one `incrementSharesCount(originalId)` per accepted share and projected `sharesCount == countByOriginalPostId(originalId)` in the model. |
| Property 10 (P15/P16 delete) | `service.PostServiceDeletePropertyTest` | Random requester/author pairs; 204 iff equal, else `ForbiddenOperationException`; after delete, like-cleanup invoked, share rows and their fields unchanged in model, missing id -> 404. |
| Property 11 (P17–P20 follow lifecycle) | `service.FollowServicePropertyTest` | With `KeycloakClient` mocked true/false/throwing: round trip removes row and feed exclusion follows; double unfollow stable; duplicate follow -> 409 without save; arbitrary sequences keep at most one row per pair; follower-page iteration over all pages yields exactly the follower set once, zero Keycloak interactions on unfollow/followers reads. |
| Property 12 (P21/P22 error contract) | `exception.GlobalExceptionHandlerPropertyTest` + `controller.ApiErrorContractWebMvcPropertyTest` | Direct invocation of advice methods with randomized failure inputs asserting status/title/detail and absence of stack-trace content in the serialized body; WebMvc-level randomized failure requests (missing header, invalid bodies, unknown ids, duplicates, forbidden deletes, self-follow, stubbed 503) asserting status codes and that repository mocks record no saving mutations for rejected requests. |

### Example-based / integration / smoke tests (no MySQL, no Eureka)

- `config.OpenApiConfigTest` — the `OpenAPI` bean exposes title `LocalCart - User&Sellers API`, version `1.0`, a non-empty description, server `http://localhost:8081` (PReq 15.1).
- `controller.WebRoutingTest` (`@WebMvcTest`) — `GET /api/posts/feed` resolves to the feed operation (never treated as an id); digit-constrained `{id}` rejects `feed`/`abc` as 400 at the advice layer; route-set assertion that exactly the ten documented method+path pairs are exposed (Req 13.10).
- `controller.PostControllerWebMvcTest`, `controller.FollowControllerWebMvcTest` — one concrete scenario per endpoint family asserting status codes (201 + `Location` on create/share/follow; 200 shapes; 204 on delete/unlike/unfollow), `@Valid` rejection with field-named detail, missing `X-User-Id` -> 400 ProblemDetail, and DTO-only response types.
- `config.CurrentUserArgumentResolverTest` — resolver returns header value, throws `MissingCurrentUserException` (rendered 400) on absent/blank header; single registration point verified.
- `client.KeycloakClientTest` — `enabled=false` returns true for arbitrary ids with zero HTTP interactions (smoke); stubbed RestClient scenarios for 200 -> true, 404 -> false, timeout/connect error -> `ServiceUnavailableException`; token caching issues exactly one token request across repeated lookups within validity (example-level). No real HTTP server is required: the client's request factory/exchange layer is stubbed.
- `entity.EntityMappingSmokeTest` — reflection assertions: all three entities carry `@Table` with the specified names, the four Lombok annotations, `@Enumerated(STRING)` on visibility, index/unique-constraint metadata matching the design, and `createdAt` is assigned by `@PrePersist`.
- `UserServiceApplicationTests` — existing context-load test remains but is excluded from CI runs that lack MySQL/Eureka (documented in delivery notes); structural tests replace it as the compile/run gate, per Req 17.5.
- Delivery notes (`HELP.md` or a dedicated section appended there) capture Req 16: prerequisites (XAMPP MySQL, Eureka 8761, run `UserServiceApplication`), Swagger URL, the two-user scenario (user-A/user-B) covering create public + followers posts, B's empty feed, B reads A's public post and gets 403 on the followers post, B follows A, feed now shows both, like/unlike, share, A lists followers, A deletes a post, plus duplicate like 409 / self-follow 400 / foreign delete 403, and the exact route table for gateway configuration.

## Out of Scope

- JWT/API-Gateway security integration (the resolver is designed for a later swap, but no token parsing is implemented).
- Spring Security, Docker/Kubernetes artifacts, API Gateway routing files, Keycloak realm export/import files.
- Any `User` entity/table, user profiles, or user registration flows.
- Comment threads, notifications, media upload/storage (only `imageUrl` strings), blocking, moderation.
- Update/edit of posts; cascading deletion of shares; unlike counters beyond likes; share-count decrement.
- Asynchronous messaging (Kafka/Rabbit), caching layers, pagination beyond the specified feed-cursor and followers-page semantics.
- Seeded demo data and Flyway/Liquibase migrations (`ddl-auto=update` only).
