# Structure du projet MS4 - Custom Order Service

## Vue d'ensemble
Microservice de gestion des demandes personnalisées et des devis pour LocalCart.

## Arborescence des fichiers créés

```
custom-order-service/
├── src/
│   ├── main/
│   │   ├── java/tn/esprit/customorderservice/
│   │   │   ├── CustomOrderServiceApplication.java (Point d'entrée)
│   │   │   │
│   │   │   ├── config/
│   │   │   │   ├── OpenAPIConfig.java (Configuration Swagger)
│   │   │   │   └── RabbitMQConfig.java (Configuration RabbitMQ + Outbox)
│   │   │   │
│   │   │   ├── dto/
│   │   │   │   ├── CreateMessageDTO.java
│   │   │   │   ├── CreateQuoteDTO.java
│   │   │   │   ├── CreateRequestDTO.java
│   │   │   │   ├── QuoteDTO.java
│   │   │   │   ├── QuoteMessageDTO.java
│   │   │   │   ├── RequestAttachmentDTO.java
│   │   │   │   ├── RequestDTO.java
│   │   │   │   └── UpdateRequestDTO.java
│   │   │   │
│   │   │   ├── entities/
│   │   │   │   ├── OutboxEvent.java (Pattern Outbox pour RabbitMQ)
│   │   │   │   ├── Quote.java
│   │   │   │   ├── QuoteMessage.java
│   │   │   │   ├── Request.java
│   │   │   │   └── RequestAttachment.java
│   │   │   │
│   │   │   ├── enums/
│   │   │   │   ├── MessageSenderType.java (CUSTOMER / SELLER)
│   │   │   │   ├── QuoteStatus.java (PENDING / ACCEPTED / REJECTED / EXPIRED)
│   │   │   │   └── RequestStatus.java (OPEN / QUOTED / ACCEPTED / COMPLETED / CANCELLED / EXPIRED)
│   │   │   │
│   │   │   ├── events/
│   │   │   │   ├── CustomOrderCreatedEvent.java (Consommé de MS3)
│   │   │   │   └── CustomRequestAcceptedEvent.java (Publié vers MS3)
│   │   │   │
│   │   │   ├── exceptions/
│   │   │   │   ├── BadRequestException.java
│   │   │   │   ├── GlobalExceptionHandler.java
│   │   │   │   ├── ResourceNotFoundException.java
│   │   │   │   └── UnauthorizedException.java
│   │   │   │
│   │   │   ├── mappers/
│   │   │   │   ├── QuoteMapper.java
│   │   │   │   ├── QuoteMessageMapper.java
│   │   │   │   ├── RequestAttachmentMapper.java
│   │   │   │   └── RequestMapper.java
│   │   │   │
│   │   │   ├── repositories/
│   │   │   │   ├── OutboxEventRepository.java
│   │   │   │   ├── QuoteMessageRepository.java
│   │   │   │   ├── QuoteRepository.java
│   │   │   │   ├── RequestAttachmentRepository.java
│   │   │   │   └── RequestRepository.java
│   │   │   │
│   │   │   ├── services/ (À IMPLÉMENTER)
│   │   │   │   ├── RequestService.java
│   │   │   │   ├── QuoteService.java
│   │   │   │   ├── OutboxPublisher.java
│   │   │   │   └── CustomOrderCreatedConsumer.java
│   │   │   │
│   │   │   └── controllers/ (À IMPLÉMENTER)
│   │   │       ├── RequestController.java
│   │   │       └── QuoteController.java
│   │   │
│   │   └── resources/
│   │       └── application.properties
│   │
│   └── test/
│       └── java/tn/esprit/customorderservice/
│           └── CustomOrderServiceApplicationTests.java
│
├── pom.xml
├── README.md
├── STRUCTURE.md (ce fichier)
└── .gitignore
```

## Composants créés

### ✅ Entités JPA (5)
Toutes les entités avec relations, contraintes et lifecycle callbacks.

### ✅ Enums (3)
- RequestStatus : États d'une demande
- QuoteStatus : États d'un devis
- MessageSenderType : Type d'expéditeur d'un message

### ✅ DTOs (8)
DTOs pour les requêtes et réponses API avec validation Bean Validation.

### ✅ Repositories (5)
Interfaces Spring Data JPA avec requêtes personnalisées.

### ✅ Mappers (4)
Conversion entre entités et DTOs.

### ✅ Exceptions (4)
Gestion globale des erreurs avec réponses HTTP appropriées.

### ✅ Configuration (2)
- RabbitMQ : Exchanges, queues, bindings, DLQ
- OpenAPI : Documentation Swagger

### ✅ Events (2)
Événements pour communication asynchrone avec MS3.

### ✅ Outbox Pattern
Table OutboxEvent pour publication fiable des événements.

## Prochaines étapes d'implémentation

### 1. Services métier (Priorité HAUTE)
```java
// À créer dans src/main/java/tn/esprit/customorderservice/services/

RequestService.java
- createRequest()
- updateRequest()
- deleteRequest()
- getRequest()
- getAllRequests()
- acceptQuote()

QuoteService.java
- createQuote()
- getQuotesForRequest()
- addMessage()
- getMessages()

OutboxPublisher.java
- publishEvent()
- processOutboxEvents() [@Scheduled]

CustomOrderCreatedConsumer.java
- handleCustomOrderCreated() [@RabbitListener]
```

### 2. Contrôleurs REST (Priorité HAUTE)
```java
// À créer dans src/main/java/tn/esprit/customorderservice/controllers/

RequestController.java
- POST   /api/requests
- GET    /api/requests
- GET    /api/requests/{id}
- PUT    /api/requests/{id}
- DELETE /api/requests/{id}
- POST   /api/requests/{id}/accept/{quoteId}

QuoteController.java
- POST   /api/requests/{id}/quotes
- GET    /api/requests/{id}/quotes
- POST   /api/quotes/{id}/messages
- GET    /api/quotes/{id}/messages
```

### 3. Sécurité JWT (Priorité MOYENNE)
- Configuration Spring Security
- Extraction du userId du JWT Keycloak
- Validation des rôles (CUSTOMER / SELLER)
- Contrôle d'accès par utilisateur

### 4. Tests (Priorité MOYENNE)
- Tests unitaires des services
- Tests d'intégration des contrôleurs
- Tests des repositories

### 5. Documentation (Priorité BASSE)
- Annotations Swagger sur les contrôleurs
- Exemples de requêtes/réponses

## Dépendances Maven installées

✅ Spring Boot Starter Data JPA
✅ Spring Boot Starter Web MVC
✅ Spring Boot Starter Validation
✅ Spring Boot Starter AMQP (RabbitMQ)
✅ Spring Cloud Netflix Eureka Client
✅ MySQL Connector
✅ Lombok
✅ SpringDoc OpenAPI

## Configuration actuelle

### Base de données
- Type: MySQL
- Nom: `customOrder`
- Création automatique: oui
- DDL: update (création automatique des tables)

### Serveur
- Port: 8084
- Context path: /customOrder

### Eureka
- URL: http://localhost:8761/eureka
- Registration: activé

### RabbitMQ
- Host: localhost
- Port: 5672
- Credentials: guest/guest

## Points techniques implémentés

### ✅ Pattern Outbox
Table `outbox_events` pour garantir la publication fiable des événements.

### ✅ Dead Letter Queue (DLQ)
Configuration RabbitMQ avec DLX et DLQ pour les messages échoués.

### ✅ Validation Bean Validation
Annotations @NotNull, @NotBlank, @Size, etc. sur les DTOs.

### ✅ Exception Handling
Gestionnaire global retournant des réponses JSON structurées.

### ✅ Lazy Loading
Relations JPA avec FetchType.LAZY pour optimiser les performances.

### ✅ Lifecycle Callbacks
@PrePersist et @PreUpdate pour gérer automatiquement les timestamps.

## Flux de données principal

1. **Client crée une demande**
   - POST /api/requests → RequestService → DB

2. **Artisan soumet un devis**
   - POST /api/requests/{id}/quotes → QuoteService → DB

3. **Négociation (optionnelle)**
   - POST /api/quotes/{id}/messages → DB

4. **Client accepte un devis**
   - POST /api/requests/{id}/accept/{quoteId}
   - Transaction MySQL : Update Request + Update Quote
   - Insertion dans OutboxEvent
   - OutboxPublisher publie CustomRequestAcceptedEvent → RabbitMQ → MS3

5. **MS3 crée la commande**
   - MS3 consomme CustomRequestAcceptedEvent
   - MS3 crée la commande
   - MS3 publie CustomOrderCreatedEvent → RabbitMQ → MS4

6. **MS4 met à jour la demande**
   - CustomOrderCreatedConsumer reçoit l'événement
   - Update Request.orderId

## État du projet

✅ **PHASE 1 COMPLÈTE** : Structure, entités, repositories, DTOs, mappers
⏳ **PHASE 2 EN ATTENTE** : Services métier et contrôleurs REST
⏳ **PHASE 3 EN ATTENTE** : Sécurité JWT
⏳ **PHASE 4 EN ATTENTE** : Tests

Le projet compile sans erreur et est prêt pour l'implémentation des services et contrôleurs.
