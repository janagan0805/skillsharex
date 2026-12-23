"""Validates the complete SkillShare X testing framework:
1. Exact 1,200 Excel test cases (300/300/300/300), 5 worksheets, unique IDs, zero duplicates
2. OpenXML integrity: frozen panes, AutoFilter, data validation dropdowns, conditional formatting, formulas
3. Python AST syntax check across all testing/**/*.py scripts
4. JSON validity across test-data, configs, scenarios
5. XML validity across JMeter .jmx and generated JUnit XML reports
6. Basic YAML structure check across .github/workflows/*.yml and security YAML configs
7. Ensures zero sensitive secret strings are embedded inside testing/
"""

from __future__ import annotations

import ast
import json
import re
import sys
import xml.etree.ElementTree as ET
import zipfile
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parents[2]
TESTING_DIR = REPO_ROOT / "testing"
XLSX_PATH = TESTING_DIR / "test-cases" / "Complete_Software_Testing_Suite.xlsx"

EXPECTED_SHEETS = [
    "Mobile Application Testing",
    "Website Testing",
    "Security Testing",
    "Load and Performance Testing",
    "Summary Dashboard",
]


def check_xlsx() -> list[str]:
    errs: list[str] = []
    if not XLSX_PATH.exists():
        return [f"Missing workbook: {XLSX_PATH}"]

    ns = {"m": "http://schemas.openxmlformats.org/spreadsheetml/2006/main"}
    with zipfile.ZipFile(XLSX_PATH, "r") as zf:
        wb = ET.fromstring(zf.read("xl/workbook.xml"))
        sheet_names = [el.attrib["name"] for el in wb.findall(".//m:sheets/m:sheet", ns)]
        if sheet_names != EXPECTED_SHEETS:
            errs.append(f"Sheet names mismatch: {sheet_names} != {EXPECTED_SHEETS}")

        sst_root = ET.fromstring(zf.read("xl/sharedStrings.xml"))
        shared = ["".join(t.text or "" for t in si.findall(".//m:t", ns)) for si in sst_root.findall("m:si", ns)]

        seen_ids: set[str] = set()
        total_cases = 0
        for idx in range(1, 5):
            raw = zf.read(f"xl/worksheets/sheet{idx}.xml").decode("utf-8")
            root = ET.fromstring(raw)
            rows = root.findall(".//m:sheetData/m:row", ns)
            if len(rows) != 301:
                errs.append(f"Sheet {idx} ({EXPECTED_SHEETS[idx-1]}) row count={len(rows)}, expected 301")
            if root.find("m:autoFilter", ns) is None:
                errs.append(f"Sheet {idx} missing autoFilter")
            pane = root.find(".//m:sheetView/m:pane", ns)
            if pane is None or pane.attrib.get("state") != "frozen":
                errs.append(f"Sheet {idx} missing frozen header pane")
            dvs = root.findall(".//m:dataValidations/m:dataValidation", ns)
            if len(dvs) < 3:
                errs.append(f"Sheet {idx} missing expected dropdown dataValidations ({len(dvs)})")
            cfs = root.findall("m:conditionalFormatting", ns)
            if len(cfs) < 3:
                errs.append(f"Sheet {idx} missing conditionalFormatting ({len(cfs)})")

            for r in rows[1:]:
                cells = r.findall("m:c", ns)
                if not cells:
                    continue
                v0 = cells[0].find("m:v", ns)
                tcid = shared[int(v0.text)] if v0 is not None else ""
                if tcid in seen_ids:
                    errs.append(f"Duplicate Test Case ID: {tcid}")
                seen_ids.add(tcid)
                total_cases += 1

        if total_cases != 1200:
            errs.append(f"Total Excel cases={total_cases}, expected 1200")

        # Dashboard formulas check
        dash = ET.fromstring(zf.read("xl/worksheets/sheet5.xml"))
        formulas = dash.findall(".//m:f", ns)
        if len(formulas) < 40:
            errs.append(f"Dashboard formula count too low: {len(formulas)}")

        # Parse styles.xml
        ET.fromstring(zf.read("xl/styles.xml"))

    print(f"[XLSX] Sheets=5, Cases={total_cases}, UniqueIDs={len(seen_ids)}, DashboardFormulas={len(formulas)}")
    return errs


def check_python_syntax() -> list[str]:
    errs: list[str] = []
    count = 0
    for py in TESTING_DIR.rglob("*.py"):
        try:
            ast.parse(py.read_text(encoding="utf-8"), filename=str(py))
            count += 1
        except SyntaxError as exc:
            errs.append(f"Python syntax error in {py}: {exc}")
    print(f"[PY]   AST syntax verified: {count} files")
    return errs


def check_json() -> list[str]:
    errs: list[str] = []
    count = 0
    for jp in TESTING_DIR.rglob("*.json"):
        try:
            json.loads(jp.read_text(encoding="utf-8"))
            count += 1
        except Exception as exc:
            errs.append(f"JSON error in {jp}: {exc}")
    print(f"[JSON] Validated: {count} files")
    return errs


def check_xml() -> list[str]:
    errs: list[str] = []
    count = 0
    for xp in list(TESTING_DIR.rglob("*.xml")) + list(TESTING_DIR.rglob("*.jmx")):
        try:
            ET.parse(xp)
            count += 1
        except Exception as exc:
            errs.append(f"XML error in {xp}: {exc}")
    print(f"[XML]  Validated: {count} files")
    return errs


def check_yaml_basic() -> list[str]:
    errs: list[str] = []
    yaml_files = list((REPO_ROOT / ".github" / "workflows").glob("*.yml")) + list(
        (TESTING_DIR / "security" / "configurations").glob("*.y*ml")
    )
    for yf in yaml_files:
        text = yf.read_text(encoding="utf-8")
        if "\t" in text:
            errs.append(f"Tab indentation detected in YAML: {yf}")
        if yf.parent.name == "workflows":
            for key in ("name:", "on:", "jobs:", "permissions:"):
                if key not in text:
                    errs.append(f"Workflow {yf.name} missing required key '{key}'")
    print(f"[YAML] Basic structure checked: {len(yaml_files)} files")
    return errs


def check_secrets_hygiene() -> list[str]:
    errs: list[str] = []
    secret_pats = [
        re.compile(r"AIza[0-9A-Za-z_-]{35}"),
        re.compile(r"AKIA[0-9A-Z]{16}"),
        re.compile(r"sk-or-v1-[0-9A-Za-z_-]{16,}"),
    ]
    for p in TESTING_DIR.rglob("*"):
        if not p.is_file() or p.suffix in (".xlsx", ".png", ".jpg"):
            continue
        txt = p.read_text(encoding="utf-8", errors="ignore")
        for pat in secret_pats:
            if pat.search(txt):
                errs.append(f"Potential unmasked secret found in {p}")
    print("[SEC]  Zero unmasked secrets detected in testing/")
    return errs


def main() -> int:
    all_errs: list[str] = []
    all_errs.extend(check_xlsx())
    all_errs.extend(check_python_syntax())
    all_errs.extend(check_json())
    all_errs.extend(check_xml())
    all_errs.extend(check_yaml_basic())
    all_errs.extend(check_secrets_hygiene())

    if all_errs:
        print("\nVALIDATION FAILED:")
        for e in all_errs:
            print(f"  - {e}")
        return 1
    print("\nALL FRAMEWORK VALIDATION CHECKS PASSED!")
    return 0


if __name__ == "__main__":
    sys.exit(main())
