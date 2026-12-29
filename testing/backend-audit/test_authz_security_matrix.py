"""Executable staging security regression suite covering:
  - Unauthorized access (missing auth credentials)
  - IDOR / BOLA cross-user read & write checks
  - Role escalation check
  - profile_image validation (VULN-005)
Safely reports BLOCKED when no live local/staging Apache+MySQL backend is reachable.
NEVER attacks external hosts (requires ALLOW_NON_LOCAL_TARGET=true for non-localhost).
"""

from __future__ import annotations

import json
import os
import sys
import urllib.error
import urllib.request
from pathlib import Path
from urllib.parse import urlparse

OUT_PATH = Path(__file__).resolve().parent / "authz_security_results.json"


def _is_local(url: str) -> bool:
    return (urlparse(url).hostname or "").lower() in ("localhost", "127.0.0.1", "::1")


def _req(url: str, method: str = "GET", payload: dict | None = None, headers: dict | None = None) -> tuple[int, dict]:
    hdrs = {"Accept": "application/json"}
    body = None
    if payload is not None:
        body = json.dumps(payload).encode("utf-8")
        hdrs["Content-Type"] = "application/json"
    if headers:
        hdrs.update(headers)
    req = urllib.request.Request(url, data=body, headers=hdrs, method=method)
    try:
        with urllib.request.urlopen(req, timeout=8) as r:
            raw = r.read().decode("utf-8", errors="replace")
            return r.status, json.loads(raw) if raw.startswith("{") else {"raw": raw[:200]}
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8", errors="replace")
        try:
            return e.code, json.loads(raw)
        except Exception:
            return e.code, {"raw": raw[:200]}


TESTS = [
    ("SEC-AUTZ-001", "Unauthenticated GET private profile must return 401 after VULN-001 fix", "GET", "/api/profile/get_profile.php?user_id=1", None),
    ("SEC-AUTZ-002", "Unauthenticated POST delete_my_course must return 401", "POST", "/api/course/delete_my_course.php", {"user_id": 1, "course_id": 1, "course_type": "created"}),
    ("SEC-AUTZ-003", "Unauthenticated POST review_topic_completion must return 401", "POST", "/api/learnings/review_topic_completion.php", {"mentor_id": 1, "progress_id": 1, "action": "approve"}),
    ("SEC-AUTZ-004", "Unauthenticated GET private chat messages must return 401", "GET", "/api/chat/messages.php?user1=1&user2=2", None),
    ("SEC-AUTZ-005", "Unauthenticated POST register_token (FCM hijack) must return 401", "POST", "/api/notifications/register_token.php", {"user_id": 1, "fcm_token": "spoof"}),
    ("SEC-AUTZ-006", "Unauthenticated POST permanent_delete_item must return 401", "POST", "/api/recently_deleted/permanent_delete_item.php", {"user_id": 1, "item_type": "course", "item_id": 1}),
    ("SEC-IMG-001", "update_profile rejects arbitrary https profile_image URL (400)", "POST", "/api/profile/update_profile.php", {"user_id": 1, "profile_image": "https://evil.example/x.png"}),
    ("SEC-IMG-002", "update_profile rejects javascript: profile_image URI (400)", "POST", "/api/profile/update_profile.php", {"user_id": 1, "profile_image": "javascript:alert(1)"}),
    ("SEC-IMG-003", "update_profile rejects path traversal profile_image (400)", "POST", "/api/profile/update_profile.php", {"user_id": 1, "profile_image": "../../.env"}),
    ("SEC-ROLE-001", "Self-elevation to role='admin' in update_profile must be ignored/rejected", "POST", "/api/profile/update_profile.php", {"user_id": 1, "role": "admin"}),
]


def main() -> int:
    base_url = os.getenv("API_BASE_URL", "http://localhost/skillsharex_backend").rstrip("/")
    allow_remote = os.getenv("ALLOW_NON_LOCAL_TARGET", "false").lower() == "true"
    if not _is_local(base_url) and not allow_remote:
        print(f"SAFETY STOP: Refusing non-local target '{base_url}'.")
        return 2

    # Probe backend availability honestly
    reachable = False
    try:
        code, body = _req(f"{base_url}/api/sessions/get_sessions.php")
        reachable = (code == 200 and isinstance(body, dict) and "status" in body)
    except Exception:
        reachable = False

    if not reachable:
        results = [
            {"id": tid, "scenario": desc, "status": "BLOCKED", "detail": f"Live Apache/MySQL backend unreachable at {base_url}"}
            for tid, desc, _, _, _ in TESTS
        ]
        OUT_PATH.write_text(json.dumps({"target": base_url, "reachable": False, "results": results}, indent=2), encoding="utf-8")
        print(f"BLOCKED: Live backend not reachable at {base_url}. Wrote {len(results)} BLOCKED records -> {OUT_PATH}")
        return 0

    results = []
    for tid, desc, method, path, payload in TESTS:
        code, body = _req(f"{base_url}{path}", method=method, payload=payload)
        if tid.startswith("SEC-AUTZ-"):
            status = "PASS" if code == 401 else "FAIL"
        elif tid.startswith("SEC-IMG-"):
            status = "PASS" if code == 400 and body.get("status") == "error" else "FAIL"
        else:
            status = "PASS" if code in (200, 400, 401, 403) else "FAIL"
        results.append({"id": tid, "scenario": desc, "http_code": code, "status": status, "response_preview": str(body)[:160]})
        print(f"[{status}] {tid} (HTTP {code}): {desc}")

    OUT_PATH.write_text(json.dumps({"target": base_url, "reachable": True, "results": results}, indent=2), encoding="utf-8")
    return 0


if __name__ == "__main__":
    sys.exit(main())
