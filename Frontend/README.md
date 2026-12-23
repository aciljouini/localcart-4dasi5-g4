# LocalCart Front

Application Angular 22 (composants standalone, SCSS, Tailwind CSS 4) de LocalCart. Tous les appels passent par l'API Gateway (`http://localhost:8090`), l'authentification par Keycloak.

## Prérequis

- Node.js LTS : 22.22.3 ou plus, ou 24.15 ou plus
- Angular CLI 22 (`npm install -g @angular/cli`), facultatif : les scripts npm utilisent la version du projet

## Lancer l'application

```bash
npm install
npm start          # http://localhost:4200
npm run build      # build de production dans dist/
npm test           # tests unitaires (Vitest)
```

Les adresses de la Gateway et de Keycloak, ainsi que la devise d'affichage, sont dans `src/environments/environment.ts`.

## Client Keycloak

Keycloak tourne sur `http://localhost:8089`, realm `localcart`. Client `localcart-front` :

| Réglage | Valeur |
| --- | --- |
| Client authentication | OFF (client public) |
| Standard flow | ON |
| Valid redirect URIs | `http://localhost:4200/*` |
| Valid post logout redirect URIs | `http://localhost:4200/*` |
| Web origins | `http://localhost:4200` |

Rôles du realm : `BUYER`, `SELLER`, `ADMIN`. Un utilisateur sans rôle ne voit que le dashboard, le feed, le chat et le catalogue.

## Services backend à démarrer

| Service | Port | Nécessaire pour |
| --- | --- | --- |
| Keycloak | 8089 | connexion |
| eureka-server | 8761 | tout |
| api-gateway | 8090 | tout |
| user-service | 8085 | feed, profils |
| catalog-service | 8082 | catalogue, commande (vérification du stock) |
| order-service | 8083 | panier, commandes, dépôt d'un avis |
| custom-order-service | 8084 | demandes sur mesure |
| delivery-service | 8087 | livraisons |
| review-service | 8081 | avis, modération |
| chat-service | 8086 | chat (Python, voir `Backend/chat-service/README.md`) |

Avec leurs bases : MySQL, PostgreSQL, MongoDB, et RabbitMQ.

## Identité et droits côté backend

La Gateway ajoute `X-User-Id` et `X-User-Roles` à partir du token. Les services s'en servent pour identifier l'utilisateur et répondent 403 s'il n'est pas propriétaire de la ressource ; un `ADMIN` passe ces contrôles, sauf pour payer une commande et pour agir à la place d'un client ou d'un artisan. Les `customerId`, `artisanId` et `reporterId` envoyés pour désigner l'utilisateur courant sont ignorés.

## Organisation : un dossier par microservice

```
src/app/
  core/         authentification, intercepteur, erreurs, toasts
  layout/       sidebar, barre du haut, page 404
  shared/       composants, pipes et utilitaires communs
  home/         page d'accueil publique
  dashboard/    première page après connexion
  features/
    user-social/      MS1  Acil
    catalog/          MS2  Lobna
    orders/           MS3  Eya
    custom-requests/  MS4  Nouha
    delivery/         MS5  Souha
    reviews/          MS6  Issra
    chat/             MSC  commun
```

Règles :

- Chacun travaille dans son dossier : `<nom>.routes.ts`, `models/`, `services/`, `pages/`, `components/`. Un service Angular par controller backend.
- Une modification de `core/`, `layout/`, `shared/` ou `app.routes.ts` concerne toute l'équipe : la signaler.
- Une feature peut réutiliser un service ou un composant d'une autre (la fiche produit affiche les avis), sans le dupliquer.
- Styles communs dans `src/tailwind.css` : `.card`, `.btn`, `.input`, `.table`, `.badge`.
- Couleurs du logo : `primary` (vert, actions et liens) et `accent` (orange, mises en avant).
- Lecture de données : `Loader` avec `<app-state>`. Écriture : `Action`, qui gère le bouton désactivé et les toasts. Voir `shared/util/async-state.ts`.
