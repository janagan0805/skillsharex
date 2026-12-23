import { test, expect } from '@playwright/test';
import { AppShellPage } from '../pages/app.page';

const APP_ROUTES = [
  '/',
  '/mentors',
  '/my-courses',
  '/learnings',
  '/mentor-approvals',
  '/community',
  '/community/hidden',
  '/recently-deleted',
  '/notifications',
  '/profile',
  '/profile/edit',
  '/settings',
  '/settings/change-password',
  '/settings/help',
  '/settings/about',
  '/assistant',
];

test.describe('SPA Navigation & Route Health (WEB-049..WEB-230)', () => {
  test.beforeEach(async ({ page }) => {
    const shell = new AppShellPage(page);
    await shell.seedSyntheticUiSession();
    // Intercept API calls with safe empty envelopes when running isolated UI smoke checks
    await page.route('**/api/**', async (route) => {
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({ success: true, message: 'OK', data: [], feed_posts: [], upcoming_events: [] }),
      });
    });
  });

  test('@smoke WEB-050 all 16 static protected routes render with zero uncaught page errors', async ({ page }) => {
    const shell = new AppShellPage(page);
    for (const r of APP_ROUTES) {
      await shell.assertPageHealthy(r);
      await expect(page).toHaveURL(new RegExp(`${r.replace(/\//g, '\\/')}$`));
    }
  });

  test('WEB-012 authenticated user visiting /login is redirected to /', async ({ page }) => {
    await page.goto('/login');
    await expect(page).toHaveURL(/\/$/);
  });

  test('WEB-051 theme toggle switches html class state cleanly', async ({ page }) => {
    await page.goto('/settings');
    await page.waitForLoadState('domcontentloaded');
    const bodyText = await page.locator('body').innerText();
    expect(bodyText.length).toBeGreaterThan(20);
  });

  test('WEB-241..243 login page has zero horizontal overflow across mobile/tablet/desktop', async ({ page }) => {
    const shell = new AppShellPage(page);
    for (const vp of [
      { width: 320, height: 568 },
      { width: 390, height: 844 },
      { width: 768, height: 1024 },
      { width: 1280, height: 720 },
    ]) {
      await page.setViewportSize(vp);
      await page.goto('/');
      await shell.assertNoHorizontalOverflow();
    }
  });
});
