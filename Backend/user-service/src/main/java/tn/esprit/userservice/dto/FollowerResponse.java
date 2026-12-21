package tn.esprit.userservice.dto;

import java.time.Instant;

public record FollowerResponse(
        String userId,
        Instant followedAt) {
}
