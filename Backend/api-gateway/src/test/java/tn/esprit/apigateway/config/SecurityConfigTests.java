package tn.esprit.apigateway.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * Role rules on the catalog routes. No service is registered, so a request that
 * passes security ends in 503: only 403 means "refused by the Gateway".
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "eureka.client.enabled=false")
class SecurityConfigTests {

    @Autowired
    private WebTestClient client;

    @MockBean
    private ReactiveJwtDecoder jwtDecoder;

    /** The token value is the role itself. */
    @BeforeEach
    void setUp() {
        when(jwtDecoder.decode(anyString())).thenAnswer(call -> {
            String role = call.getArgument(0);
            return Mono.just(Jwt.withTokenValue(role)
                    .header("alg", "none")
                    .subject("user-1")
                    .claim("realm_access", Map.of("roles", List.of(role)))
                    .build());
        });
    }

    @Test
    void onlySellerCreatesProducts() {
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE.value(), call(HttpMethod.POST, "/products", "SELLER"));
        assertEquals(HttpStatus.FORBIDDEN.value(), call(HttpMethod.POST, "/products", "ADMIN"));
        assertEquals(HttpStatus.FORBIDDEN.value(), call(HttpMethod.POST, "/products", "BUYER"));
    }

    @Test
    void adminStillManagesProductsAndCategories() {
        for (String role : List.of("SELLER", "ADMIN")) {
            assertEquals(HttpStatus.SERVICE_UNAVAILABLE.value(), call(HttpMethod.POST, "/categories", role));
            assertEquals(HttpStatus.SERVICE_UNAVAILABLE.value(), call(HttpMethod.PUT, "/products/p1", role));
            assertEquals(HttpStatus.SERVICE_UNAVAILABLE.value(), call(HttpMethod.DELETE, "/products/p1", role));
        }
    }

    @Test
    void userEndpointsAreRoutedForAnyAuthenticatedUser() {
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE.value(), call(HttpMethod.GET, "/api/users/summary?ids=u1", "BUYER"));
        client.get().uri("/api/users/summary?ids=u1").exchange().expectStatus().isUnauthorized();
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE.value(), call(HttpMethod.GET, "/api/users/suggestions?limit=5", "BUYER"));
        client.get().uri("/api/users/suggestions").exchange().expectStatus().isUnauthorized();
    }

    private int call(HttpMethod method, String uri, String role) {
        return client.method(method).uri(uri)
                .headers(h -> h.setBearerAuth(role))
                .exchange()
                .returnResult(Void.class)
                .getStatus().value();
    }
}
