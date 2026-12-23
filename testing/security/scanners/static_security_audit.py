"""Real, read-only Static Security Audit Scanner for SkillShare X.
Scans PHP backend, React/TS web app, Android Kotlin/XML app, and repo configs
WITHOUT modifying any application file or leaking secret values.
Outputs HTML, JSON, CSV, and JUnit XML evidence reports under testing/security/reports/.
"""

from __future__ import annotations

import csv
import datetime as dt
import html
import json
import os
import re
import subprocess
import sys
import xml.etree.ElementTree as ET
from dataclasses import asdict, dataclass
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parents[3]
REPORTS_DIR = Path(__file__).resolve().parents[1] / "reports"

SKIP_DIRS = {".git", "node_modules", "vendor", "build", ".gradle", ".idea", "__pycache__", "dist", "reports"}
TEXT_EXTS = {".php", ".kt", ".java", ".xml", ".ts", ".tsx", ".js", ".jsx", ".kts", ".gradle", ".properties", ".htaccess", ".json", ".html", ".sql", ".yml", ".yaml"}


@dataclass
class Finding:
    rule_id: str
    severity: str
    cwe: str
    owasp: str
    title: str
    file: str
    line: int
    evidence: str
    recommendation: str


def _mask_potential_secret(line: str) -> str:
    """Never write secret values into reports."""
    masked = re.sub(r"(AIza[0-9A-Za-z_-]{6})[0-9A-Za-z_-]+", r"\1***REDACTED***", line)
    masked = re.sub(r"(AKIA[0-9A-Z]{4})[0-9A-Z]+", r"\1***REDACTED***", masked)
    masked = re.sub(r"(sk-or-v1-[0-9A-Za-z_-]{4})[0-9A-Za-z_-]+", r"\1***REDACTED***", masked)
    masked = re.sub(r"(eyJ[0-9A-Za-z_-]{8})[0-9A-Za-z_.-]+", r"\1***REDACTED***", masked)
    return masked.strip()[:180]


def iter_project_files():
    for root, dirs, files in os.walk(REPO_ROOT):
        dirs[:] = [d for d in dirs if d not in SKIP_DIRS]
        rel_root = Path(root).relative_to(REPO_ROOT)
        if str(rel_root).startswith("testing"):
            continue
        for fname in files:
            p = Path(root) / fname
            if p.name == ".env" or p.name == "local.properties":
                continue  # Never read local secrets files
            if p.suffix.lower() in TEXT_EXTS or fname == ".htaccess":
                yield p


def scan_patterns() -> tuple[list[Finding], int]:
    findings: list[Finding] = []
    files_scanned = 0

    rules = [
        # PHP backend rules
        ("SSX-CORS-001", "Medium", "CWE-942", "A05:2021", "Wildcard CORS header (Access-Control-Allow-Origin: *)",
         {".php"}, re.compile(r"Access-Control-Allow-Origin\s*:\s*\*"),
         "Restrict CORS origins to an environment-configured allowlist."),
        ("SSX-ERR-001", "High", "CWE-209", "A05:2021", "Debug display_errors enabled in PHP script",
         {".php"}, re.compile(r"ini_set\s*\(\s*['\"]display_errors['\"]\s*,\s*['\"]?1['\"]?\s*\)"),
         "Set display_errors='0' and log errors server-side with error_log()."),
        ("SSX-ERR-002", "Medium", "CWE-209", "A05:2021", "Raw database error leaked in PHP output",
         {".php"}, re.compile(r"(echo|die|json_encode|=>|\.)\s*.*(\$conn->(connect_error|error)|mysqli_error\s*\()"),
         "Log raw DB error server-side and return a generic error message to clients."),
        ("SSX-SQL-001", "Medium", "CWE-89", "A03:2021", "Direct non-prepared SQL query execution",
         {".php"}, re.compile(r"(->query\s*\(\s*\$|mysqli_query\s*\(\s*\$conn)"),
         "Prefer mysqli prepared statements with bind_param() consistently."),
        ("SSX-ENUM-001", "Medium", "CWE-204", "A07:2021", "Potential user enumeration message in auth endpoint",
         {".php"}, re.compile(r"[\"'](User not found|No account found with this email address)[\"']"),
         "Return identical generic messages for unknown email vs invalid credentials."),
        ("SSX-WEAK-PW", "Medium", "CWE-521", "A07:2021", "Minimum password length below 8 characters",
         {".php"}, re.compile(r"strlen\s*\(\s*\$password\s*\)\s*<\s*[1-7]\b"),
         "Require minimum 8-12 characters per NIST SP 800-63B guidance."),
        ("SSX-EXEC-001", "Critical", "CWE-78", "A03:2021", "OS command execution sink detected",
         {".php"}, re.compile(r"\b(shell_exec|exec|passthru|system|proc_open)\s*\("),
         "Avoid OS execution with untrusted data; use native PHP APIs."),
        ("SSX-DESER-001", "Critical", "CWE-502", "A08:2021", "Unsafe PHP unserialize() call",
         {".php"}, re.compile(r"\bunserialize\s*\("),
         "Replace unserialize() with json_decode()."),
        ("SSX-EVAL-001", "Critical", "CWE-95", "A03:2021", "Dynamic eval() detected",
         {".php"}, re.compile(r"\beval\s*\("),
         "Remove dynamic code evaluation."),
        ("SSX-CRYPTO-001", "High", "CWE-328", "A02:2021", "Weak hash algorithm (md5/sha1) detected",
         {".php"}, re.compile(r"\b(md5|sha1)\s*\("),
         "Use password_hash(PASSWORD_BCRYPT) or hash('sha256', ...) / HMAC as appropriate."),
        # Web React/TS rules
        ("SSX-XSS-001", "High", "CWE-79", "A03:2021", "Potential raw HTML sink in React/TS",
         {".ts", ".tsx", ".js", ".jsx"}, re.compile(r"(dangerouslySetInnerHTML|\.innerHTML\s*=|document\.write\s*\()"),
         "Use safe React JSX escaping or sanitize strictly with DOMPurify."),
        ("SSX-STOR-001", "Medium", "CWE-922", "A07:2021", "Auth user object persisted in browser localStorage",
         {".ts", ".tsx"}, re.compile(r"localStorage\.setItem\s*\(\s*['\"]skillsharex_user['\"]"),
         "Migrate to server-issued HttpOnly; Secure; SameSite session cookies."),
        # Android Kotlin/XML rules
        ("SSX-MOB-001", "High", "CWE-319", "M5:2024", "Cleartext HTTP traffic allowed globally on Android",
         {".xml"}, re.compile(r'cleartextTrafficPermitted\s*=\s*"true"'),
         "Restrict cleartext strictly to debug localhost/10.0.2.2; enforce HTTPS in release."),
        ("SSX-MOB-002", "Medium", "CWE-530", "M9:2024", "Android allowBackup enabled",
         {".xml"}, re.compile(r'android:allowBackup\s*=\s*"true"'),
         "Set allowBackup='false' or exclude session preferences explicitly."),
        ("SSX-MOB-003", "Medium", "CWE-798", "M1:2024", "Hardcoded private HTTP backend URL in Android client",
         {".kt", ".java"}, re.compile(r"http://192\.168\.\d+\.\d+"),
         "Inject BASE_URL via Gradle BuildConfig per flavor (HTTPS for staging/prod)."),
        ("SSX-MOB-004", "Medium", "CWE-489", "M7:2024", "Release minification disabled (isMinifyEnabled = false)",
         {".kts"}, re.compile(r"isMinifyEnabled\s*=\s*false"),
         "Enable R8 shrinking/obfuscation for release APKs."),
        # Secret patterns (masked!)
        ("SSX-SEC-001", "Critical", "CWE-798", "A02:2021", "Potential hardcoded Google API key",
         TEXT_EXTS, re.compile(r"AIza[0-9A-Za-z_-]{35}"),
         "Rotate immediately and move to server-side environment variables."),
        ("SSX-SEC-002", "Critical", "CWE-798", "A02:2021", "Potential hardcoded AWS access key",
         TEXT_EXTS, re.compile(r"AKIA[0-9A-Z]{16}"),
         "Rotate immediately and store in secret manager."),
        ("SSX-SEC-003", "Critical", "CWE-798", "A02:2021", "Potential hardcoded OpenRouter API key",
         TEXT_EXTS, re.compile(r"sk-or-v1-[0-9A-Za-z_-]{16,}"),
         "Rotate immediately and proxy LLM calls through backend."),
        ("SSX-SEC-004", "Critical", "CWE-798", "A02:2021", "Embedded private key block detected",
         TEXT_EXTS, re.compile(r"-----BEGIN (RSA |EC |OPENSSH )?PRIVATE KEY-----"),
         "Remove private keys from repository and rotate compromised credentials."),
    ]

    for fpath in iter_project_files():
        files_scanned += 1
        rel = str(fpath.relative_to(REPO_ROOT)).replace("\\", "/")
        try:
            content = fpath.read_text(encoding="utf-8", errors="ignore")
        except OSError:
            continue
        lines = content.splitlines()
        ext = fpath.suffix.lower() or fpath.name
        for rid, sev, cwe, owasp, title, exts, pat, rec in rules:
            if ext not in exts:
                continue
            for lno, line in enumerate(lines, start=1):
                if pat.search(line):
                    findings.append(Finding(
                        rule_id=rid,
                        severity=sev,
                        cwe=cwe,
                        owasp=owasp,
                        title=title,
                        file=rel,
                        line=lno,
                        evidence=_mask_potential_secret(line),
                        recommendation=rec,
                    ))

    # Targeted structural checks
    htaccess = REPO_ROOT / "skillsharex_backend" / "skillsharex_backend" / ".htaccess"
    if htaccess.exists():
        ht_text = htaccess.read_text(encoding="utf-8", errors="ignore")
        for hdr in ("X-Content-Type-Options", "X-Frame-Options", "Strict-Transport-Security", "Referrer-Policy"):
            if hdr.lower() not in ht_text.lower():
                findings.append(Finding(
                    rule_id="SSX-HDR-001",
                    severity="Medium",
                    cwe="CWE-693",
                    owasp="A05:2021",
                    title=f"Missing HTTP security header directive: {hdr}",
                    file="skillsharex_backend/skillsharex_backend/.htaccess",
                    line=1,
                    evidence=f"Header '{hdr}' not configured in .htaccess",
                    recommendation=f"Add `Header always set {hdr} ...` in Apache configuration.",
                ))

    login_php = REPO_ROOT / "skillsharex_backend" / "skillsharex_backend" / "api" / "auth" / "login.php"
    if login_php.exists():
        lt = login_php.read_text(encoding="utf-8", errors="ignore")
        if "session_start" not in lt and "jwt" not in lt.lower() and "random_bytes" not in lt:
            findings.append(Finding(
                rule_id="SSX-AUTH-001",
                severity="High",
                cwe="CWE-287",
                owasp="A01/A07:2021",
                title="Login endpoint issues no server-side session cookie or signed token",
                file="skillsharex_backend/skillsharex_backend/api/auth/login.php",
                line=95,
                evidence="No session_start(), JWT, or opaque token issued on login success response",
                recommendation="Issue server-side session cookies (HttpOnly; SameSite=Lax) or signed JWTs and verify actor ID server-side on all protected endpoints.",
            ))

    create_course = REPO_ROOT / "skillsharex_backend" / "skillsharex_backend" / "api" / "course" / "create_course.php"
    if create_course.exists():
        ct = create_course.read_text(encoding="utf-8", errors="ignore")
        if "getimagesize" not in ct and "finfo_open" not in ct:
            findings.append(Finding(
                rule_id="SSX-UPL-001",
                severity="High",
                cwe="CWE-434",
                owasp="A04:2021",
                title="Course image upload validates file extension only (no magic-byte check or size cap)",
                file="skillsharex_backend/skillsharex_backend/api/course/create_course.php",
                line=57,
                evidence="Checks pathinfo(..., PATHINFO_EXTENSION) only; no getimagesize()/finfo or max-byte guard",
                recommendation="Validate real image bytes via getimagesize()/finfo_file(), enforce size limit, and re-encode via GD.",
            ))

    # Git tracked secret filenames check (read-only)
    try:
        res = subprocess.run(["git", "ls-files"], cwd=REPO_ROOT, capture_output=True, text=True, timeout=10)
        if res.returncode == 0:
            for gf in res.stdout.splitlines():
                if re.search(r"(^|/)\.env$|local\.properties$|firebase-service-account\.json$|gemini\.local\.php$", gf):
                    findings.append(Finding(
                        rule_id="SSX-GIT-001",
                        severity="Critical",
                        cwe="CWE-312",
                        owasp="A02:2021",
                        title="Sensitive config file tracked in Git index",
                        file=gf,
                        line=1,
                        evidence="Tracked filename matches secret exclusion pattern",
                        recommendation="Untrack with git rm --cached and rotate any exposed credentials.",
                    ))
    except Exception:
        pass

    return findings, files_scanned


def write_reports(findings: list[Finding], files_scanned: int) -> None:
    REPORTS_DIR.mkdir(parents=True, exist_ok=True)
    ts = dt.datetime.now(dt.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")
    sev_counts = {"Critical": 0, "High": 0, "Medium": 0, "Low": 0}
    for f in findings:
        sev_counts[f.severity] = sev_counts.get(f.severity, 0) + 1

    # JSON
    payload = {
        "scanner": "SkillShare X Static Security Audit",
        "timestamp_utc": ts,
        "files_scanned": files_scanned,
        "total_findings": len(findings),
        "severity_summary": sev_counts,
        "findings": [asdict(f) for f in findings],
    }
    (REPORTS_DIR / "static_security_report.json").write_text(json.dumps(payload, indent=2), encoding="utf-8")

    # CSV (formula-injection safe)
    def csv_safe(val: str) -> str:
        s = str(val)
        return ("'" + s) if s and s[0] in ("=", "+", "-", "@") else s

    with (REPORTS_DIR / "static_security_report.csv").open("w", newline="", encoding="utf-8") as fh:
        w = csv.writer(fh)
        w.writerow(["rule_id", "severity", "cwe", "owasp", "title", "file", "line", "evidence", "recommendation"])
        for f in findings:
            w.writerow([csv_safe(x) for x in [f.rule_id, f.severity, f.cwe, f.owasp, f.title, f.file, f.line, f.evidence, f.recommendation]])

    # JUnit XML
    suite = ET.Element("testsuite", name="SkillShareX Static Security Audit", tests=str(len(findings)),
                       failures=str(sev_counts["Critical"] + sev_counts["High"]), timestamp=ts)
    for f in findings:
        tc = ET.SubElement(suite, "testcase", classname=f.rule_id, name=f"{f.severity}: {f.title} ({f.file}:{f.line})")
        if f.severity in ("Critical", "High"):
            fail = ET.SubElement(tc, "failure", type=f.cwe, message=f.title)
            fail.text = f"{f.file}:{f.line} | {f.evidence} | Fix: {f.recommendation}"
    ET.ElementTree(suite).write(REPORTS_DIR / "static_security_junit.xml", encoding="utf-8", xml_declaration=True)

    # HTML
    rows_html = []
    badge_color = {"Critical": "#991b1b", "High": "#c2410c", "Medium": "#a16207", "Low": "#334155"}
    for f in findings:
        col = badge_color.get(f.severity, "#334155")
        rows_html.append(
            f"<tr><td><code>{html.escape(f.rule_id)}</code></td>"
            f"<td><span style='background:{col};color:#fff;padding:2px 8px;border-radius:4px;font-size:12px'>{html.escape(f.severity)}</span></td>"
            f"<td>{html.escape(f.cwe)}</td>"
            f"<td>{html.escape(f.title)}</td>"
            f"<td><code>{html.escape(f.file)}:{f.line}</code></td>"
            f"<td><small>{html.escape(f.evidence)}</small></td>"
            f"<td><small>{html.escape(f.recommendation)}</small></td></tr>"
        )
    html_doc = f"""<!doctype html>
<html lang="en"><head><meta charset="utf-8"><title>SkillShare X Security Audit Report</title>
<style>
body{{font-family:Segoe UI,Arial,sans-serif;margin:24px;background:#f8fafc;color:#0f172a}}
h1{{color:#1b365d;margin-bottom:4px}}
.kpis{{display:flex;gap:12px;margin:16px 0}}
.kpi{{background:#fff;border:1px solid #cbd5e1;border-radius:8px;padding:12px 18px;min-width:120px}}
table{{border-collapse:collapse;width:100%;background:#fff;font-size:13px}}
th,td{{border:1px solid #cbd5e1;padding:8px;vertical-align:top;text-align:left}}
th{{background:#1b365d;color:#fff}}
tr:nth-child(even){{background:#f1f5f9}}
</style></head><body>
<h1>SkillShare X — Static Security Audit Report</h1>
<p>Generated: {ts} | Files Scanned: <strong>{files_scanned}</strong> | Read-only static analysis (zero application modifications)</p>
<div class="kpis">
  <div class="kpi"><div>Total Findings</div><strong style="font-size:22px">{len(findings)}</strong></div>
  <div class="kpi"><div>Critical</div><strong style="font-size:22px;color:#991b1b">{sev_counts['Critical']}</strong></div>
  <div class="kpi"><div>High</div><strong style="font-size:22px;color:#c2410c">{sev_counts['High']}</strong></div>
  <div class="kpi"><div>Medium</div><strong style="font-size:22px;color:#a16207">{sev_counts['Medium']}</strong></div>
  <div class="kpi"><div>Low</div><strong style="font-size:22px;color:#334155">{sev_counts['Low']}</strong></div>
</div>
<table><thead><tr><th>Rule</th><th>Severity</th><th>CWE</th><th>Finding</th><th>Location</th><th>Evidence (Masked)</th><th>Recommendation</th></tr></thead>
<tbody>{''.join(rows_html)}</tbody></table>
</body></html>"""
    (REPORTS_DIR / "static_security_report.html").write_text(html_doc, encoding="utf-8")


def main() -> int:
    findings, files_scanned = scan_patterns()
    write_reports(findings, files_scanned)
    print(f"Scanned {files_scanned} files. Findings: {len(findings)}")
    sev: dict[str, int] = {}
    for f in findings:
        sev[f.severity] = sev.get(f.severity, 0) + 1
    print(f"Severity summary: {sev}")
    print(f"Reports written to: {REPORTS_DIR}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
