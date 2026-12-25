package tn.esprit.userservice.controller;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tn.esprit.userservice.client.KeycloakClient;
import tn.esprit.userservice.client.KeycloakClient.KeycloakUser;
import tn.esprit.userservice.client.KeycloakClient.RealmUser;
import tn.esprit.userservice.config.CurrentUserArgumentResolver;
import tn.esprit.userservice.exception.GlobalExceptionHandler;
import tn.esprit.userservice.exception.ServiceUnavailableException;
import tn.esprit.userservice.repository.FollowRepository;
import tn.esprit.userservice.service.UserSuggestionService;
import tn.esprit.userservice.service.UserSummaryService;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** GET /api/users/summary and /api/users/suggestions with Keycloak mocked (no database, no Eureka). */
class UserControllerTests {

    private static final String KNOWN = "1a2b3c4d-0000-0000-0000-000000000001";
    private static final String UNKNOWN = "9f8e7d6c-0000-0000-0000-000000000002";

    private final KeycloakClient keycloak = mock(KeycloakClient.class);
    private final FollowRepository follows = mock(FollowRepository.class);
    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new UserController(new UserSummaryService(keycloak), new UserSuggestionService(keycloak, follows)))
            .setCustomArgumentResolvers(new CurrentUserArgumentResolver())
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    @Test
    void returnsNamesAndAFallbackForAnUnknownId() throws Exception {
        when(keycloak.findUser(KNOWN)).thenReturn(Optional.of(new KeycloakUser("lea", "Léa", "Martin")));
        when(keycloak.findUser(UNKNOWN)).thenReturn(Optional.empty());

        mvc.perform(get("/api/users/summary").param("ids", KNOWN + "," + UNKNOWN).header("X-User-Id", "me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(KNOWN))
                .andExpect(jsonPath("$[0].username").value("lea"))
                .andExpect(jsonPath("$[0].firstName").value("Léa"))
                .andExpect(jsonPath("$[0].lastName").value("Martin"))
                .andExpect(jsonPath("$[1].id").value(UNKNOWN))
                .andExpect(jsonPath("$[1].username").value("Utilisateur 9f8e7d6c"));
    }

    @Test
    void answers200WithFallbacksWhenKeycloakIsDown() throws Exception {
        when(keycloak.findUser(anyString())).thenThrow(new ServiceUnavailableException("Keycloak"));

        mvc.perform(get("/api/users/summary").param("ids", KNOWN).header("X-User-Id", "me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].username").value("Utilisateur 1a2b3c4d"));
    }

    @Test
    void suggestsUsersToFollow() throws Exception {
        when(keycloak.listUsers()).thenReturn(List.of(new RealmUser(KNOWN, "lea", "Léa", "Martin", true)));
        when(keycloak.realmRoles(KNOWN)).thenReturn(Set.of("SELLER", "OFFLINE_ACCESS"));

        mvc.perform(get("/api/users/suggestions").header("X-User-Id", "me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(KNOWN))
                .andExpect(jsonPath("$[0].username").value("lea"))
                .andExpect(jsonPath("$[0].roles[0]").value("SELLER"))
                .andExpect(jsonPath("$[0].roles.length()").value(1))
                .andExpect(jsonPath("$[0].followersCount").value(0));
    }

    @Test
    void suggestsNobodyWhenKeycloakIsDown() throws Exception {
        when(keycloak.listUsers()).thenThrow(new ServiceUnavailableException("Keycloak"));

        mvc.perform(get("/api/users/suggestions").header("X-User-Id", "me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void rejectsTooManyOrMissingIds() throws Exception {
        String tooMany = IntStream.rangeClosed(1, 101).mapToObj(i -> "u" + i).collect(Collectors.joining(","));
        mvc.perform(get("/api/users/summary").param("ids", tooMany).header("X-User-Id", "me"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/users/summary").header("X-User-Id", "me"))
                .andExpect(status().isBadRequest());
    }
}
