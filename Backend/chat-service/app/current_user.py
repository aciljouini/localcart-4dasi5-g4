"""Utilisateur courant, tel que transmis par la Gateway (en-têtes X-User-Id et X-User-Roles)."""
from collections.abc import Mapping
from dataclasses import dataclass
from typing import Annotated

from fastapi import Depends, Header

from app.exceptions import ApiError


@dataclass(frozen=True)
class CurrentUser:
    id: str
    roles: frozenset[str]


def resolve_user(user_id: str | None, roles: str | None) -> CurrentUser | None:
    if not user_id or not user_id.strip():
        return None
    return CurrentUser(user_id.strip(), frozenset(r.strip() for r in (roles or "").split(",") if r.strip()))


def user_from_headers(headers: Mapping[str, str]) -> CurrentUser | None:
    """Pour la poignée de main WebSocket, où l'absence d'utilisateur ferme la socket au lieu de répondre 401."""
    return resolve_user(headers.get("x-user-id"), headers.get("x-user-roles"))


async def get_current_user(
    x_user_id: Annotated[str | None, Header()] = None,
    x_user_roles: Annotated[str | None, Header()] = None,
) -> CurrentUser:
    user = resolve_user(x_user_id, x_user_roles)
    if user is None:
        raise ApiError(401, "L'en-tête X-User-Id est obligatoire")
    return user


UserDep = Annotated[CurrentUser, Depends(get_current_user)]
