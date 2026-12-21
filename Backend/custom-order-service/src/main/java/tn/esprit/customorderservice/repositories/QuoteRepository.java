package tn.esprit.customorderservice.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import tn.esprit.customorderservice.entities.Quote;
import tn.esprit.customorderservice.enums.QuoteStatus;

import java.util.List;
import java.util.Optional;

/**
 * Repository pour gérer les devis
 */
@Repository
public interface QuoteRepository extends JpaRepository<Quote, Long> {
    
    /**
     * Trouver tous les devis d'une demande
     */
    List<Quote> findByRequestId(Long requestId);
    
    /**
     * Trouver tous les devis d'une demande triés par date
     */
    List<Quote> findByRequestIdOrderByCreatedAtDesc(Long requestId);
    
    /**
     * Trouver tous les devis d'une demande avec messages
     */
    @Query("SELECT q FROM Quote q LEFT JOIN FETCH q.messages WHERE q.request.id = :requestId ORDER BY q.createdAt DESC")
    List<Quote> findByRequestIdWithMessagesOrderByCreatedAtDesc(@Param("requestId") Long requestId);
    
    /**
     * Trouver les devis d'un artisan
     */
    List<Quote> findByArtisanId(String artisanId);
    
    /**
     * Trouver les devis d'un artisan triés par date
     */
    List<Quote> findByArtisanIdOrderByCreatedAtDesc(String artisanId);
    
    /**
     * Trouver les devis d'un artisan par statut
     */
    List<Quote> findByArtisanIdAndStatus(String artisanId, QuoteStatus status);
    
    /**
     * Trouver un devis avec ses messages
     */
    @Query("SELECT q FROM Quote q LEFT JOIN FETCH q.messages WHERE q.id = :id")
    Optional<Quote> findByIdWithMessages(@Param("id") Long id);
    
    /**
     * Vérifier si un artisan a déjà soumis un devis pour une demande
     */
    boolean existsByRequestIdAndArtisanId(Long requestId, String artisanId);
}
