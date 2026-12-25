# catalog (MS2)

Responsable : **Lobna**. Backend : `catalog-service`.

## Écrans

- `/catalog` (public) : liste paginée, arbre des catégories, filtre par prix
- `/catalog/:id` (public) : images, caractéristiques, stock, note, avis (composant de `reviews/`), ajout au panier (BUYER, service de `orders/`), contrôle du stock (SELLER)
- `/catalog/manage` (SELLER, ADMIN) : ses produits (pour un ADMIN : tous ceux de la plateforme, avec leur vendeur), création de catégories
- `/catalog/manage/new` (SELLER ; un ADMIN est redirigé vers `/catalog/manage`) et `/catalog/manage/:id/edit` (SELLER, ADMIN) : formulaire produit

## Endpoints

- `ProductService` : `GET|POST /products`, `GET|PUT|DELETE /products/{id}`, `POST /products/{id}/stock/check`
- `CategoryService` : `GET|POST /categories`

## Limites du backend

- `GET /products` ne filtre pas par vendeur : `/catalog/manage` charge tout le catalogue puis filtre.
- Filtrer sur une catégorie n'inclut pas ses sous-catégories.
