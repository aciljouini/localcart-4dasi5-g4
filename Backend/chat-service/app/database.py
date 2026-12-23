"""Moteur SQLAlchemy asynchrone, création de la base et des tables."""
from collections.abc import AsyncIterator

import aiomysql
from sqlalchemy.exc import InterfaceError, OperationalError
from sqlalchemy.exc import TimeoutError as PoolTimeoutError
from sqlalchemy.ext.asyncio import AsyncSession, async_sessionmaker, create_async_engine
from sqlalchemy.orm import DeclarativeBase

from app.config import settings

CONNECT_TIMEOUT = 3

# Erreurs qui signifient « base injoignable » : traduites en 503
DATABASE_DOWN = (OperationalError, InterfaceError, PoolTimeoutError, ConnectionError)


class Base(DeclarativeBase):
    pass


_url = settings.database_url
_is_mysql = _url.get_backend_name() == "mysql"

engine = create_async_engine(
    _url,
    **(
        {
            "pool_pre_ping": True,
            "pool_recycle": 1800,
            "pool_timeout": 5,
            "isolation_level": "READ COMMITTED",
            "connect_args": {"connect_timeout": CONNECT_TIMEOUT},
        }
        if _is_mysql
        else {}
    ),
)
SessionLocal = async_sessionmaker(engine, expire_on_commit=False)


async def init_db() -> None:
    """Crée la base si elle n'existe pas, puis les tables manquantes."""
    if _is_mysql:
        connection = await aiomysql.connect(
            host=settings.db_host,
            port=settings.db_port,
            user=settings.db_user,
            password=settings.db_password,
            connect_timeout=CONNECT_TIMEOUT,
        )
        try:
            async with connection.cursor() as cursor:
                name = settings.db_name.replace("`", "``")
                await cursor.execute("SHOW DATABASES LIKE %s", (settings.db_name,))
                if not await cursor.fetchone():
                    await cursor.execute(f"CREATE DATABASE IF NOT EXISTS `{name}` CHARACTER SET utf8mb4")
        finally:
            connection.close()
    async with engine.begin() as connection:
        await connection.run_sync(Base.metadata.create_all)


async def get_session() -> AsyncIterator[AsyncSession]:
    async with SessionLocal() as session:
        yield session
