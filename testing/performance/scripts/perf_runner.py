"""Zero-dependency Python performance smoke probe & scenario validator for SkillShare X.
Safely skips when local staging API is unreachable; never fabricates latency results.
"""

from __future__ import annotations

import json
import os
import statistics
import sys
import time
import urllib.request
from pathlib import Path
from urllib.parse import urlparse

PERF_ROOT = Path(__file__).resolve().parents[1]
SCENARIOS_PATH = PERF_ROOT / "scenarios" / "scenarios.json"
REPORTS_DIR = PERF_ROOT / "reports"


def is_local(url: str) -> bool:
    return (urlparse(url).hostname or "").lower() in ("localhost", "127.0.0.1", "::1")


def main() -> int:
    data = json.loads(SCENARIOS_PATH.read_text(encoding="utf-8"))
    for p in data.get("profiles", []):
        script = PERF_ROOT / p["script"]
        if not script.exists():
            print(f"MISSING SCRIPT: {script}")
            return 1

    base_url = os.getenv("API_BASE_URL", "http://localhost/skillsharex_backend").rstrip("/")
    allow_remote = os.getenv("ALLOW_NON_LOCAL_TARGET", "false").lower() == "true"
    if not is_local(base_url) and not allow_remote:
        print(f"SAFETY STOP: Refusing non-local API_BASE_URL '{base_url}'.")
        return 2

    target = f"{base_url}/api/sessions/get_sessions.php"
    try:
        urllib.request.urlopen(target, timeout=3)
    except Exception as exc:
        print(f"SKIP: Staging API unreachable at {base_url} ({exc}). No runtime latency collected.")
        return 0

    samples_ms: list[float] = []
    errors = 0
    for _ in range(5):
        t0 = time.perf_counter()
        try:
            with urllib.request.urlopen(target, timeout=8) as r:
                r.read()
                if r.status != 200:
                    errors += 1
        except Exception:
            errors += 1
        samples_ms.append((time.perf_counter() - t0) * 1000.0)

    REPORTS_DIR.mkdir(parents=True, exist_ok=True)
    report = {
        "target": target,
        "requests": len(samples_ms),
        "errors": errors,
        "min_ms": round(min(samples_ms), 2),
        "median_ms": round(statistics.median(samples_ms), 2),
        "max_ms": round(max(samples_ms), 2),
        "note": "Low-load Python stdlib probe (1 sequential VU). Run k6 for concurrent VU testing.",
    }
    out = REPORTS_DIR / "python_smoke_perf.json"
    out.write_text(json.dumps(report, indent=2), encoding="utf-8")
    print(f"Wrote {out}: {report}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
