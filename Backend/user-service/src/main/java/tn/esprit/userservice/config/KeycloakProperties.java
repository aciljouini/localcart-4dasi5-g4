package tn.esprit.userservice.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Binds the {@code keycloak.*} configuration keys used by the Keycloak admin client.
 *
 * <ul>
 *   <li>{@code keycloak.enabled} — when false, user-existence checks short-circuit to true</li>
 *   <li>{@code keycloak.base-url}, {@code keycloak.realm}, {@code keycloak.client-id},
 *       {@code keycloak.client-secret} — client_credentials admin token configuration</li>
 * </ul>
 */
@ConfigurationProperties(prefix = "keycloak")
public record KeycloakProperties(
        boolean enabled,
        String baseUrl,
        String realm,
        String clientId,
        String clientSecret) {
}
