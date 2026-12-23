# chat (MSC)

Responsable : **commun à l'équipe**. Backend : pas encore de `chat-service`.

## Écran

- `/chat` : page « En cours de développement »

## Fonctionnalités prévues

- Liste des conversations et compteur de messages non lus
- Conversation entre acheteur et vendeur, historique paginé
- Messages en temps réel
- Ouvrir une conversation depuis un produit ou une commande

La Gateway prévoit déjà `/api/conversations/**` (REST) et `/ws/**` (WebSocket, token accepté dans `?access_token=`). Aucun endpoint n'est appelé aujourd'hui.
