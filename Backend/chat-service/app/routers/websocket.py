"""WebSocket /ws/chat : messages, accusés de réception et de lecture en temps réel."""
import json
import logging
from typing import Any

from fastapi import APIRouter, WebSocket, WebSocketDisconnect

from app import service
from app.connection_manager import manager
from app.current_user import user_from_headers
from app.database import DATABASE_DOWN, SessionLocal
from app.exceptions import DATABASE_DOWN_MESSAGE, ApiError, BadRequestError
from app.models import MessageStatus
from app.schemas import MessageResponse

logger = logging.getLogger("uvicorn.error")
router = APIRouter()

UNAUTHENTICATED = 4401


@router.websocket("/ws/chat")
async def chat(socket: WebSocket) -> None:
    # Accepter d'abord : une socket refusée avant l'ouverture ne transmet pas de code de fermeture au client
    await socket.accept()
    user = user_from_headers(socket.headers)
    if user is None:
        await socket.close(UNAUTHENTICATED, "X-User-Id manquant")
        return

    manager.add(user.id, socket)
    try:
        await _deliver_pending(user.id)
        while True:
            frame = await socket.receive()
            if frame["type"] == "websocket.disconnect":
                break
            await _handle(socket, user.id, frame.get("text") or "")
    except (WebSocketDisconnect, RuntimeError):
        pass  # le client est parti pendant un envoi
    finally:
        manager.remove(user.id, socket)


async def _handle(socket: WebSocket, user_id: str, text: str) -> None:
    """Traite une trame. Un échec répond « error » sans fermer la socket."""
    frame: dict[str, Any] = {}
    try:
        frame = _parse(text)
        match frame.get("type"):
            case "message":
                await _on_message(socket, user_id, frame)
            case "read":
                await _on_read(user_id, _required_text(frame, "conversationId"))
            case "ping":
                await socket.send_json({"type": "pong"})
            case _:
                raise BadRequestError("Type de trame inconnu")
    except ApiError as error:
        await _send_error(socket, frame, error.status, error.message)
    except DATABASE_DOWN as error:
        logger.error("Base de données indisponible : %s", error)
        await _send_error(socket, frame, 503, f"{DATABASE_DOWN_MESSAGE} : action non enregistrée")
    except (WebSocketDisconnect, RuntimeError):
        raise
    except Exception:
        logger.exception("Erreur inattendue sur une trame WebSocket")
        await _send_error(socket, frame, 500, "Erreur inattendue")


async def _on_message(socket: WebSocket, user_id: str, frame: dict[str, Any]) -> None:
    conversation_id = _required_text(frame, "conversationId")
    content = _required_text(frame, "content")
    async with SessionLocal() as session:
        message, conversation = await service.send_message(session, conversation_id, user_id, content)

    payload = MessageResponse.model_validate(message).model_dump(mode="json", by_alias=True)
    # À partir d'ici le message est enregistré : plus aucun échec ne doit être signalé à l'expéditeur
    await manager.send(user_id, {"type": "message", "message": payload}, exclude=socket)
    try:
        await socket.send_json({"type": "ack", "message": payload, **_client_id(frame)})
    finally:
        await _push_to_recipient(conversation.other_participant(user_id), user_id, payload)


async def _push_to_recipient(recipient_id: str, sender_id: str, payload: dict[str, Any]) -> None:
    if not await manager.send(recipient_id, {"type": "message", "message": payload}):
        return  # hors ligne : le message attend dans l'historique
    try:
        async with SessionLocal() as session:
            changed = await service.mark_delivered(session, [payload["id"]])
    except DATABASE_DOWN as error:
        logger.error("Statut DELIVERED non enregistré : %s", error)
        return  # sera rattrapé à la prochaine connexion du destinataire
    if changed:
        await _notify_delivered(sender_id, payload["id"])


async def _on_read(user_id: str, conversation_id: str) -> None:
    async with SessionLocal() as session:
        conversation = await service.mark_read(session, conversation_id, user_id)
    await manager.send(
        conversation.other_participant(user_id), {"type": "read", "conversationId": conversation_id}
    )


async def _deliver_pending(user_id: str) -> None:
    try:
        async with SessionLocal() as session:
            pending = await service.deliver_pending(session, user_id)
    except DATABASE_DOWN as error:
        logger.error("Messages en attente non marqués DELIVERED : %s", error)
        return
    for message_id, sender_id in pending:
        await _notify_delivered(sender_id, message_id)


async def _notify_delivered(sender_id: str, message_id: str) -> None:
    await manager.send(
        sender_id, {"type": "status", "messageId": message_id, "status": MessageStatus.DELIVERED.value}
    )


def _parse(text: str) -> dict[str, Any]:
    try:
        frame = json.loads(text)
    except ValueError as error:
        raise BadRequestError("Trame JSON invalide") from error
    if not isinstance(frame, dict):
        raise BadRequestError("Trame JSON invalide")
    return frame


def _required_text(frame: dict[str, Any], name: str) -> str:
    value = frame.get(name)
    if not isinstance(value, str) or not value:
        raise BadRequestError(f"{name} est obligatoire")
    return value


def _client_id(frame: dict[str, Any]) -> dict[str, Any]:
    """Référence facultative choisie par le client, renvoyée telle quelle pour associer la réponse à son envoi."""
    return {"clientId": frame["clientId"]} if isinstance(frame.get("clientId"), str) else {}


async def _send_error(socket: WebSocket, frame: dict[str, Any], code: int, message: str) -> None:
    await socket.send_json({"type": "error", "code": code, "message": message, **_client_id(frame)})
