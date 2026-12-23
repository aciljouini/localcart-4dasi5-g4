"""Client d'administration Keycloak : vérifie qu'un vendeur existe, uniquement à la création d'une conversation."""
import asyncio
import logging
import time
from urllib.parse import quote

import httpx

from app.config import settings
from app.exceptions import ServiceUnavailableError

logger = logging.getLogger("uvicorn.error")

TIMEOUT = httpx.Timeout(3.0, connect=2.0)
TOKEN_EXPIRY_MARGIN = 30
SELLER_ROLE = "SELLER"


class KeycloakClient:
    def __init__(self, transport: httpx.AsyncBaseTransport | None = None):
        self._transport = transport
        self._token: str | None = None
        self._usable_until = 0.0
        self._lock = asyncio.Lock()

    async def is_seller(self, user_id: str) -> bool:
        """False si l'utilisateur n'existe pas ou n'a pas le rôle SELLER ; 503 si Keycloak ne répond pas."""
        if not user_id.strip("."):
            return False  # « .. » changerait le chemin de l'appel
        user_path = f"/admin/realms/{settings.keycloak_realm}/users/{quote(user_id, safe='')}"
        try:
            async with httpx.AsyncClient(
                base_url=settings.keycloak_base_url, timeout=TIMEOUT, transport=self._transport
            ) as http:
                headers = {"Authorization": f"Bearer {await self._admin_token(http)}"}
                user = await http.get(user_path, headers=headers)
                if user.status_code == 404:
                    return False
                self._check(user)
                roles = await http.get(f"{user_path}/role-mappings/realm", headers=headers)
                if roles.status_code == 404:
                    return False
                self._check(roles)
                return any(role["name"].upper() == SELLER_ROLE for role in roles.json())
        except (httpx.HTTPError, ValueError, KeyError) as error:
            logger.error("Vérification du vendeur impossible dans Keycloak : %r", error)
            raise ServiceUnavailableError("Keycloak") from error

    async def _admin_token(self, http: httpx.AsyncClient) -> str:
        """Token client_credentials, gardé en mémoire jusqu'à 30 s avant son expiration."""
        async with self._lock:
            if self._token is None or time.monotonic() >= self._usable_until:
                response = await http.post(
                    f"/realms/{settings.keycloak_realm}/protocol/openid-connect/token",
                    data={
                        "grant_type": "client_credentials",
                        "client_id": settings.keycloak_client_id,
                        "client_secret": settings.keycloak_client_secret,
                    },
                )
                response.raise_for_status()
                body = response.json()
                self._usable_until = time.monotonic() + body["expires_in"] - TOKEN_EXPIRY_MARGIN
                self._token = body["access_token"]
            return self._token

    def _check(self, response: httpx.Response) -> None:
        if response.status_code == 401:
            self._token = None  # token révoqué (Keycloak redémarré) : en demander un autre au prochain appel
        response.raise_for_status()


keycloak = KeycloakClient()
