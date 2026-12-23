"""Enregistrement dans Eureka. Si le serveur est arrêté, la bibliothèque réessaie toutes les 30 s."""
import asyncio
import logging

import py_eureka_client.eureka_client as eureka_client

from app.config import settings

logger = logging.getLogger("uvicorn.error")


async def register() -> None:
    # Appels HTTP bloquants : exécutés hors de la boucle asyncio
    try:
        await asyncio.to_thread(
            eureka_client.init,
            eureka_server=settings.eureka_server,
            app_name=settings.app_name,
            instance_port=settings.server_port,
            instance_ip=settings.instance_ip,
            instance_host=settings.instance_ip,
            health_check_url="/health",
            should_discover=False,
        )
    except Exception:
        logger.exception("Enregistrement Eureka impossible")


async def unregister() -> None:
    try:
        await asyncio.to_thread(eureka_client.stop)
    except Exception:
        logger.exception("Désinscription Eureka impossible")
