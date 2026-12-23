import { test, expect } from '@playwright/test';
import { AppShellPage } from '../pages/app.page';

test.describe('Browser Security, Accessibility & UX Checks (WEB-251..WEB-300)', () => {
  test('WEB-260 html element exposes valid lang attribute', async ({ page }) => {
    await page.goto('/login');
    const lang = await page.locator('html').getAttribute('lang');
    expect(lang && lang.length >= 2).toBeTruthy();
  });

  test('WEB-264 password input uses type=password by default and no credentials in URL', async ({ page }) => {
    let seenUrl = '';
    page.on('request', (req) => {
      if (req.url().includes('login.php')) seenUrl = req.url();
    });
    await page.route('**/api/auth/login.php', (r) =>
      r.fulfill({ status: 200, contentType: 'application/json', body: '{"status":"error","message":"Invalid"}' })
    );
    await page.goto('/login');
    const pw = page.locator('input[type="password"]').first();
    await expect(pw).toHaveAttribute('type', 'password');
    await page.locator('input[type="email"]').first().fill('qa@example.test');
    await pw.fill('DoNotLeakInUrl!123');
    await page.locator('button[type="submit"]').first().click();
    await page.waitForTimeout(300);
    expect(seenUrl).not.toContain('DoNotLeakInUrl');
  });

  test('WEB-165 community feed escapes XSS probe payload safely', async ({ page }) => {
    const shell = new AppShellPage(page);
    await shell.seedSyntheticUiSession();
    await page.route('**/api/**', async (route) => {
      if (route.request().url().includes('community/feed.php')) {
        await route.fulfill({
          status: 200,
          contentType: 'application/json',
          body: JSON.stringify({
            feed_posts: [
              {
                post_id: '99',
                author_id: 2,
                post_type: 'discussion',
                user_name: 'QA User',
                user_avatar_url: null,
                post_title: '<img src=x onerror="window.__qa_xss=1"> Probe',
                post_content: '<script>window.__qa_xss=1</script> Safe check',
                post_image: null,
                like_count: 0,
                comment_count: 0,
                is_liked: false,
                timestamp: '2026-12-23T10:00:00Z',
              },
            ],
            upcoming_events: [],
          }),
        });
      } else {
        await route.fulfill({ status: 200, contentType: 'application/json', body: '{"success":true,"data":[]}' });
      }
    });
    await page.goto('/community');
    const xssFlag = await page.evaluate(() => (window as unknown as Record<string, unknown>).__qa_xss);
    expect(xssFlag).toBeUndefined();
  });

  test('WEB-276 login DOMContentLoaded finishes under 3000ms locally', async ({ page }) => {
    await page.goto('/login');
    const dclMs = await page.evaluate(() => {
      const nav = performance.getEntriesByType('navigation')[0] as PerformanceNavigationTiming | undefined;
      return nav ? nav.domContentLoadedEventEnd : 0;
    });
    expect(dclMs).toBeLessThan(3000);
  });
});
