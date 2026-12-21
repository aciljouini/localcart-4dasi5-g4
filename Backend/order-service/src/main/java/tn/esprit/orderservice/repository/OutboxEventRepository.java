package tn.esprit.orderservice.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import tn.esprit.orderservice.entity.OutboxEvent;

import java.util.List;

@Repository
public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {

    /** Toutes les lignes à traiter (PENDING ou FAILED avec encore des tentatives). */
    @Query("""
            SELECT o FROM OutboxEvent o
            WHERE o.status = 'PENDING'
               OR (o.status = 'FAILED' AND o.retryCount < :maxRetries)
            ORDER BY o.createdAt ASC
            """)
    List<OutboxEvent> findPendingOrRetryable(@Param("maxRetries") int maxRetries);

    /** Nettoyer les événements publiés plus anciens que N jours (optionnel). */
    @Modifying
    @Query("DELETE FROM OutboxEvent o WHERE o.status = 'PUBLISHED' AND o.publishedAt < :cutoff")
    void deleteOldPublished(
            @Param("cutoff") java.time.LocalDateTime cutoff);
}
