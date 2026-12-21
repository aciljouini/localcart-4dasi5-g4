package tn.esprit.customorderservice.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Configuration OpenAPI/Swagger pour la documentation de l'API
 */
@Configuration
public class OpenAPIConfig {
    
    @Bean
    public OpenAPI customOrderServiceAPI() {
        Server devServer = new Server();
        devServer.setUrl("http://localhost:8084/customOrder");
        devServer.setDescription("Serveur de développement");
        
        Contact contact = new Contact();
        contact.setEmail("nouha.bessadok@example.com");
        contact.setName("Nouha Bessadok");
        
        License license = new License()
                .name("Apache 2.0")
                .url("https://www.apache.org/licenses/LICENSE-2.0.html");
        
        Info info = new Info()
                .title("Custom Order Service API")
                .version("1.0")
                .contact(contact)
                .description("API de gestion des demandes personnalisées et des devis pour LocalCart (MS4)")
                .termsOfService("https://example.com/terms")
                .license(license);
        
        return new OpenAPI()
                .info(info)
                .servers(List.of(devServer));
    }
}
