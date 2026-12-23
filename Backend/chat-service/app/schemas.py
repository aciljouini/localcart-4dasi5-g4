"""Corps JSON (camelCase) échangés en REST et en WebSocket."""
from datetime import datetime
from typing import Annotated

from pydantic import BaseModel, ConfigDict, PlainSerializer
from pydantic.alias_generators import to_camel

from app.models import Conversation, Message, MessageStatus

PREVIEW_LENGTH = 100

# Toujours six décimales : le front compare ces dates comme du texte
UtcDate = Annotated[datetime, PlainSerializer(lambda d: d.strftime("%Y-%m-%dT%H:%M:%S.%fZ"), return_type=str)]


class ApiModel(BaseModel):
    model_config = ConfigDict(alias_generator=to_camel, populate_by_name=True, from_attributes=True)


class ErrorResponse(BaseModel):
    status: int
    message: str


class CreateConversationRequest(ApiModel):
    seller_id: str | None = None


class LastMessage(ApiModel):
    sender_id: str
    preview: str
    sent_at: UtcDate


class ConversationResponse(ApiModel):
    id: str
    buyer_id: str
    seller_id: str
    other_user_id: str
    created_at: UtcDate
    last_message_at: UtcDate | None
    unread_count: int
    last_message: LastMessage | None

    @classmethod
    def of(cls, conversation: Conversation, last: Message | None, user_id: str) -> "ConversationResponse":
        return cls(
            id=conversation.id,
            buyer_id=conversation.buyer_id,
            seller_id=conversation.seller_id,
            other_user_id=conversation.other_participant(user_id),
            created_at=conversation.created_at,
            last_message_at=conversation.last_message_at,
            unread_count=conversation.unread_count(user_id),
            last_message=last
            and LastMessage(sender_id=last.sender_id, preview=last.content[:PREVIEW_LENGTH], sent_at=last.sent_at),
        )


class MessageResponse(ApiModel):
    id: str
    conversation_id: str
    sender_id: str
    content: str
    sent_at: UtcDate
    status: MessageStatus


class MessagePage(ApiModel):
    items: list[MessageResponse]
    # Valeur à passer dans ?before= pour la page suivante ; null à la fin de l'historique
    next_before: UtcDate | None
