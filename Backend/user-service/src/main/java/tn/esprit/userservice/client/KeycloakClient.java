package tn.esprit.userservice.client;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import lombok.RequiredArgsConstructor;
import tn.esprit.userservice.config.KeycloakProperties;
import tn.esprit.userservice.exception.ServiceUnavailableException;

/**
 * Synchronous Keycloak admin client: a user-existence check executed before
 * creating a follow (Requirements 12.1-12.5, 17.7), the lookup of a user's
 * display names ({@link #findUser(String)}) and the listing of realm users.
 *
 * <ul>
 *   <li>{@code keycloak.enabled=false} short-circuits {@link #userExists(String)}
 *       to {@code true} with zero HTTP calls (Req 12.1).</li>
 *   <li>When enabled, an admin token is obtained once via the client_credentials
 *       grant and cached until 30 s before its {@code expires_in} (Req 12.2).</li>
 *   <li>{@code GET /admin/realms/{realm}/users/{id}} answers 2xx -> exists,
 *       404 -> unknown user, connect/read errors and any other failure ->
 *       {@link ServiceUnavailableException} mapped to 503 (Req 12.3, 12.4).</li>
 *   <li>The {@link RestClient} is built lazily with 2 s connect / 3 s read
 *       timeouts using Boot's {@link ClientHttpRequestFactorySettings}; no extra
 *       HTTP-client dependency is added.</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class KeycloakClient {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(2);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(3);
    private static final Duration TOKEN_EXPIRY_MARGIN = Duration.ofSeconds(30);
    private static final String TOKEN_GRANT_TYPE = "client_credentials";

    private static final int USERS_PAGE_SIZE = 100;
    /** Safety cap: callers need one more request per user to read the roles. */
    private static final int MAX_USERS = 1000;

    private final KeycloakProperties props;

    private volatile RestClient restClient;
    private volatile CachedToken token;

    /**
     * Reports whether the given Keycloak user id exists; invoked exclusively from {@code FollowService.follow(...)}.
     */
    public boolean userExists(String userId) {
        if (!props.enabled()) {
            return true;
        }
        try {
            client().get()
                    .uri(props.baseUrl() + "/admin/realms/{r}/users/{id}", props.realm(), userId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken())
                    .retrieve()
                    .toBodilessEntity();                    // any 2xx lands here
            return true;
        } catch (HttpClientErrorException.NotFound e) {
            return false;                                  // 404 -> unknown user
        } catch (RestClientException e) {                   // connect/read errors, other failures
            throw new ServiceUnavailableException("Keycloak");
        }
    }

    /**
     * Names of the given user, empty when the id is unknown or the client is disabled.
     *
     * @throws ServiceUnavailableException Keycloak unreachable or refusing the call
     */
    public Optional<KeycloakUser> findUser(String userId) {
        if (!props.enabled()) {
            return Optional.empty();
        }
        try {
            return Optional.ofNullable(client().get()
                    .uri(props.baseUrl() + "/admin/realms/{r}/users/{id}", props.realm(), userId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken())
                    .retrieve()
                    .body(KeycloakUser.class));
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();
        } catch (RestClientException e) {
            throw new ServiceUnavailableException("Keycloak");
        }
    }

    /**
     * Users of the realm (at most {@value #MAX_USERS}), without their roles; empty when the client is disabled.
     *
     * @throws ServiceUnavailableException Keycloak unreachable or refusing the call
     */
    public List<RealmUser> listUsers() {
        List<RealmUser> users = new ArrayList<>();
        if (!props.enabled()) {
            return users;
        }
        try {
            List<RealmUser> page;
            do {
                page = client().get()
                        .uri(props.baseUrl() + "/admin/realms/{r}/users?first={first}&max={max}&briefRepresentation=true",
                                props.realm(), users.size(), USERS_PAGE_SIZE)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken())
                        .retrieve()
                        .body(new ParameterizedTypeReference<List<RealmUser>>() { });
                if (page != null) {
                    users.addAll(page);
                }
            } while (page != null && page.size() == USERS_PAGE_SIZE && users.size() < MAX_USERS);
            return users;
        } catch (RestClientException e) {
            throw new ServiceUnavailableException("Keycloak");
        }
    }

    /**
     * Effective realm roles of a user, in upper case like the Gateway does; empty for an unknown id.
     * {@code /roles/{role}/users} would need fewer calls but requires view-realm,
     * while this client is only granted view-users.
     *
     * @throws ServiceUnavailableException Keycloak unreachable or refusing the call
     */
    public Set<String> realmRoles(String userId) {
        if (!props.enabled()) {
            return Set.of();
        }
        try {
            List<RealmRole> roles = client().get()
                    .uri(props.baseUrl() + "/admin/realms/{r}/users/{id}/role-mappings/realm/composite", props.realm(), userId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken())
                    .retrieve()
                    .body(new ParameterizedTypeReference<List<RealmRole>>() { });
            return roles == null ? Set.of()
                    : roles.stream().map(role -> role.name().toUpperCase(Locale.ROOT)).collect(Collectors.toSet());
        } catch (HttpClientErrorException.NotFound e) {
            return Set.of();
        } catch (RestClientException e) {
            throw new ServiceUnavailableException("Keycloak");
        }
    }

    /** The only fields read when listing the realm users. */
    public record RealmUser(String id, String username, String firstName, String lastName, Boolean enabled) {
    }

    private record RealmRole(String name) {
    }

    /** The only fields read from Keycloak's user representation. */
    public record KeycloakUser(String username, String firstName, String lastName) {
    }

    /**
     * Returns a cached admin token, refreshing it (single token request) when
     * less than the 30 s expiry margin remains.
     */
    private String adminToken() {
        CachedToken current = token;
        if (current != null && current.usable()) {
            return current.accessToken();
        }
        synchronized (this) {
            current = token;
            if (current != null && current.usable()) {
                return current.accessToken();
            }
            CachedToken fresh = fetchToken();
            token = fresh;
            return fresh.accessToken();
        }
    }

    private CachedToken fetchToken() {
        try {
            MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
            form.add("grant_type", TOKEN_GRANT_TYPE);
            form.add("client_id", props.clientId());
            form.add("client_secret", props.clientSecret());

            Map<String, Object> body = client().post()
                    .uri(props.baseUrl() + "/realms/{r}/protocol/openid-connect/token", props.realm())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(new ParameterizedTypeReference<Map<String, Object>>() { });

            String accessToken = body == null ? null : String.valueOf(body.get("access_token"));
            Object expiresIn = body == null ? null : body.get("expires_in");
            long expiresInSeconds = expiresIn instanceof Number number ? number.longValue() : 0L;
            if (accessToken == null || accessToken.isBlank() || expiresInSeconds <= 0L) {
                throw new ServiceUnavailableException("Keycloak");
            }
            return new CachedToken(accessToken, Instant.now().plus(Duration.ofSeconds(expiresInSeconds)));
        } catch (ServiceUnavailableException e) {
            throw e;
        } catch (RestClientException e) {
            throw new ServiceUnavailableException("Keycloak");
        }
    }

    private RestClient client() {
        RestClient client = restClient;
        if (client == null) {
            synchronized (this) {
                client = restClient;
                if (client == null) {
                    SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
                    factory.setConnectTimeout((int) CONNECT_TIMEOUT.toMillis());
                    factory.setReadTimeout((int) READ_TIMEOUT.toMillis());
                    client = RestClient.builder()
                            .requestFactory(factory)
                            .build();
                    restClient = client;
                }
            }
        }
        return client;
    }

    /** Cached bearer token with its expiry instant; usable until {@code expiresAt - 30s}. */
    private record CachedToken(String accessToken, Instant expiresAt) {
        boolean usable() {
            return Instant.now().isBefore(expiresAt.minus(TOKEN_EXPIRY_MARGIN));
        }
    }
}
