package tn.esprit.apigateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
@EnableDiscoveryClient
public class ApiGatewayApplication {

	public static void main(String[] args) {
		SpringApplication.run(ApiGatewayApplication.class, args);
	}

	@Bean
	public RouteLocator gatewayRoutes(RouteLocatorBuilder builder) {
		return builder.routes()
				// MS6 - review-service (order -1: must match before catalog-service's /products/**)
				.route("review-service", r -> r.order(-1)
						.path("/reviews/**", "/products/*/reviews", "/products/*/rating")
						.uri("lb://review-service"))
				// MS1 - user-service
				.route("user-service", r -> r.path("/api/posts/**", "/api/users/**")
						.uri("lb://user-service"))
				// MS2 - catalog-service
				.route("catalog-service", r -> r.path("/products/**", "/categories/**")
						.uri("lb://catalog-service"))
				// MS3 - order-service (includes payment)
				.route("order-service", r -> r.path("/cart/**", "/orders/**")
						.uri("lb://order-service"))
				// MS4 - custom-order-service
				.route("custom-order-service", r -> r.path("/api/requests/**", "/api/quotes/**", "/api/artisan/**")
						.uri("lb://custom-order-service"))
				// MS5 - delivery-service
				.route("delivery-service", r -> r.path("/deliveries/**", "/couriers/**", "/zones/**")
						.uri("lb://delivery-service"))
				// MSC - chat-service (REST)
				.route("chat-service", r -> r.path("/api/conversations/**")
						.uri("lb://chat-service"))
				// MSC - chat-service (WebSocket)
				.route("chat-service-ws", r -> r.path("/ws/**")
						.uri("lb:ws://chat-service"))
				.build();
	}
}
