package tn.esprit.catalogservice.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import tn.esprit.catalogservice.model.Product;

public interface ProductRepository extends MongoRepository<Product, String> {
}