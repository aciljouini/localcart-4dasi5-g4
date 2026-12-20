package tn.esprit.userservice.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tn.esprit.userservice.entity.Post;
import tn.esprit.userservice.entity.Visibility;
import tn.esprit.userservice.exception.ForbiddenOperationException;
import tn.esprit.userservice.repository.FollowRepository;

/**
 * Single visibility closure for posts (Requirements 6.2, 6.3, 8.2, 9.3).
 * PUBLIC posts pass for everyone; FOLLOWERS posts pass only for the author
 * or a requester who follows the author (follow edge requester -> author).
 * Missing-post (404) checks stay with the callers.
 */
@Component
@RequiredArgsConstructor
public class VisibilityGuard {

    private final FollowRepository followRepository;

    public void ensureVisible(Post post, String requesterId) {
        if (post.getVisibility() == Visibility.PUBLIC) {
            return;
        }
        boolean visible = requesterId.equals(post.getAuthorId())
                || followRepository.existsByFollowerIdAndFollowedId(requesterId, post.getAuthorId());
        if (!visible) {
            throw new ForbiddenOperationException("Post is not visible to the requester");
        }
    }
}
