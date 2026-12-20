package tn.esprit.userservice.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Registration point for {@code @ConfigurationProperties} records. Kept separate from
 * {@code OpenApiConfig} so property binding does not depend on OpenAPI wiring.
 */
@Configuration
@EnableConfigurationProperties(KeycloakProperties.class)
public class PropertiesConfig {
}
