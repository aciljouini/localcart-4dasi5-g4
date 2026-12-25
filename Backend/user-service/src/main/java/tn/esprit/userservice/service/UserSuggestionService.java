package tn.esprit.userservice.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tn.esprit.userservice.client.KeycloakClient;
import tn.esprit.userservice.client.KeycloakClient.RealmUser;
import tn.esprit.userservice.dto.UserSuggestionResponse;
import tn.esprit.userservice.exception.ServiceUnavailableException;
import tn.esprit.userservice.repository.FollowRepository;
import tn.esprit.userservice.repository.FollowRepository.FollowerCount;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Buyers and sellers the current user does not follow yet, most followed first.
 *
 * <p>The Keycloak user list is cached: reading it costs one call per user. Suggestions
 * are optional content, so an unreachable Keycloak yields an empty list, never an error.
 */
@Slf4j
@Service
public class UserSuggestionService {

    static final int MAX_LIMIT = 20;
    static final Duration CACHE_TTL = Duration.ofMinutes(5);
    /** After a failure, answer at once instead of making every request wait for a timeout. */
    static final Duration RETRY_DELAY = Duration.ofSeconds(10);
    private static final List<String> SUGGESTED_ROLES = List.of("BUYER", "SELLER");

    private final KeycloakClient keycloakClient;
    private final FollowRepository followRepository;
    private final Clock clock;

    private List<Member> members = List.of();
    private Instant membersExpireAt = Instant.MIN;

    @Autowired
    public UserSuggestionService(KeycloakClient keycloakClient, FollowRepository followRepository) {
        this(keycloakClient, followRepository, Clock.systemUTC());
    }

    UserSuggestionService(KeycloakClient keycloakClient, FollowRepository followRepository, Clock clock) {
        this.keycloakClient = keycloakClient;
        this.followRepository = followRepository;
        this.clock = clock;
    }

    /** limit is clamped to 1..{@value #MAX_LIMIT}. */
    public List<UserSuggestionResponse> suggestions(String currentUserId, int limit) {
        List<Member> all = members();
        if (all.isEmpty()) {
            return List.of();
        }
        Set<String> excluded = new HashSet<>(followRepository.findFollowedIds(currentUserId));
        excluded.add(currentUserId);
        List<Member> candidates = new ArrayList<>(all.stream().filter(m -> !excluded.contains(m.user().id())).toList());
        if (candidates.isEmpty()) {
            return List.of();
        }
        Map<String, Long> followers = followRepository
                .countFollowers(candidates.stream().map(m -> m.user().id()).toList()).stream()
                .collect(Collectors.toMap(FollowerCount::getUserId, FollowerCount::getFollowers));
        // The sort is stable: shuffling first gives a random order among equal counts.
        Collections.shuffle(candidates);
        return candidates.stream()
                .map(m -> new UserSuggestionResponse(m.user().id(), m.user().username(), m.user().firstName(),
                        m.user().lastName(), m.roles(), followers.getOrDefault(m.user().id(), 0L)))
                .sorted(Comparator.comparingLong(UserSuggestionResponse::followersCount).reversed())
                .limit(Math.min(Math.max(limit, 1), MAX_LIMIT))
                .toList();
    }

    /** synchronized: a single request reloads the list, the others wait for it. */
    private synchronized List<Member> members() {
        if (clock.instant().isBefore(membersExpireAt)) {
            return members;
        }
        Duration validity = CACHE_TTL;
        try {
            members = loadMembers();
        } catch (ServiceUnavailableException e) {
            log.warn("Keycloak unavailable, no user suggestions");
            members = List.of();
            validity = RETRY_DELAY;
        }
        membersExpireAt = clock.instant().plus(validity);
        return members;
    }

    private List<Member> loadMembers() {
        List<Member> result = new ArrayList<>();
        for (RealmUser user : keycloakClient.listUsers()) {
            if (!Boolean.TRUE.equals(user.enabled())) {
                continue;
            }
            Set<String> granted = keycloakClient.realmRoles(user.id());
            List<String> roles = SUGGESTED_ROLES.stream().filter(granted::contains).toList();
            if (!roles.isEmpty() && !granted.contains("ADMIN")) {
                result.add(new Member(user, roles));
            }
        }
        return List.copyOf(result);
    }

    private record Member(RealmUser user, List<String> roles) {
    }
}
