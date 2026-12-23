# SkillShare X — Master Test Strategy

## 1. Objective

Establish a maintainable, reproducible, isolated QA, Security, Performance, and CI/CD testing framework covering all three tiers of SkillShare X:
1. **Mobile App** (`skillsharex/` — Android Kotlin/Compose) — **300** test cases (`MOB-001`..`MOB-300`)
2. **Website** (`Skillsharex web/web-app/` — React/TypeScript/Vite SPA) — **300** test cases (`WEB-001`..`WEB-300`)
3. **Security & Vulnerability** (Full stack, OWASP Top 10 / API Top 10 / MASVS) — **300** test cases (`SEC-001`..`SEC-300`)
4. **Load & Performance** (PHP API, MySQL queries, SPA rendering, AI endpoints) — **300** test cases (`PERF-001`..`PERF-300`)

**Total Test Cases:** **1,200** unique test cases managed in `testing/test-cases/Complete_Software_Testing_Suite.xlsx`.

## 2. Tool Selection Rationale

| Area | Selected Tooling | Rationale |
|---|---|---|
| Mobile UI Automation | **Appium (Python + pytest + UiAutomator2)** + existing **Espresso/Compose** unit/instrumented specs | Appium works out-of-the-box with built APKs (`com.example.skillsharex`) using Page Object Model, integrates cleanly with pytest reporting (HTML/JSON/JUnit), and avoids modifying Android Gradle files. |
| Website Automation | **Playwright (`@playwright/test`, TypeScript)** | Matches web app's TypeScript stack, supports Chromium/Firefox/WebKit, mobile viewports, network interception, accessibility assertions, screenshots/traces on failure, and HTML/JSON/JUnit reporting. |
| Security Testing | **Custom Python Static Audit Scanner** + **Semgrep**, **Bandit**, **Trivy**, **OWASP ZAP Baseline**, **OWASP Dependency-Check**, **MobSF** | Static audit runs immediately with zero external installs and produces exact evidence. Semgrep/Trivy/ZAP/MobSF/Dependency-Check provide deep SAST/SCA/DAST/mobile coverage in CI or local Docker. |
| Performance Testing | **k6** (primary) + **Locust** (Python) + **Apache JMeter** (`.jmx`) | k6 is lightweight, scriptable in JS with strict threshold gates and JSON summaries; Locust/JMeter provide alternative team-friendly execution options. |
| Test Management | **Excel (`Complete_Software_Testing_Suite.xlsx`)** | 5-worksheet OpenXML workbook with AutoFilter, frozen headers, data-validation dropdowns, conditional formatting, and formula-driven Summary Dashboard. |

## 3. Environment & Safety Boundaries

- **Isolation:** All test assets reside strictly under `testing/` and `.github/workflows/`.
- **Targets:** Active tests run **only** against local (`http://localhost/skillsharex_backend`, `http://localhost:5173`) or explicitly authorized staging environments. External/production hosts are rejected by script safety guards.
- **No Destructive Data Ops:** Synthetic test fixtures live in `testing/test-data/`. No real customer PII is used.
- **Secrets Hygiene:** Credentials, SMTP passwords, Gemini API keys, and staging URLs are supplied exclusively via environment variables / GitHub Secrets.
- **Gradual Load Ramp:** Performance tests start with conservative smoke/baseline VU profiles (1–5 VUs) and cap stress/spike levels to protect local/staging environments.

## 4. Automation vs. Manual Coverage

- **Automated (Executable Scripts Provided):** Core smoke, functional happy/negative paths, API contract & input validation, static security rules, header/CORS checks, and k6/Locust/JMeter performance profiles.
- **Semi-Automated / Requires Environment:** Appium tests (require built APK + emulator/device + running backend), Playwright E2E (requires Node/npm + built SPA + running backend), ZAP/MobSF/Trivy/Semgrep (require respective binaries/Docker).
- **Manual:** Physical-device hardware behavior (calls, microphone, battery/thermal, Doze mode), screen-reader usability (TalkBack/NVDA), visual/design review, complex social-engineering/business-logic threat modeling, and server-side DB profiling (`EXPLAIN ANALYZE`).

## 5. Entry & Exit Criteria

- **Entry:** Clean build of target app, running staging DB seeded with synthetic fixtures, required env vars set.
- **Exit (Release Gate):**
  - 100% of Critical/Blocker tests executed with zero open Blocker defects.
  - Pass rate >= 95% for automated smoke/regression suites.
  - Zero unresolved Critical/High security vulnerabilities without documented risk acceptance.
  - API p95 latency within documented SLA targets under target baseline load with error rate < 1%.

## 6. Honest Execution Reporting

All 1,200 Excel test cases initialize to `Not Executed`. Automated results are never fabricated as `Passed`. Each report clearly separates executed checks (e.g., static security audit and framework validation) from unexecuted runtime checks requiring external services/devices.
