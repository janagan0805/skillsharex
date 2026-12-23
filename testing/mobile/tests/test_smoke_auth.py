"""Executable Appium smoke & authentication tests mapped to MOB-001..MOB-070."""

from __future__ import annotations

import pytest

from pages.auth_pages import LoginPage, OnboardingPage, SignUpPage
from pages.main_pages import MainScaffoldPage


@pytest.mark.smoke
@pytest.mark.requires_device
def test_mob_003_cold_launch_and_onboarding_to_login(driver):
    """MOB-003 / MOB-009: Cold launch reaches Onboarding and 'Get Started' opens Login."""
    onboarding = OnboardingPage(driver)
    assert onboarding.is_loaded(), "Expected onboarding controls after splash exit"
    onboarding.tap_get_started()
    login = LoginPage(driver)
    assert login.is_loaded(), "Expected LoginScreen after tapping Get Started"


@pytest.mark.auth
@pytest.mark.requires_device
def test_mob_021_navigate_login_to_signup(driver):
    """MOB-021: Tapping Sign Up on LoginScreen opens SignUpScreen."""
    OnboardingPage(driver).skip_if_present()
    login = LoginPage(driver)
    assert login.is_loaded()
    login.open_signup()
    assert SignUpPage(driver).is_loaded(), "Expected SignUpScreen inputs"


@pytest.mark.auth
@pytest.mark.requires_device
def test_mob_047_empty_login_shows_validation(driver):
    """MOB-047: Submitting empty login form stays on LoginScreen with error."""
    OnboardingPage(driver).skip_if_present()
    login = LoginPage(driver)
    login.click(login.LOGIN_BTN)
    assert login.is_loaded(), "Must remain on LoginScreen when credentials are blank"


@pytest.mark.auth
@pytest.mark.requires_device
def test_mob_049_invalid_password_stays_on_login(driver, mobile_cfg):
    """MOB-049: Wrong password is rejected and keeps user on LoginScreen."""
    OnboardingPage(driver).skip_if_present()
    login = LoginPage(driver)
    login.login(mobile_cfg.qa_email, "DefinitelyWrongPass!999")
    assert login.is_loaded(), "Invalid password must not enter HomeDashboardScreen"


@pytest.mark.smoke
@pytest.mark.auth
@pytest.mark.requires_device
def test_mob_046_valid_login_displays_five_bottom_tabs(driver, mobile_cfg):
    """MOB-046 / MOB-071: Valid login enters MainScaffold with all 5 bottom tabs."""
    if not mobile_cfg.qa_password:
        pytest.skip("Set QA_LEARNER_PASSWORD env var to run authenticated Appium login test.")
    OnboardingPage(driver).skip_if_present()
    LoginPage(driver).login(mobile_cfg.qa_email, mobile_cfg.qa_password)
    scaffold = MainScaffoldPage(driver)
    tabs = scaffold.all_tabs_visible()
    assert all(tabs.values()), f"Expected all 5 bottom tabs visible, got {tabs}"
