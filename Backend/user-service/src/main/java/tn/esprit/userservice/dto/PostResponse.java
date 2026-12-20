package tn.esprit.userservice.dto;

import java.time.Instant;
import tn.esprit.userservice.entity.Visibility;

public record PostResponse(
        Long id,
        String authorId,
        String content,
        String imageUrl,
        Visibility visibility,
        Long originalPostId,
        long likesCount,
        long sharesCount,
        Instant createdAt,
        boolean likedByMe) {
}
