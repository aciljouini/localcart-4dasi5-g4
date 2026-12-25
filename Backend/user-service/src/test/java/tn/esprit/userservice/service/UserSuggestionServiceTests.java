package tn.esprit.userservice.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.esprit.userservice.client.KeycloakClient;
import tn.esprit.userservice.client.KeycloakClient.RealmUser;
import tn.esprit.userservice.dto.UserSuggestionResponse;
import tn.esprit.userservice.exception.ServiceUnavailableException;
import tn.esprit.userservice.repository.FollowRepository;
import tn.esprit.userservice.repository.FollowRepository.FollowerCount;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserSuggestionServiceTests {

    private static final Instant START = Instant.parse("2026-01-01T10:00:00Z");

    private final KeycloakClient keycloak = mock(KeycloakClient.class);
    private final FollowRepository follows = mock(FollowRepository.class);
    private final Clock clock = mock(Clock.class);
    private final UserSuggestionService service = new UserSuggestionService(keycloak, follows, clock);
    private final List<RealmUser> realm = new ArrayList<>();

    @BeforeEach
    void setUp() {
        when(clock.instant()).thenReturn(START);
        when(keycloak.listUsers()).thenReturn(realm);
        user("me", true, "BUYER");
        user("buyer", true, "BUYER", "OFFLINE_ACCESS");
        user("seller", true, "SELLER");
    }

    @Test
    void excludesTheCurrentUser() {
        assertEquals(Set.of("buyer", "seller"), Set.copyOf(suggestedIds(20)));
    }

    @Test
    void excludesUsersAlreadyFollowed() {
        when(follows.findFollowedIds("me")).thenReturn(List.of("seller"));
        assertEquals(List.of("buyer"), suggestedIds(20));
    }

    @Test
    void excludesAdminsDisabledAccountsAndUsersWithoutRole() {
        user("admin", true, "ADMIN");
        user("admin-seller", true, "SELLER", "ADMIN");
        user("disabled", false, "SELLER");
        user("no-role", true, "OFFLINE_ACCESS");
        assertEquals(Set.of("buyer", "seller"), Set.copyOf(suggestedIds(20)));
        verify(keycloak, never()).realmRoles("disabled");
    }

    @Test
    void returnsAnEmptyListWhenKeycloakIsDownThenRecovers() {
        when(keycloak.listUsers()).thenThrow(new ServiceUnavailableException("Keycloak")).thenReturn(realm);
        assertEquals(List.of(), suggestedIds(5));
        assertEquals(List.of(), suggestedIds(5));
        verify(keycloak, times(1)).listUsers();

        when(clock.instant()).thenReturn(START.plus(UserSuggestionService.RETRY_DELAY));
        assertEquals(2, suggestedIds(5).size());
    }

    @Test
    void returnsAnEmptyListWhenRolesCannotBeRead() {
        when(keycloak.realmRoles(anyString())).thenThrow(new ServiceUnavailableException("Keycloak"));
        assertEquals(List.of(), suggestedIds(5));
    }

    @Test
    void sortsByFollowersAndClampsTheLimit() {
        for (int i = 0; i < 30; i++) {
            user("extra-" + i, true, "BUYER");
        }
        FollowerCount seller = count("seller", 7);
        FollowerCount buyer = count("buyer", 3);
        when(follows.countFollowers(anyCollection())).thenReturn(List.of(buyer, seller));

        List<UserSuggestionResponse> result = service.suggestions("me", 1000);
        assertEquals(UserSuggestionService.MAX_LIMIT, result.size());
        assertEquals(List.of("seller", "buyer"), result.stream().limit(2).map(UserSuggestionResponse::id).toList());
        assertEquals(7, result.get(0).followersCount());
        assertEquals(List.of("BUYER"), result.get(1).roles());
        assertEquals(1, suggestedIds(0).size());
    }

    @Test
    void cachesTheUserListButNotTheFollows() {
        suggestedIds(5);
        when(follows.findFollowedIds("me")).thenReturn(List.of("seller"));
        assertEquals(List.of("buyer"), suggestedIds(5));
        verify(keycloak, times(1)).listUsers();

        when(clock.instant()).thenReturn(START.plus(UserSuggestionService.CACHE_TTL));
        suggestedIds(5);
        verify(keycloak, times(2)).listUsers();
    }

    private List<String> suggestedIds(int limit) {
        return service.suggestions("me", limit).stream().map(UserSuggestionResponse::id).toList();
    }

    private void user(String id, boolean enabled, String... roles) {
        realm.add(new RealmUser(id, "name-" + id, null, null, enabled));
        when(keycloak.realmRoles(id)).thenReturn(Set.of(roles));
    }

    private static FollowerCount count(String userId, long followers) {
        FollowerCount count = mock(FollowerCount.class);
        when(count.getUserId()).thenReturn(userId);
        when(count.getFollowers()).thenReturn(followers);
        return count;
    }
}
