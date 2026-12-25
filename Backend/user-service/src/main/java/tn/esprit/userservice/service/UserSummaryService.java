package tn.esprit.userservice.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tn.esprit.userservice.client.KeycloakClient;
import tn.esprit.userservice.dto.UserSummaryResponse;
import tn.esprit.userservice.exception.BadRequestException;
import tn.esprit.userservice.exception.ServiceUnavailableException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Resolves Keycloak user ids to display names, with a short in-memory cache.
 *
 * <p>Names are cosmetic: an unknown id or an unreachable Keycloak yields the
 * "Utilisateur xxxxxxxx" fallback, never an error. Fallbacks caused by an outage
 * are not cached, so real names come back as soon as Keycloak does.
 */
@Slf4j
@Service
public class UserSummaryService {

    static final int MAX_IDS = 100;
    static final Duration CACHE_TTL = Duration.ofMinutes(5);
    private static final int MAX_CACHE_SIZE = 10_000;
    /** Anything else cannot be a Keycloak id and is never sent to the admin API. */
    private static final Pattern VALID_ID = Pattern.compile("[A-Za-z0-9-]{1,64}");

    private final KeycloakClient keycloakClient;
    private final Clock clock;
    private final Map<String, CachedSummary> cache = new ConcurrentHashMap<>();

    @Autowired
    public UserSummaryService(KeycloakClient keycloakClient) {
        this(keycloakClient, Clock.systemUTC());
    }

    UserSummaryService(KeycloakClient keycloakClient, Clock clock) {
        this.keycloakClient = keycloakClient;
        this.clock = clock;
    }

    /** One summary per distinct id, in request order. */
    public List<UserSummaryResponse> summaries(List<String> ids) {
        List<String> distinct = ids.stream().map(String::trim).filter(id -> !id.isEmpty()).distinct().toList();
        if (distinct.size() > MAX_IDS) {
            throw new BadRequestException("At most " + MAX_IDS + " ids per request");
        }
        Instant now = clock.instant();
        boolean keycloakUp = true;
        List<UserSummaryResponse> result = new ArrayList<>(distinct.size());
        for (String id : distinct) {
            CachedSummary cached = cache.get(id);
            if (cached != null && now.isBefore(cached.expiresAt())) {
                result.add(cached.summary());
            } else if (!keycloakUp || !VALID_ID.matcher(id).matches()) {
                result.add(fallback(id));
            } else {
                try {
                    UserSummaryResponse summary = load(id);
                    store(id, summary, now);
                    result.add(summary);
                } catch (ServiceUnavailableException e) {
                    // One timeout is enough: do not wait again for each remaining id.
                    log.warn("Keycloak unavailable, user names replaced by their id");
                    keycloakUp = false;
                    result.add(fallback(id));
                }
            }
        }
        return result;
    }

    private UserSummaryResponse load(String id) {
        return keycloakClient.findUser(id)
                .filter(user -> user.username() != null)
                .map(user -> new UserSummaryResponse(id, user.username(), user.firstName(), user.lastName()))
                .orElseGet(() -> fallback(id));
    }

    private void store(String id, UserSummaryResponse summary, Instant now) {
        if (cache.size() >= MAX_CACHE_SIZE) {
            cache.values().removeIf(entry -> !now.isBefore(entry.expiresAt()));
            if (cache.size() >= MAX_CACHE_SIZE) {
                cache.clear();
            }
        }
        cache.put(id, new CachedSummary(summary, now.plus(CACHE_TTL)));
    }

    private static UserSummaryResponse fallback(String id) {
        return new UserSummaryResponse(id, "Utilisateur " + id.substring(0, Math.min(8, id.length())), null, null);
    }

    private record CachedSummary(UserSummaryResponse summary, Instant expiresAt) {
    }
}
