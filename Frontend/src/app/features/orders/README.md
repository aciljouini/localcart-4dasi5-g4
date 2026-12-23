# orders (MS3)

Responsable : **Eya**. Backend : `order-service` (panier, commandes, paiement).

## Écrans

- `/cart` (BUYER) : panier, retrait d'un article, commande avec adresse de livraison
- `/orders` : achats du BUYER ; SELLER et ADMIN ouvrent une commande par son numéro
- `/orders/:id` : articles, suivi, paiement et actions selon le statut

| Action | Qui | Statut |
| --- | --- | --- |
| Payer | client | `PENDING_PAYMENT` |
| Annuler | client, vendeur, ADMIN | `CREATED`, `PENDING_PAYMENT`, `CONFIRMED` |
| Marquer expédiée | vendeur, ADMIN | `CONFIRMED` |
| Marquer livrée | vendeur, ADMIN | `SHIPPED` |
| Rembourser | vendeur, ADMIN | paiement `COMPLETED` |

Le client est remboursé en annulant sa commande payée.

## Endpoints

- `CartService` : `GET /cart`, `POST /cart/items`, `DELETE /cart/items/{itemId}`
- `OrderService` : `GET|POST /orders`, `GET /orders/{id}`, `PUT /orders/{id}/status`, `POST /orders/{id}/cancel`, `GET /orders/verify`
- `PaymentService` : `POST /orders/{id}/pay`, `GET /orders/{id}/payment`, `POST /orders/{id}/refund`

## Limites du backend

- Pas de liste des commandes par vendeur, ni de liste complète pour l'ADMIN.
- Pas d'endpoint pour changer une quantité : retirer l'article puis l'ajouter à nouveau.
- Le paiement est simulé : seules des cartes de démonstration sont proposées.
