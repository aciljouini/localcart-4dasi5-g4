package tn.esprit.orderservice.service;

import tn.esprit.orderservice.dto.request.CreateOrderRequest;
import tn.esprit.orderservice.dto.request.UpdateOrderStatusRequest;
import tn.esprit.orderservice.dto.response.OrderResponse;
import tn.esprit.orderservice.dto.response.PurchaseVerificationResponse;

import java.util.List;

public interface OrderService {

    /** Crée une commande depuis le panier du client. Appelle MS2 avant toute écriture. */
    OrderResponse createOrder(String customerId, CreateOrderRequest request);

    /** Récupère une commande par son ID (client, vendeur de la commande ou ADMIN). */
    OrderResponse getOrderById(Long orderId, String userId, String userRoles);

    /** Liste les commandes d'un client triées par date décroissante. */
    List<OrderResponse> getOrdersByCustomer(String customerId);

    /**
     * Change le statut d'une commande (transitions restreintes).
     * CONFIRMED n'est accessible que via /pay.
     * Réservé à un vendeur de la commande ou à un ADMIN.
     */
    OrderResponse updateOrderStatus(Long orderId, UpdateOrderStatusRequest request, String userId, String userRoles);

    /**
     * Annule une commande ; déclenche un remboursement si paiement COMPLETED.
     * Réservé au client, à un vendeur de la commande ou à un ADMIN.
     */
    void cancelOrder(Long orderId, String reason, String userId, String userRoles);

    /**
     * Vérifie si un client a acheté un produit (commandes CONFIRMED/SHIPPED/DELIVERED).
     * Retourne orderId et sellerId si hasPurchased = true.
     * Utilisé par MS6.
     */
    PurchaseVerificationResponse verifyPurchase(String customerId, String productId);
}
