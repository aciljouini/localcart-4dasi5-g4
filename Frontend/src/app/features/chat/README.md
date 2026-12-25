# chat (MSC)

Responsable : **commun à l'équipe**. Backend : `Backend/chat-service` (Python, port 8086).

## Écrans

- `/chat` (BUYER, SELLER ; un ADMIN est redirigé vers `/dashboard`) : mes conversations à gauche ; à droite, les messages de celle indiquée par `?conversation=<id>`
- Fiche produit (`/catalog/:id`) : bouton « Contacter le vendeur » pour un `BUYER`
- Barre latérale : total des messages non lus sur l'entrée « Chat »

## Fichiers

- `services/chat.service.ts` : appels REST et connexion WebSocket unique, ouverte tant qu'un acheteur ou un vendeur est connecté (jamais pour un ADMIN)
- `pages/chat-page.ts`, `components/message-bubble.ts` : écran et bulle de message
- `models/chat.model.ts` : types, fusion des messages, ordre des statuts

## Endpoints appelés

| Méthode | URL | Usage |
| --- | --- | --- |
| POST | `/api/conversations` | contacter un vendeur |
| GET | `/api/conversations` | liste et compteurs |
| GET | `/api/conversations/{id}/messages?before=&size=` | historique |
| PUT | `/api/conversations/{id}/read` | marquer comme lu |
| WS | `/ws/chat?access_token=` | envoi et réception en direct |

## Comportement

- Reconnexion automatique après 1 s, 2 s, 4 s… (30 s au plus), puis rechargement de la liste et de l'historique ouvert.
- Le texte saisi n'est effacé que lorsque le serveur confirme l'enregistrement.
- Un message n'est marqué lu que si la conversation est ouverte et l'onglet visible.
- chat-service ne connaît que les identifiants Keycloak : le nom de l'autre personne vient de user-service (`core/users/user-name.service.ts`), « Utilisateur 1a2b3c4d » à défaut.
