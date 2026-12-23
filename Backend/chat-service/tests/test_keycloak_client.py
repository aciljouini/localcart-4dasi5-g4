import asyncio

import httpx
import pytest

from app.exceptions import ServiceUnavailableError
from app.keycloak_client import KeycloakClient


def fake_keycloak(calls: list[str], roles=("SELLER",), expires_in=300):
    def answer(request: httpx.Request) -> httpx.Response:
        calls.append(request.url.path)
        if request.url.path.endswith("/token"):
            return httpx.Response(200, json={"access_token": "t", "expires_in": expires_in})
        assert request.headers["Authorization"] == "Bearer t"
        if "unknown" in request.url.path:
            return httpx.Response(404)
        if request.url.path.endswith("/role-mappings/realm"):
            return httpx.Response(200, json=[{"name": r} for r in roles])
        return httpx.Response(200, json={"id": "s1"})

    return KeycloakClient(httpx.MockTransport(answer))


async def _check(client: KeycloakClient, *ids: str) -> list[bool]:
    return [await client.is_seller(i) for i in ids]


def token_calls(calls: list[str]) -> int:
    return sum(path.endswith("/token") for path in calls)


def test_seller_unknown_user_and_token_cache():
    calls: list[str] = []
    assert asyncio.run(_check(fake_keycloak(calls), "s1", "unknown", "..")) == [True, False, False]
    assert token_calls(calls) == 1


def test_token_renewed_30_seconds_before_expiry():
    calls: list[str] = []
    asyncio.run(_check(fake_keycloak(calls, expires_in=30), "s1", "s1"))
    assert token_calls(calls) == 2


def test_user_without_seller_role():
    assert asyncio.run(_check(fake_keycloak([], roles=("BUYER",)), "s1")) == [False]


@pytest.mark.parametrize("failure", [httpx.ConnectError("refused"), httpx.ReadTimeout("slow"), 401, 500])
def test_keycloak_failure_is_503(failure):
    def answer(_):
        if isinstance(failure, int):
            return httpx.Response(failure)
        raise failure

    with pytest.raises(ServiceUnavailableError):
        asyncio.run(_check(KeycloakClient(httpx.MockTransport(answer)), "s1"))
