import os

# Avant tout import de app : ces valeurs priment sur le fichier .env
os.environ["DATABASE_URL"] = "sqlite+aiosqlite://"
os.environ["KEYCLOAK_ENABLED"] = "false"
os.environ["EUREKA_ENABLED"] = "false"

import pytest
from fastapi.testclient import TestClient

from app.main import app


@pytest.fixture
def client():
    # Base en mémoire recréée à chaque test : elle disparaît avec engine.dispose() à l'arrêt
    with TestClient(app) as test_client:
        yield test_client


def as_user(user_id: str) -> dict[str, str]:
    return {"X-User-Id": user_id}


@pytest.fixture
def conversation_id(client) -> str:
    response = client.post("/api/conversations", json={"sellerId": "seller"}, headers=as_user("buyer"))
    assert response.status_code == 201
    return response.json()["id"]
