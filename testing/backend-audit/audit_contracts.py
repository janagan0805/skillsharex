"""Comprehensive read-only backend, contract, database, and security static auditor
for SkillShare X. Writes structured JSON evidence to testing/backend-audit/audit_evidence.json.
"""

from __future__ import annotations

import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
BACKEND = ROOT / "skillsharex_backend" / "skillsharex_backend"
ANDROID_API = ROOT / "skillsharex" / "app" / "src" / "main" / "java" / "com" / "example" / "skillsharex" / "network" / "AuthApi.kt"
WEB_API_DIR = ROOT / "Skillsharex web" / "web-app" / "src" / "api"
OUT_JSON = Path(__file__).resolve().parent / "audit_evidence.json"


def check_android_contracts() -> list[dict]:
    results = []
    text = ANDROID_API.read_text(encoding="utf-8", errors="ignore")
    lines = text.splitlines()
    for i, line in enumerate(lines):
        if line.strip().startswith("//"):
            continue
        m = re.search(r'@(GET|POST|PUT|DELETE|PATCH)\("(api/[^"]+)"\)', line)
        if not m:
            continue
        method, path = m.group(1), m.group(2)
        context = "\n".join(lines[max(0, i - 3):min(len(lines), i + 10)])
        req_fmt = (
            "multipart" if "@Multipart" in context
            else "form-urlencoded" if "@FormUrlEncoded" in context
            else "json-body" if "@Body" in context
            else "query" if method == "GET" else "none"
        )
        php_file = BACKEND / path
        exists = php_file.exists()
        php_method_ok = True
        php_accepts_json = None
        php_accepts_post = None
        if exists:
            pt = php_file.read_text(encoding="utf-8", errors="ignore")
            if method == "GET" and "REQUEST_METHOD'] !== 'POST'" in pt:
                php_method_ok = False
            php_accepts_json = "php://input" in pt
            php_accepts_post = "$_POST" in pt
        results.append({
            "client": "Android",
            "source": f"AuthApi.kt:{i+1}",
            "http_method": method,
            "request_format": req_fmt,
            "endpoint": path,
            "exists": exists,
            "method_ok": php_method_ok,
            "php_reads_json": php_accepts_json,
            "php_reads_post": php_accepts_post,
            "mismatch_flag": (
                "MISSING_ENDPOINT" if not exists
                else "METHOD_MISMATCH" if not php_method_ok
                else "JSON_BODY_NOT_PARSED" if (req_fmt == "json-body" and php_accepts_json is False)
                else "FORM_NOT_PARSED" if (req_fmt == "form-urlencoded" and php_accepts_post is False)
                else "OK"
            ),
        })
    return results


def check_web_contracts() -> list[dict]:
    results = []
    for f in sorted(WEB_API_DIR.glob("*.ts")):
        if f.name == "client.ts":
            continue
        txt = f.read_text(encoding="utf-8", errors="ignore")
        lines = txt.splitlines()
        for i, line in enumerate(lines):
            for m in re.finditer(r"/(api/[a-zA-Z0-9_/]+\.php)", line):
                path = m.group(1)
                ctx = "\n".join(lines[max(0, i - 2):min(len(lines), i + 6)])
                method = "POST" if re.search(r"apiClient\.post\b", ctx) else "GET"
                req_fmt = (
                    "multipart" if "FormData" in ctx and method == "POST"
                    else "form-urlencoded" if "URLSearchParams" in ctx
                    else "json-body" if method == "POST"
                    else "query"
                )
                php_file = BACKEND / path
                exists = php_file.exists()
                php_reads_json = None
                php_reads_post = None
                cors_star = None
                if exists:
                    pt = php_file.read_text(encoding="utf-8", errors="ignore")
                    php_reads_json = "php://input" in pt
                    php_reads_post = "$_POST" in pt
                    cors_star = bool(re.search(r"Access-Control-Allow-Origin:\s*\*", pt))
                results.append({
                    "client": "Web",
                    "source": f"{f.name}:{i+1}",
                    "http_method": method,
                    "request_format": req_fmt,
                    "endpoint": path,
                    "exists": exists,
                    "php_reads_json": php_reads_json,
                    "php_reads_post": php_reads_post,
                    "cors_wildcard": cors_star,
                    "mismatch_flag": (
                        "MISSING_ENDPOINT" if not exists
                        else "JSON_BODY_NOT_PARSED" if (req_fmt == "json-body" and php_reads_json is False)
                        else "OK"
                    ),
                })
    return results


def audit_php_endpoints() -> list[dict]:
    items = []
    for p in sorted((BACKEND / "api").rglob("*.php")):
        rel = str(p.relative_to(BACKEND)).replace("\\", "/")
        pt = p.read_text(encoding="utf-8", errors="ignore")
        uses_prepared = "->prepare(" in pt or "mysqli_prepare(" in pt
        uses_raw_query = bool(re.search(r"(->query\s*\(\s*\$|mysqli_query\s*\(\s*\$conn)", pt))
        has_display_errors_on = bool(re.search(r"ini_set\s*\(\s*['\"]display_errors['\"]\s*,\s*['\"]?1", pt))
        has_cors_star = bool(re.search(r"Access-Control-Allow-Origin:\s*\*", pt))
        leaks_db_err = bool(re.search(r"(echo|die|json_encode|=>|\.)\s*.*(\$conn->(connect_error|error)|mysqli_error\s*\()", pt))
        has_auth_token = bool(re.search(r"(session_start|getallheaders|HTTP_AUTHORIZATION|Bearer )", pt))
        checks_method = "REQUEST_METHOD" in pt
        uses_transaction = "begin_transaction" in pt
        has_file_upload = "$_FILES" in pt
        checks_image_bytes = ("getimagesize" in pt or "finfo_open" in pt or "mime_content_type" in pt) if has_file_upload else None
        checks_file_size = ("size" in pt and ("1024" in pt or "maxBytes" in pt or "max_size" in pt or "MAX_" in pt)) if has_file_upload else None
        has_http_error_code = "http_response_code(" in pt
        uses_success_key = "'success'" in pt or '"success"' in pt
        uses_status_key = "'status'" in pt or '"status"' in pt
        envelope = "mixed" if (uses_success_key and uses_status_key) else "success" if uses_success_key else "status" if uses_status_key else "raw/other"
        items.append({
            "endpoint": rel,
            "lines": len(pt.splitlines()),
            "prepared_statements": uses_prepared,
            "raw_query": uses_raw_query,
            "display_errors_on": has_display_errors_on,
            "cors_wildcard": has_cors_star,
            "leaks_db_error": leaks_db_err,
            "server_session_auth": has_auth_token,
            "checks_http_method": checks_method,
            "uses_transaction": uses_transaction,
            "has_file_upload": has_file_upload,
            "upload_checks_magic_bytes": checks_image_bytes,
            "upload_checks_size": checks_file_size,
            "sets_http_status_code": has_http_error_code,
            "envelope": envelope,
        })
    return items


def audit_db_schema() -> dict:
    db_dir = BACKEND / "database"
    tables_created: dict[str, list[str]] = {}
    indexes_added: list[str] = []
    fks_found: list[str] = []
    sql_files = sorted(db_dir.glob("*.sql")) + [BACKEND / "skillsharex (5).sql"]
    for sf in sql_files:
        txt = sf.read_text(encoding="utf-8", errors="ignore")
        for m in re.finditer(r"CREATE TABLE(?:\s+IF NOT EXISTS)?\s+`?([a-zA-Z0-9_]+)`?", txt, re.I):
            tables_created.setdefault(m.group(1), []).append(sf.name)
        for m in re.finditer(r"(ADD\s+(?:UNIQUE\s+)?INDEX|CREATE\s+(?:UNIQUE\s+)?INDEX)\s+`?([a-zA-Z0-9_]+)`?", txt, re.I):
            indexes_added.append(f"{sf.name}: {m.group(0)}")
        for m in re.finditer(r"FOREIGN KEY\s*\(([^)]+)\)\s*REFERENCES\s+`?([a-zA-Z0-9_]+)`?\s*\(([^)]+)\)", txt, re.I):
            fks_found.append(f"{sf.name}: FK({m.group(1)}) -> {m.group(2)}({m.group(3)})")
    return {
        "sql_files": [sf.name for sf in sql_files],
        "tables": tables_created,
        "index_count": len(indexes_added),
        "foreign_key_count": len(fks_found),
        "foreign_keys": fks_found,
        "indexes": indexes_added,
    }


def main() -> None:
    android = check_android_contracts()
    web = check_web_contracts()
    php = audit_php_endpoints()
    db = audit_db_schema()

    evidence = {
        "android_contracts": android,
        "android_issues": [x for x in android if x["mismatch_flag"] != "OK"],
        "web_contracts": web,
        "web_issues": [x for x in web if x["mismatch_flag"] != "OK"],
        "php_endpoints_count": len(php),
        "php_endpoints": php,
        "php_summary": {
            "raw_query_files": [x["endpoint"] for x in php if x["raw_query"]],
            "display_errors_on": [x["endpoint"] for x in php if x["display_errors_on"]],
            "cors_wildcard": [x["endpoint"] for x in php if x["cors_wildcard"]],
            "leaks_db_error": [x["endpoint"] for x in php if x["leaks_db_error"]],
            "with_server_auth_token": [x["endpoint"] for x in php if x["server_session_auth"]],
            "missing_http_method_check": [x["endpoint"] for x in php if not x["checks_http_method"]],
            "file_upload_endpoints": [x for x in php if x["has_file_upload"]],
            "with_transactions": [x["endpoint"] for x in php if x["uses_transaction"]],
            "envelope_counts": {
                k: sum(1 for x in php if x["envelope"] == k)
                for k in sorted({x["envelope"] for x in php})
            },
        },
        "database_audit": db,
    }
    OUT_JSON.parent.mkdir(parents=True, exist_ok=True)
    OUT_JSON.write_text(json.dumps(evidence, indent=2), encoding="utf-8")

    print(f"Android contracts: {len(android)}, issues: {len(evidence['android_issues'])}")
    for x in evidence["android_issues"]:
        print("  ANDROID ISSUE:", x["mismatch_flag"], x["http_method"], x["request_format"], x["endpoint"], x["source"])
    print(f"Web contracts: {len(web)}, issues: {len(evidence['web_issues'])}")
    for x in evidence["web_issues"]:
        print("  WEB ISSUE:", x["mismatch_flag"], x["http_method"], x["request_format"], x["endpoint"], x["source"])
    print(f"PHP endpoints: {len(php)}")
    print("PHP summary:", json.dumps(evidence["php_summary"], indent=2))
    print(f"DB tables found ({len(db['tables'])}): {sorted(db['tables'].keys())}")
    print(f"DB FKs: {db['foreign_key_count']}, indexes added: {db['index_count']}")


if __name__ == "__main__":
    main()
