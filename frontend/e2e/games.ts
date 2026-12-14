import type { Page } from '@playwright/test';

// A game opens in the page that opens it: does there what opens it, and returns the page once it shows the game.
export async function openGame(page: Page, open: (page: Page) => Promise<unknown>): Promise<Page> {
  await open(page);
  await page.waitForURL(/\/games\/[^/]+$/);
  return page;
}

// "Host a game" on the play page asks for the game's name in a modal, whose "Host" opens its lobby
export async function hostGame(page: Page, name: string): Promise<Page> {
  await page.getByRole('button', { name: 'Host a game' }).click();
  const dialog = page.getByRole('dialog', { name: 'Host a game' });
  await dialog.getByLabel('Game name').fill(name);
  return openGame(page, () => dialog.getByRole('button', { name: 'Host', exact: true }).click());
}
