package tn.esprit.orderservice.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import tn.esprit.orderservice.entity.Order;
import tn.esprit.orderservice.entity.OrderStatus;

import java.util.List;

@Repository
public interface OrderRepository extends JpaRepository<Order, Long> {
    
    List<Order> findByCustomerIdOrderByCreatedAtDesc(Long customerId);
    
    List<Order> findByStatusOrderByCreatedAtDesc(OrderStatus status);
    
    @Query("SELECT CASE WHEN COUNT(o) > 0 THEN true ELSE false END " +
           "FROM Order o JOIN o.items oi " +
           "WHERE o.customerId = :customerId " +
           "AND oi.productId = :productId " +
           "AND o.status IN ('CONFIRMED', 'SHIPPED', 'DELIVERED')")
    boolean hasCustomerPurchasedProduct(@Param("customerId") Long customerId, 
                                        @Param("productId") Long productId);
}
