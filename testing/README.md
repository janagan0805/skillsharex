# SkillShare X — Complete Testing, Automation, Security & Performance Framework

Isolated, production-quality QA framework built for **SkillShare X** without modifying application source code, UI, business logic, database schemas, or build configurations.

- **Excel Master Suite (1,200 unique test cases):** `testing/test-cases/Complete_Software_Testing_Suite.xlsx`
- **Mobile App Under Test:** `skillsharex/` (Android Kotlin/Jetpack Compose, `com.example.skillsharex`)
- **Web App Under Test:** `Skillsharex web/web-app/` (React 18, TypeScript, Vite 6, Tailwind CSS)
- **Backend API Under Test:** `skillsharex_backend/skillsharex_backend/` (PHP 8 + MySQL, 71 endpoints)
- **GitHub Repository:** `https://github.com/janagan0805/skillsharex.git` (`main`)

---

## 1. Directory Architecture

```text
testing/
├── mobile/                  # Appium (Python + pytest + UiAutomator2) POM suite + API contract tests
│   ├── config/              # Environment-driven Appium capabilities & safety guard
│   ├── pages/               # Onboarding, Login, SignUp, MainScaffold Page Objects
│   ├── tests/               # Smoke, auth, core flow & stdlib API contract specs
│   └── reports/             # Failure screenshots, HTML, JUnit XML
├── website/                 # Playwright (TypeScript) E2E, responsive, a11y & security specs
│   ├── pages/               # AuthPage & AppShellPage POMs
│   ├── tests/               # auth.spec.ts, navigation.spec.ts, security_a11y_ux.spec.ts
│   └── reports/             # HTML report, JSON, JUnit XML, traces
├── security/
│   ├── scanners/            # static_security_audit.py (read-only) & api_security_checks.py
│   ├── configurations/      # Semgrep, Bandit, Trivy, OWASP ZAP, Dependency-Check, MobSF
│   └── reports/             # HTML, JSON, CSV, JUnit XML security evidence reports
├── performance/
│   ├── scenarios/           # scenarios.json & Apache JMeter skillsharex_load_plan.jmx
│   ├── scripts/             # k6 smoke/load/stress/spike/soak/auth, Locust, Python smoke probe
│   └── reports/             # k6 summary JSON & probe outputs
├── test-data/               # Synthetic fixtures & env.example (no real PII or secrets)
├── test-cases/              # Complete_Software_Testing_Suite.xlsx (5 sheets, 1,200 cases)
├── scripts/                 # Excel generator, framework validator, unified report builder
├── documentation/           # ARCHITECTURE_SUMMARY.md, DEFECTS_AND_FINDINGS.md, TEST_STRATEGY.md
├── reports/                 # Unified HTML/JSON/CSV summary dashboard
└── README.md
```

---

## 2. Prerequisites & Setup

| Suite | Required Tools |
|---|---|
| Core / Excel / Static Security / Validator | Python 3.11+ (uses stdlib — zero extra packages required) |
| Mobile UI Automation | JDK 17, Android SDK/Emulator (API 34), Node.js 20+, Appium (`npm i -g appium`), UiAutomator2 driver, `pip install -r testing/mobile/requirements.txt` |
| Website Automation | Node.js 20+, `cd testing/website && npm install && npx playwright install` |
| Deep Security Scanning | Semgrep, Bandit, Trivy, Docker (for OWASP ZAP / MobSF), OWASP Dependency-Check |
| Load & Performance | k6 (`https://k6.io`), optionally Locust (`pip install locust`) or Apache JMeter 5.6+ |

Copy environment defaults before running live tests:
```powershell
Copy-Item testing\test-data\env.example testing\test-data\.env
```
*(Never commit `.env` files or real credentials.)*

---

## 3. Running Each Suite

### Generate Excel Workbook (1,200 Unique Cases)
```powershell
python testing\scripts\generate_test_suite_excel.py
```

### Validate Entire Framework
```powershell
python testing\scripts\validate_framework.py
```

### Security Testing
```powershell
# Read-only static audit across PHP, React/TS, and Android (works offline, zero installs)
python testing\security\scanners\static_security_audit.py

# Safe API security checks (requires local XAMPP/staging backend)
python testing\security\scanners\api_security_checks.py

# Optional deep scanners (when installed)
semgrep --config testing\security\configurations\semgrep-rules.yml .
trivy fs --config testing\security\configurations\trivy.yaml .
bandit -c testing\security\configurations\bandit.yaml -r testing\
```

### Mobile Testing (Appium + Gradle)
```powershell
# Existing Android JVM unit tests
cd skillsharex
.\gradlew.bat testDebugUnitTest

# Build debug APK and run Appium suite (requires running Appium server + emulator)
.\gradlew.bat assembleDebug
cd ..
pytest testing\mobile\tests -m "requires_device" --html=testing\mobile\reports\appium_report.html --self-contained-html

# API contract checks (no emulator needed; requires local PHP/MySQL backend)
pytest testing\mobile\tests\test_mobile_api_contract.py
```

### Website Testing (Playwright)
```powershell
cd testing\website
npm install
npx playwright install chromium
npm run typecheck
npm run test:list
npm run test:chromium
```

### Performance Testing (k6 / Locust / JMeter)
```powershell
# Safe Python sequential smoke probe (requires local backend)
python testing\performance\scripts\perf_runner.py

# k6 conservative baseline (5 simulated VUs, 30s)
k6 run testing\performance\scripts\k6_smoke.js

# Gradual load / auth / spike / stress / soak (staging ONLY)
k6 run testing\performance\scripts\k6_load.js
k6 run testing\performance\scripts\k6_auth_workflow.js
k6 run testing\performance\scripts\k6_spike.js
k6 run testing\performance\scripts\k6_stress.js
k6 run testing\performance\scripts\k6_soak.js

# Alternative runners
locust -f testing\performance\scripts\locustfile.py --host http://localhost/skillsharex_backend
jmeter -n -t testing\performance\scenarios\skillsharex_load_plan.jmx -l testing\performance\reports\jmeter.jtl
```

### Generate Unified Report
```powershell
python testing\scripts\generate_unified_report.py
```

---

## 4. GitHub Actions Workflows

Four workflows live in `.github/workflows/`:

1. **`mobile-tests.yml`** — Push/PR runs Appium Python syntax & discovery + Android JVM unit tests (`testDebugUnitTest`). Manual `workflow_dispatch` supports `run_emulator_appium=true` to build the debug APK and run Appium on an Android API 34 emulator.
2. **`website-tests.yml`** — Push/PR runs `npm run typecheck` & `npm run build` on `Skillsharex web/web-app/`, then runs Playwright against the built SPA served locally.
3. **`security-tests.yml`** — Push/PR runs the read-only Python static security audit and framework validator. Manual `workflow_dispatch` enables Semgrep, Trivy, and OWASP ZAP baseline scan (using `STAGING_WEB_URL` secret).
4. **`performance-tests.yml`** — Manual `workflow_dispatch` ONLY with selectable profile (`smoke`/`load`/`auth_workflow`/`spike`/`stress`), VU cap, and duration. Requires `STAGING_API_BASE_URL` secret.

Recommended GitHub Repository Secrets:
- `STAGING_API_BASE_URL` (staging only — never production)
- `STAGING_WEB_URL` (staging only)
- `QA_LEARNER_EMAIL` / `QA_LEARNER_PASSWORD` (synthetic QA account)

---

## 5. Known Limitations

- Local environment used for framework generation has **Python 3.13 + Git**, without Node.js/npm, JDK/Android SDK, k6, Semgrep, Trivy, Apache/PHP, or MySQL.
- Consequently, **runtime mobile UI, Playwright browser, and k6 load tests were NOT executed on this host** and remain honestly marked `Not Executed` in `Complete_Software_Testing_Suite.xlsx` and `testing/reports/unified_summary.html`.
- All **read-only static security findings** discovered during real scanning are documented with exact file/line evidence in `testing/documentation/DEFECTS_AND_FINDINGS.md` and `testing/security/reports/`.
- Simulated virtual users (VUs) in k6/Locust/JMeter represent concurrent HTTP clients, **not** distinct registered database accounts.
