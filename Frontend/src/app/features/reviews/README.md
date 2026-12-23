# reviews (MS6)

Responsable : **Issra**. Backend : `review-service`.

## Écrans

- `/reviews/moderation` (ADMIN) : avis par statut, signalements, publier / masquer / supprimer
- `<app-product-reviews>`, affiché dans `/catalog/:id` : note moyenne et répartition, liste, dépôt et modification (BUYER), réponse (vendeur du produit), signalement, suppression (auteur, ADMIN)

## Endpoints

- `ReviewService` : `GET|POST /reviews`, `GET|PUT|DELETE /reviews/{id}`, `POST /reviews/{id}/reply`, `POST /reviews/{id}/report`, `GET /reviews/{id}/reports`, `PUT /reviews/{id}/moderate`
- `ProductReviewService` : `GET /products/{id}/reviews`, `GET /products/{id}/rating`

## À savoir

- Le dépôt appelle d'abord `GET /orders/verify` (order-service) pour obtenir l'`orderId` que `POST /reviews` exige.
- `GET /orders/verify` renvoie un seul achat : un client qui rachète le même produit peut recevoir une erreur 409 pour un second avis.
