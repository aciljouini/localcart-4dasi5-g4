"""API REST /api/conversations."""
from datetime import datetime, timezone
from typing import Annotated

from fastapi import APIRouter, Depends, Query, Response
from sqlalchemy.ext.asyncio import AsyncSession

from app import service
from app.connection_manager import manager
from app.current_user import UserDep
from app.database import get_session
from app.schemas import (
    ConversationResponse,
    CreateConversationRequest,
    ErrorResponse,
    MessagePage,
    MessageResponse,
)

SessionDep = Annotated[AsyncSession, Depends(get_session)]


def _errors(*statuses: int) -> dict:
    return {status: {"model": ErrorResponse} for status in (400, 401, *statuses, 503)}


router = APIRouter(prefix="/api/conversations", tags=["Conversations"])


@router.post(
    "",
    response_model=ConversationResponse,
    status_code=201,
    responses={200: {"model": ConversationResponse, "description": "Conversation existante"}, **_errors(404)},
)
async def start_conversation(
    request: CreateConversationRequest, user: UserDep, session: SessionDep, response: Response
) -> ConversationResponse:
    """Démarre la conversation entre l'utilisateur courant (acheteur) et un vendeur, ou renvoie l'existante."""
    conversation, created = await service.start_conversation(session, user.id, request.seller_id)
    if not created:
        response.status_code = 200
    last = None if created else await service.last_message(session, conversation)
    return ConversationResponse.of(conversation, last, user.id)


@router.get("", response_model=list[ConversationResponse], responses=_errors())
async def list_conversations(user: UserDep, session: SessionDep) -> list[ConversationResponse]:
    """Mes conversations, la plus récemment active en premier."""
    return [ConversationResponse.of(c, last, user.id) for c, last in await service.list_conversations(session, user.id)]


@router.get("/{conversation_id}/messages", response_model=MessagePage, responses=_errors(403, 404))
async def get_messages(
    conversation_id: str,
    user: UserDep,
    session: SessionDep,
    before: Annotated[datetime | None, Query(description="Date ISO : messages strictement antérieurs")] = None,
    size: Annotated[int, Query(ge=1, le=100)] = 30,
) -> MessagePage:
    """Historique paginé, du plus récent au plus ancien."""
    if before is not None and before.tzinfo is not None:
        before = before.astimezone(timezone.utc).replace(tzinfo=None)
    messages, has_more = await service.get_history(session, conversation_id, user.id, before, size)
    return MessagePage(
        items=[MessageResponse.model_validate(m) for m in messages],
        next_before=messages[-1].sent_at if has_more else None,
    )


@router.put("/{conversation_id}/read", status_code=204, responses=_errors(403, 404))
async def mark_read(conversation_id: str, user: UserDep, session: SessionDep) -> None:
    """Marque lus les messages reçus, remet mon compteur à zéro et prévient l'autre participant."""
    conversation = await service.mark_read(session, conversation_id, user.id)
    await manager.send(
        conversation.other_participant(user.id), {"type": "read", "conversationId": conversation.id}
    )
