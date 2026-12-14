#!/usr/bin/env python3
"""Lightweight Alertmanager -> Devin Oncall webhook relay.

Adds the X-Webhook-Secret header required by Devin incoming webhooks and keeps
an in-memory ring buffer of recent deliveries at GET /events for inspection.
"""

from collections import deque
from datetime import datetime, timezone
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import json
import os
import urllib.error
import urllib.request

DEVIN_WEBHOOK_URL = os.environ.get("DEVIN_WEBHOOK_URL", "").strip()
DEVIN_WEBHOOK_SECRET = os.environ.get("DEVIN_WEBHOOK_SECRET", "").strip()
FORWARD_RESOLVED = os.environ.get("FORWARD_RESOLVED", "false").lower() == "true"
MAX_BODY_BYTES = 1_048_576  # 1 MiB

EVENTS = deque(maxlen=50)


class RelayHandler(BaseHTTPRequestHandler):
    timeout = 10
    def _send_json(self, status: int, body: dict) -> None:
        encoded = json.dumps(body).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(encoded)))
        self.end_headers()
        self.wfile.write(encoded)

    def do_GET(self) -> None:
        if self.path == "/health":
            self._send_json(
                200,
                {
                    "status": "ok",
                    "webhook_configured": bool(DEVIN_WEBHOOK_URL and DEVIN_WEBHOOK_SECRET),
                },
            )
            return
        if self.path == "/events":
            self._send_json(200, {"events": list(EVENTS)})
            return
        self._send_json(404, {"error": "not found"})

    def do_POST(self) -> None:
        if self.path != "/alertmanager":
            self._send_json(404, {"error": "not found"})
            return

        try:
            length = int(self.headers.get("Content-Length", "0"))
        except ValueError:
            self._send_json(400, {"error": "invalid Content-Length"})
            return
        if length < 0:
            self._send_json(400, {"error": "negative Content-Length"})
            return
        if length > MAX_BODY_BYTES:
            self._send_json(413, {"error": f"payload exceeds {MAX_BODY_BYTES} bytes"})
            return
        raw_body = self.rfile.read(length)
        try:
            payload = json.loads(raw_body.decode("utf-8"))
        except Exception as exc:
            self._send_json(400, {"error": f"invalid json: {exc}"})
            return

        alerts = payload.get("alerts", [])
        alert_summary = [
            {
                "alertname": a.get("labels", {}).get("alertname"),
                "status": a.get("status"),
                "severity": a.get("labels", {}).get("severity"),
            }
            for a in alerts
        ]
        record = {
            "timestamp": datetime.now(timezone.utc).isoformat(),
            "status": payload.get("status"),
            "alerts": alert_summary,
            "forwarded": False,
            "devin_status": None,
            "detail": "",
        }

        if payload.get("status") == "resolved" and not FORWARD_RESOLVED:
            record["detail"] = "skipped resolved notification (FORWARD_RESOLVED=false)"
            EVENTS.appendleft(record)
            print(f"[relay] {record}", flush=True)
            self._send_json(200, {"status": "skipped_resolved"})
            return

        if not DEVIN_WEBHOOK_URL or not DEVIN_WEBHOOK_SECRET:
            record["detail"] = "DEVIN_WEBHOOK_URL or DEVIN_WEBHOOK_SECRET not configured"
            EVENTS.appendleft(record)
            print(f"[relay] {record}", flush=True)
            self._send_json(202, {"status": "logged_only", "detail": record["detail"]})
            return

        req = urllib.request.Request(
            DEVIN_WEBHOOK_URL,
            data=raw_body,
            method="POST",
            headers={
                "Content-Type": "application/json",
                "X-Webhook-Secret": DEVIN_WEBHOOK_SECRET,
            },
        )
        try:
            with urllib.request.urlopen(req, timeout=15) as resp:
                resp_body = resp.read().decode("utf-8", errors="replace")[:500]
                record["forwarded"] = True
                record["devin_status"] = resp.status
                record["detail"] = resp_body
                EVENTS.appendleft(record)
                print(f"[relay] forwarded -> HTTP {resp.status}: {alert_summary}", flush=True)
                self._send_json(200, {"status": "forwarded", "devin_status": resp.status})
        except urllib.error.HTTPError as exc:
            err_body = exc.read().decode("utf-8", errors="replace")[:500]
            record["devin_status"] = exc.code
            record["detail"] = err_body
            EVENTS.appendleft(record)
            print(f"[relay] Devin HTTP error {exc.code}: {err_body}", flush=True)
            self._send_json(502, {"status": "upstream_error", "devin_status": exc.code})
        except Exception as exc:
            record["detail"] = str(exc)
            EVENTS.appendleft(record)
            print(f"[relay] error forwarding: {exc}", flush=True)
            self._send_json(502, {"status": "error", "detail": str(exc)})


if __name__ == "__main__":
    server = ThreadingHTTPServer(("0.0.0.0", 8088), RelayHandler)
    print("[relay] listening on :8088", flush=True)
    server.serve_forever()
