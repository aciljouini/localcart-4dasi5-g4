export const environment = {
  /** API Gateway : seul point d'entrée du front vers les microservices. */
  apiUrl: 'http://localhost:8090',
  keycloak: {
    url: 'http://localhost:8089',
    realm: 'localcart',
    clientId: 'localcart-front',
  },
  /** Devise d'affichage : le backend ne renvoie que des montants, order-service raisonne en EUR. */
  currency: 'EUR',
};
