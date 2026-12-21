package tn.esprit.customorderservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

@EnableDiscoveryClient
@SpringBootApplication
public class CustomOrderServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(CustomOrderServiceApplication.class, args);
	}

}
