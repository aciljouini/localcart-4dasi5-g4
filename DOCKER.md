# LocalCart avec Docker

## Prérequis
- Docker Desktop lancé (« Engine running »), avec au moins 6 à 8 Go de RAM.
- **Arrêter avant** tout ce qui utilise les mêmes ports : Keycloak local (8089), Eureka, les services, la Gateway, `npm start` (4200).
  MySQL de XAMPP et PostgreSQL local peuvent rester allumés : les bases Docker ne sont pas exposées sur le PC.

## Lancer
```
copy .env.example .env
docker compose up -d --build
```
Le premier lancement prend 10 à 20 minutes (téléchargement des images et des dépendances Maven/npm). Les suivants sont rapides.

Suivre l'état : `docker compose ps` — les logs d'un service : `docker compose logs -f user-service`

## Première fois seulement : utilisateurs Keycloak
Le realm est importé automatiquement, mais pas les utilisateurs.
1. http://localhost:8089 → admin / admin → realm **localcart**
2. *Users* → créer `buyer1` (BUYER), `seller1` (SELLER), `admin1` (ADMIN), mot de passe avec *Temporary* OFF.
Ils sont gardés dans le volume Docker : pas besoin de les recréer ensuite.

## Adresses
| Quoi | URL |
|---|---|
| Front | http://localhost:4200 |
| Gateway | http://localhost:8090 |
| Eureka | http://localhost:8761 |
| Keycloak | http://localhost:8089 |
| RabbitMQ | http://localhost:15672 (guest / guest) |

## Arrêter
- `docker compose down` : arrête tout, garde les données.
- `docker compose down -v` : arrête tout et **efface** les données (bases, utilisateurs Keycloak).

## Problèmes fréquents
- « port is already allocated » : un service local tourne encore sur ce port, l'arrêter.
- Un service absent d'Eureka : attendre 1 minute, sinon `docker compose logs <service>`.
- Après une modification du code : `docker compose up -d --build <service>`.
