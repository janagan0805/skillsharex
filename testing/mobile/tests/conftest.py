"""Pytest fixtures for SkillShare X Appium mobile suite.
Captures failure screenshots automatically when an Appium driver session is active.
"""

from __future__ import annotations

import os
import sys
from pathlib import Path

import pytest

MOBILE_ROOT = Path(__file__).resolve().parent.parent
if str(MOBILE_ROOT) not in sys.path:
    sys.path.insert(0, str(MOBILE_ROOT))

from config.appium_config import MobileTestConfig


@pytest.fixture(scope="session")
def mobile_cfg() -> MobileTestConfig:
    return MobileTestConfig.from_env()


@pytest.fixture()
def driver(mobile_cfg: MobileTestConfig, request: pytest.FixtureRequest):
    if not os.path.exists(mobile_cfg.app_path):
        pytest.skip(f"APK not found at {mobile_cfg.app_path}. Build debug APK first.")
    try:
        from appium import webdriver
        from appium.options.android import UiAutomator2Options
    except ImportError:
        pytest.skip("Appium-Python-Client not installed. Run: pip install -r testing/mobile/requirements.txt")

    options = UiAutomator2Options().load_capabilities(mobile_cfg.to_appium_caps())
    drv = webdriver.Remote(mobile_cfg.appium_server_url, options=options)
    yield drv
    if request.node.rep_call.failed if hasattr(request.node, "rep_call") else False:
        reports_dir = MOBILE_ROOT / "reports"
        reports_dir.mkdir(parents=True, exist_ok=True)
        drv.save_screenshot(str(reports_dir / f"FAIL_{request.node.name}.png"))
    drv.quit()


@pytest.hookimpl(hookwrapper=True)
def pytest_runtest_makereport(item, call):
    outcome = yield
    rep = outcome.get_result()
    setattr(item, f"rep_{rep.when}", rep)
