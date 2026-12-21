package tn.esprit.userservice.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.userservice.dto.LikeResultResponse;
import tn.esprit.userservice.entity.Like;
import tn.esprit.userservice.entity.Post;
import tn.esprit.userservice.exception.ConflictException;
import tn.esprit.userservice.exception.ForbiddenOperationException;
import tn.esprit.userservice.exception.ResourceNotFoundException;
import tn.esprit.userservice.repository.LikeRepository;
import tn.esprit.userservice.repository.PostRepository;

/**
 * Like lifecycle: unique like rows with atomic counter updates (Requirements 8.1-8.5).
 * The like path surfaces invisible posts as 404 (not 403) per Requirement 8.2.
 */
@Service
@RequiredArgsConstructor
public class LikeService {

    private final PostRepository postRepository;
    private final LikeRepository likeRepository;
    private final VisibilityGuard visibilityGuard;

    @Transactional
    public LikeResultResponse like(String userId, Long postId) {
        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new ResourceNotFoundException("Post", postId));
        try {
            visibilityGuard.ensureVisible(post, userId);
        } catch (ForbiddenOperationException ex) {
            // Requirement 8.2: an invisible post must not be distinguishable
            // from a missing one on the like path, so surface it as 404.
            throw new ResourceNotFoundException("Post", postId);
        }
        if (likeRepository.existsByPostIdAndUserId(postId, userId)) {
            throw new ConflictException("Post is already liked by the requester");
        }
        likeRepository.save(Like.builder().postId(postId).userId(userId).build());
        postRepository.incrementLikesCount(postId);
        long updatedCount = postRepository.findById(postId)
                .map(Post::getLikesCount)
                .orElse(post.getLikesCount());
        return new LikeResultResponse(postId, updatedCount);
    }

    @Transactional
    public void unlike(String userId, Long postId) {
        long deleted = likeRepository.deleteByPostIdAndUserId(postId, userId);
        if (deleted > 0) {
            postRepository.decrementLikesCount(postId);
        }
    }
}
