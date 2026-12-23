"""Page Objects for SkillShare X MainScaffold bottom navigation tabs (Routes.kt)."""

from __future__ import annotations

from .base_page import BasePage


class MainScaffoldPage(BasePage):
    """Exact BottomNavBar labels from skillsharex/.../navigation/Routes.kt."""

    TAB_HOME = ("xpath", "//*[@text='Home']")
    TAB_COMMUNITY = ("xpath", "//*[@text='Commu']")
    TAB_LEARNINGS = ("xpath", "//*[@text='Learnings']")
    TAB_MENTORS = ("xpath", "//*[@text='Mentors']")
    TAB_PROFILE = ("xpath", "//*[@text='Profile']")

    def all_tabs_visible(self) -> dict[str, bool]:
        return {
            "Home": self.is_text_visible("Home", timeout=5),
            "Commu": self.is_text_visible("Commu", timeout=3),
            "Learnings": self.is_text_visible("Learnings", timeout=3),
            "Mentors": self.is_text_visible("Mentors", timeout=3),
            "Profile": self.is_text_visible("Profile", timeout=3),
        }

    def open_home(self) -> None:
        self.click(self.TAB_HOME)

    def open_community(self) -> None:
        self.click(self.TAB_COMMUNITY)

    def open_learnings(self) -> None:
        self.click(self.TAB_LEARNINGS)

    def open_mentors(self) -> None:
        self.click(self.TAB_MENTORS)

    def open_profile(self) -> None:
        self.click(self.TAB_PROFILE)
