"""Environment-driven Appium configuration for SkillShare X Android (com.example.skillsharex)."""

from __future__ import annotations

import os
from dataclasses import dataclass
from urllib.parse import urlparse


def _is_local_host(url: str) -> bool:
    host = (urlparse(url).hostname or "").lower()
    return host in ("localhost", "127.0.0.1", "10.0.2.2", "::1")


@dataclass(frozen=True)
class MobileTestConfig:
    appium_server_url: str
    platform_version: str
    device_name: str
    app_path: str
    app_package: str
    app_activity: str
    api_base_url: str
    qa_email: str
    qa_password: str
    qa_user_id: int
    allow_non_local: bool

    @classmethod
    def from_env(cls) -> "MobileTestConfig":
        api_url = os.getenv("API_BASE_URL", "http://localhost/skillsharex_backend").rstrip("/")
        allow_non_local = os.getenv("ALLOW_NON_LOCAL_TARGET", "false").lower() == "true"
        if not _is_local_host(api_url) and not allow_non_local:
            raise ValueError(
                f"Refusing non-local API target '{api_url}'. "
                "Set ALLOW_NON_LOCAL_TARGET=true only for an authorized staging environment."
            )
        return cls(
            appium_server_url=os.getenv("APPIUM_SERVER_URL", "http://127.0.0.1:4723"),
            platform_version=os.getenv("ANDROID_PLATFORM_VERSION", "14"),
            device_name=os.getenv("ANDROID_DEVICE_NAME", "Android Emulator"),
            app_path=os.getenv("ANDROID_APP_PATH", "skillsharex/app/build/outputs/apk/debug/app-debug.apk"),
            app_package=os.getenv("ANDROID_APP_PACKAGE", "com.example.skillsharex"),
            app_activity=os.getenv("ANDROID_APP_ACTIVITY", ".MainActivity"),
            api_base_url=api_url,
            qa_email=os.getenv("QA_LEARNER_EMAIL", "qa.learner1@example.test"),
            qa_password=os.getenv("QA_LEARNER_PASSWORD", ""),
            qa_user_id=int(os.getenv("QA_LEARNER_USER_ID", "0") or "0"),
            allow_non_local=allow_non_local,
        )

    def to_appium_caps(self) -> dict:
        return {
            "platformName": "Android",
            "appium:automationName": "UiAutomator2",
            "appium:platformVersion": self.platform_version,
            "appium:deviceName": self.device_name,
            "appium:app": os.path.abspath(self.app_path),
            "appium:appPackage": self.app_package,
            "appium:appActivity": self.app_activity,
            "appium:noReset": False,
            "appium:autoGrantPermissions": False,
            "appium:newCommandTimeout": 120,
        }
