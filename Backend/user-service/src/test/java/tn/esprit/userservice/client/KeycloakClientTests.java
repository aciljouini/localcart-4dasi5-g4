package tn.esprit.userservice.client;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.esprit.userservice.client.KeycloakClient.KeycloakUser;
import tn.esprit.userservice.config.KeycloakProperties;
import tn.esprit.userservice.exception.ServiceUnavailableException;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** findUser against a local fake of Keycloak's token and admin endpoints. */
class KeycloakClientTests {

    private HttpServer server;
    private KeycloakClient client;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/realms/localcart/protocol/openid-connect/token",
                exchange -> answer(exchange, 200, "{\"access_token\":\"t\",\"expires_in\":300}"));
        server.createContext("/admin/realms/localcart/users/known", exchange -> {
            boolean authorized = "Bearer t".equals(exchange.getRequestHeaders().getFirst("Authorization"));
            answer(exchange, authorized ? 200 : 401,
                    "{\"id\":\"known\",\"username\":\"lea\",\"firstName\":\"Léa\",\"email\":\"x@example.com\",\"enabled\":true}");
        });
        server.createContext("/admin/realms/localcart/users/unknown", exchange -> answer(exchange, 404, "{}"));
        server.createContext("/admin/realms/localcart/users/refused", exchange -> answer(exchange, 403, "{}"));
        server.start();
        client = new KeycloakClient(new KeycloakProperties(true,
                "http://" + server.getAddress().getAddress().getHostAddress() + ":" + server.getAddress().getPort(),
                "localcart", "user-service", "test"));
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void readsNamesOfAKnownUser() {
        assertEquals(Optional.of(new KeycloakUser("lea", "Léa", null)), client.findUser("known"));
    }

    @Test
    void unknownUserIsEmpty() {
        assertEquals(Optional.empty(), client.findUser("unknown"));
    }

    @Test
    void refusedOrUnreachableKeycloakIsServiceUnavailable() {
        assertThrows(ServiceUnavailableException.class, () -> client.findUser("refused"));
        server.stop(0);
        assertThrows(ServiceUnavailableException.class, () -> client.findUser("known"));
    }

    private static void answer(HttpExchange exchange, int status, String json) throws IOException {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }
}
