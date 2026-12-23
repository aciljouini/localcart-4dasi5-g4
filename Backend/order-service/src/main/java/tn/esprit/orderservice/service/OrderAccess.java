package tn.esprit.orderservice.service;

import tn.esprit.orderservice.entity.Order;
import tn.esprit.orderservice.exception.ForbiddenException;

import java.util.List;

/**
 * Règles d'accès à une commande, d'après les headers X-User-Id et X-User-Roles de la Gateway.
 */
final class OrderAccess {

    private OrderAccess() {
    }

    /** Client de la commande uniquement. */
    static void checkCustomer(Order order, String userId) {
        if (!order.getCustomerId().equals(userId)) {
            throw new ForbiddenException("Cette commande appartient à un autre client");
        }
    }

    /** Vendeur d'un article de la commande, ou ADMIN. */
    static void checkSeller(Order order, String userId, String userRoles) {
        if (!isSellerOrAdmin(order, userId, userRoles)) {
            throw new ForbiddenException("Seul un vendeur de cette commande peut effectuer cette action");
        }
    }

    /** Client de la commande, vendeur d'un de ses articles, ou ADMIN. */
    static void checkParticipant(Order order, String userId, String userRoles) {
        if (!order.getCustomerId().equals(userId) && !isSellerOrAdmin(order, userId, userRoles)) {
            throw new ForbiddenException("Vous n'avez pas accès à cette commande");
        }
    }

    private static boolean isSellerOrAdmin(Order order, String userId, String userRoles) {
        boolean admin = userRoles != null && List.of(userRoles.split(",")).contains("ROLE_ADMIN");
        return admin || order.getSellerIds().contains(userId);
    }
}
