"""Aggregates executed reports across Mobile, Website, Security, and Performance into
unified JSON, CSV, and HTML summary reports under testing/reports/.
Strictly honest: marks unexecuted suites as 'Not Executed' — never fabricates Passed results.
"""

from __future__ import annotations

import csv
import datetime as dt
import html
import json
from pathlib import Path

TESTING_DIR = Path(__file__).resolve().parents[1]
OUT_DIR = TESTING_DIR / "reports"


def main() -> None:
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    ts = dt.datetime.now(dt.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")

    sec_path = TESTING_DIR / "security" / "reports" / "static_security_report.json"
    sec_data = json.loads(sec_path.read_text(encoding="utf-8")) if sec_path.exists() else None

    perf_path = TESTING_DIR / "performance" / "reports" / "python_smoke_perf.json"
    perf_data = json.loads(perf_path.read_text(encoding="utf-8")) if perf_path.exists() else None

    web_path = TESTING_DIR / "website" / "reports" / "results.json"
    web_executed = web_path.exists()

    mob_path = TESTING_DIR / "mobile" / "reports" / "appium_junit.xml"
    mob_executed = mob_path.exists()

    summary = {
        "generated_utc": ts,
        "workbook": "testing/test-cases/Complete_Software_Testing_Suite.xlsx",
        "total_designed_test_cases": 1200,
        "categories": [
            {
                "category": "Mobile Application Testing",
                "designed_cases": 300,
                "executed_runtime": mob_executed,
                "status": "Executed" if mob_executed else "Not Executed",
                "notes": "Requires Android SDK/emulator + debug APK + Appium server (not installed on current host).",
            },
            {
                "category": "Website Testing",
                "designed_cases": 300,
                "executed_runtime": web_executed,
                "status": "Executed" if web_executed else "Not Executed",
                "notes": "Requires Node.js/npm + Playwright browsers + Vite build (not installed on current host).",
            },
            {
                "category": "Security Testing",
                "designed_cases": 300,
                "executed_runtime": sec_data is not None,
                "status": "Static Audit Executed" if sec_data else "Not Executed",
                "files_scanned": sec_data["files_scanned"] if sec_data else 0,
                "findings": sec_data["total_findings"] if sec_data else 0,
                "severity_summary": sec_data["severity_summary"] if sec_data else {},
                "notes": "Read-only static audit executed; dynamic ZAP/Semgrep/Trivy/MobSF require external CLIs or staging URL.",
            },
            {
                "category": "Load and Performance Testing",
                "designed_cases": 300,
                "executed_runtime": perf_data is not None,
                "status": "Executed" if perf_data else "Not Executed",
                "notes": "Requires k6/Locust/JMeter and running local/staging PHP + MySQL backend (not running on current host).",
            },
        ],
    }

    (OUT_DIR / "unified_summary.json").write_text(json.dumps(summary, indent=2), encoding="utf-8")

    with (OUT_DIR / "unified_summary.csv").open("w", newline="", encoding="utf-8") as fh:
        w = csv.writer(fh)
        w.writerow(["category", "designed_cases", "status", "notes"])
        for c in summary["categories"]:
            w.writerow([c["category"], c["designed_cases"], c["status"], c["notes"]])

    rows = "".join(
        f"<tr><td>{html.escape(c['category'])}</td><td>{c['designed_cases']}</td>"
        f"<td><strong>{html.escape(c['status'])}</strong></td><td>{html.escape(c['notes'])}</td></tr>"
        for c in summary["categories"]
    )
    sec_block = ""
    if sec_data:
        sec_block = (
            f"<h2>Static Security Audit Snapshot</h2>"
            f"<p>Files scanned: <strong>{sec_data['files_scanned']}</strong> | "
            f"Total findings: <strong>{sec_data['total_findings']}</strong> | "
            f"Severity breakdown: <code>{html.escape(json.dumps(sec_data['severity_summary']))}</code></p>"
            f"<p>Full evidence report: <a href='../security/reports/static_security_report.html'>static_security_report.html</a></p>"
        )

    html_doc = f"""<!doctype html>
<html lang="en"><head><meta charset="utf-8"><title>SkillShare X Unified QA Report</title>
<style>
body{{font-family:Segoe UI,Arial,sans-serif;margin:28px;background:#f8fafc;color:#0f172a}}
h1,h2{{color:#1b365d}}
table{{border-collapse:collapse;width:100%;background:#fff}}
th,td{{border:1px solid #cbd5e1;padding:10px;text-align:left}}
th{{background:#1b365d;color:#fff}}
</style></head><body>
<h1>SkillShare X — Unified QA, Security &amp; Performance Report</h1>
<p>Generated: {ts} | Total Designed Test Cases: <strong>1,200</strong></p>
<table><thead><tr><th>Category</th><th>Designed Cases</th><th>Status</th><th>Notes</th></tr></thead>
<tbody>{rows}</tbody></table>
{sec_block}
</body></html>"""
    (OUT_DIR / "unified_summary.html").write_text(html_doc, encoding="utf-8")
    print(f"Unified reports written to {OUT_DIR}")


if __name__ == "__main__":
    main()
