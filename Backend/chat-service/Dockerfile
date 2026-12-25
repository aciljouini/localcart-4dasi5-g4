FROM python:3.10-slim
WORKDIR /app
COPY requirements.txt .
# cryptography : nécessaire pour se connecter à MySQL 8 avec un mot de passe
RUN pip install --no-cache-dir -r requirements.txt cryptography
COPY app ./app
# Un seul processus : les connexions WebSocket sont gardées en mémoire
CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8086"]
