package tn.esprit.customorderservice.repositories;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import tn.esprit.customorderservice.entities.Request;
import tn.esprit.customorderservice.enums.RequestStatus;

import java.util.List;
import java.util.Optional;

/**
 * Repository pour gérer les demandes personnalisées
 */
@Repository
public interface RequestRepository extends JpaRepository<Request, Long> {
    
    /**
     * Trouver toutes les demandes d'un client
     */
    List<Request> findByCustomerId(String customerId);
    
    /**
     * Trouver les demandes d'un client triées par date de création
     */
    List<Request> findByCustomerIdOrderByCreatedAtDesc(String customerId);
    
    /**
     * Trouver les demandes d'un client avec pagination
     */
    Page<Request> findByCustomerId(String customerId, Pageable pageable);
    
    /**
     * Trouver les demandes d'un client par statut avec pagination
     */
    Page<Request> findByCustomerIdAndStatus(String customerId, RequestStatus status, Pageable pageable);
    
    /**
     * Trouver les demandes par statut
     */
    List<Request> findByStatus(RequestStatus status);
    
    /**
     * Trouver les demandes par statut avec pagination
     */
    Page<Request> findByStatus(RequestStatus status, Pageable pageable);
    
    /**
     * Trouver les demandes ouvertes (OPEN et QUOTED)
     */
    @Query("SELECT r FROM Request r WHERE r.status IN ('OPEN', 'QUOTED') ORDER BY r.createdAt DESC")
    List<Request> findAvailableRequests();
    
    /**
     * Trouver une demande avec ses devis et pièces jointes
     */
    @Query("SELECT r FROM Request r LEFT JOIN FETCH r.quotes LEFT JOIN FETCH r.attachments WHERE r.id = :id")
    Optional<Request> findByIdWithDetails(@Param("id") Long id);
    
    /**
     * Trouver une demande avec ses pièces jointes et devis (alias)
     */
    @Query("SELECT r FROM Request r LEFT JOIN FETCH r.quotes LEFT JOIN FETCH r.attachments WHERE r.id = :id")
    Optional<Request> findByIdWithAttachmentsAndQuotes(@Param("id") Long id);
}
