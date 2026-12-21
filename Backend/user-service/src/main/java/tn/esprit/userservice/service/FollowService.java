package tn.esprit.userservice.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.userservice.client.KeycloakClient;
import tn.esprit.userservice.dto.FollowerResponse;
import tn.esprit.userservice.entity.Follow;
import tn.esprit.userservice.exception.BadRequestException;
import tn.esprit.userservice.exception.ConflictException;
import tn.esprit.userservice.exception.ResourceNotFoundException;
import tn.esprit.userservice.repository.FollowRepository;

import java.util.List;

/**
 * Follow lifecycle: local preconditions first (self-follow, duplicate edge),
 * then the single synchronous external call of the service (Keycloak existence
 * check), then persistence (Requirements 11.1-11.8, 12.5, 17.7).
 *
 * Unfollow is idempotent (always completes, no exception path) and the
 * followers listing performs zero Keycloak calls (Requirements 11.6-11.8).
 */
@Service
@RequiredArgsConstructor
public class FollowService {

    static final int DEFAULT_PAGE_SIZE = 20;
    static final int MAX_PAGE_SIZE = 100;

    private final FollowRepository followRepository;
    private final KeycloakClient keycloakClient;

    @Transactional
    public void follow(String followerId, String targetId) {
        if (targetId.equals(followerId)) {
            throw new BadRequestException("Cannot follow yourself");
        }
        if (followRepository.existsByFollowerIdAndFollowedId(followerId, targetId)) {
            throw new ConflictException("Already following this user");
        }
        if (!keycloakClient.userExists(targetId)) {
            throw new ResourceNotFoundException("User", targetId);
        }
        followRepository.save(Follow.builder()
                .followerId(followerId)
                .followedId(targetId)
                .build());
    }

    @Transactional
    public void unfollow(String followerId, String targetId) {
        // Deleted-row count intentionally ignored: unfollow is idempotent and
        // always completes (Requirement 11.6, property P18).
        followRepository.deleteByFollowerIdAndFollowedId(followerId, targetId);
    }

    @Transactional(readOnly = true)
    public List<FollowerResponse> followers(String userId, int page, int size) {
        int resolvedSize = (size <= 0) ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE);
        int resolvedPage = Math.max(page, 0);
        Page<Follow> result = followRepository.findByFollowedId(userId,
                PageRequest.of(resolvedPage, resolvedSize));
        return result.map(f -> new FollowerResponse(f.getFollowerId(), f.getCreatedAt()))
                .getContent();
    }
}
