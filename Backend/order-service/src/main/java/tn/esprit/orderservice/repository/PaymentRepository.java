package tn.esprit.orderservice.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import tn.esprit.orderservice.entity.Payment;

import java.util.Optional;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {
    
    /**
     * Trouve un paiement par l'ID de la commande.
     */
    Optional<Payment> findByOrderId(Long orderId);
    
    /**
     * Vérifie si un paiement existe pour une commande donnée.
     */
    boolean existsByOrderId(Long orderId);
    
    /**
     * Trouve un paiement par la référence de transaction (pour idempotence).
     */
    Optional<Payment> findByTransactionRef(String transactionRef);
}
