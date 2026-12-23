"""Règles métier du chat. Chaque fonction qui écrit valide sa transaction."""
from datetime import datetime, timedelta

from sqlalchemy import and_, func, or_, select, update
from sqlalchemy.exc import IntegrityError
from sqlalchemy.ext.asyncio import AsyncSession

from app.config import settings
from app.exceptions import BadRequestError, ForbiddenError, NotFoundError
from app.keycloak_client import keycloak
from app.models import Conversation, Message, MessageStatus, utcnow

MAX_CONTENT_LENGTH = 2000
MAX_USER_ID_LENGTH = 64


async def start_conversation(session: AsyncSession, buyer_id: str, seller_id: str | None) -> tuple[Conversation, bool]:
    """Renvoie la conversation et True si elle vient d'être créée."""
    seller_id = (seller_id or "").strip()
    if not seller_id:
        raise BadRequestError("sellerId est obligatoire")
    if seller_id == buyer_id:
        raise BadRequestError("Vous ne pouvez pas démarrer une conversation avec vous-même")

    existing = await _find_between(session, buyer_id, seller_id)
    if existing:
        return existing, False  # sans Keycloak : une conversation existante reste accessible s'il est arrêté

    await session.rollback()  # libère la connexion pendant l'appel à Keycloak
    if len(seller_id) > MAX_USER_ID_LENGTH or (settings.keycloak_enabled and not await keycloak.is_seller(seller_id)):
        raise NotFoundError("Vendeur introuvable")

    conversation = Conversation(buyer_id=buyer_id, seller_id=seller_id)
    session.add(conversation)
    try:
        await session.commit()
    except IntegrityError:  # créée au même moment par une autre requête
        await session.rollback()
        existing = await _find_between(session, buyer_id, seller_id)
        if existing is None:
            raise
        return existing, False
    return conversation, True


async def _find_between(session: AsyncSession, buyer_id: str, seller_id: str) -> Conversation | None:
    return await session.scalar(
        select(Conversation).where(Conversation.buyer_id == buyer_id, Conversation.seller_id == seller_id)
    )


def _with_last_message():
    # sent_at est unique dans une conversation (voir send_message) : au plus un message correspond
    return select(Conversation, Message).outerjoin(
        Message,
        and_(Message.conversation_id == Conversation.id, Message.sent_at == Conversation.last_message_at),
    )


async def last_message(session: AsyncSession, conversation: Conversation) -> Message | None:
    row = (await session.execute(_with_last_message().where(Conversation.id == conversation.id))).first()
    return row[1] if row else None


async def list_conversations(session: AsyncSession, user_id: str) -> list[tuple[Conversation, Message | None]]:
    rows = await session.execute(
        _with_last_message()
        .where(or_(Conversation.buyer_id == user_id, Conversation.seller_id == user_id))
        .order_by(func.coalesce(Conversation.last_message_at, Conversation.created_at).desc())
    )
    return [(conversation, message) for conversation, message in rows]


async def get_conversation(
    session: AsyncSession, conversation_id: str, user_id: str, lock: bool = False
) -> Conversation:
    """404 si elle n'existe pas, 403 si l'utilisateur n'y participe pas."""
    query = select(Conversation).where(Conversation.id == conversation_id)
    conversation = await session.scalar(query.with_for_update() if lock else query)
    if conversation is None:
        raise NotFoundError("Conversation introuvable")
    if not conversation.has_participant(user_id):
        raise ForbiddenError()
    return conversation


async def get_history(
    session: AsyncSession, conversation_id: str, user_id: str, before: datetime | None, size: int
) -> tuple[list[Message], bool]:
    """Messages du plus récent au plus ancien, et True s'il en reste de plus anciens."""
    await get_conversation(session, conversation_id, user_id)
    query = select(Message).where(Message.conversation_id == conversation_id)
    if before is not None:
        query = query.where(Message.sent_at < before)
    messages = list(await session.scalars(query.order_by(Message.sent_at.desc()).limit(size + 1)))
    return messages[:size], len(messages) > size


async def send_message(
    session: AsyncSession, conversation_id: str, sender_id: str, content: str
) -> tuple[Message, Conversation]:
    if not content.strip():
        raise BadRequestError("Le message est vide")
    if len(content) > MAX_CONTENT_LENGTH:
        raise BadRequestError(f"Le message dépasse {MAX_CONTENT_LENGTH} caractères")

    # La ligne est verrouillée : compteur et date restent justes si les deux participants écrivent ensemble
    conversation = await get_conversation(session, conversation_id, sender_id, lock=True)
    sent_at = utcnow()
    if conversation.last_message_at and sent_at <= conversation.last_message_at:
        sent_at = conversation.last_message_at + timedelta(microseconds=1)

    message = Message(
        conversation_id=conversation.id, sender_id=sender_id, content=content, sent_at=sent_at
    )
    session.add(message)
    conversation.last_message_at = sent_at
    if sender_id == conversation.buyer_id:
        conversation.unread_count_seller += 1
    else:
        conversation.unread_count_buyer += 1
    await session.commit()
    return message, conversation


async def mark_read(session: AsyncSession, conversation_id: str, user_id: str) -> Conversation:
    conversation = await get_conversation(session, conversation_id, user_id, lock=True)
    await session.execute(
        update(Message)
        .where(
            Message.conversation_id == conversation_id,
            Message.sender_id != user_id,
            Message.status != MessageStatus.READ.value,
        )
        .values(status=MessageStatus.READ.value)
    )
    if user_id == conversation.buyer_id:
        conversation.unread_count_buyer = 0
    else:
        conversation.unread_count_seller = 0
    await session.commit()
    return conversation


async def mark_delivered(session: AsyncSession, message_ids: list[str]) -> bool:
    """SENT -> DELIVERED ; ne touche pas à un message déjà lu. True si au moins un message a changé."""
    result = await session.execute(
        update(Message)
        .where(Message.id.in_(message_ids), Message.status == MessageStatus.SENT.value)
        .values(status=MessageStatus.DELIVERED.value)
    )
    await session.commit()
    return result.rowcount > 0


async def deliver_pending(session: AsyncSession, user_id: str) -> list[tuple[str, str]]:
    """À la connexion : marque DELIVERED les messages reçus hors ligne et renvoie (id du message, expéditeur)."""
    rows = await session.execute(
        select(Message.id, Message.sender_id)
        .join(Conversation, Message.conversation_id == Conversation.id)
        .where(
            or_(Conversation.buyer_id == user_id, Conversation.seller_id == user_id),
            Message.sender_id != user_id,
            Message.status == MessageStatus.SENT.value,
        )
    )
    pending = [(message_id, sender_id) for message_id, sender_id in rows]
    if pending:
        await mark_delivered(session, [message_id for message_id, _ in pending])
    return pending
