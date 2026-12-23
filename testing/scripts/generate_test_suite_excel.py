"""Builds testing/test-cases/Complete_Software_Testing_Suite.xlsx using pure Python stdlib
(zero external dependencies) producing a standards-compliant OpenXML .xlsx workbook with:
  - Exactly 5 worksheets:
      1. Mobile Application Testing (300 cases: MOB-001..MOB-300)
      2. Website Testing (300 cases: WEB-001..WEB-300)
      3. Security Testing (300 cases: SEC-001..SEC-300)
      4. Load and Performance Testing (300 cases: PERF-001..PERF-300)
      5. Summary Dashboard (formula-driven KPIs, breakdowns, progress bars)
  - Frozen header rows, AutoFilter, column widths, wrapped text, zebra striping
  - Dropdown Data Validations for Execution Status, Priority, Severity, Automation Status
  - Conditional Formatting for Execution Status, Priority, Severity, and Data Bars on Dashboard
  - Strict uniqueness & count assertions (1,200 unique test cases, all initialized to Not Executed)
"""

from __future__ import annotations

import datetime as dt
import json
import os
import sys
import zipfile
from pathlib import Path
from xml.sax.saxutils import escape

SCRIPT_DIR = Path(__file__).resolve().parent
if str(SCRIPT_DIR) not in sys.path:
    sys.path.insert(0, str(SCRIPT_DIR))

from cases_mobile import HEADERS, build_mobile_cases
from cases_performance import build_performance_cases
from cases_security import build_security_cases
from cases_website import build_website_cases

OUT_PATH = SCRIPT_DIR.parent / "test-cases" / "Complete_Software_Testing_Suite.xlsx"
EXECUTED_RESULTS_PATH = SCRIPT_DIR.parent / "reports" / "executed_results.json"

SHEET_META = [
    ("Mobile Application Testing", "MOB", build_mobile_cases),
    ("Website Testing", "WEB", build_website_cases),
    ("Security Testing", "SEC", build_security_cases),
    ("Load and Performance Testing", "PERF", build_performance_cases),
]

COL_WIDTHS = [
    14,  # A: Test Case ID
    24,  # B: Platform
    24,  # C: Module
    17,  # D: Testing Type
    42,  # E: Test Scenario
    28,  # F: Preconditions
    46,  # G: Test Steps
    26,  # H: Test Data
    40,  # I: Expected Result
    24,  # J: Actual Result
    17,  # K: Execution Status
    12,  # L: Priority
    12,  # M: Severity
    16,  # N: Automation Status
    30,  # O: Evidence Reference
    30,  # P: Remarks
]


def col_letter(idx_zero: int) -> str:
    n = idx_zero + 1
    out = ""
    while n > 0:
        n, rem = divmod(n - 1, 26)
        out = chr(65 + rem) + out
    return out


def xml_text(val: str) -> str:
    # Strip illegal XML 1.0 control characters (keep tab, LF, CR)
    cleaned = "".join(
        ch for ch in val
        if ch in ("\t", "\n", "\r") or ord(ch) >= 0x20
    )
    return escape(cleaned)


class SharedStrings:
    def __init__(self) -> None:
        self._map: dict[str, int] = {}
        self.items: list[str] = []

    def add(self, text: str) -> int:
        if text in self._map:
            return self._map[text]
        idx = len(self.items)
        self._map[text] = idx
        self.items.append(text)
        return idx

    def to_xml(self) -> str:
        parts = [
            '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>',
            f'<sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" '
            f'count="{len(self.items)}" uniqueCount="{len(self.items)}">',
        ]
        for s in self.items:
            preserve = ' xml:space="preserve"' if (s.startswith(" ") or s.endswith(" ") or "\n" in s or "\t" in s) else ""
            parts.append(f'<si><t{preserve}>{xml_text(s)}</t></si>')
        parts.append("</sst>")
        return "".join(parts)


# Style indices (must match styles.xml cellXfs order!)
S_DEFAULT = 0
S_HEADER = 1          # Navy header white bold centered
S_CELL_ODD = 2        # Wrapped left-top light
S_CELL_EVEN = 3       # Wrapped left-top zebra
S_ID_ODD = 4          # Bold centered ID odd
S_ID_EVEN = 5         # Bold centered ID even
S_CENTER_ODD = 6      # Centered odd (status/priority/severity)
S_CENTER_EVEN = 7     # Centered even
S_TITLE = 8           # Dashboard main title banner
S_SUBTITLE = 9        # Dashboard subtitle
S_SECTION = 10        # Dashboard section header
S_TH = 11             # Dashboard table header
S_TD = 12             # Dashboard table text
S_TD_NUM = 13         # Dashboard integer
S_TD_PCT = 14         # Dashboard percentage 0.0%
S_KPI_LABEL = 15      # KPI card label
S_KPI_VAL = 16        # KPI card large value
S_KPI_PCT = 17        # KPI card percentage
S_TOTAL_TXT = 18      # Total row label
S_TOTAL_NUM = 19      # Total row int
S_TOTAL_PCT = 20      # Total row pct
S_PROG = 21           # Progress bar formula text (consolas/blue)


def build_styles_xml() -> str:
    return '''<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <numFmts count="1">
    <numFmt numFmtId="164" formatCode="0.0%"/>
  </numFmts>
  <fonts count="10">
    <font><sz val="10"/><name val="Calibri"/><color rgb="FF1E293B"/></font>
    <font><b/><sz val="10"/><name val="Calibri"/><color rgb="FFFFFFFF"/></font>
    <font><b/><sz val="10"/><name val="Calibri"/><color rgb="FF0F172A"/></font>
    <font><b/><sz val="18"/><name val="Calibri"/><color rgb="FFFFFFFF"/></font>
    <font><i/><sz val="10"/><name val="Calibri"/><color rgb="FFE2E8F0"/></font>
    <font><b/><sz val="11"/><name val="Calibri"/><color rgb="FFFFFFFF"/></font>
    <font><b/><sz val="9"/><name val="Calibri"/><color rgb="FF475569"/></font>
    <font><b/><sz val="20"/><name val="Calibri"/><color rgb="FF1B365D"/></font>
    <font><b/><sz val="10"/><name val="Calibri"/><color rgb="FF1B365D"/></font>
    <font><sz val="10"/><name val="Consolas"/><color rgb="FF2563EB"/></font>
  </fonts>
  <fills count="9">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF1B365D"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFF4F7FB"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFFFFFFF"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF2C5282"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFE2E8F0"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFEFF6FF"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF0F2942"/></patternFill></fill>
  </fills>
  <borders count="4">
    <border><left/><right/><top/><bottom/><diagonal/></border>
    <border>
      <left style="thin"><color rgb="FFCBD5E1"/></left>
      <right style="thin"><color rgb="FFCBD5E1"/></right>
      <top style="thin"><color rgb="FFCBD5E1"/></top>
      <bottom style="thin"><color rgb="FFCBD5E1"/></bottom>
      <diagonal/>
    </border>
    <border>
      <left style="medium"><color rgb="FF1B365D"/></left>
      <right style="medium"><color rgb="FF1B365D"/></right>
      <top style="medium"><color rgb="FF1B365D"/></top>
      <bottom style="medium"><color rgb="FF1B365D"/></bottom>
      <diagonal/>
    </border>
    <border>
      <left style="thin"><color rgb="FF94A3B8"/></left>
      <right style="thin"><color rgb="FF94A3B8"/></right>
      <top style="medium"><color rgb="FF1B365D"/></top>
      <bottom style="double"><color rgb="FF1B365D"/></bottom>
      <diagonal/>
    </border>
  </borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="22">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="0" fillId="4" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="left" vertical="top" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="0" fillId="3" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="left" vertical="top" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="2" fillId="4" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="0" fontId="2" fillId="3" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="0" fontId="0" fillId="4" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="0" fillId="3" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="3" fillId="8" borderId="0" xfId="0" applyFont="1" applyFill="1" applyAlignment="1"><alignment horizontal="left" vertical="center" indent="1"/></xf>
    <xf numFmtId="0" fontId="4" fillId="8" borderId="0" xfId="0" applyFont="1" applyFill="1" applyAlignment="1"><alignment horizontal="left" vertical="center" indent="1"/></xf>
    <xf numFmtId="0" fontId="5" fillId="5" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="left" vertical="center" indent="1"/></xf>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="0" fillId="4" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="left" vertical="center"/></xf>
    <xf numFmtId="3" fontId="0" fillId="4" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="right" vertical="center"/></xf>
    <xf numFmtId="164" fontId="0" fillId="4" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="right" vertical="center"/></xf>
    <xf numFmtId="0" fontId="6" fillId="7" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="3" fontId="7" fillId="7" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="164" fontId="7" fillId="7" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="0" fontId="8" fillId="6" borderId="3" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="left" vertical="center"/></xf>
    <xf numFmtId="3" fontId="8" fillId="6" borderId="3" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="right" vertical="center"/></xf>
    <xf numFmtId="164" fontId="8" fillId="6" borderId="3" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="right" vertical="center"/></xf>
    <xf numFmtId="0" fontId="9" fillId="4" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="left" vertical="center"/></xf>
  </cellXfs>
  <cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles>
  <dxfs count="11">
    <dxf><font><b/><color rgb="FF166534"/></font><fill><patternFill><bgColor rgb="FFDCFCE7"/></patternFill></fill></dxf>
    <dxf><font><b/><color rgb="FF991B1B"/></font><fill><patternFill><bgColor rgb="FFFEE2E2"/></patternFill></fill></dxf>
    <dxf><font><b/><color rgb="FF9A3412"/></font><fill><patternFill><bgColor rgb="FFFFEDD5"/></patternFill></fill></dxf>
    <dxf><font><b/><color rgb="FF1E40AF"/></font><fill><patternFill><bgColor rgb="FFDBEAFE"/></patternFill></fill></dxf>
    <dxf><font><color rgb="FF475569"/></font><fill><patternFill><bgColor rgb="FFF1F5F9"/></patternFill></fill></dxf>
    <dxf><font><b/><color rgb="FFB91C1C"/></font><fill><patternFill><bgColor rgb="FFFECACA"/></patternFill></fill></dxf>
    <dxf><font><b/><color rgb="FF9A3412"/></font><fill><patternFill><bgColor rgb="FFFED7AA"/></patternFill></fill></dxf>
    <dxf><font><color rgb="FF854D0E"/></font><fill><patternFill><bgColor rgb="FFFEF9C3"/></patternFill></fill></dxf>
    <dxf><font><color rgb="FF075985"/></font><fill><patternFill><bgColor rgb="FFE0F2FE"/></patternFill></fill></dxf>
    <dxf><font><color rgb="FF334155"/></font><fill><patternFill><bgColor rgb="FFE2E8F0"/></patternFill></fill></dxf>
    <dxf><font><b/><color rgb="FF6B21A8"/></font><fill><patternFill><bgColor rgb="FFF3E8FF"/></patternFill></fill></dxf>
  </dxfs>
</styleSheet>'''


def _s_cell(ref: str, sidx: int, style: int) -> str:
    return f'<c r="{ref}" t="s" s="{style}"><v>{sidx}</v></c>'


def _n_cell(ref: str, val: int | float, style: int) -> str:
    return f'<c r="{ref}" s="{style}"><v>{val}</v></c>'


def _f_cell(ref: str, formula: str, cached: int | float | str, style: int, is_str: bool = False) -> str:
    if is_str:
        return f'<c r="{ref}" t="str" s="{style}"><f>{escape(formula)}</f><v>{xml_text(str(cached))}</v></c>'
    return f'<c r="{ref}" s="{style}"><f>{escape(formula)}</f><v>{cached}</v></c>'


def build_testcase_sheet_xml(rows: list[dict], sst: SharedStrings) -> str:
    last_row = len(rows) + 1
    parts = [
        '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>',
        '<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">',
        f'<dimension ref="A1:P{last_row}"/>',
        '<sheetViews><sheetView workbookViewId="0">'
        '<pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/>'
        '<selection pane="bottomLeft" activeCell="A2" sqref="A2"/>'
        '</sheetView></sheetViews>',
        '<sheetFormatPr defaultRowHeight="18"/>',
        '<cols>',
    ]
    for ci, w in enumerate(COL_WIDTHS, start=1):
        parts.append(f'<col min="{ci}" max="{ci}" width="{w}" customWidth="1"/>')
    parts.append('</cols><sheetData>')

    # Header row
    hcells = []
    for ci, h in enumerate(HEADERS):
        hcells.append(_s_cell(f"{col_letter(ci)}1", sst.add(h), S_HEADER))
    parts.append(f'<row r="1" ht="30" customHeight="1">{"".join(hcells)}</row>')

    # Data rows
    for rnum, rec in enumerate(rows, start=2):
        even = (rnum % 2 == 0)
        rcells = []
        max_lines = 1
        for ci, h in enumerate(HEADERS):
            val = str(rec.get(h, ""))
            if val.count("\n") + 1 > max_lines:
                max_lines = val.count("\n") + 1
            if ci == 0:
                st = S_ID_EVEN if even else S_ID_ODD
            elif ci in (10, 11, 12, 13):
                st = S_CENTER_EVEN if even else S_CENTER_ODD
            else:
                st = S_CELL_EVEN if even else S_CELL_ODD
            rcells.append(_s_cell(f"{col_letter(ci)}{rnum}", sst.add(val), st))
        est_lines = max(max_lines, max(len(str(rec["Test Scenario"])) // 38 + 1, len(str(rec["Test Steps"])) // 42 + 1))
        ht = min(110, max(28, est_lines * 14 + 8))
        parts.append(f'<row r="{rnum}" ht="{ht}" customHeight="1">{"".join(rcells)}</row>')

    parts.append('</sheetData>')
    parts.append(f'<autoFilter ref="A1:P{last_row}"/>')

    # Conditional formatting (Execution Status K, Priority L, Severity M)
    status_rules = [
        (0, "Passed", 1), (1, "Failed", 2), (2, "Blocked", 3),
        (3, "In Progress", 4), (4, "Not Executed", 5), (10, "Skipped", 6),
    ]
    parts.append(f'<conditionalFormatting sqref="K2:K{last_row}">')
    for dxf, text, pri in status_rules:
        parts.append(f'<cfRule type="cellIs" dxfId="{dxf}" priority="{pri}" operator="equal"><formula>"{text}"</formula></cfRule>')
    parts.append('</conditionalFormatting>')

    prio_rules = [(5, "Critical", 7), (6, "High", 8), (7, "Medium", 9), (9, "Low", 10)]
    parts.append(f'<conditionalFormatting sqref="L2:L{last_row}">')
    for dxf, text, pri in prio_rules:
        parts.append(f'<cfRule type="cellIs" dxfId="{dxf}" priority="{pri}" operator="equal"><formula>"{text}"</formula></cfRule>')
    parts.append('</conditionalFormatting>')

    sev_rules = [(5, "Blocker", 11), (1, "Critical", 12), (6, "Major", 13), (8, "Minor", 14), (9, "Trivial", 15)]
    parts.append(f'<conditionalFormatting sqref="M2:M{last_row}">')
    for dxf, text, pri in sev_rules:
        parts.append(f'<cfRule type="cellIs" dxfId="{dxf}" priority="{pri}" operator="equal"><formula>"{text}"</formula></cfRule>')
    parts.append('</conditionalFormatting>')

    # Data Validations (dropdown lists)
    parts.append(
        '<dataValidations count="4">'
        f'<dataValidation type="list" allowBlank="0" showInputMessage="1" showErrorMessage="1" sqref="K2:K{last_row}">'
        '<formula1>"Not Executed,Passed,Failed,Blocked,In Progress,Skipped"</formula1></dataValidation>'
        f'<dataValidation type="list" allowBlank="0" showInputMessage="1" showErrorMessage="1" sqref="L2:L{last_row}">'
        '<formula1>"Critical,High,Medium,Low"</formula1></dataValidation>'
        f'<dataValidation type="list" allowBlank="0" showInputMessage="1" showErrorMessage="1" sqref="M2:M{last_row}">'
        '<formula1>"Blocker,Critical,Major,Minor,Trivial"</formula1></dataValidation>'
        f'<dataValidation type="list" allowBlank="0" showInputMessage="1" showErrorMessage="1" sqref="N2:N{last_row}">'
        '<formula1>"Automated,Semi-Automated,Manual"</formula1></dataValidation>'
        '</dataValidations>'
    )
    parts.append('<pageSetup orientation="landscape" fitToWidth="1" fitToHeight="0"/>')
    parts.append('</worksheet>')
    return "".join(parts)


def build_dashboard_xml(datasets: list[tuple[str, list[dict]]], sst: SharedStrings) -> str:
    widths = [30, 13, 13, 12, 12, 12, 13, 13, 15, 14, 18]
    parts = [
        '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>',
        '<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">',
        '<dimension ref="A1:K42"/>',
        '<sheetViews><sheetView workbookViewId="0" showGridLines="0"/></sheetViews>',
        '<sheetFormatPr defaultRowHeight="19"/>',
        '<cols>',
    ]
    for ci, w in enumerate(widths, start=1):
        parts.append(f'<col min="{ci}" max="{ci}" width="{w}" customWidth="1"/>')
    parts.append('</cols><sheetData>')

    # Banner rows 1-2
    parts.append(f'<row r="1" ht="34" customHeight="1">{_s_cell("A1", sst.add("SKILLSHAREX — COMPLETE SOFTWARE TESTING DASHBOARD"), S_TITLE)}'
                 + "".join(f'<c r="{col_letter(c)}1" s="{S_TITLE}"/>' for c in range(1, 11)) + '</row>')
    gen_ts = dt.datetime.now().strftime("%Y-%m-%d %H:%M")
    parts.append(f'<row r="2" ht="20" customHeight="1">{_s_cell("A2", sst.add(f"1,200 Unique Test Cases  |  Android (Compose) • Web (React/Vite) • PHP/MySQL API  |  Generated: {gen_ts}  |  All formulas live-update when statuses change"), S_SUBTITLE)}'
                 + "".join(f'<c r="{col_letter(c)}2" s="{S_SUBTITLE}"/>' for c in range(1, 11)) + '</row>')
    parts.append('<row r="3" ht="10" customHeight="1"/>')

    # Compute exact current counts for cached values
    def _counts(rows: list[dict]) -> dict[str, int]:
        c = {"Passed": 0, "Failed": 0, "Blocked": 0, "In Progress": 0, "Not Executed": 0}
        for r in rows:
            st = r["Execution Status"]
            if st in c:
                c[st] += 1
        c["Executed"] = c["Passed"] + c["Failed"] + c["Blocked"] + c["In Progress"]
        return c

    sheet_counts = [_counts(rows) for _, rows in datasets]
    total_cases = sum(len(d) for _, d in datasets)
    total_exec = sum(c["Executed"] for c in sheet_counts)
    total_pass = sum(c["Passed"] for c in sheet_counts)
    total_fail = sum(c["Failed"] for c in sheet_counts)
    total_blk = sum(c["Blocked"] for c in sheet_counts)
    total_inp = sum(c["In Progress"] for c in sheet_counts)
    total_not = sum(c["Not Executed"] for c in sheet_counts)
    total_comp = (total_exec / total_cases) if total_cases else 0.0
    total_ppct = (total_pass / total_exec) if total_exec else 0.0
    total_auto = sum(1 for _, d in datasets for r in d if r["Automation Status"] == "Automated")
    total_semi = sum(1 for _, d in datasets for r in d if r["Automation Status"] == "Semi-Automated")
    total_manual = sum(1 for _, d in datasets for r in d if r["Automation Status"] == "Manual")

    def _bar(pct: float) -> str:
        filled = round(pct * 12)
        return ("█" * filled) + ("░" * (12 - filled))

    # KPI Cards Row 4-5 (using merged cells across pairs)
    kpis = [
        ("A", "B", "TOTAL TEST CASES", "B14", total_cases, S_KPI_VAL),
        ("C", "D", "EXECUTED", "C14", total_exec, S_KPI_VAL),
        ("E", "F", "PASSED", "D14", total_pass, S_KPI_VAL),
        ("G", "H", "FAILED", "E14", total_fail, S_KPI_VAL),
        ("I", "I", "NOT EXECUTED", "H14", total_not, S_KPI_VAL),
        ("J", "K", "PASS % (EXECUTED)", "J14", total_ppct, S_KPI_PCT),
    ]
    r4 = []
    r5 = []
    for c1, c2, lbl, ref, cached, vstyle in kpis:
        r4.append(_s_cell(f"{c1}4", sst.add(lbl), S_KPI_LABEL))
        r5.append(_f_cell(f"{c1}5", ref, cached, vstyle))
        if c1 != c2:
            r4.append(f'<c r="{c2}4" s="{S_KPI_LABEL}"/>')
            r5.append(f'<c r="{c2}5" s="{vstyle}"/>')
    parts.append(f'<row r="4" ht="20" customHeight="1">{"".join(r4)}</row>')
    parts.append(f'<row r="5" ht="34" customHeight="1">{"".join(r5)}</row>')
    parts.append('<row r="6" ht="12" customHeight="1"/>')

    # Section 1: Category-wise Execution Breakdown (rows 8-14)
    parts.append(f'<row r="8" ht="24" customHeight="1">{_s_cell("A8", sst.add("1. Category-wise Execution Breakdown (Formula-Driven)"), S_SECTION)}'
                 + "".join(f'<c r="{col_letter(c)}8" s="{S_SECTION}"/>' for c in range(1, 11)) + '</row>')
    t1_headers = [
        "Testing Category / Sheet", "Total Cases", "Executed", "Passed",
        "Failed", "Blocked", "In Progress", "Not Executed", "% Complete",
        "Pass % (Exec)", "Progress Bar",
    ]
    parts.append('<row r="9" ht="26" customHeight="1">'
                 + "".join(_s_cell(f"{col_letter(ci)}9", sst.add(h), S_TH) for ci, h in enumerate(t1_headers)) + '</row>')

    for idx, (sname, rows) in enumerate(datasets):
        rn = 10 + idx
        n = len(rows)
        sc = sheet_counts[idx]
        comp = sc["Executed"] / n if n else 0.0
        ppct = sc["Passed"] / sc["Executed"] if sc["Executed"] else 0.0
        q = f"'{sname}'"
        f_tot = f"COUNTA({q}!A2:A{n+1})"
        f_pass = f'COUNTIF({q}!K2:K{n+1},"Passed")'
        f_fail = f'COUNTIF({q}!K2:K{n+1},"Failed")'
        f_blk = f'COUNTIF({q}!K2:K{n+1},"Blocked")'
        f_inp = f'COUNTIF({q}!K2:K{n+1},"In Progress")'
        f_not = f'COUNTIF({q}!K2:K{n+1},"Not Executed")'
        f_exec = f"D{rn}+E{rn}+F{rn}+G{rn}"
        f_comp = f"IF(B{rn}=0,0,C{rn}/B{rn})"
        f_ppct = f"IF(C{rn}=0,0,D{rn}/C{rn})"
        f_bar = f'REPT("█",ROUND(I{rn}*12,0))&REPT("░",12-ROUND(I{rn}*12,0))'
        row_xml = (
            _s_cell(f"A{rn}", sst.add(sname), S_TD)
            + _f_cell(f"B{rn}", f_tot, n, S_TD_NUM)
            + _f_cell(f"C{rn}", f_exec, sc["Executed"], S_TD_NUM)
            + _f_cell(f"D{rn}", f_pass, sc["Passed"], S_TD_NUM)
            + _f_cell(f"E{rn}", f_fail, sc["Failed"], S_TD_NUM)
            + _f_cell(f"F{rn}", f_blk, sc["Blocked"], S_TD_NUM)
            + _f_cell(f"G{rn}", f_inp, sc["In Progress"], S_TD_NUM)
            + _f_cell(f"H{rn}", f_not, sc["Not Executed"], S_TD_NUM)
            + _f_cell(f"I{rn}", f_comp, round(comp, 6), S_TD_PCT)
            + _f_cell(f"J{rn}", f_ppct, round(ppct, 6), S_TD_PCT)
            + _f_cell(f"K{rn}", f_bar, _bar(comp), S_PROG, is_str=True)
        )
        parts.append(f'<row r="{rn}" ht="22" customHeight="1">{row_xml}</row>')

    # Total row 14
    trow = (
        _s_cell("A14", sst.add("TOTAL SUITE"), S_TOTAL_TXT)
        + _f_cell("B14", "SUM(B10:B13)", total_cases, S_TOTAL_NUM)
        + _f_cell("C14", "SUM(C10:C13)", total_exec, S_TOTAL_NUM)
        + _f_cell("D14", "SUM(D10:D13)", total_pass, S_TOTAL_NUM)
        + _f_cell("E14", "SUM(E10:E13)", total_fail, S_TOTAL_NUM)
        + _f_cell("F14", "SUM(F10:F13)", total_blk, S_TOTAL_NUM)
        + _f_cell("G14", "SUM(G10:G13)", total_inp, S_TOTAL_NUM)
        + _f_cell("H14", "SUM(H10:H13)", total_not, S_TOTAL_NUM)
        + _f_cell("I14", "IF(B14=0,0,C14/B14)", round(total_comp, 6), S_TOTAL_PCT)
        + _f_cell("J14", "IF(C14=0,0,D14/C14)", round(total_ppct, 6), S_TOTAL_PCT)
        + _f_cell("K14", 'REPT("█",ROUND(I14*12,0))&REPT("░",12-ROUND(I14*12,0))', _bar(total_comp), S_PROG, is_str=True)
    )
    parts.append(f'<row r="14" ht="24" customHeight="1">{trow}</row>')
    parts.append('<row r="15" ht="12" customHeight="1"/>')

    # Section 2: Automation Readiness Breakdown (rows 16-22)
    parts.append(f'<row r="16" ht="24" customHeight="1">{_s_cell("A16", sst.add("2. Automation Readiness Breakdown"), S_SECTION)}'
                 + "".join(f'<c r="{col_letter(c)}16" s="{S_SECTION}"/>' for c in range(1, 6)) + '</row>')
    t2_headers = ["Testing Category", "Automated", "Semi-Automated", "Manual", "Total", "% Automated"]
    parts.append('<row r="17" ht="24" customHeight="1">'
                 + "".join(_s_cell(f"{col_letter(ci)}17", sst.add(h), S_TH) for ci, h in enumerate(t2_headers)) + '</row>')
    for idx, (sname, rows) in enumerate(datasets):
        rn = 18 + idx
        n = len(rows)
        q = f"'{sname}'"
        c_auto = sum(1 for r in rows if r["Automation Status"] == "Automated")
        c_semi = sum(1 for r in rows if r["Automation Status"] == "Semi-Automated")
        c_man = sum(1 for r in rows if r["Automation Status"] == "Manual")
        row_xml = (
            _s_cell(f"A{rn}", sst.add(sname), S_TD)
            + _f_cell(f"B{rn}", f'COUNTIF({q}!N2:N{n+1},"Automated")', c_auto, S_TD_NUM)
            + _f_cell(f"C{rn}", f'COUNTIF({q}!N2:N{n+1},"Semi-Automated")', c_semi, S_TD_NUM)
            + _f_cell(f"D{rn}", f'COUNTIF({q}!N2:N{n+1},"Manual")', c_man, S_TD_NUM)
            + _f_cell(f"E{rn}", f"SUM(B{rn}:D{rn})", n, S_TD_NUM)
            + _f_cell(f"F{rn}", f"IF(E{rn}=0,0,B{rn}/E{rn})", c_auto / n, S_TD_PCT)
        )
        parts.append(f'<row r="{rn}" ht="21" customHeight="1">{row_xml}</row>')
    parts.append(
        '<row r="22" ht="23" customHeight="1">'
        + _s_cell("A22", sst.add("TOTAL"), S_TOTAL_TXT)
        + _f_cell("B22", "SUM(B18:B21)", total_auto, S_TOTAL_NUM)
        + _f_cell("C22", "SUM(C18:C21)", total_semi, S_TOTAL_NUM)
        + _f_cell("D22", "SUM(D18:D21)", total_manual, S_TOTAL_NUM)
        + _f_cell("E22", "SUM(E18:E21)", total_cases, S_TOTAL_NUM)
        + _f_cell("F22", "IF(E22=0,0,B22/E22)", total_auto / total_cases, S_TOTAL_PCT)
        + '</row>'
    )
    parts.append('<row r="23" ht="12" customHeight="1"/>')

    # Section 3: Priority Breakdown (rows 24-29)
    parts.append(f'<row r="24" ht="24" customHeight="1">{_s_cell("A24", sst.add("3. Priority Distribution Across Suite"), S_SECTION)}'
                 + "".join(f'<c r="{col_letter(c)}24" s="{S_SECTION}"/>' for c in range(1, 6)) + '</row>')
    parts.append('<row r="25" ht="24" customHeight="1">'
                 + "".join(_s_cell(f"{col_letter(ci)}25", sst.add(h), S_TH)
                           for ci, h in enumerate(["Priority", "Mobile", "Website", "Security", "Performance", "Total"])) + '</row>')
    for pi, plevel in enumerate(["Critical", "High", "Medium", "Low"]):
        rn = 26 + pi
        counts = [sum(1 for r in d if r["Priority"] == plevel) for _, d in datasets]
        row_xml = _s_cell(f"A{rn}", sst.add(plevel), S_TD)
        for ci, (sname, rows) in enumerate(datasets):
            n = len(rows)
            row_xml += _f_cell(f"{col_letter(ci+1)}{rn}", f'COUNTIF(\'{sname}\'!L2:L{n+1},"{plevel}")', counts[ci], S_TD_NUM)
        row_xml += _f_cell(f"F{rn}", f"SUM(B{rn}:E{rn})", sum(counts), S_TOTAL_NUM)
        parts.append(f'<row r="{rn}" ht="21" customHeight="1">{row_xml}</row>')

    # Section 4: Severity Breakdown (rows 31-37)
    parts.append('<row r="30" ht="12" customHeight="1"/>')
    parts.append(f'<row r="31" ht="24" customHeight="1">{_s_cell("A31", sst.add("4. Severity Distribution Across Suite"), S_SECTION)}'
                 + "".join(f'<c r="{col_letter(c)}31" s="{S_SECTION}"/>' for c in range(1, 6)) + '</row>')
    parts.append('<row r="32" ht="24" customHeight="1">'
                 + "".join(_s_cell(f"{col_letter(ci)}32", sst.add(h), S_TH)
                           for ci, h in enumerate(["Severity", "Mobile", "Website", "Security", "Performance", "Total"])) + '</row>')
    for si, slevel in enumerate(["Blocker", "Critical", "Major", "Minor", "Trivial"]):
        rn = 33 + si
        counts = [sum(1 for r in d if r["Severity"] == slevel) for _, d in datasets]
        row_xml = _s_cell(f"A{rn}", sst.add(slevel), S_TD)
        for ci, (sname, rows) in enumerate(datasets):
            n = len(rows)
            row_xml += _f_cell(f"{col_letter(ci+1)}{rn}", f'COUNTIF(\'{sname}\'!M2:M{n+1},"{slevel}")', counts[ci], S_TD_NUM)
        row_xml += _f_cell(f"F{rn}", f"SUM(B{rn}:E{rn})", sum(counts), S_TOTAL_NUM)
        parts.append(f'<row r="{rn}" ht="21" customHeight="1">{row_xml}</row>')

    # Section 5: Governance Notes (rows 39-42)
    notes = [
        "Initial Status Policy: All 1,200 test cases start as 'Not Executed'. Never mark unexecuted tests as Passed.",
        "Safety Policy: Active security and performance tests target local/staging environments ONLY (never production).",
        "Real Static Findings: See testing/documentation/DEFECTS_AND_FINDINGS.md and testing/security/reports/.",
        "How to Use: Update Execution Status dropdowns on sheets 1-4; KPI cards, percentages, and progress bars auto-update.",
    ]
    parts.append('<row r="38" ht="12" customHeight="1"/>')
    for ni, text in enumerate(notes):
        rn = 39 + ni
        parts.append(f'<row r="{rn}" ht="19" customHeight="1">{_s_cell(f"A{rn}", sst.add(text), S_TD)}'
                     + "".join(f'<c r="{col_letter(c)}{rn}" s="{S_TD}"/>' for c in range(1, 11)) + '</row>')

    parts.append('</sheetData>')

    # Merged cells for banner, KPI cards, section headers, and notes
    merges = [
        "A1:K1", "A2:K2",
        "A4:B4", "A5:B5", "C4:D4", "C5:D5", "E4:F4", "E5:F5", "G4:H4", "G5:H5", "J4:K4", "J5:K5",
        "A8:K8", "A16:F16", "A24:F24", "A31:F31",
        "A39:K39", "A40:K40", "A41:K41", "A42:K42",
    ]
    parts.append(f'<mergeCells count="{len(merges)}">' + "".join(f'<mergeCell ref="{m}"/>' for m in merges) + '</mergeCells>')

    # Conditional formatting Data Bar on % Complete and Pass %
    parts.append(
        '<conditionalFormatting sqref="I10:I14">'
        '<cfRule type="dataBar" priority="1">'
        '<dataBar><cfvo type="num" val="0"/><cfvo type="num" val="1"/><color rgb="FF2563EB"/></dataBar>'
        '</cfRule></conditionalFormatting>'
        '<conditionalFormatting sqref="J10:J14">'
        '<cfRule type="dataBar" priority="2">'
        '<dataBar><cfvo type="num" val="0"/><cfvo type="num" val="1"/><color rgb="FF16A34A"/></dataBar>'
        '</cfRule></conditionalFormatting>'
    )
    parts.append('<pageSetup orientation="landscape" fitToWidth="1" fitToHeight="1"/>')
    parts.append('</worksheet>')
    return "".join(parts)


def verify_uniqueness(datasets: list[tuple[str, list[dict]]]) -> None:
    seen_ids: set[str] = set()
    seen_scenarios: set[tuple[str, str]] = set()
    total = 0
    for sname, rows in datasets:
        if len(rows) != 300:
            raise ValueError(f"{sname}: expected 300 rows, got {len(rows)}")
        for r in rows:
            tcid = r["Test Case ID"]
            if tcid in seen_ids:
                raise ValueError(f"Duplicate Test Case ID: {tcid}")
            seen_ids.add(tcid)
            key = (sname, r["Test Scenario"].strip().lower())
            if key in seen_scenarios:
                raise ValueError(f"Duplicate Scenario in {sname}: {r['Test Scenario']}")
            seen_scenarios.add(key)
            if r["Execution Status"] != "Not Executed":
                raise ValueError(f"Initial status must be Not Executed: {tcid}")
            if list(r.keys()) != HEADERS:
                raise ValueError(f"Column mismatch on {tcid}")
            total += 1
    if total != 1200:
        raise ValueError(f"Expected 1200 total cases, got {total}")


def write_workbook(datasets: list[tuple[str, list[dict]]], out_path: Path) -> None:
    out_path.parent.mkdir(parents=True, exist_ok=True)
    sst = SharedStrings()
    sheet_xmls = [build_testcase_sheet_xml(rows, sst) for _, rows in datasets]
    dash_xml = build_dashboard_xml(datasets, sst)
    all_sheets = [sname for sname, _ in datasets] + ["Summary Dashboard"]
    all_xmls = sheet_xmls + [dash_xml]

    content_types = (
        '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>'
        '<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">'
        '<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>'
        '<Default Extension="xml" ContentType="application/xml"/>'
        '<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>'
        '<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>'
        '<Override PartName="/xl/sharedStrings.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sharedStrings+xml"/>'
        '<Override PartName="/docProps/core.xml" ContentType="application/vnd.openxmlformats-package.core-properties+xml"/>'
        '<Override PartName="/docProps/app.xml" ContentType="application/vnd.openxmlformats-officedocument.extended-properties+xml"/>'
        + "".join(
            f'<Override PartName="/xl/worksheets/sheet{i}.xml" '
            'ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>'
            for i in range(1, len(all_sheets) + 1)
        )
        + '</Types>'
    )

    root_rels = (
        '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>'
        '<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">'
        '<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>'
        '<Relationship Id="rId2" Type="http://schemas.openxmlformats.org/package/2006/relationships/metadata/core-properties" Target="docProps/core.xml"/>'
        '<Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/extended-properties" Target="docProps/app.xml"/>'
        '</Relationships>'
    )

    wb_rels = (
        '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>'
        '<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">'
        + "".join(
            f'<Relationship Id="rId{i}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" '
            f'Target="worksheets/sheet{i}.xml"/>'
            for i in range(1, len(all_sheets) + 1)
        )
        + f'<Relationship Id="rId{len(all_sheets)+1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>'
        + f'<Relationship Id="rId{len(all_sheets)+2}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/sharedStrings" Target="sharedStrings.xml"/>'
        + '</Relationships>'
    )

    wb_xml = (
        '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>'
        '<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" '
        'xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">'
        '<workbookPr defaultThemeVersion="166925"/>'
        '<bookViews><workbookView activeTab="4"/></bookViews>'
        '<sheets>'
        + "".join(
            f'<sheet name="{escape(name)}" sheetId="{i}" r:id="rId{i}"/>'
            for i, name in enumerate(all_sheets, start=1)
        )
        + '</sheets>'
        '<calcPr calcId="191029" fullCalcOnLoad="1"/>'
        '</workbook>'
    )

    now_iso = dt.datetime.now(dt.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")
    core_xml = (
        '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>'
        '<cp:coreProperties xmlns:cp="http://schemas.openxmlformats.org/package/2006/metadata/core-properties" '
        'xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:dcterms="http://purl.org/dc/terms/" '
        'xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance">'
        '<dc:title>SkillShare X - Complete Software Testing Suite</dc:title>'
        '<dc:creator>SkillShare X QA Automation Framework</dc:creator>'
        f'<dcterms:created xsi:type="dcterms:W3CDTF">{now_iso}</dcterms:created>'
        f'<dcterms:modified xsi:type="dcterms:W3CDTF">{now_iso}</dcterms:modified>'
        '</cp:coreProperties>'
    )

    app_xml = (
        '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>'
        '<Properties xmlns="http://schemas.openxmlformats.org/officeDocument/2006/extended-properties" '
        'xmlns:vt="http://schemas.openxmlformats.org/officeDocument/2006/docPropsVTypes">'
        '<Application>SkillShare X Test Suite Generator</Application>'
        f'<HeadingPairs><vt:vector size="2" baseType="variant"><vt:variant><vt:lpstr>Worksheets</vt:lpstr></vt:variant>'
        f'<vt:variant><vt:i4>{len(all_sheets)}</vt:i4></vt:variant></vt:vector></HeadingPairs>'
        f'<TitlesOfParts><vt:vector size="{len(all_sheets)}" baseType="lpstr">'
        + "".join(f'<vt:lpstr>{escape(n)}</vt:lpstr>' for n in all_sheets)
        + '</vt:vector></TitlesOfParts></Properties>'
    )

    with zipfile.ZipFile(out_path, "w", zipfile.ZIP_DEFLATED) as zf:
        zf.writestr("[Content_Types].xml", content_types.encode("utf-8"))
        zf.writestr("_rels/.rels", root_rels.encode("utf-8"))
        zf.writestr("docProps/core.xml", core_xml.encode("utf-8"))
        zf.writestr("docProps/app.xml", app_xml.encode("utf-8"))
        zf.writestr("xl/workbook.xml", wb_xml.encode("utf-8"))
        zf.writestr("xl/_rels/workbook.xml.rels", wb_rels.encode("utf-8"))
        zf.writestr("xl/styles.xml", build_styles_xml().encode("utf-8"))
        zf.writestr("xl/sharedStrings.xml", sst.to_xml().encode("utf-8"))
        for i, xml in enumerate(all_xmls, start=1):
            zf.writestr(f"xl/worksheets/sheet{i}.xml", xml.encode("utf-8"))


def apply_executed_results(datasets: list[tuple[str, list[dict]]], results_path: Path) -> int:
    if not results_path.exists():
        return 0
    payload = json.loads(results_path.read_text(encoding="utf-8"))
    results = payload.get("results", {})
    allowed = {"Not Executed", "Passed", "Failed", "Blocked", "In Progress", "Skipped"}
    applied = 0
    for _, rows in datasets:
        for r in rows:
            entry = results.get(r["Test Case ID"])
            if not entry:
                continue
            status = entry.get("status", "Not Executed")
            if status not in allowed:
                raise ValueError(f"Invalid status '{status}' for {r['Test Case ID']}")
            r["Execution Status"] = status
            r["Actual Result"] = entry.get("actual", "")
            if entry.get("evidence"):
                r["Evidence Reference"] = entry["evidence"]
            if entry.get("remarks"):
                r["Remarks"] = entry["remarks"]
            applied += 1
    return applied


def main() -> None:
    datasets = [(name, builder()) for name, _, builder in SHEET_META]
    verify_uniqueness(datasets)
    applied = apply_executed_results(datasets, EXECUTED_RESULTS_PATH)
    write_workbook(datasets, OUT_PATH)
    size_kb = os.path.getsize(OUT_PATH) / 1024
    print(f"SUCCESS: Wrote {OUT_PATH} ({size_kb:.1f} KB) | Real executed overrides applied: {applied}")
    for name, rows in datasets:
        p = sum(1 for r in rows if r["Execution Status"] == "Passed")
        f = sum(1 for r in rows if r["Execution Status"] == "Failed")
        ne = sum(1 for r in rows if r["Execution Status"] == "Not Executed")
        print(f"  - {name}: {len(rows)} cases (Passed={p}, Failed={f}, Not Executed={ne})")
    print("  - Summary Dashboard: live formulas + synced cached values")


if __name__ == "__main__":
    main()
