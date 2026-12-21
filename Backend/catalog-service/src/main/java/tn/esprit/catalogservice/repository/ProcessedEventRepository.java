package tn.esprit.catalogservice.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import tn.esprit.catalogservice.model.ProcessedEvent;

public interface ProcessedEventRepository extends MongoRepository<ProcessedEvent, String> {
}