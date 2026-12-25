package tn.esprit.userservice.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.esprit.userservice.client.KeycloakClient;
import tn.esprit.userservice.client.KeycloakClient.KeycloakUser;
import tn.esprit.userservice.dto.UserSummaryResponse;
import tn.esprit.userservice.exception.ServiceUnavailableException;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class UserSummaryServiceTests {

    private static final Instant START = Instant.parse("2026-01-01T10:00:00Z");

    private final KeycloakClient keycloak = mock(KeycloakClient.class);
    private final Clock clock = mock(Clock.class);
    private final UserSummaryService service = new UserSummaryService(keycloak, clock);

    @BeforeEach
    void setUp() {
        when(clock.instant()).thenReturn(START);
    }

    @Test
    void cachesNamesUntilTheTtlExpires() {
        when(keycloak.findUser("u1")).thenReturn(Optional.of(new KeycloakUser("lea", null, null)));
        service.summaries(List.of("u1", "u1"));
        service.summaries(List.of("u1"));
        verify(keycloak, times(1)).findUser("u1");

        when(clock.instant()).thenReturn(START.plus(UserSummaryService.CACHE_TTL));
        service.summaries(List.of("u1"));
        verify(keycloak, times(2)).findUser("u1");
    }

    @Test
    void stopsCallingKeycloakAfterAFailureAndDoesNotCacheTheFallback() {
        when(keycloak.findUser(anyString())).thenThrow(new ServiceUnavailableException("Keycloak"))
                .thenReturn(Optional.of(new KeycloakUser("lea", null, null)));
        List<UserSummaryResponse> down = service.summaries(List.of("11111111-aaaa", "22222222-bbbb"));
        assertEquals(List.of("Utilisateur 11111111", "Utilisateur 22222222"),
                down.stream().map(UserSummaryResponse::username).toList());
        verify(keycloak, times(1)).findUser(anyString());

        assertEquals("lea", service.summaries(List.of("11111111-aaaa")).get(0).username());
    }

    @Test
    void neverSendsAMalformedIdToKeycloak() {
        assertEquals("Utilisateur ../roles", service.summaries(List.of("../roles")).get(0).username());
        verifyNoInteractions(keycloak);
    }
}
