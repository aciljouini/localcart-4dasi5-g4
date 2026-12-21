package tn.esprit.userservice.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * OpenAPI metadata for the LocalCart user-service social API.
 *
 * <p>Exposes a single {@link OpenAPI} bean with the API title/version/description and the
 * local server URL, and registers a reusable {@code X-User-Id} header parameter component
 * named {@code XUserId}. Controllers reference it via {@code @Parameter(ref = "XUserId")}
 * so Swagger UI can send the acting user's id (Keycloak {@code sub}) on every endpoint
 * that acts as the current user. Swapping the header for a JWT-based resolution later
 * changes only the current-user resolver, not this documentation contract.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI localCartUserSellersOpenApi() {
        Parameter xUserIdHeader = new Parameter()
                .in("header")
                .name("X-User-Id")
                .required(true)
                .description("Keycloak sub of the acting user");

        return new OpenAPI()
                .info(new Info()
                        .title("LocalCart - User&Sellers API")
                        .version("1.0")
                        .description("Posts, likes, shares, follows and the personalized feed of the LocalCart user-service."))
                .servers(List.of(new Server().url("http://localhost:8081")))
                .components(new Components().addParameters("XUserId", xUserIdHeader));
    }
}
