"""Tables. Les utilisateurs sont désignés par leur identifiant Keycloak, sans clé étrangère."""
import uuid
from datetime import datetime, timezone
from enum import Enum

from sqlalchemy import DateTime, ForeignKey, Index, String, Text, UniqueConstraint
from sqlalchemy.dialects.mysql import DATETIME
from sqlalchemy.orm import Mapped, mapped_column

from app.database import Base

# Microsecondes conservées : l'historique est trié et paginé sur cette date
Timestamp = DateTime().with_variant(DATETIME(fsp=6), "mysql")
_UTF8 = {"mysql_charset": "utf8mb4", "mysql_engine": "InnoDB"}


def utcnow() -> datetime:
    """Date UTC sans fuseau, comme stockée en base."""
    return datetime.now(timezone.utc).replace(tzinfo=None)


def new_id() -> str:
    return str(uuid.uuid4())


class MessageStatus(str, Enum):
    SENT = "SENT"
    DELIVERED = "DELIVERED"
    READ = "READ"


class Conversation(Base):
    __tablename__ = "conversations"
    __table_args__ = (
        UniqueConstraint("buyer_id", "seller_id", name="uk_conversation_buyer_seller"),
        Index("idx_conversation_buyer", "buyer_id"),
        Index("idx_conversation_seller", "seller_id"),
        _UTF8,
    )

    id: Mapped[str] = mapped_column(String(36), primary_key=True, default=new_id)
    buyer_id: Mapped[str] = mapped_column(String(64))
    seller_id: Mapped[str] = mapped_column(String(64))
    created_at: Mapped[datetime] = mapped_column(Timestamp, default=utcnow)
    last_message_at: Mapped[datetime | None] = mapped_column(Timestamp)
    unread_count_buyer: Mapped[int] = mapped_column(default=0)
    unread_count_seller: Mapped[int] = mapped_column(default=0)

    def has_participant(self, user_id: str) -> bool:
        return user_id in (self.buyer_id, self.seller_id)

    def other_participant(self, user_id: str) -> str:
        return self.seller_id if user_id == self.buyer_id else self.buyer_id

    def unread_count(self, user_id: str) -> int:
        return self.unread_count_buyer if user_id == self.buyer_id else self.unread_count_seller


class Message(Base):
    __tablename__ = "messages"
    __table_args__ = (Index("idx_message_conversation_sent", "conversation_id", "sent_at"), _UTF8)

    id: Mapped[str] = mapped_column(String(36), primary_key=True, default=new_id)
    conversation_id: Mapped[str] = mapped_column(ForeignKey("conversations.id"))
    sender_id: Mapped[str] = mapped_column(String(64))
    content: Mapped[str] = mapped_column(Text)
    sent_at: Mapped[datetime] = mapped_column(Timestamp)
    status: Mapped[str] = mapped_column(String(10), default=MessageStatus.SENT.value)
