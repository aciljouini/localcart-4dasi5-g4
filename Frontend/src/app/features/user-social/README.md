# user-social (MS1)

Responsable : **Acil**. Backend : `user-service`.

## Écrans

- `/feed` : créer une publication, aimer, partager, supprimer les siennes, « Charger plus » avec `nextCursor` ; panneau « Suggestions à suivre » (BUYER, SELLER ; masqué pour un ADMIN)
- `/users/:id` : abonnés, suivre / ne plus suivre (masqué sur sa propre page)

## Endpoints

- `PostService` : `GET /api/posts/feed`, `POST /api/posts`, `GET|DELETE /api/posts/{id}`, `POST|DELETE /api/posts/{id}/likes`, `POST /api/posts/{id}/shares`
- `FollowService` : `GET /api/users/suggestions?limit=`, `GET /api/users/{id}/followers`, `POST|DELETE /api/users/{id}/follow`. Garde l'état « je suis X » commun au panneau et à `/users/:id`

## Limites du backend

- Les noms d'utilisateur viennent de `GET /api/users/summary?ids=` (`core/users/user-name.service.ts`). Utilisateur inconnu ou Keycloak arrêté : « Utilisateur 1a2b3c4d ».
- Aucun endpoint ne dit si je suis quelqu'un : le front parcourt la liste de ses abonnés.
- Aucun endpoint ne liste ni ne compte les publications d'un auteur : le dashboard compte les miennes parmi les 50 dernières du feed.
