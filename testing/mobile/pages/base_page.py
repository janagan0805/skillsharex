"""Base Page Object for SkillShare X Appium UiAutomator2 automation."""

from __future__ import annotations

from pathlib import Path
from typing import Tuple

Locator = Tuple[str, str]


class BasePage:
    def __init__(self, driver, timeout: int = 15) -> None:
        from selenium.webdriver.support.ui import WebDriverWait

        self.driver = driver
        self.wait = WebDriverWait(driver, timeout)

    def find_visible(self, locator: Locator):
        from selenium.webdriver.support import expected_conditions as EC

        return self.wait.until(EC.visibility_of_element_located(locator))

    def click(self, locator: Locator) -> None:
        from selenium.webdriver.support import expected_conditions as EC

        self.wait.until(EC.element_to_be_clickable(locator)).click()

    def type_text(self, locator: Locator, text: str) -> None:
        el = self.find_visible(locator)
        el.clear()
        el.send_keys(text)

    def is_text_visible(self, text: str, timeout: int = 5) -> bool:
        try:
            from selenium.webdriver.support import expected_conditions as EC
            from selenium.webdriver.support.ui import WebDriverWait

            WebDriverWait(self.driver, timeout).until(
                EC.visibility_of_element_located(("xpath", f"//*[contains(@text, '{text}')]"))
            )
            return True
        except Exception:
            return False

    def capture_screenshot(self, name: str, reports_dir: str = "testing/mobile/reports") -> Path:
        out_dir = Path(reports_dir)
        out_dir.mkdir(parents=True, exist_ok=True)
        path = out_dir / f"{name}.png"
        self.driver.save_screenshot(str(path))
        return path

    def go_back(self) -> None:
        self.driver.back()
