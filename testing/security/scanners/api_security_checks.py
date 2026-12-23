"""Safe, non-destructive API security check runner for SkillShare X.
Targets localhost by default. Refuses external hosts unless ALLOW_NON_LOCAL_TARGET=true.
"""

from __future__ import annotations

import json
import os
import sys
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path
from urllib.parse import urlparse

REPORTS_DIR = Path(__file__).resolve().parents[1] / "reports"


def is_local(url: str) -> bool:
    return (urlparse(url).hostname or "").lower() in ("localhost", "127.0.0.1", "::1")


def request_raw(url: str, method: str = "GET", body: bytes | None = None, headers: dict | None = None):
    hdrs = {"Accept": "application/json"}
    if headers:
        hdrs.update(headers)
    req = urllib.request.Request(url, data=body, headers=hdrs, method=method)
    try:
        with urllib.request.urlopen(req, timeout=8) as resp:
            return resp.status, dict(resp.headers.items()), resp.read().decode("utf-8", errors="replace")
    except urllib.error.HTTPError as e:
        return e.code, dict(e.headers.items()), e.read().decode("utf-8", errors="replace")


def run_checks(base_url: str) -> dict:
    results = []
    # 1. Security headers check
    code, hdrs, _ = request_raw(f"{base_url}/api/sessions/get_sessions.php")
    lower_hdrs = {k.lower(): v for k, v in hdrs.items()}
    for h in ("x-content-type-options", "x-frame-options", "referrer-policy", "strict-transport-security"):
        results.append({
            "check": f"header_{h}",
            "status": "PASS" if h in lower_hdrs else "WARN",
            "detail": lower_hdrs.get(h, "Header missing (FIND-010)"),
        })

    # 2. Dotfile / secret exposure checks
    for path in (".env", ".git/config", "config/firebase-service-account.json", "config/gemini.local.php"):
        c, _, _ = request_raw(f"{base_url}/{path}")
        results.append({
            "check": f"dotfile_block_{path}",
            "status": "PASS" if c in (403, 404) else "FAIL",
            "detail": f"HTTP {c}",
        })

    # 3. GET rejected on POST-only login
    c, _, body = request_raw(f"{base_url}/api/auth/login.php", method="GET")
    results.append({
        "check": "login_rejects_get",
        "status": "PASS" if c == 405 or "Only POST" in body else "FAIL",
        "detail": f"HTTP {c}",
    })

    # 4. Feed limit clamping check
    c, _, body = request_raw(f"{base_url}/api/community/feed.php?user_id=0&limit=999999&offset=-10")
    try:
        parsed = json.loads(body)
        ok = len(parsed.get("feed_posts", [])) <= 50
    except json.JSONDecodeError:
        ok = False
    results.append({
        "check": "feed_limit_clamped",
        "status": "PASS" if c == 200 and ok else "FAIL",
        "detail": f"HTTP {c}, clamped={ok}",
    })

    return {"target": base_url, "total_checks": len(results), "results": results}


def main() -> int:
    base_url = os.getenv("API_BASE_URL", "http://localhost/skillsharex_backend").rstrip("/")
    allow_remote = os.getenv("ALLOW_NON_LOCAL_TARGET", "false").lower() == "true"
    if not is_local(base_url) and not allow_remote:
        print(f"SAFETY STOP: Refusing non-local target {base_url}. Set ALLOW_NON_LOCAL_TARGET=true for staging.")
        return 2
    try:
        request_raw(f"{base_url}/api/sessions/get_sessions.php")
    except Exception as exc:
        print(f"SKIP: Local staging API not reachable at {base_url} ({exc})")
        return 0
    report = run_checks(base_url)
    REPORTS_DIR.mkdir(parents=True, exist_ok=True)
    out = REPORTS_DIR / "api_security_checks.json"
    out.write_text(json.dumps(report, indent=2), encoding="utf-8")
    print(f"Completed {report['total_checks']} safe API security checks -> {out}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
