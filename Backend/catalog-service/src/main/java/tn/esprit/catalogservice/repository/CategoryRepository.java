package tn.esprit.catalogservice.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import tn.esprit.catalogservice.model.Category;

public interface CategoryRepository extends MongoRepository<Category, String> {
    boolean existsByNameIgnoreCase(String name);
}