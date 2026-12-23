import pytest

from app import service
from app.config import Settings
from app.exceptions import ServiceUnavailableError
from tests.conftest import as_user

URL = "/api/conversations"


def send(client, user: str, conversation_id: str, *contents: str) -> None:
    with client.websocket_connect("/ws/chat", headers=as_user(user)) as socket:
        for content in contents:
            socket.send_json({"type": "message", "conversationId": conversation_id, "content": content})
            assert socket.receive_json()["type"] == "ack"


def test_health(client):
    assert client.get("/health").json() == {"status": "UP"}


def test_missing_user_is_401(client):
    response = client.get(URL)
    assert response.status_code == 401
    assert response.json()["status"] == 401 and response.json()["message"]


def test_created_then_existing(client, conversation_id):
    again = client.post(URL, json={"sellerId": "seller"}, headers=as_user("buyer"))
    assert again.status_code == 200
    assert again.json()["id"] == conversation_id
    assert again.json()["otherUserId"] == "seller"


@pytest.mark.parametrize("body", [{}, {"sellerId": " "}, {"sellerId": "buyer"}, {"sellerId": 5}])
def test_invalid_seller_is_400(client, body):
    response = client.post(URL, json=body, headers=as_user("buyer"))
    assert response.status_code == 400
    assert set(response.json()) == {"status", "message"}


@pytest.fixture
def keycloak(monkeypatch):
    """Vérification activée, avec une réponse Keycloak choisie par le test."""

    def answer(result):
        async def is_seller(_):
            if isinstance(result, Exception):
                raise result
            return result

        monkeypatch.setattr(service, "settings", Settings(keycloak_enabled=True))
        monkeypatch.setattr(service.keycloak, "is_seller", is_seller)

    return answer


def test_not_a_seller_is_404(client, keycloak):
    keycloak(False)
    assert client.post(URL, json={"sellerId": "x"}, headers=as_user("buyer")).status_code == 404


def test_keycloak_down_only_blocks_creation(client, conversation_id, keycloak):
    keycloak(ServiceUnavailableError("Keycloak"))
    assert client.post(URL, json={"sellerId": "x"}, headers=as_user("buyer")).status_code == 503
    assert client.post(URL, json={"sellerId": "seller"}, headers=as_user("buyer")).status_code == 200
    send(client, "buyer", conversation_id, "Bonjour")


def test_only_participants(client, conversation_id):
    for user, status in (("buyer", 200), ("seller", 200), ("intruder", 403)):
        assert client.get(f"{URL}/{conversation_id}/messages", headers=as_user(user)).status_code == status
    assert client.put(f"{URL}/{conversation_id}/read", headers=as_user("intruder")).status_code == 403
    assert client.get(f"{URL}/unknown/messages", headers=as_user("buyer")).status_code == 404
    assert client.put(f"{URL}/unknown/read", headers=as_user("buyer")).status_code == 404
    assert client.get(URL, headers=as_user("intruder")).json() == []


def test_history_is_paginated_newest_first(client, conversation_id):
    send(client, "buyer", conversation_id, "un", "deux", "trois")
    first = client.get(f"{URL}/{conversation_id}/messages?size=2", headers=as_user("seller")).json()
    assert [m["content"] for m in first["items"]] == ["trois", "deux"]
    rest = client.get(
        f"{URL}/{conversation_id}/messages", params={"size": 2, "before": first["nextBefore"]}, headers=as_user("seller")
    ).json()
    assert [m["content"] for m in rest["items"]] == ["un"]
    assert rest["nextBefore"] is None


def test_unread_count_and_sort(client, conversation_id):
    other = client.post(URL, json={"sellerId": "seller"}, headers=as_user("buyer2")).json()["id"]
    send(client, "buyer", conversation_id, "un", "deux")

    first, second = client.get(URL, headers=as_user("seller")).json()
    assert (first["id"], first["unreadCount"], first["lastMessage"]["preview"]) == (conversation_id, 2, "deux")
    assert (second["id"], second["lastMessage"]) == (other, None)
    assert client.get(URL, headers=as_user("buyer")).json()[0]["unreadCount"] == 0

    assert client.put(f"{URL}/{conversation_id}/read", headers=as_user("seller")).status_code == 204
    assert client.get(URL, headers=as_user("seller")).json()[0]["unreadCount"] == 0
    history = client.get(f"{URL}/{conversation_id}/messages", headers=as_user("buyer")).json()["items"]
    assert {m["status"] for m in history} == {"READ"}
