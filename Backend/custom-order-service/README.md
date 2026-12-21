# MS4 : Custom Order Service (Demandes sur mesure & Devis)

## Description
Microservice de gestion des demandes personnalisées et des propositions commerciales (devis) pour la plateforme LocalCart.

**Responsable**: Nouha Bessadok

## Base de données
- **Type**: MySQL
- **Nom**: `customOrder`
- **Port**: 3306

## Rôle du microservice
- Gestion des demandes personnalisées publiées par les clients
- Gestion des propositions commerciales (devis) envoyées par les artisans
- Négociation entre clients et artisans via messagerie
- Comparaison et acceptation de devis
- Création automatique de commande dans MS3 après acceptation d'un devis

## Entités

### Request (Demande)
- `id`: Identifiant unique
- `customerId`: ID Keycloak du client
- `title`: Titre de la demande
- `description`: Description détaillée
- `budget`: Budget estimé (optionnel)
- `desiredDate`: Date de livraison souhaitée (optionnelle)
- `status`: Statut (OPEN/QUOTED/ACCEPTED/COMPLETED/CANCELLED/EXPIRED)
- `acceptedQuoteId`: ID du devis accepté
- `orderId`: ID de la commande créée dans MS3
- `createdAt`, `updatedAt`: Timestamps

### Quote (Devis)
- `id`: Identifiant unique
- `requestId`: ID de la demande associée
- `artisanId`: ID Keycloak de l'artisan
- `price`: Prix proposé
- `deliveryDays`: Délai de livraison en jours
- `message`: Message accompagnant le devis
- `validUntil`: Date de validité
- `status`: Statut (PENDING/ACCEPTED/REJECTED/EXPIRED)
- `createdAt`: Timestamp

### QuoteMessage (Message de négociation)
- `id`: Identifiant unique
- `quoteId`: ID du devis associé
- `senderId`: ID Keycloak de l'expéditeur
- `senderType`: Type d'expéditeur (CUSTOMER/SELLER)
- `content`: Contenu du message
- `sentAt`: Timestamp

### RequestAttachment (Pièce jointe)
- `id`: Identifiant unique
- `requestId`: ID de la demande associée
- `fileUrl`: URL du fichier
- `fileName`: Nom du fichier
- `uploadedAt`: Timestamp

## API Endpoints

### Demandes
- `POST /api/requests` - Publier une demande (201, 400)
- `GET /api/requests` - Consulter les demandes disponibles (200)
- `GET /api/requests/{id}` - Consulter une demande (200, 404)
- `PUT /api/requests/{id}` - Modifier une demande (200, 403, 404)
- `DELETE /api/requests/{id}` - Annuler une demande (204, 403, 404)

### Devis
- `POST /api/requests/{id}/quotes` - Envoyer un devis (201, 404, 409)
- `GET /api/requests/{id}/quotes` - Consulter les devis d'une demande (200, 404)

### Messages de négociation
- `POST /api/quotes/{id}/messages` - Envoyer un message (201, 403, 404)
- `GET /api/quotes/{id}/messages` - Consulter les messages (200, 403, 404)

### Acceptation de devis
- `POST /api/requests/{id}/accept/{quoteId}` - Accepter un devis (200, 400, 403, 404, 409)

## Communication

### Synchrone
- **Entrante**: JWT Keycloak validé par l'API Gateway
- **Sortante**: Aucune communication synchrone directe avec d'autres microservices

### Asynchrone (RabbitMQ)
- **Publie**: 
  - `CustomRequestAccepted` - Après acceptation d'un devis (vers MS3)
  
- **Consomme**: 
  - `CustomOrderCreated` - Confirmation de création de commande (de MS3)

## Fonctionnalités avancées

### 1. Machine à états
Gestion du cycle de vie des demandes et des devis avec transitions valides uniquement.

### 2. Transaction MySQL
Acceptation d'un seul devis par demande garantie par transaction.

### 3. Négociation
Échange de messages entre client et artisan via `QuoteMessage`.

### 4. Pièces jointes
Support de photos et documents de référence via URL.

### 5. Pattern Outbox
Publication fiable des événements vers RabbitMQ avec table `outbox_events`.

### 6. Idempotence
Évite les doublons lors de la création automatique des commandes.

### 7. Validation et expiration
- Validation de la date de validité des devis
- Expiration automatique des demandes et propositions

## Résilience

### Si MS3 est indisponible
L'acceptation du devis est enregistrée dans MS4. L'événement reste en attente dans RabbitMQ et sera traité au retour de MS3.

### Si RabbitMQ est indisponible
L'événement reste dans la table Outbox et sera publié ultérieurement.

### Si MS4 est indisponible
Les opérations sur les demandes et les devis sont temporairement indisponibles.

### Si Keycloak est indisponible
Les nouvelles requêtes nécessitant une authentification peuvent être refusées par l'API Gateway.

## Configuration

### Port
- **8084**

### Context path
- `/customOrder`

### Eureka
- Enregistré auprès d'Eureka sur `http://localhost:8761/eureka`

### RabbitMQ
- Host: localhost
- Port: 5672
- Username: guest
- Password: guest

## Démarrage

### Prérequis
- Java 17
- Maven
- MySQL
- RabbitMQ
- Eureka Server

### Lancement
```bash
mvn clean install
mvn spring-boot:run
```

### Documentation API
Une fois lancé, accéder à:
- Swagger UI: http://localhost:8084/customOrder/swagger-ui.html
- OpenAPI JSON: http://localhost:8084/customOrder/v3/api-docs

## Technologies utilisées
- Spring Boot 4.1.2
- Spring Cloud 2025.0.0
- Spring Data JPA
- Spring AMQP (RabbitMQ)
- Spring Validation
- MySQL Connector
- Lombok
- SpringDoc OpenAPI (Swagger)
- Eureka Client

## Structure du projet
```
src/main/java/tn/esprit/customorderservice/
├── config/              # Configurations (RabbitMQ, OpenAPI)
├── dto/                 # Data Transfer Objects
├── entities/            # Entités JPA
├── enums/               # Énumérations
├── events/              # Événements asynchrones
├── exceptions/          # Gestion des exceptions
├── mappers/             # Mappers Entity <-> DTO
├── repositories/        # Repositories JPA
├── services/            # Logique métier (à implémenter)
└── controllers/         # Contrôleurs REST (à implémenter)
```

## Prochaines étapes
1. Implémenter les services métier
2. Implémenter les contrôleurs REST
3. Implémenter l'OutboxPublisher pour publier les événements
4. Implémenter le consumer pour CustomOrderCreated
5. Ajouter la gestion de l'authentification JWT
6. Ajouter les tests unitaires et d'intégration
