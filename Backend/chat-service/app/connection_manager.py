"""Sockets ouvertes, en mémoire : le service doit donc tourner avec un seul processus."""
import asyncio
from typing import Any

from fastapi import WebSocket

SEND_TIMEOUT = 5


class ConnectionManager:
    def __init__(self) -> None:
        # Un utilisateur peut avoir plusieurs onglets
        self._sockets: dict[str, set[WebSocket]] = {}

    def add(self, user_id: str, socket: WebSocket) -> None:
        self._sockets.setdefault(user_id, set()).add(socket)

    def remove(self, user_id: str, socket: WebSocket) -> None:
        sockets = self._sockets.get(user_id)
        if sockets is not None:
            sockets.discard(socket)
            if not sockets:
                del self._sockets[user_id]

    async def send(self, user_id: str, payload: dict[str, Any], exclude: WebSocket | None = None) -> int:
        """Envoie à toutes les sockets de l'utilisateur et renvoie le nombre d'envois réussis."""
        targets = [s for s in self._sockets.get(user_id, ()) if s is not exclude]
        results = await asyncio.gather(*(self._send_one(user_id, s, payload) for s in targets))
        return sum(results)

    async def _send_one(self, user_id: str, socket: WebSocket, payload: dict[str, Any]) -> bool:
        try:
            await asyncio.wait_for(socket.send_json(payload), SEND_TIMEOUT)
            return True
        except Exception:  # socket fermée ou bloquée : elle ne compte plus comme connectée
            self.remove(user_id, socket)
            return False


manager = ConnectionManager()
