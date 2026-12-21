package tn.esprit.customorderservice.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import tn.esprit.customorderservice.entities.QuoteMessage;

import java.util.List;

/**
 * Repository pour gérer les messages de négociation
 */
@Repository
public interface QuoteMessageRepository extends JpaRepository<QuoteMessage, Long> {
    
    /**
     * Trouver tous les messages d'un devis, triés par date
     */
    List<QuoteMessage> findByQuoteIdOrderBySentAtAsc(Long quoteId);
}
