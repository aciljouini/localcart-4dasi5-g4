package tn.esprit.userservice.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.userservice.config.CurrentUserId;
import tn.esprit.userservice.dto.FollowerResponse;
import tn.esprit.userservice.service.FollowService;

import java.net.URI;
import java.util.List;

/**
 * REST surface for the follow graph (base path {@code /api/users}).
 *
 * <p>The controller contains no business logic: it resolves the acting user id
 * centrally through {@code @CurrentUserId} (never touching
 * {@code HttpServletRequest}), passes the digit-constrained path id to
 * {@link FollowService} as a plain target-user {@code String}, and only sets
 * HTTP status codes and headers. Non-numeric ids fail the {@code \\d+}
 * constraint and surface as 400 via the global exception-handler advice.
 */
@Tag(name = "Users", description = "Follows and followers between Keycloak-identified users")
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class FollowController {

    private final FollowService followService;

    @Operation(summary = "Follow a target user as the current user",
            parameters = {@Parameter(ref = "XUserId")})
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Follow created; Location header points to the target's followers listing"),
            @ApiResponse(responseCode = "400", description = "Self-follow, invalid id, or missing X-User-Id header"),
            @ApiResponse(responseCode = "404", description = "Target user does not exist"),
            @ApiResponse(responseCode = "409", description = "Target already followed by the current user"),
            @ApiResponse(responseCode = "503", description = "Keycloak unavailable")
    })
    @PostMapping("/{id:\\d+}/follow")
    public ResponseEntity<Void> follow(
            @PathVariable String id,
            @Parameter(hidden = true) @CurrentUserId String currentUserId) {
        followService.follow(currentUserId, id);
        return ResponseEntity.status(HttpStatus.CREATED)
                .location(URI.create("/api/users/" + id + "/followers"))
                .build();
    }

    @Operation(summary = "Unfollow a target user (idempotent)",
            parameters = {@Parameter(ref = "XUserId")})
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Follow removed if present; always succeeds")
    })
    @DeleteMapping("/{id:\\d+}/follow")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unfollow(
            @PathVariable String id,
            @Parameter(hidden = true) @CurrentUserId String currentUserId) {
        followService.unfollow(currentUserId, id);
    }

    @Operation(summary = "List a user's followers (offset pagination)",
            parameters = {@Parameter(ref = "XUserId")})
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Follower page for the requested user"),
            @ApiResponse(responseCode = "400", description = "Invalid page/size types, invalid id, or missing X-User-Id header")
    })
    @GetMapping("/{id:\\d+}/followers")
    public List<FollowerResponse> followers(
            @PathVariable String id,
            @RequestParam(defaultValue = "0") Integer page,
            @RequestParam(defaultValue = "20") Integer size,
            @Parameter(hidden = true) @CurrentUserId String currentUserId) {
        return followService.followers(id, page, size);
    }
}
