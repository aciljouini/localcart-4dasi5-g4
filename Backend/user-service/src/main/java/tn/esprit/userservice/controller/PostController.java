package tn.esprit.userservice.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.userservice.config.CurrentUserId;
import tn.esprit.userservice.dto.CreatePostRequest;
import tn.esprit.userservice.dto.FeedResponse;
import tn.esprit.userservice.dto.LikeResultResponse;
import tn.esprit.userservice.dto.PostResponse;
import tn.esprit.userservice.dto.SharePostRequest;
import tn.esprit.userservice.service.LikeService;
import tn.esprit.userservice.service.PostService;

import java.net.URI;

/**
 * REST surface for posts, likes, shares and the personalized feed
 * (base path {@code /api/posts}).
 *
 * <p>The controller contains no business logic: it parses/validates input, resolves the
 * acting user id centrally through {@code @CurrentUserId} (never touching
 * {@code HttpServletRequest}), delegates to {@link PostService} / {@link LikeService},
 * and only sets HTTP status codes and headers. The literal {@code /feed} route is
 * declared before the digit-constrained {@code {id}} routes so it can never be parsed
 * as an id; non-numeric ids fail the {@code \\d+} constraint and surface as 400 via the
 * global exception-handler advice.
 */
@Tag(name = "Posts", description = "Post creation and retrieval, likes, shares, and the personalized feed")
@RestController
@RequestMapping("/api/posts")
@RequiredArgsConstructor
public class PostController {

    private final PostService postService;
    private final LikeService likeService;

    @Operation(summary = "Create a post authored by the current user",
            parameters = {@Parameter(ref = "XUserId")})
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Post created; Location header points to it"),
            @ApiResponse(responseCode = "400", description = "Invalid payload or missing X-User-Id header")
    })
    @PostMapping
    public ResponseEntity<PostResponse> create(
            @Valid @RequestBody CreatePostRequest request,
            @Parameter(hidden = true) @CurrentUserId String currentUserId) {
        PostResponse response = postService.create(currentUserId, request);
        return ResponseEntity.created(URI.create("/api/posts/" + response.id()))
                .body(response);
    }

    @Operation(summary = "Fetch the current user's personalized feed (cursor pagination)",
            parameters = {@Parameter(ref = "XUserId")})
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Feed page with optional next cursor"),
            @ApiResponse(responseCode = "400", description = "Invalid cursor/size type or missing X-User-Id header")
    })
    @GetMapping("/feed")
    public FeedResponse feed(
            @RequestParam(required = false) Long cursor,
            @RequestParam(required = false) Integer size,
            @Parameter(hidden = true) @CurrentUserId String currentUserId) {
        return postService.feed(currentUserId, cursor, size);
    }

    @Operation(summary = "Fetch a post by id subject to visibility rules",
            parameters = {@Parameter(ref = "XUserId")})
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Post returned"),
            @ApiResponse(responseCode = "400", description = "Invalid id or missing X-User-Id header"),
            @ApiResponse(responseCode = "403", description = "Followers-only post hidden from the requester"),
            @ApiResponse(responseCode = "404", description = "Post not found")
    })
    @GetMapping("/{id:\\d+}")
    public PostResponse getById(
            @PathVariable Long id,
            @Parameter(hidden = true) @CurrentUserId String currentUserId) {
        return postService.getById(currentUserId, id);
    }

    @Operation(summary = "Delete a post (author only)",
            parameters = {@Parameter(ref = "XUserId")})
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Post deleted with its likes"),
            @ApiResponse(responseCode = "400", description = "Invalid id or missing X-User-Id header"),
            @ApiResponse(responseCode = "403", description = "Requester is not the author"),
            @ApiResponse(responseCode = "404", description = "Post not found")
    })
    @DeleteMapping("/{id:\\d+}")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void delete(
            @PathVariable Long id,
            @Parameter(hidden = true) @CurrentUserId String currentUserId) {
        postService.delete(currentUserId, id);
    }

    @Operation(summary = "Like a visible post",
            parameters = {@Parameter(ref = "XUserId")})
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Like recorded; updated likesCount returned"),
            @ApiResponse(responseCode = "400", description = "Invalid id or missing X-User-Id header"),
            @ApiResponse(responseCode = "404", description = "Post missing or not visible to the requester"),
            @ApiResponse(responseCode = "409", description = "Post already liked by the requester")
    })
    @PostMapping("/{id:\\d+}/likes")
    public ResponseEntity<LikeResultResponse> like(
            @PathVariable Long id,
            @Parameter(hidden = true) @CurrentUserId String currentUserId) {
        return ResponseEntity.status(org.springframework.http.HttpStatus.CREATED)
                .body(likeService.like(currentUserId, id));
    }

    @Operation(summary = "Unlike a post (idempotent)",
            parameters = {@Parameter(ref = "XUserId")})
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Like removed if present; always succeeds"),
            @ApiResponse(responseCode = "400", description = "Invalid id or missing X-User-Id header")
    })
    @DeleteMapping("/{id:\\d+}/likes")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void unlike(
            @PathVariable Long id,
            @Parameter(hidden = true) @CurrentUserId String currentUserId) {
        likeService.unlike(currentUserId, id);
    }

    @Operation(summary = "Share a visible post (flattened to the original post)",
            parameters = {@Parameter(ref = "XUserId")})
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Share created; Location header points to it"),
            @ApiResponse(responseCode = "400", description = "Invalid payload/id or missing X-User-Id header"),
            @ApiResponse(responseCode = "403", description = "Followers-only post hidden from the requester"),
            @ApiResponse(responseCode = "404", description = "Post not found")
    })
    @PostMapping("/{id:\\d+}/shares")
    public ResponseEntity<PostResponse> share(
            @PathVariable Long id,
            @Valid @RequestBody SharePostRequest request,
            @Parameter(hidden = true) @CurrentUserId String currentUserId) {
        PostResponse response = postService.share(currentUserId, id, request);
        return ResponseEntity.created(URI.create("/api/posts/" + response.id()))
                .body(response);
    }
}
