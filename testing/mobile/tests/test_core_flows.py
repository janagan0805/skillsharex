"""Executable Appium navigation & core feature tests (MOB-071..MOB-250)."""

from __future__ import annotations

import pytest

from pages.auth_pages import LoginPage, OnboardingPage
from pages.main_pages import MainScaffoldPage


def _ensure_logged_in(driver, mobile_cfg) -> MainScaffoldPage:
    if not mobile_cfg.qa_password:
        pytest.skip("Set QA_LEARNER_PASSWORD env var to run authenticated mobile flows.")
    OnboardingPage(driver).skip_if_present()
    login = LoginPage(driver)
    if login.is_loaded():
        login.login(mobile_cfg.qa_email, mobile_cfg.qa_password)
    return MainScaffoldPage(driver)


@pytest.mark.core
@pytest.mark.requires_device
def test_mob_072_switch_all_bottom_nav_tabs(driver, mobile_cfg):
    """MOB-072: Cycling Home -> Commu -> Learnings -> Mentors -> Profile -> Home succeeds."""
    scaffold = _ensure_logged_in(driver, mobile_cfg)
    for action in (
        scaffold.open_community,
        scaffold.open_learnings,
        scaffold.open_mentors,
        scaffold.open_profile,
        scaffold.open_home,
    ):
        action()
        assert all(scaffold.all_tabs_visible().values()), "BottomNavBar must remain intact across tabs"


@pytest.mark.core
@pytest.mark.requires_device
def test_mob_169_community_tab_loads(driver, mobile_cfg):
    """MOB-169: Community tab renders without fatal crash."""
    scaffold = _ensure_logged_in(driver, mobile_cfg)
    scaffold.open_community()
    assert scaffold.is_text_visible("Commu", timeout=5)


@pytest.mark.core
@pytest.mark.requires_device
def test_mob_093_mentors_tab_loads(driver, mobile_cfg):
    """MOB-093: Mentors directory tab renders."""
    scaffold = _ensure_logged_in(driver, mobile_cfg)
    scaffold.open_mentors()
    assert scaffold.is_text_visible("Mentors", timeout=5)


@pytest.mark.core
@pytest.mark.requires_device
def test_mob_195_profile_tab_loads(driver, mobile_cfg):
    """MOB-195: Profile tab renders user section."""
    scaffold = _ensure_logged_in(driver, mobile_cfg)
    scaffold.open_profile()
    assert scaffold.is_text_visible("Profile", timeout=5)
