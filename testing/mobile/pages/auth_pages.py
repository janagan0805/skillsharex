"""Page Objects for SkillShare X Onboarding, Login, Sign Up, and Forgot Password screens."""

from __future__ import annotations

from .base_page import BasePage


class OnboardingPage(BasePage):
    GET_STARTED_BTN = ("xpath", "//*[@text='Get Started']")
    NEXT_BTN = ("xpath", "//*[@text='Next']")
    SKIP_BTN = ("xpath", "//*[@text='Skip']")

    def is_loaded(self) -> bool:
        return self.is_text_visible("Get Started", timeout=10) or self.is_text_visible("Next", timeout=5)

    def tap_get_started(self) -> None:
        self.click(self.GET_STARTED_BTN)

    def skip_if_present(self) -> None:
        if self.is_text_visible("Skip", timeout=3):
            self.click(self.SKIP_BTN)
        elif self.is_text_visible("Get Started", timeout=3):
            self.click(self.GET_STARTED_BTN)


class LoginPage(BasePage):
    TITLE = ("xpath", "//*[contains(@text, 'Login') or contains(@text, 'Skillsharex')]")
    EMAIL_FIELD = ("xpath", "//android.widget.EditText[1]")
    PASSWORD_FIELD = ("xpath", "//android.widget.EditText[2]")
    LOGIN_BTN = ("xpath", "//*[@text='Login' or @text='Sign In']")
    SIGNUP_LINK = ("xpath", "//*[contains(@text, 'Sign Up') or contains(@text, 'Create Account')]")
    FORGOT_LINK = ("xpath", "//*[contains(@text, 'Forgot Password')]")

    def is_loaded(self) -> bool:
        return self.is_text_visible("Login", timeout=10)

    def login(self, email: str, password: str) -> None:
        self.type_text(self.EMAIL_FIELD, email)
        self.type_text(self.PASSWORD_FIELD, password)
        self.click(self.LOGIN_BTN)

    def open_signup(self) -> None:
        self.click(self.SIGNUP_LINK)

    def open_forgot_password(self) -> None:
        self.click(self.FORGOT_LINK)


class SignUpPage(BasePage):
    NAME_FIELD = ("xpath", "//android.widget.EditText[1]")
    EMAIL_FIELD = ("xpath", "//android.widget.EditText[2]")
    PHONE_FIELD = ("xpath", "//android.widget.EditText[3]")
    PASSWORD_FIELD = ("xpath", "//android.widget.EditText[4]")
    SUBMIT_BTN = ("xpath", "//*[@text='Sign Up' or @text='Register']")

    def is_loaded(self) -> bool:
        return self.is_text_visible("Sign Up", timeout=8) or self.is_text_visible("Create", timeout=5)

    def submit_registration(self, full_name: str, email: str, phone: str, password: str) -> None:
        self.type_text(self.NAME_FIELD, full_name)
        self.type_text(self.EMAIL_FIELD, email)
        self.type_text(self.PHONE_FIELD, phone)
        self.type_text(self.PASSWORD_FIELD, password)
        self.click(self.SUBMIT_BTN)
