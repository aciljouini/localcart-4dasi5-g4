package tn.esprit.userservice.config;

/**
 * Value object carrying the acting user's id (the Keycloak {@code sub} resolved
 * from the {@code X-User-Id} header). Kept as a dedicated record so the current-user
 * mechanism can later swap header resolution for a JWT {@code sub} without touching
 * any controller logic (Requirements 2.1, 2.4).
 */
public record CurrentUser(String id) {
}
