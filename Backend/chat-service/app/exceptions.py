"""Erreurs métier et leur traduction en { status, message }."""
import logging

from fastapi import FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from starlette.exceptions import HTTPException

from app.database import DATABASE_DOWN

logger = logging.getLogger("uvicorn.error")

DATABASE_DOWN_MESSAGE = "La base de données est indisponible"


class ApiError(Exception):
    def __init__(self, status: int, message: str):
        super().__init__(message)
        self.status = status
        self.message = message


class BadRequestError(ApiError):
    def __init__(self, message: str):
        super().__init__(400, message)


class ForbiddenError(ApiError):
    def __init__(self, message: str = "Vous ne participez pas à cette conversation"):
        super().__init__(403, message)


class NotFoundError(ApiError):
    def __init__(self, message: str):
        super().__init__(404, message)


class ServiceUnavailableError(ApiError):
    def __init__(self, service: str):
        super().__init__(503, f"{service} est indisponible")


def _body(status: int, message: str) -> JSONResponse:
    return JSONResponse({"status": status, "message": message}, status_code=status)


async def _api_error(_: Request, error: ApiError) -> JSONResponse:
    return _body(error.status, error.message)


async def _http_error(_: Request, error: HTTPException) -> JSONResponse:
    return _body(error.status_code, str(error.detail))


async def _validation_error(_: Request, error: RequestValidationError) -> JSONResponse:
    fields = "; ".join(f"{'.'.join(map(str, e['loc'][1:])) or 'body'}: {e['msg']}" for e in error.errors())
    return _body(400, f"Requête invalide ({fields})")


async def _database_down(_: Request, error: Exception) -> JSONResponse:
    logger.error("Base de données indisponible : %s", error)
    return _body(503, DATABASE_DOWN_MESSAGE)


async def _unexpected(_: Request, __: Exception) -> JSONResponse:
    return _body(500, "Erreur inattendue")


def register_exception_handlers(app: FastAPI) -> None:
    app.add_exception_handler(ApiError, _api_error)
    app.add_exception_handler(HTTPException, _http_error)
    app.add_exception_handler(RequestValidationError, _validation_error)
    for error in DATABASE_DOWN:
        app.add_exception_handler(error, _database_down)
    app.add_exception_handler(Exception, _unexpected)
