# reviews (MS6)

Responsable : **Issra**. Backend : `review-service`.

## Écrans

- `/reviews` (connecté), « Avis & Notes » : choix d'un produit (ou saisie de son identifiant si le catalogue ne répond pas), puis `<app-product-reviews>`
- `/reviews/moderation` (ADMIN) : avis par statut, signalements, publier / masquer / supprimer
- `<app-product-reviews>`, affiché dans `/reviews` et `/catalog/:id` : note moyenne et répartition, liste, dépôt et modification (BUYER), réponse (vendeur du produit), signalement (un SELLER : seulement les avis sur ses produits), suppression (auteur, ADMIN)

## Endpoints

- `ReviewService` : `GET|POST /reviews`, `GET|PUT|DELETE /reviews/{id}`, `POST /reviews/{id}/reply`, `POST /reviews/{id}/report`, `GET /reviews/{id}/reports`, `PUT /reviews/{id}/moderate`
- `ProductReviewService` : `GET /products/{id}/reviews`, `GET /products/{id}/rating`

## À savoir

- Aucun endpoint ne liste les avis de l'utilisateur connecté : pas d'onglet « Mes avis ».
- Le dépôt appelle d'abord `GET /orders/verify` (order-service) pour obtenir l'`orderId` que `POST /reviews` exige.
- `GET /orders/verify` renvoie un seul achat : un client qui rachète le même produit peut recevoir une erreur 409 pour un second avis.
