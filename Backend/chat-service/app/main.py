"""chat-service (MSC) : messagerie temps réel entre acheteurs et vendeurs."""
import asyncio
import logging
import re
from contextlib import asynccontextmanager

from fastapi import FastAPI

from app import eureka
from app.config import settings
from app.database import engine, init_db
from app.exceptions import register_exception_handlers
from app.routers import conversations, websocket

logger = logging.getLogger("uvicorn.error")

DB_RETRY_SECONDS = 5


class HideAccessToken(logging.Filter):
    """La Gateway transmet ?access_token=<JWT> : uvicorn l'écrirait en clair dans ses logs."""

    _token = re.compile(r"(access_token=)[^&\s\"]+")

    def filter(self, record: logging.LogRecord) -> bool:
        if isinstance(record.args, tuple):
            record.args = tuple(self._token.sub(r"\1***", a) if isinstance(a, str) else a for a in record.args)
        return True


for name in ("uvicorn.error", "uvicorn.access"):
    logging.getLogger(name).addFilter(HideAccessToken())


async def _prepare_database() -> None:
    """Le service démarre même si MySQL est arrêté, et crée les tables dès qu'il répond."""
    while True:
        try:
            await init_db()
            logger.info("Base de données prête")
            return
        except Exception as error:
            logger.error("Base de données indisponible, nouvel essai dans %s s : %s", DB_RETRY_SECONDS, error)
            await asyncio.sleep(DB_RETRY_SECONDS)


@asynccontextmanager
async def lifespan(_: FastAPI):
    database = asyncio.create_task(_prepare_database())
    # Premier essai terminé avant d'accepter des requêtes, sauf si MySQL ne répond pas
    await asyncio.wait({database}, timeout=4)
    if settings.eureka_enabled:
        await eureka.register()
    yield
    database.cancel()
    if settings.eureka_enabled:
        await eureka.unregister()
    await engine.dispose()


app = FastAPI(title="LocalCart - chat-service", version="1.0.0", lifespan=lifespan)
register_exception_handlers(app)
app.include_router(conversations.router)
app.include_router(websocket.router)


@app.get("/health", tags=["Santé"])
async def health() -> dict[str, str]:
    return {"status": "UP"}
