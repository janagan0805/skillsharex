import { test, expect } from '@playwright/test';
import { AuthPage } from '../pages/auth.page';

const qaEmail = process.env.QA_LEARNER_EMAIL || 'qa.learner1@example.test';
const qaPassword = process.env.QA_LEARNER_PASSWORD || '';

test.describe('Authentication & Guest Routes (WEB-001..WEB-048)', () => {
  test('@smoke WEB-001 unauthenticated root redirects to /login', async ({ page }) => {
    await page.goto('/');
    await expect(page).toHaveURL(/\/login$/);
  });

  test('@smoke WEB-002 login page renders core form controls', async ({ page }) => {
    const auth = new AuthPage(page);
    await auth.gotoLogin();
    await expect(auth.passwordInput).toBeVisible();
    await expect(auth.submitButton).toBeVisible();
    await expect(auth.registerLink).toBeVisible();
    await expect(auth.forgotLink).toBeVisible();
  });

  test('WEB-003 direct /register navigation renders form', async ({ page }) => {
    const auth = new AuthPage(page);
    await auth.gotoRegister();
    await expect(page).toHaveURL(/\/register$/);
  });

  test('WEB-004 direct /forgot-password navigation renders form', async ({ page }) => {
    const auth = new AuthPage(page);
    await auth.gotoForgotPassword();
    await expect(page).toHaveURL(/\/forgot-password$/);
  });

  test('WEB-005 unknown path falls back cleanly to /login', async ({ page }) => {
    await page.goto('/does-not-exist-qa-route');
    await expect(page).toHaveURL(/\/login$/);
  });

  test('WEB-006..011 protected routes redirect guests to /login', async ({ page }) => {
    for (const route of ['/mentors', '/courses/1', '/profile', '/settings/change-password', '/community', '/assistant']) {
      await page.goto(route);
      await expect(page).toHaveURL(/\/login$/);
    }
  });

  test('WEB-019 corrupt localStorage user falls back safely to /login', async ({ page }) => {
    await page.addInitScript(() => window.localStorage.setItem('skillsharex_user', '{invalid-json'));
    await page.goto('/');
    await expect(page).toHaveURL(/\/login$/);
  });

  test('WEB-024 wrong password stays on /login with error feedback', async ({ page }) => {
    await page.route('**/api/auth/login.php', async (route) => {
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({ status: 'error', message: 'Invalid password' }),
      });
    });
    const auth = new AuthPage(page);
    await auth.gotoLogin();
    await auth.login(qaEmail, 'WrongPass!999');
    await expect(page).toHaveURL(/\/login$/);
    await expect(page.getByText(/invalid password/i)).toBeVisible();
  });

  test('@smoke WEB-021 valid login (mocked or live) navigates to dashboard', async ({ page }) => {
    if (!qaPassword) {
      await page.route('**/api/auth/login.php', async (route) => {
        await route.fulfill({
          status: 200,
          contentType: 'application/json',
          body: JSON.stringify({
            status: 'success',
            message: 'Login successful',
            user: { id: 1, full_name: 'QA Learner One', email: qaEmail, role: 'learner', profile_image: null },
          }),
        });
      });
    }
    const auth = new AuthPage(page);
    await auth.gotoLogin();
    await auth.login(qaEmail, qaPassword || 'SyntheticMockOnly');
    await expect(page).toHaveURL(/\/$/);
  });
});
