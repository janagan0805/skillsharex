import { Page, expect } from '@playwright/test';

export class AppShellPage {
  readonly page: Page;

  constructor(page: Page) {
    this.page = page;
  }

  /**
   * Injects a synthetic localStorage session ONLY for UI rendering / routing smoke checks
   * against mocked APIs. Never use to bypass backend auth testing.
   */
  async seedSyntheticUiSession(user = {
    id: 1,
    full_name: 'QA Learner One',
    email: 'qa.learner1@example.test',
    role: 'learner',
    profile_image: null,
  }) {
    await this.page.addInitScript((payload) => {
      window.localStorage.setItem('skillsharex_user', JSON.stringify(payload));
    }, user);
  }

  async assertNoHorizontalOverflow() {
    const overflow = await this.page.evaluate(() => {
      return document.documentElement.scrollWidth > document.documentElement.clientWidth + 1;
    });
    expect(overflow, `Horizontal overflow detected on ${this.page.url()}`).toBeFalsy();
  }

  async assertPageHealthy(route: string) {
    const errors: string[] = [];
    this.page.on('pageerror', (e) => errors.push(e.message));
    await this.page.goto(route);
    await this.page.waitForLoadState('domcontentloaded');
    expect(errors, `Uncaught pageerrors on ${route}: ${errors.join('; ')}`).toEqual([]);
  }
}
