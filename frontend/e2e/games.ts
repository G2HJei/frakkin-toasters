import type { Page } from '@playwright/test';

// A game opens in the page that opens it: does there what opens it, and returns the page once it shows the game.
export async function openGame(page: Page, open: (page: Page) => Promise<unknown>): Promise<Page> {
  await open(page);
  await page.waitForURL(/\/games\/[^/]+$/);
  return page;
}
