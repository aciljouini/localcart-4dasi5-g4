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
| user-service | 8084 | feed, profils |
| catalog-service | 8082 | catalogue, commande (vérification du stock) |
| order-service | 8083 | panier, commandes, dépôt d'un avis |
| custom-order-service | 8084 | demandes sur mesure |
| delivery-service | 8087 | livraisons |
| review-service | 8081 | avis, modération |

Avec leurs bases : MySQL, PostgreSQL, MongoDB, et RabbitMQ.

## Points à corriger côté backend

Relevés en lisant le code ; le front appelle les chemins des controllers et fonctionnera dès qu'ils seront corrigés.

1. **Livraisons injoignables.** La Gateway route `/api/deliveries/**`, mais les controllers exposent `/deliveries`, `/couriers` et `/zones`. Router `"/deliveries/**", "/couriers/**", "/zones/**"` vers `delivery-service`.
2. **Demandes sur mesure injoignables.** `custom-order-service` a `server.servlet.context-path=/customOrder`, que la Gateway n'ajoute pas. Retirer ce context-path, et ajouter `/api/artisan/**` à la route pour l'onglet « Mes devis ».
3. **Port 8084 utilisé deux fois**, par `user-service` et `custom-order-service` : ils ne peuvent pas tourner ensemble sur la même machine.
4. **`PATCH` absent des méthodes CORS** de la Gateway : le changement de disponibilité d'un livreur est bloqué par le navigateur.
5. **Premier accès au panier en erreur 500.** `CartServiceImpl.getCart` crée le panier dans une transaction `readOnly`, ce que MySQL refuse. Le front l'affiche comme un panier vide ; retirer `readOnly = true`.
6. **Identité fournie par le client.** `order-service`, `custom-order-service`, `review-service`, `catalog-service` et `delivery-service` font confiance au `customerId`, `sellerId` ou `artisanId` de la requête au lieu du header `X-User-Id` de la Gateway. Un utilisateur connecté peut donc agir au nom d'un autre. Masquer les boutons dans le front n'est pas une protection.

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
