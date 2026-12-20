package tn.esprit.orderservice.service;

import tn.esprit.orderservice.dto.request.CreateOrderRequest;
import tn.esprit.orderservice.dto.request.UpdateOrderStatusRequest;
import tn.esprit.orderservice.dto.response.OrderResponse;

import java.util.List;

/**
 * Service de gestion des commandes.
 */
public interface OrderService {

    /**
     * Crée une commande à partir du panier du client.
     * Vide le panier après création.
     *
     * @param request contient customerId et deliveryAddress
     * @return la commande créée
     * @throws tn.esprit.orderservice.exception.ResourceNotFoundException si le panier est introuvable
     * @throws tn.esprit.orderservice.exception.BusinessException si le panier est vide
     */
    OrderResponse createOrder(CreateOrderRequest request);

    /**
     * Récupère une commande par son ID.
     *
     * @param orderId identifiant de la commande
     * @return la commande
     * @throws tn.esprit.orderservice.exception.ResourceNotFoundException si introuvable
     */
    OrderResponse getOrderById(Long orderId);

    /**
     * Récupère toutes les commandes d'un client, triées par date de création décroissante.
     *
     * @param customerId identifiant du client
     * @return liste des commandes
     */
    List<OrderResponse> getOrdersByCustomer(Long customerId);

    /**
     * Met à jour le statut d'une commande (transitions valides uniquement).
     * Utilisé principalement par les vendeurs pour passer à SHIPPED ou DELIVERED.
     *
     * @param orderId identifiant de la commande
     * @param request nouveau statut et raison optionnelle
     * @return la commande mise à jour
     * @throws tn.esprit.orderservice.exception.ResourceNotFoundException si introuvable
     * @throws tn.esprit.orderservice.exception.BusinessException si transition invalide
     */
    OrderResponse updateOrderStatus(Long orderId, UpdateOrderStatusRequest request);

    /**
     * Annule une commande (statuts CREATED, PENDING_PAYMENT ou CONFIRMED uniquement).
     * Phase A : simple changement de statut.
     * Phase B ajoutera la logique de remboursement si paiement effectué.
     *
     * @param orderId identifiant de la commande
     * @param reason raison de l'annulation
     * @throws tn.esprit.orderservice.exception.ResourceNotFoundException si introuvable
     * @throws tn.esprit.orderservice.exception.BusinessException si commande non annulable
     */
    void cancelOrder(Long orderId, String reason);

    /**
     * Vérifie si un client a déjà acheté un produit (commandes CONFIRMED, SHIPPED ou DELIVERED).
     * Utilisé par MS6 (Avis) pour vérifier l'éligibilité à laisser un avis.
     *
     * @param customerId identifiant du client
     * @param productId identifiant du produit
     * @return true si le client a acheté ce produit
     */
    boolean hasCustomerPurchasedProduct(Long customerId, Long productId);
}
