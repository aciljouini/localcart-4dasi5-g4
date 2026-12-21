package tn.esprit.userservice.mapper;

import org.springframework.stereotype.Component;
import tn.esprit.userservice.dto.PostResponse;
import tn.esprit.userservice.entity.Post;

/**
 * Single entity-to-DTO translation point for posts.
 * Maps every {@link PostResponse} field, including counters and {@code createdAt}.
 */
@Component
public class PostMapper {

    public PostResponse toResponse(Post post, boolean likedByMe) {
        return new PostResponse(
                post.getId(),
                post.getAuthorId(),
                post.getContent(),
                post.getImageUrl(),
                post.getVisibility(),
                post.getOriginalPostId(),
                post.getLikesCount(),
                post.getSharesCount(),
                post.getCreatedAt(),
                likedByMe);
    }
}
