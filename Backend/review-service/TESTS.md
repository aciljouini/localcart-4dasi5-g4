# MS6 – Avis & Notes : comment vérifier les CRUD et les communications

## 1. Démarrer

1. Démarrez MongoDB (service MongoDB de Windows, ou MongoDB Compass connecté à `mongodb://localhost:27017`).
2. Dans IntelliJ, lancez `ReviewServiceApplication` (bouton ▶). L'API répond sur http://localhost:8081.
   Sans serveur Eureka lancé, des messages d'erreur Eureka s'affichent mais l'API fonctionne.

Base utilisée : `review_db` (collections `reviews`, `seller_replies`, `reports`).

## 2. Endpoints

| Méthode | URL | Rôle | Codes attendus |
|---|---|---|---|
| POST | `/reviews` | créer un avis (1 par achat) | 201, 400 (note hors 1..5), 409 (même orderId+productId) |
| GET | `/reviews?status=REPORTED` | liste admin / file de modération | 200 |
| GET | `/reviews/{id}` | lire un avis | 200, 404 |
| PUT | `/reviews/{id}` | l'auteur modifie note/commentaire | 200, 403 (pas l'auteur) |
| DELETE | `/reviews/{id}` | supprimer (+ réponse + signalements) | 204, 404 |
| GET | `/products/{id}/reviews` | avis visibles d'un produit (PUBLISHED + REPORTED) | 200 |
| GET | `/products/{id}/rating` | moyenne, nombre, répartition par étoile | 200 |
| POST | `/reviews/{id}/reply` | réponse du vendeur (une seule) | 201, 403 (autre vendeur), 409 (déjà répondu) |
| POST | `/reviews/{id}/report` | signaler (l'avis passe REPORTED) | 201, 400 (son propre avis), 409 (déjà signalé) |
| GET | `/reviews/{id}/reports` | signalements d'un avis | 200 |
| PUT | `/reviews/{id}/moderate` | `{"status":"PUBLISHED"}` ou `{"status":"HIDDEN"}` | 200, 400 si REPORTED |

Un avis HIDDEN disparaît de `/products/{id}/reviews` et n'entre plus dans la moyenne.

## 3. Vérifier avec Postman (le plus simple)

1. Postman → **Import** → `review-service.postman_collection.json`.
2. Videz la base si elle contient d'anciens tests (voir §5).
3. Clic droit sur la collection → **Run collection** → Run.
4. Les 17 requêtes doivent être vertes (23 assertions). La requête 1 enregistre l'id créé dans la variable `{{reviewId}}`, réutilisée ensuite.

## 4. Vérifier avec curl

Script complet (Git Bash / Linux / macOS) : `./test-api.sh`. Chaque étape affiche le code HTTP attendu dans son titre.

Exemples à la main :

```bash
# Créer
curl -X POST http://localhost:8081/reviews -H "Content-Type: application/json" \
  -d '{"productId":"P1","customerId":"C1","sellerId":"S1","orderId":"O1","rating":5,"comment":"Excellent"}'
# -> 201, copiez "id"

curl http://localhost:8081/products/P1/reviews
curl http://localhost:8081/products/P1/rating

curl -X POST http://localhost:8081/reviews/<ID>/reply  -H "Content-Type: application/json" -d '{"sellerId":"S1","text":"Merci !"}'
curl -X POST http://localhost:8081/reviews/<ID>/report -H "Content-Type: application/json" -d '{"reporterId":"C5","reason":"Spam"}'
curl -X PUT  http://localhost:8081/reviews/<ID>/moderate -H "Content-Type: application/json" -d '{"status":"HIDDEN"}'
```

## 5. Vérifier dans MongoDB

Ouvrez `mongosh` puis tapez `use review_db`, ou utilisez MongoDB Compass.
```js
db.reviews.find().pretty()
db.seller_replies.find()
db.reports.find()
db.reviews.getIndexes()          // doit contenir uniq_order_product
db.reviews.deleteMany({}); db.reports.deleteMany({}); db.seller_replies.deleteMany({})   // remise à zéro
```
Dans MongoDB Compass : `mongodb://localhost:27017`, base `review_db`.

## 6. Via la Gateway / Eureka

Si le service est enregistré dans Eureka (http://localhost:8761, nom `REVIEW-SERVICE`), changez seulement `baseUrl` dans Postman vers l'URL de la gateway, ex. `http://localhost:8080`, avec la route correspondante.

## 7. Communication synchrone : MS6 → MS3 (`GET /orders/verify`)

Avant d'enregistrer un avis, MS6 appelle MS3 avec OpenFeign et **attend sa réponse** :
`GET order-service/orders/verify?customerId=C1&productId=P1` → `true` ou `false`.

| Cas | Résultat de `POST /reviews` |
|---|---|
| MS3 répond `true` | 201, avis créé |
| MS3 répond `false` | 403 `Customer C9 has not purchased product P1` |
| MS3 arrêté, trop lent (> 3 s) ou circuit ouvert | 503 `Order service unavailable...` |

Circuit breaker Resilience4j : il s'ouvre après 50 % d'échecs (au moins 5 appels) et réessaie après 10 s.

## 8. Communication asynchrone : MS6 → MS2 via RabbitMQ (`ReviewPosted`)

Même principe que l'atelier RabbitMQ (Job → Candidat) :
- `config/RabbitMQConfig.java` déclare la queue durable `reviewQueue` ;
- `producer/ReviewProducer.java` publie un message texte avec `rabbitTemplate.convertAndSend("reviewQueue", message)` ;
- `ReviewService.create()` sauvegarde l'avis dans MongoDB, puis appelle `reviewProducer.envoyerReviewPosted(message)`.

Message publié :
```
ReviewPosted;reviewId=6b29...;productId=P1;rating=5
```
Si RabbitMQ est arrêté, l'avis est quand même créé (201) et la console affiche `RabbitMQ indisponible...`.

**Côté MS2 (Lobna)**, comme `JobConsumer` dans l'atelier :
```java
@Service
public class ReviewConsumer {
    @RabbitListener(queues = "reviewQueue")
    public void recevoirReviewPosted(String message) {
        // message = "ReviewPosted;reviewId=...;productId=P1;rating=5"
        Map<String, String> champs = new HashMap<>();
        for (String part : message.split(";")) {
            String[] kv = part.split("=", 2);
            if (kv.length == 2) champs.put(kv[0], kv[1]);
        }
        String productId = champs.get("productId");
        int rating = Integer.parseInt(champs.get("rating"));
        // averageRating = (averageRating * ratingCount + rating) / (ratingCount + 1); ratingCount++
    }
}
```

### Installer et démarrer RabbitMQ sur Windows (comme dans l'atelier)
1. Installer **Erlang** (site officiel d'Erlang ou Blackboard).
2. Installer **RabbitMQ Server** (site officiel de RabbitMQ ou Blackboard).
3. Ajouter `C:\Program Files\RabbitMQ Server\rabbitmq_server-x.x.x\sbin` à la variable d'environnement PATH.
4. Invite de commande **en administrateur** :
   ```
   rabbitmq-plugins enable rabbitmq_management
   rabbitmq-service start
   rabbitmqctl status
   ```
5. Ouvrir http://localhost:15672 → `guest` / `guest`.
   Si la page ne s'ouvre pas : `rabbitmq-plugins list` (doit afficher `[E*] rabbitmq_management`),
   puis `rabbitmq-service.bat stop` et `rabbitmq-service.bat start`.

## 9. Tester les deux communications

1. Démarrer dans l'ordre : MongoDB, RabbitMQ, (Eureka), le faux MS3 `python fake-ms3-ms2.py`, puis `ReviewServiceApplication`.
2. `application.properties` : `clients.order-service.url=http://localhost:8083`.
3. Postman **POST** `http://localhost:8081/reviews` :
   `{"productId":"P1","customerId":"C1","sellerId":"S1","orderId":"O1","rating":5}` → **201**
   - terminal Python : `[MS3] verify ('C1', 'P1') -> True` → **synchrone OK** ;
   - console IntelliJ : `ReviewPosted envoyé à RabbitMQ : ReviewPosted;reviewId=...;productId=P1;rating=5` → **asynchrone OK**.
4. http://localhost:15672 → **Queues and Streams** → `reviewQueue` : *Ready* = 1 (MS2 n'écoute pas encore).
   Cliquer sur `reviewQueue` → **Get messages** → **Get Message(s)** : le texte du message apparaît.
   Quand MS2 aura son `@RabbitListener`, le message sera consommé et *Ready* repassera à 0.
5. Même requête avec `"customerId":"C9","orderId":"O9"` → **403**, aucun message ajouté.
6. Arrêter le script Python (Ctrl+C) et créer un avis avec `"orderId":"O2"` → **503**.
7. `rabbitmq-service stop` (en administrateur), relancer le script Python, créer un avis avec
   `"customerId":"C2","orderId":"O3"` → **201** ; la console affiche `RabbitMQ indisponible...`.
   Puis `rabbitmq-service start`.
