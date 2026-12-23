# custom-requests (MS4)

Responsable : **Nouha**. Backend : `custom-order-service`. Les controllers existent, les écrans suivent leurs DTO.

## Écrans

- `/requests` : mes demandes (BUYER), toutes les demandes avec filtre par statut (SELLER, ADMIN), mes devis (SELLER), publication d'une demande (BUYER)
- `/requests/:id` : détail, modification et annulation (client), envoi d'un devis (SELLER), messages, acceptation d'un devis (client)

## Endpoints

- `RequestService` : `GET|POST /api/requests`, `GET|PUT|DELETE /api/requests/{id}`, `GET /api/requests/customer/{customerId}`, `POST /api/requests/{id}/accept/{quoteId}`
- `QuoteService` : `GET|POST /api/requests/{id}/quotes`, `GET /api/quotes/{id}`, `GET|POST /api/quotes/{id}/messages`, `GET /api/artisan/{id}/quotes`, `GET /api/artisan/{id}/quotes/pending`

## Limites du backend

- « Annuler » supprime la demande : aucun endpoint ne la passe en `CANCELLED`.
- Un champ vidé à la modification garde son ancienne valeur (le backend ignore `null`).
- Les pièces jointes ne se modifient pas après la publication.
