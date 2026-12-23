# delivery (MS5)

Responsable : **Souha**. Backend : `delivery-service`.

> Injoignable via la Gateway tant qu'elle ne route pas `/deliveries/**`, `/couriers/**` et `/zones/**`. Le changement de disponibilité demande aussi `PATCH` dans les méthodes CORS. Voir `Frontend/README.md`.

## Écrans

- `/deliveries` : toutes (ADMIN), ses expéditions (SELLER), celles de ses 20 dernières commandes payées (BUYER), recherche par commande
- `/deliveries/new` (SELLER, ADMIN) : création, préremplie depuis une commande
- `/deliveries/:id` : détail, historique de suivi, affectation d'un livreur et changement de statut (vendeur, ADMIN), suppression (ADMIN)
- `/deliveries/quote` : estimation des frais
- `/deliveries/couriers` et `/deliveries/zones` (ADMIN) : liste, création, modification, suppression, disponibilité

## Endpoints

- `DeliveryService` : `GET|POST /deliveries`, `GET|DELETE /deliveries/{id}`, `GET /deliveries/order/{orderId}`, `GET /deliveries/seller`, `GET /deliveries/{id}/tracking`, `PUT /deliveries/{id}/assign`, `PUT /deliveries/{id}/status`, `POST /deliveries/quote`
- `CourierService` : `GET|POST /couriers`, `GET|PUT|DELETE /couriers/{id}`, `PATCH /couriers/{id}/availability`
- `ZoneService` : `GET|POST /zones`, `GET|PUT|DELETE /zones/{id}`

## À savoir

- `nextStatuses()` reprend les transitions de `DeliveryStateMachine` : modifier les deux ensemble.
- L'estimation cherche une zone dont le nom est exactement celui de la ville.
