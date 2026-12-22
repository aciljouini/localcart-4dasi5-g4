"""Faux MS3 (order-service) pour tester l'appel synchrone de MS6 sans le vrai MS3.
Lancer :  python fake-ms3-ms2.py      (écoute sur http://localhost:8083)

GET /orders/verify?customerId=C1&productId=P1
    -> {"hasPurchased": true, "orderId": 1, "sellerId": "S1"}  ou  {"hasPurchased": false}
(même réponse que le vrai MS3). À ne pas lancer en même temps que le vrai MS3 (même port 8083).
Achats simulés : C1 et C2 ont acheté P1. Tout le reste -> false.
"""
from http.server import BaseHTTPRequestHandler, HTTPServer
from urllib.parse import urlparse, parse_qs

PURCHASES = {("C1", "P1"), ("C2", "P1")}


class Handler(BaseHTTPRequestHandler):
    def _reply(self, code, body=b""):
        self.send_response(code)
        self.send_header("Content-Type", "application/json")
        self.end_headers()
        self.wfile.write(body)

    def do_GET(self):
        url = urlparse(self.path)
        if url.path != "/orders/verify":
            return self._reply(404)
        q = parse_qs(url.query)
        key = (q.get("customerId", [""])[0], q.get("productId", [""])[0])
        ok = key in PURCHASES
        print(f"[MS3] verify {key} -> {ok}", flush=True)
        body = b'{"hasPurchased": true, "orderId": 1, "sellerId": "S1"}' if ok else b'{"hasPurchased": false}'
        self._reply(200, body)

    def log_message(self, *args):
        pass


if __name__ == "__main__":
    print("Faux MS3 sur http://localhost:8083/orders/verify", flush=True)
    HTTPServer(("0.0.0.0", 8083), Handler).serve_forever()
