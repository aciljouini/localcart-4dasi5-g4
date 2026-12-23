# chat-service (MSC)

Messagerie en temps réel entre acheteurs et vendeurs. Microservice commun à l'équipe.

- Une conversation relie un acheteur et un vendeur ; il n'y en a qu'une par couple.
- Les messages passent par WebSocket ; la liste, l'historique et les compteurs de non-lus par REST.
- Les utilisateurs sont désignés par leur identifiant Keycloak (`sub`) ; aucune table d'utilisateurs.

## Stack

Python 3.10+, FastAPI, Uvicorn, SQLAlchemy 2 (async) avec aiomysql, Pydantic v2, httpx, py-eureka-client, python-dotenv. Base MySQL `chat_db`, créée au démarrage avec ses tables.

## Lancer le service

Depuis `Backend/chat-service`, dans PowerShell ou cmd :

```
py -m venv .venv
.venv\Scripts\activate
pip install -r requirements.txt
copy .env.example .env
uvicorn app.main:app --port 8086 --reload
```

- Santé : http://localhost:8086/health
- Swagger : http://localhost:8086/docs
- Tests : `python -m pytest` (SQLite en mémoire, sans Keycloak, Eureka ni MySQL)

Le service garde les sockets ouvertes en mémoire : le lancer avec **un seul processus** (pas de `--workers`).

### Erreur « Unable to create process » à la création du venv

Elle apparaît si le nom d'utilisateur Windows contient un espace (`C:\Users\Mon PC`) et qu'un fichier porte le début de ce nom (`C:\Users\Mon`). Soit renommer ce fichier, soit créer le venv par le chemin court de Python, dans PowerShell :

```
$py = (New-Object -ComObject Scripting.FileSystemObject).GetFile((py -c "import sys;print(sys.executable)")).ShortPath
& $py -m venv .venv
```

## Configuration (`.env`)

| Variable | Défaut | Rôle |
| --- | --- | --- |
| `DB_HOST`, `DB_PORT` | `localhost`, `3306` | MySQL |
| `DB_USER`, `DB_PASSWORD` | `root`, vide | compte MySQL |
| `DB_NAME` | `chat_db` | base, créée si elle n'existe pas |
| `EUREKA_ENABLED` | `true` | s'enregistrer dans Eureka |
| `EUREKA_SERVER` | `http://localhost:8761/eureka` | serveur Eureka |
| `SERVER_PORT` | `8086` | port annoncé à Eureka : le même que `--port` |
| `INSTANCE_IP` | `127.0.0.1` | adresse que la Gateway appelle |
| `KEYCLOAK_ENABLED` | `true` | `false` : ne pas vérifier le vendeur (tests locaux) |
| `KEYCLOAK_BASE_URL`, `KEYCLOAK_REALM` | `http://localhost:8089`, `localcart` | Keycloak |
| `KEYCLOAK_CLIENT_ID`, `KEYCLOAK_CLIENT_SECRET` | `chat-service`, `change-me` | client ci-dessous |

Si la Gateway tourne sur une autre machine : `INSTANCE_IP` = l'adresse de ce poste, et ajouter `--host 0.0.0.0` à uvicorn. Le service fait confiance à `X-User-Id` : ne pas l'exposer hors d'un réseau de confiance.

## Client Keycloak à créer

Realm `localcart`, *Clients* → *Create client* :

1. Client ID : `chat-service`
2. **Client authentication : ON**, **Service accounts roles : ON** (les autres flux peuvent être décochés)
3. Onglet *Service accounts roles* → *Assign role* → filtrer par client → `realm-management` **`view-users`**
4. Onglet *Credentials* : copier le secret dans `KEYCLOAK_CLIENT_SECRET` du fichier `.env`, puis redémarrer le service

## Identité

La Gateway valide le JWT et transmet `X-User-Id` et `X-User-Roles`. Pour tester le service directement, envoyer ces en-têtes à la main (champs disponibles dans Swagger).

## API REST

Préfixe `/api/conversations`. Erreurs : `{ "status": 403, "message": "…" }`.

| Méthode | URL | Réponses |
| --- | --- | --- |
| POST | `/api/conversations` avec `{ "sellerId" }` | 201 créée, 200 existante, 400 `sellerId` absent ou soi-même, 404 vendeur introuvable ou sans rôle `SELLER`, 503 Keycloak indisponible |
| GET | `/api/conversations` | 200, la plus récemment active en premier, avec `unreadCount` et `lastMessage` |
| GET | `/api/conversations/{id}/messages?before=<date ISO>&size=30` | 200 `{ items, nextBefore }`, 403, 404 |
| PUT | `/api/conversations/{id}/read` | 204, 403, 404 |
| GET | `/health` | 200 `{ "status": "UP" }` |

S'y ajoutent 401 sans `X-User-Id` et 503 si MySQL est arrêté. L'historique va du plus récent au plus ancien ; `nextBefore` est à renvoyer dans `before` pour la page suivante et vaut `null` à la fin. `size` : 100 au plus. Dates en UTC.

## WebSocket `/ws/chat`

Depuis le navigateur : `ws://localhost:8090/ws/chat?access_token=<JWT>` (la Gateway valide le token). Sans `X-User-Id`, la connexion est fermée avec le code **4401**.

Client → serveur :

```json
{ "type": "message", "conversationId": "…", "content": "Bonjour", "clientId": "1" }
{ "type": "read", "conversationId": "…" }
{ "type": "ping" }
```

`clientId` est facultatif : il est renvoyé dans le `ack` ou l'`error` correspondant.

Serveur → client :

```json
{ "type": "ack", "message": { "id": "…", "conversationId": "…", "senderId": "…", "content": "Bonjour", "sentAt": "2026-01-01T10:00:00.000000Z", "status": "SENT" }, "clientId": "1" }
{ "type": "message", "message": { } }
{ "type": "status", "messageId": "…", "status": "DELIVERED" }
{ "type": "read", "conversationId": "…" }
{ "type": "error", "code": 403, "message": "…", "clientId": "1" }
{ "type": "pong" }
```

- `message` arrive dans tous les onglets du destinataire, et dans les autres onglets de l'expéditeur.
- `read` signifie que l'autre participant a lu mes messages.
- Codes d'`error` : 400 trame invalide, message vide ou de plus de 2000 caractères ; 403 non participant ; 404 conversation inconnue ; 503 MySQL indisponible.

Statuts : `SENT` (enregistré) → `DELIVERED` (reçu par au moins un onglet) → `READ`.

## Cas de panne

| Panne | Comportement |
| --- | --- |
| Keycloak arrêté, mauvais secret ou rôle `view-users` manquant | seule la création d'une nouvelle conversation répond 503 ; la cause est dans les logs |
| MySQL arrêté pendant un envoi | `error` 503 à l'expéditeur, rien n'est perdu en silence |
| MySQL arrêté au démarrage | le service démarre, répond 503 et réessaie toutes les 5 s |
| Eureka arrêté | le service fonctionne et réessaie de s'enregistrer toutes les 30 s |
| Destinataire hors ligne | message conservé en `SENT`, compté dans ses non-lus, passé à `DELIVERED` à sa connexion |
| Service redémarré | les clients se reconnectent seuls et rechargent l'historique |
