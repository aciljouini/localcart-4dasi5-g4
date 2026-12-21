package tn.esprit.orderservice.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import tn.esprit.orderservice.entity.Order;
import tn.esprit.orderservice.entity.OrderStatus;

import java.util.List;
import java.util.Optional;

@Repository
public interface OrderRepository extends JpaRepository<Order, Long> {
    
    List<Order> findByCustomerIdOrderByCreatedAtDesc(String customerId);
    
    List<Order> findByStatusOrderByCreatedAtDesc(OrderStatus status);
    
    @Query("SELECT CASE WHEN COUNT(o) > 0 THEN true ELSE false END " +
           "FROM Order o JOIN o.items oi " +
           "WHERE o.customerId = :customerId " +
           "AND oi.productId = :productId " +
           "AND o.status IN ('CONFIRMED', 'SHIPPED', 'DELIVERED')")
    boolean hasCustomerPurchasedProduct(@Param("customerId") String customerId, 
                                        @Param("productId") String productId);
    
    @Query("SELECT o FROM Order o JOIN o.items oi " +
           "WHERE o.customerId = :customerId " +
           "AND oi.productId = :productId " +
           "AND o.status IN ('CONFIRMED', 'SHIPPED', 'DELIVERED') " +
           "ORDER BY o.confirmedAt DESC")
    Optional<Order> findFirstPurchaseByCustomerAndProduct(@Param("customerId") String customerId,
                                                           @Param("productId") String productId);
}
