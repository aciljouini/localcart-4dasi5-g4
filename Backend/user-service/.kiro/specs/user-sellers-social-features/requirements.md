# Requirements Document

## Introduction

This document defines the functional and non-functional requirements for the "User&Sellers" social features module of the LocalCart `user-service` Spring Boot microservice. The service provides LinkedIn/Facebook-style social interactions: posts (with visibility control), likes, shares, and follows, plus a personalized news feed built from followed accounts. Identity is managed externally by Keycloak; this service stores no user table and references users only by their Keycloak `sub` as a plain `String`. The current user is read from the `X-User-Id` request header until API Gateway / Keycloak security is added. The service exposes a REST API documented with springdoc-openapi (Swagger UI) and persists data in MySQL.

## Glossary

- **User_Service**: The Spring Boot microservice `user-service` (base package `tn.esprit.userservice`) that implements the social features described in this document.
- **Current_User**: The user on whose behalf an endpoint acts, identified by the value of the `X-User-Id` request header (later: the JWT `sub` claim).
- **UserId**: The Keycloak `sub` of a user, stored in this service as a plain `String` with no foreign key and no User entity.
- **Post**: A user-authored entry with optional image, a visibility level, an optional `originalPostId` (making the Post a Share), and denormalized `likesCount` / `sharesCount` counters.
- **Share**: A Post whose `originalPostId` references another Post. Shares of Shares reference the original Post (flattened).
- **Visibility**: Post visibility enum `{PUBLIC, FOLLOWERS}` stored as STRING; default `PUBLIC`.
- **Like**: A unique (Post, UserId) association recorded in the `likes` table.
- **Follow**: A unique (follower UserId, followed UserId) association recorded in the `follows` table.
- **Feed**: The personalized news feed of the Current_User: posts authored by followed users plus the Current_User's own posts, ordered by `id` DESC with cursor pagination.
- **Keycloak_Client**: The component that verifies a UserId exists through the Keycloak Admin REST API using Spring `RestClient`.
- **Problem_Detail**: The Spring `ProblemDetail` error response body used for all error responses.
- **X-User-Id Header**: Required HTTP request header carrying the Current_User's UserId on every endpoint that acts as the Current_User.
- **Swagger_UI**: The springdoc-openapi Swagger UI served at `http://localhost:8081/swagger-ui.html`.

## Requirements

### Requirement 1: Build and Dependency Configuration

**User Story:** As a developer, I want the service's Maven build and configuration to include validation support and database settings, so that the social features compile and run against MySQL without manual setup.

#### Acceptance Criteria

1. THE Build SHALL include the `spring-boot-starter-validation` dependency in addition to the existing dependencies, without removing or re-versioning any existing dependency.
2. THE Configuration SHALL set `server.port=8081`, a MySQL datasource URL for `user_service_db` with `createDatabaseIfNotExist=true`, datasource credentials from `${DB_USER:root}` and `${DB_PASSWORD:}`, `spring.jpa.hibernate.ddl-auto=update`, `spring.jpa.open-in-view=false`, and `spring.jpa.show-sql=true`.
3. THE Configuration SHALL NOT set a Hibernate dialect (dialect is auto-detected).
4. THE Configuration SHALL retain the existing `spring.application.name` and `eureka.*` properties unchanged.
5. THE Configuration SHALL set `springdoc.swagger-ui.path=/swagger-ui.html` and the Keycloak properties `keycloak.enabled=false`, `keycloak.base-url=http://localhost:8080`, `keycloak.realm=localcart`, `keycloak.client-id=user-service`, `keycloak.client-secret=change-me`.
6. THE Build SHALL compile successfully with `mvn clean compile` producing no compilation errors.
7. THE Application_Entry_Point (`UserServiceApplication`) SHALL remain unchanged.

### Requirement 2: Current User Resolution (X-User-Id Header)

**User Story:** As a developer, I want Current_User resolution centralized in a single component, so that the header mechanism can later be replaced by the JWT `sub` without touching controllers' logic.

#### Acceptance Criteria

1. THE User_Service SHALL resolve the Current_User in exactly one component (a `HandlerMethodArgumentResolver` or a small Current_User helper), and all controllers SHALL obtain the Current_User exclusively through that component.
2. WHEN an endpoint that acts as the Current_User receives a request without the `X-User-Id` header, THEN THE Global_Exception_Handler SHALL return a 400 Problem_Detail response.
3. THE Swagger_Documentation SHALL document the `X-User-Id` header as a reusable header parameter (or via `@Parameter` on each endpoint).
4. WHEN the Current_User mechanism is replaced by a JWT-based one in the future, THEN THE controllers SHALL require no logic change (header resolution is isolated in the single component).

### Requirement 3: Post Persistence Model

**User Story:** As a developer, I want Post, Like, and Follow entities mapped with Lombok and explicit table names, so that data persists in MySQL with correct indexes and constraints.

#### Acceptance Criteria

1. THE Persistence_Layer SHALL define a `Post` entity mapped to table `posts` with fields: `id Long` (IDENTITY), `authorId String` (not null, indexed), `content String` (TEXT, max 5000, may be empty only when `originalPostId` is set), `imageUrl String` (nullable), `visibility Visibility {PUBLIC, FOLLOWERS}` (default `PUBLIC`, stored as STRING), `originalPostId Long` (nullable, set when the Post is a Share), `likesCount long` (default 0), `sharesCount long` (default 0), `createdAt Instant` (set automatically on insert).
2. THE Post_Mapping SHALL include an index on `(authorId, id)`.
3. THE Persistence_Layer SHALL define a `Like` entity mapped to table `likes` with fields `id`, `postId Long`, `userId String`, `createdAt Instant`, and a unique constraint on `(postId, userId)`.
4. THE Persistence_Layer SHALL define a `Follow` entity mapped to table `follows` with fields `id`, `followerId String`, `followedId String`, `createdAt Instant`, a unique constraint on `(followerId, followedId)`, and an index on `followedId`.
5. THE Entities SHALL use Lombok `@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder` and SHALL NOT expose a no-arg constructor only (all four Lombok annotations present).

### Requirement 4: Repository Layer with Atomic Counter Updates

**User Story:** As a developer, I want repository methods for feed pagination and atomic counter updates, so that denormalized counters never suffer lost updates from read-modify-write cycles.

#### Acceptance Criteria

1. THE Post_Repository SHALL provide a feed query supporting cursor pagination over posts where `authorId = viewer OR authorId IN followed ids`, with `id < cursor` when a cursor is supplied, ordered by `id DESC`, paginated via `Pageable`.
2. THE Post_Repository SHALL provide `@Modifying` queries that increment and decrement `likesCount` atomically in the database.
3. THE Post_Repository SHALL provide `@Modifying` queries that increment and decrement `sharesCount` atomically in the database.
4. THE Like_Repository SHALL provide `existsByPostIdAndUserId`, `deleteByPostIdAndUserId` returning the number of deleted rows, and `deleteByPostId`.
5. THE Follow_Repository SHALL provide `existsByFollowerIdAndFollowedId`, `deleteByFollowerIdAndFollowedId` returning the number of deleted rows, `findByFollowedId(Pageable)`, and a query returning the list of followed ids for a given follower id.

#### Correctness Properties

- **P1 (Counter atomicity):** For any sequence of concurrent like/unlike operations on the same post, the final `likesCount` equals the number of distinct rows in `likes` for that post; counters are updated via database-side atomic updates, never read-modify-write in Java.
- **P2 (Counter floor invariant):** After any sequence of unlike operations, `likesCount >= 0` and equals the count of like rows; a decrement only occurs when a like row was actually deleted.
- **P3 (Like uniqueness):** For all `(postId, userId)` pairs, at most one Like row exists (unique constraint preserved under arbitrary insert/delete sequences).

### Requirement 5: Post Creation and Retrieval DTOs

**User Story:** As a client of the API, I want validated request/response DTOs that never expose entities, so that the API contract is stable and invalid payloads are rejected early.

#### Acceptance Criteria

1. THE DTO_Layer SHALL define `CreatePostRequest(content @NotBlank @Size(max=5000), imageUrl, visibility optional default PUBLIC)`.
2. THE DTO_Layer SHALL define `SharePostRequest(comment optional @Size(max=5000), visibility optional default PUBLIC)`.
3. THE DTO_Layer SHALL define `PostResponse(id, authorId, content, imageUrl, visibility, originalPostId, likesCount, sharesCount, createdAt, likedByMe boolean)`.
4. THE DTO_Layer SHALL define `FeedResponse(items List<PostResponse>, nextCursor Long nullable)` and `FollowerResponse(userId, followedAt)`.
5. THE DTO_Layer SHALL use Java records with Bean Validation and SHALL NOT expose JPA entities in any response.
6. WHEN a request body contains a `content` that is blank or longer than 5000 characters, THEN THE User_Service SHALL reject the request with a 400 Problem_Detail identifying the offending field.
7. WHEN a `CreatePostRequest` omits `visibility`, THEN THE User_Service SHALL treat the post as `PUBLIC`.

### Requirement 6: Post Creation and Retrieval Service

**User Story:** As a seller/user, I want to create posts and retrieve them according to visibility rules, so that I control who can read my content.

#### Acceptance Criteria

1. WHEN the Current_User submits a valid `CreatePostRequest`, THEN THE Post_Service SHALL create a Post authored by the Current_User and return it mapped as `PostResponse` with the HTTP layer returning 201 and a `Location` header.
2. WHEN a client requests a post by id and the post exists and is `PUBLIC`, THEN THE Post_Service SHALL return the post to any requester.
3. WHEN a client requests a post by id and the post is `FOLLOWERS`, THEN THE Post_Service SHALL return the post only if the requester is the author or a follower of the author, otherwise return 403.
4. WHEN a client requests a post by an id that does not exist, THEN THE Post_Service SHALL return 404.
5. THE Post_Service SHALL set `createdAt` automatically on insert without relying on client-supplied values.

#### Correctness Properties

- **P4 (Visibility closure):** For all posts and requesters, a `FOLLOWERS` post is returned iff requester == author OR a follow row (author, requester) exists; otherwise the API returns 403. Checkable for arbitrary author/requester/visibility combinations.
- **P5 (Create-Read round trip):** For all valid `CreatePostRequest` payloads (content up to 5000 chars, optional image URL, either visibility), creating then fetching the post by id returns a `PostResponse` equivalent to the request fields with defaults applied (`visibility` default `PUBLIC`, counters 0, `originalPostId` null).

### Requirement 7: Personalized News Feed

**User Story:** As a user, I want a feed built only from accounts I follow plus my own posts, so that I never see content from unfollowed accounts.

#### Acceptance Criteria

1. WHEN the Current_User requests the feed, THEN THE Post_Service SHALL return only posts authored by users the Current_User follows plus the Current_User's own posts, including both `PUBLIC` and `FOLLOWERS` posts of followed authors.
2. THE Post_Service SHALL exclude any post authored by a user the Current_User does not follow (except the Current_User's own posts) from the feed.
3. WHEN the Current_User follows nobody, THEN THE Post_Service SHALL return only the Current_User's own posts.
4. THE Feed SHALL be ordered by `id` DESC with cursor pagination: `id < cursor` where cursor is the last id of the previous page; `size` SHALL default to 20 and SHALL NOT exceed 50.
5. THE Feed SHALL provide `nextCursor` equal to the last id of the returned page, or `null` when there are no more posts.
6. WHEN the feed is requested, THEN THE User_Service SHALL NOT depend on Keycloak availability for the response.

#### Correctness Properties

- **P6 (Feed membership):** For arbitrary sets of posts, authors, and follow edges, every post in the feed page satisfies `post.authorId == viewer OR exists follow(viewer -> post.authorId)`, and every such post (subject to the cursor window) appears in the feed.
- **P7 (Feed ordering and pagination):** For any dataset and any cursor/size combination within bounds, returned ids are strictly decreasing, each id is strictly less than the supplied cursor (when present), page length is at most `size`, and `nextCursor` equals the smallest id in the page or is null exactly when no further posts remain. Concatenating all pages (iterating `nextCursor`) yields every feed-eligible post exactly once in `id` DESC order.
- **P8 (Cursor pagination idempotence):** Requesting the same feed page (same cursor, same size, unchanged data) twice returns identical results.

### Requirement 8: Likes

**User Story:** As a user, I want to like and unlike posts I can see, so that I can react to sellers' content.

#### Acceptance Criteria

1. WHEN the Current_User likes a post that exists and is visible to the Current_User, THEN THE Like_Service SHALL insert a Like row and increment the post's `likesCount`, returning 201 with the updated `likesCount`.
2. WHEN the Current_User likes a post that is missing or not visible to the Current_User, THEN THE Like_Service SHALL return 404.
3. WHEN the Current_User likes a post already liked by the Current_User, THEN THE Like_Service SHALL return 409 without creating a duplicate Like row.
4. WHEN the Current_User unlikes a post, THEN THE Like_Service SHALL delete the Like row if present, decrement `likesCount` only when a row was actually deleted, never below 0, and return 204 idempotently even when the Current_User had not liked the post.
5. THE Post_Response SHALL report `likedByMe = true` exactly when a Like row exists for (post, Current_User).

#### Correctness Properties

- **P9 (Like-unlike round trip):** For all visible posts, like then unlike leaves the post with no Like row for that user and `likesCount` unchanged relative to the pre-like state.
- **P10 (Unlike idempotence):** For all states, unliking twice returns 204 and leaves `likesCount` unchanged after the first unlike (`f(x) = f(f(x))`).
- **P11 (likedByMe accuracy):** For arbitrary like states and requesters, `PostResponse.likedByMe == existsLike(postId, requester)`.

### Requirement 9: Shares

**User Story:** As a user, I want to share posts I can see, so that I can redistribute sellers' content to my own audience.

#### Acceptance Criteria

1. WHEN the Current_User shares a post that exists and is visible to the Current_User, THEN THE Share_Service SHALL create a new Post with `authorId = Current_User`, `content = comment` (which may be empty), `originalPostId = original post id`, and SHALL increment the original post's `sharesCount`, returning 201 with the `PostResponse` of the new Share.
2. WHEN the Current_User shares a post that does not exist, THEN THE Share_Service SHALL return 404.
3. WHEN the Current_User shares a post that is `FOLLOWERS` and not visible to the Current_User, THEN THE Share_Service SHALL return 403.
4. WHEN the Current_User shares an existing Share, THEN THE Share_Service SHALL flatten `originalPostId` so the new Share references the original post.
5. THE Share_Persistence SHALL set the new Post's `content` as allowed-empty because `originalPostId` is set.

#### Correctness Properties

- **P12 (Share flatten invariant):** For any chain of shares of an original post, every resulting Share's `originalPostId` equals the original post's id (never another Share's id).
- **P13 (Share counter correctness):** After any sequence of share operations, the original post's `sharesCount` equals the number of Share posts whose `originalPostId` equals the original post's id.
- **P14 (Share post validity):** For all share operations, the created post satisfies: `authorId == sharer`, `originalPostId != null`, and `content.length() <= 5000`.

### Requirement 10: Post Deletion

**User Story:** As an author, I want to delete my own posts, so that I control my content lifecycle.

#### Acceptance Criteria

1. WHEN the author deletes a post that exists, THEN THE Post_Service SHALL delete the post and its likes and return 204.
2. WHEN a non-author deletes a post, THEN THE Post_Service SHALL return 403.
3. WHEN the deleted post has Shares, THEN THE Post_Service SHALL keep those Shares (no cascade) with their `originalPostId` unchanged.
4. WHEN a client deletes a post that does not exist, THEN THE Post_Service SHALL return 404.

#### Correctness Properties

- **P15 (Delete cascades to likes only):** After deleting a post, no Like rows for that post remain, while Share posts referencing it persist with unchanged `originalPostId`, `content`, and `authorId`.
- **P16 (Delete authorization):** For all posts and requesters, deletion succeeds iff requester == author (204); all other requesters receive 403.

### Requirement 11: Follows

**User Story:** As a user, I want to follow and unfollow sellers and list my followers, so that I can build my feed sources and audience.

#### Acceptance Criteria

1. WHEN the Current_User follows a target user whose UserId exists (per Keycloak_Client), THEN THE Follow_Service SHALL save the Follow and return 201.
2. WHEN the Current_User attempts to follow the Current_User's own UserId, THEN THE Follow_Service SHALL return 400.
3. WHEN the Current_User attempts to follow a target already followed by the Current_User, THEN THE Follow_Service SHALL return 409.
4. WHEN the Current_User attempts to follow a target whose UserId does not exist according to Keycloak, THEN THE Follow_Service SHALL return 404.
5. WHEN Keycloak is unreachable, THEN THE Follow_Service SHALL return 503.
6. WHEN the Current_User unfollows a target, THEN THE Follow_Service SHALL delete the Follow row if present and return 204 idempotently.
7. WHEN a client lists a user's followers with `page` and `size`, THEN THE Follow_Service SHALL return a paginated list of `FollowerResponse`.
8. WHEN followers are listed, THEN THE User_Service SHALL NOT depend on Keycloak availability for the response.

#### Correctness Properties

- **P17 (Follow-unfollow round trip):** For all existing target users, follow then unfollow leaves no Follow row for the pair and subsequent feed requests exclude the target's posts.
- **P18 (Unfollow idempotence):** Unfollowing twice returns 204 both times and the follow table state is unchanged by the second call.
- **P19 (Follow uniqueness):** At most one Follow row exists per `(followerId, followedId)` under arbitrary follow/unfollow sequences.
- **P20 (Followers completeness):** The paginated followers listing, iterated over all pages, yields exactly the set of `followerId`s with a Follow row whose `followedId` equals the requested user, each exactly once.

### Requirement 12: Keycloak User Existence Client

**User Story:** As a developer, I want a synchronous Keycloak existence check isolated in one client, so that follow validation works when enabled and never blocks reads.

#### Acceptance Criteria

1. WHEN `keycloak.enabled=false`, THEN THE Keycloak_Client SHALL return `true` for any UserId without making any HTTP call.
2. WHEN `keycloak.enabled=true`, THEN THE Keycloak_Client SHALL obtain an admin token via the `client_credentials` grant at `{base-url}/realms/{realm}/protocol/openid-connect/token` and cache it until about 30 seconds before expiry.
3. WHEN the Keycloak_Admin_API responds 200 to `GET {base-url}/admin/realms/{realm}/users/{userId}`, THEN THE Keycloak_Client SHALL report the user exists (`true`); WHEN it responds 404, THEN THE Keycloak_Client SHALL report the user does not exist (`false`).
4. WHEN a Keycloak connection error or timeout occurs (2 s connect, 3 s read), THEN THE Keycloak_Client SHALL throw a Service_Unavailable_Exception mapped to 503.
5. THE User_Service SHALL restrict synchronous external calls to the Keycloak_Client existence check performed before creating a follow; no read endpoint shall depend on Keycloak.

### Requirement 13: REST API Surface

**User Story:** As a client, I want a documented REST API with predictable routes and status codes, so that I can integrate and test every feature from Swagger UI.

#### Acceptance Criteria

1. THE REST_Layer SHALL expose POST `/api/posts` returning 201 with `PostResponse` and a `Location` header.
2. THE REST_Layer SHALL expose GET `/api/posts/{id}` returning 200 with `PostResponse`, and GET `/api/posts/feed?cursor=&size=` returning 200 with `FeedResponse`.
3. THE REST_Layer SHALL declare the `/api/posts/feed` route before `/api/posts/{id}` (or constrain `{id}` to digits) so that the literal path `feed` is never parsed as an id.
4. THE REST_Layer SHALL expose DELETE `/api/posts/{id}` returning 204.
5. THE REST_Layer SHALL expose POST `/api/posts/{id}/likes` returning 201 with the updated likesCount and DELETE `/api/posts/{id}/likes` returning 204.
6. THE REST_Layer SHALL expose POST `/api/posts/{id}/shares` returning 201 with the `PostResponse` of the new Share.
7. THE REST_Layer SHALL expose POST `/api/users/{id}/follow` returning 201, DELETE `/api/users/{id}/follow` returning 204, and GET `/api/users/{id}/followers?page=&size=` returning 200.
8. THE Controllers SHALL contain no business logic, SHALL use constructor injection (`@RequiredArgsConstructor`) with no field `@Autowired`, and SHALL annotate request bodies with `@Valid`.
9. THE Controllers SHALL annotate the API with `@Tag`, `@Operation` summaries, and `@ApiResponses` for the main status codes.
10. THE REST_Layer SHALL return routes limited to those listed above; WHEN additional routes are added in the future, THEN THE route list SHALL be re-published for API Gateway configuration.

### Requirement 14: Error Handling Contract

**User Story:** As a client, I want consistent ProblemDetail error responses, so that failures are unambiguous and never leak internals.

#### Acceptance Criteria

1. THE Exception_Layer SHALL define `Resource_Not_Found_Exception` (404), `Forbidden_Operation_Exception` (403), `Conflict_Exception` (409), `Bad_Request_Exception` (400), and `Service_Unavailable_Exception` (503).
2. THE Global_Exception_Handler SHALL map each custom exception to a Problem_Detail response with the correct status code.
3. WHEN a `MethodArgumentNotValidException` occurs, THEN THE Global_Exception_Handler SHALL return a 400 Problem_Detail listing the field errors.
4. WHEN the `X-User-Id` header is missing on an endpoint that requires the Current_User, THEN THE Global_Exception_Handler SHALL return a 400 Problem_Detail.
5. WHEN an argument type mismatch occurs (for example a non-numeric path variable), THEN THE Global_Exception_Handler SHALL return a 400 Problem_Detail.
6. WHEN an unexpected exception occurs, THEN THE Global_Exception_Handler SHALL return a 500 Problem_Detail that does not leak stack traces.

#### Correctness Properties

- **P21 (Error status invariant):** For all failing requests, the response uses Problem_Detail with a status matching the failure semantics (404 missing resource, 403 forbidden actor, 409 duplicate state, 400 malformed input, 503 Keycloak unavailable), and the body contains no stack trace or internal detail beyond a descriptive message.
- **P22 (Error condition propagation):** For arbitrary bad inputs (blank content, oversized content, missing header, nonexistent ids, duplicate likes/follows, forbidden visibility), the API returns the specified 4xx/5xx status and performs no partial state change (e.g., no Like row created on a rejected duplicate like).

### Requirement 15: OpenAPI Documentation

**User Story:** As a tester, I want complete Swagger documentation, so that I can exercise every endpoint from the browser without external tooling.

#### Acceptance Criteria

1. THE OpenApi_Config SHALL define a bean with title `LocalCart - User&Sellers API`, version `1.0`, a short description, and server `http://localhost:8081`.
2. THE Swagger_UI SHALL be reachable at `http://localhost:8081/swagger-ui.html`.
3. THE Swagger_Documentation SHALL document the `X-User-Id` header usage for endpoints that act as the Current_User.

### Requirement 16: Startup and Verification Procedure

**User Story:** As a tester, I want an end-to-end verification procedure from Swagger UI, so that I can confirm the service works without writing code.

#### Acceptance Criteria

1. THE Delivery_Notes SHALL document starting prerequisites: XAMPP MySQL running, Eureka on 8761, then running `UserServiceApplication`.
2. THE Delivery_Notes SHALL document the Swagger URL `http://localhost:8081/swagger-ui.html`.
3. THE Delivery_Notes SHALL include a step-by-step Swagger test scenario using two fake users `user-A` and `user-B` in the `X-User-Id` header covering: A creates a public post and a followers-only post; B fetches the feed (empty beyond B's own posts since B follows nobody); B reads A's public post with GET `/api/posts/{id}` (works) and A's followers-only post (403); B follows A; B fetches the feed again (sees both of A's posts); B likes then unlikes; B shares; A lists followers; A deletes a post; plus error cases duplicate like -> 409, follow self -> 400, delete someone else's post -> 403.
4. THE Delivery_Notes SHALL list the exact routes (method + path) for API Gateway configuration.
5. WHEN the implementation completes, THEN THE Build SHALL pass `mvn clean compile` with zero errors.

### Requirement 17: Quality and Scope Constraints

**User Story:** As the service owner, I want scope and quality constraints enforced, so that the implementation stays maintainable and free of unrequested features.

#### Acceptance Criteria

1. THE Codebase SHALL use constructor injection only (`@RequiredArgsConstructor`) with no field `@Autowired`.
2. THE Persistence_Layer SHALL avoid native SQL unless JPQL cannot express the required query.
3. THE Application SHALL NOT seed test data automatically on startup.
4. THE Build SHALL add no dependency other than `spring-boot-starter-validation`.
5. WHEN tests are included, THEN THE tests SHALL run without MySQL or Eureka.
6. THE Implementation SHALL NOT add Spring Security, Docker files, API Gateway configuration, or Keycloak realm setup.
7. THE Service SHALL perform no asynchronous communication; the only synchronous external call SHALL be the Keycloak_Client existence check before creating a follow.
8. THE User_Service SHALL store no User table or User entity; UserId SHALL be persisted as a plain String with no foreign key.

## Testing Notes for Design Phase

- Strong PBT candidates (pure domain/state logic testable with mocks or an in-memory database): P1-P3 (like counters/uniqueness), P4 (visibility closure), P6-P8 (feed membership/ordering/pagination), P9-P11 (like round trip/idempotence/likedByMe), P12-P14 (share invariants), P15-P16 (delete semantics), P17-P20 (follow invariants), P21-P22 (error contract).
- Integration-test candidates (examples, not properties): Swagger UI reachability, endpoint status codes for the documented scenario, OpenAPI metadata (title/version/server), route ordering (`/api/posts/feed` before `/api/posts/{id}`).
- Keycloak_Client behavior with `keycloak.enabled=false` is a deterministic external-behavior smoke case (no HTTP call) and a 404/503 example when enabled via a stubbed RestClient.
