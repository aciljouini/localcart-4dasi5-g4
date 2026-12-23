import pytest
from sqlalchemy.exc import OperationalError
from starlette.websockets import WebSocketDisconnect

from app import service
from tests.conftest import as_user


def connect(client, user: str):
    return client.websocket_connect("/ws/chat", headers=as_user(user))


def message(conversation_id: str, content: str = "Bonjour") -> dict:
    return {"type": "message", "conversationId": conversation_id, "content": content, "clientId": "c1"}


def test_missing_user_closes_with_4401(client):
    with client.websocket_connect("/ws/chat") as socket:
        with pytest.raises(WebSocketDisconnect) as closed:
            socket.receive_json()
    assert closed.value.code == 4401


def test_message_delivered_then_read(client, conversation_id):
    with connect(client, "buyer") as buyer, connect(client, "seller") as seller:
        buyer.send_json(message(conversation_id))
        ack = buyer.receive_json()
        assert (ack["type"], ack["clientId"], ack["message"]["status"]) == ("ack", "c1", "SENT")
        assert seller.receive_json() == {"type": "message", "message": ack["message"]}
        assert buyer.receive_json() == {"type": "status", "messageId": ack["message"]["id"], "status": "DELIVERED"}

        seller.send_json({"type": "read", "conversationId": conversation_id})
        assert buyer.receive_json() == {"type": "read", "conversationId": conversation_id}


def test_offline_recipient_gets_delivered_on_connection(client, conversation_id):
    with connect(client, "buyer") as buyer:
        buyer.send_json(message(conversation_id))
        message_id = buyer.receive_json()["message"]["id"]
        with connect(client, "seller"):
            assert buyer.receive_json() == {"type": "status", "messageId": message_id, "status": "DELIVERED"}


def test_every_tab_receives_the_message(client, conversation_id):
    with connect(client, "seller") as one, connect(client, "seller") as two, connect(client, "buyer") as buyer:
        buyer.send_json(message(conversation_id))
        assert one.receive_json()["type"] == two.receive_json()["type"] == "message"


def test_errors_keep_the_socket_open(client, conversation_id):
    with connect(client, "intruder") as socket:
        for frame, code in (
            (message(conversation_id), 403),
            (message("unknown"), 404),
            (message(conversation_id, "x" * 2001), 400),
            (message(conversation_id, "  "), 400),
            ({"type": "nope"}, 400),
            ([], 400),
        ):
            socket.send_json(frame)
            error = socket.receive_json()
            assert (error["type"], error["code"]) == ("error", code)
        socket.send_text("{")
        assert socket.receive_json()["code"] == 400
        socket.send_json({"type": "ping"})
        assert socket.receive_json() == {"type": "pong"}


def test_database_down_is_reported_to_the_sender(client, conversation_id, monkeypatch):
    async def down(*_):
        raise OperationalError("INSERT", {}, Exception("MySQL server has gone away"))

    with connect(client, "buyer") as buyer:
        monkeypatch.setattr(service, "send_message", down)
        buyer.send_json(message(conversation_id))
        error = buyer.receive_json()
        assert (error["type"], error["code"], error["clientId"]) == ("error", 503, "c1")
