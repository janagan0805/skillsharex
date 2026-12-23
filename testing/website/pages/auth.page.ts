import { Page, Locator, expect } from '@playwright/test';

export class AuthPage {
  readonly page: Page;
  readonly emailInput: Locator;
  readonly passwordInput: Locator;
  readonly submitButton: Locator;
  readonly registerLink: Locator;
  readonly forgotLink: Locator;

  constructor(page: Page) {
    this.page = page;
    this.emailInput = page.locator('input[type="email"], input[name="email"]').first();
    this.passwordInput = page.locator('input[type="password"], input[name="password"]').first();
    this.submitButton = page.locator('button[type="submit"]').first();
    this.registerLink = page.locator('a[href="/register"]').first();
    this.forgotLink = page.locator('a[href="/forgot-password"]').first();
  }

  async gotoLogin() {
    await this.page.goto('/login');
    await expect(this.emailInput).toBeVisible();
  }

  async gotoRegister() {
    await this.page.goto('/register');
    await expect(this.emailInput).toBeVisible();
  }

  async gotoForgotPassword() {
    await this.page.goto('/forgot-password');
    await expect(this.emailInput).toBeVisible();
  }

  async login(email: string, password: string) {
    await this.emailInput.fill(email);
    await this.passwordInput.fill(password);
    await this.submitButton.click();
  }
}
