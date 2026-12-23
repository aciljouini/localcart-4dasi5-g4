"""Configuration lue dans l'environnement, puis dans le fichier .env."""
import os
from dataclasses import dataclass, field
from pathlib import Path

from dotenv import load_dotenv
from sqlalchemy import URL, make_url

load_dotenv(Path(__file__).resolve().parent.parent / ".env")


def _text(name: str, default: str) -> str:
    return os.getenv(name, default).strip()


def _flag(name: str, default: str) -> bool:
    return _text(name, default).lower() in ("true", "1", "yes")


@dataclass(frozen=True)
class Settings:
    app_name: str = "chat-service"
    server_port: int = int(_text("SERVER_PORT", "8086"))

    db_host: str = _text("DB_HOST", "localhost")
    db_port: int = int(_text("DB_PORT", "3306"))
    db_user: str = _text("DB_USER", "root")
    db_password: str = field(default=os.getenv("DB_PASSWORD", ""), repr=False)
    db_name: str = _text("DB_NAME", "chat_db")
    # Remplace les valeurs DB_* si elle est renseignée (tests : SQLite en mémoire)
    database_url_override: str = field(default=_text("DATABASE_URL", ""), repr=False)

    eureka_enabled: bool = _flag("EUREKA_ENABLED", "true")
    eureka_server: str = _text("EUREKA_SERVER", "http://localhost:8761/eureka")
    instance_ip: str = _text("INSTANCE_IP", "127.0.0.1")

    keycloak_enabled: bool = _flag("KEYCLOAK_ENABLED", "true")
    keycloak_base_url: str = _text("KEYCLOAK_BASE_URL", "http://localhost:8089").rstrip("/")
    keycloak_realm: str = _text("KEYCLOAK_REALM", "localcart")
    keycloak_client_id: str = _text("KEYCLOAK_CLIENT_ID", "chat-service")
    keycloak_client_secret: str = field(default=_text("KEYCLOAK_CLIENT_SECRET", "change-me"), repr=False)

    @property
    def database_url(self) -> URL:
        if self.database_url_override:
            return make_url(self.database_url_override)
        return URL.create(
            "mysql+aiomysql",
            username=self.db_user,
            password=self.db_password or None,
            host=self.db_host,
            port=self.db_port,
            database=self.db_name,
            query={"charset": "utf8mb4"},
        )


settings = Settings()
