"""Android API contract smoke tests using Python stdlib (no emulator needed).
Run against a live local/staging backend:
  API_BASE_URL=http://localhost/skillsharex_backend pytest testing/mobile/tests/test_mobile_api_contract.py
"""

from __future__ import annotations

import json
import urllib.error
import urllib.parse
import urllib.request

import pytest


def _req(url: str, data: dict | None = None, method: str = "GET", timeout: int = 8) -> tuple[int, dict]:
    encoded = None
    headers = {"Accept": "application/json"}
    if data is not None:
        encoded = urllib.parse.urlencode(data).encode("utf-8")
        headers["Content-Type"] = "application/x-www-form-urlencoded"
    req = urllib.request.Request(url, data=encoded, headers=headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=timeout) as resp:
            return resp.status, json.loads(resp.read().decode("utf-8", errors="replace"))
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8", errors="replace")
        try:
            return e.code, json.loads(raw)
        except json.JSONDecodeError:
            return e.code, {"raw": raw[:300]}


def _backend_reachable(base_url: str) -> bool:
    try:
        urllib.request.urlopen(f"{base_url}/api/sessions/get_sessions.php", timeout=3)
        return True
    except Exception:
        return False


@pytest.fixture()
def live_api(mobile_cfg) -> str:
    if not _backend_reachable(mobile_cfg.api_base_url):
        pytest.skip(f"Local staging backend not reachable at {mobile_cfg.api_base_url}")
    return mobile_cfg.api_base_url


@pytest.mark.api_contract
def test_login_empty_payload_returns_error(live_api: str):
    """MOB-047/048: login.php rejects empty email & password cleanly."""
    code, body = _req(f"{live_api}/api/auth/login.php", {"email": "", "password": ""}, method="POST")
    assert code in (200, 400)
    assert body.get("status") == "error" or body.get("success") is False


@pytest.mark.api_contract
def test_register_rejects_short_password(live_api: str):
    """MOB-027: register.php rejects passwords shorter than 6 characters."""
    code, body = _req(
        f"{live_api}/api/auth/register.php",
        {"full_name": "QA Test", "email": "qa.short@example.test", "password": "123", "phone": "9000000001"},
        method="POST",
    )
    assert code in (200, 400)
    assert body.get("success") is False


@pytest.mark.api_contract
def test_online_mentors_endpoint_shape(live_api: str):
    """MOB-073: online_mentors.php returns valid JSON envelope."""
    code, body = _req(f"{live_api}/api/dashboard/online_mentors.php")
    assert code == 200
    assert isinstance(body, dict)


@pytest.mark.api_contract
def test_community_feed_clamps_limit(live_api: str):
    """MOB-170: feed.php responds cleanly with limit=999999."""
    code, body = _req(f"{live_api}/api/community/feed.php?user_id=0&limit=999999&offset=-5")
    assert code == 200
    assert "feed_posts" in body and len(body["feed_posts"]) <= 50


@pytest.mark.api_contract
def test_sessions_endpoint_valid_json(live_api: str):
    """MOB-236: get_sessions.php returns valid JSON with status field."""
    code, body = _req(f"{live_api}/api/sessions/get_sessions.php")
    assert code == 200
    assert "status" in body
