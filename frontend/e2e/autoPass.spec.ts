import { expect, test, type Page } from '@playwright/test';
import { openGame } from './games';

// A default set in the settings is the toggle a new game starts with; changed at the table, it stays the game's own, and
// the settings keep their default.
test("the settings' auto-pass defaults are a new game's toggles", async ({ page: lobby }) => {
  await lobby.goto('/login');
  await lobby.getByLabel('name').fill(`E2E ${Date.now()}`);
  await lobby.getByRole('button', { name: 'Log in (dev)' }).click();
  await expect(lobby.getByRole('link', { name: 'New sandbox' })).toBeVisible();

  await lobby.goto('/settings');
  const defaults = lobby.getByRole('region', { name: 'Auto-pass defaults' });
  await expect(defaults.getByRole('switch', { name: 'Tiebreak policy' })).toHaveText('Keep first');
  const planning = defaults.getByRole('switch', { name: 'Strategic Planning', exact: true });
  await expect(planning).toHaveText('Ask');
  const saved = lobby.waitForResponse((response) => response.url().endsWith('/api/me/auto-pass') && response.request().method() === 'PUT');
  await planning.click();
  await expect(planning).toHaveText('Pass');
  await saved;
  // saved: it comes back from the server
  await lobby.reload();
  await expect(planning).toHaveText('Pass');

  await lobby.goto('/play');
  await lobby.getByRole('link', { name: 'New sandbox' }).click();
  await lobby.getByLabel('players').selectOption('3');
  await lobby.getByLabel('seed').fill('42');
  const page = await openGame(lobby, (from) => from.getByRole('button', { name: 'Start the sandbox' }).click());
  for (const character of ['William Adama', 'Laura Roslin', 'Kara "Starbuck" Thrace']) {
    await answer(page, character);
    await answer(page, 'Confirm');
  }

  await input(page).getByRole('button', { name: 'Auto-pass' }).click();
  const toggles = page.getByRole('dialog', { name: 'Auto-pass' });
  await expect(toggles.getByRole('switch', { name: 'Strategic Planning', exact: true })).toHaveText('Pass');
  await expect(toggles.getByRole('switch', { name: 'Tiebreak policy' })).toHaveText('Keep first');
  const calculations = toggles.getByRole('switch', { name: 'Calculations', exact: true });
  await calculations.click();
  await expect(calculations).toHaveText('Pass');

  // the game's change stays the game's
  await page.goto('/settings');
  const settings = page.getByRole('region', { name: 'Auto-pass defaults' });
  await expect(settings.getByRole('switch', { name: 'Strategic Planning', exact: true })).toHaveText('Pass');
  await expect(settings.getByRole('switch', { name: 'Calculations', exact: true })).toHaveText('Ask');
});

function input(page: Page) {
  return page.getByRole('region', { name: 'input' });
}

async function answer(page: Page, name: string) {
  const before = await page.evaluate(() => document.querySelector('[aria-label="input"]')?.innerHTML ?? '');
  await input(page).getByRole('group', { name: 'answers' }).getByRole('button', { name, exact: true }).click();
  await expect(input(page).getByRole('alert')).toHaveCount(0);
  await expect.poll(async () => page.evaluate(() => document.querySelector('[aria-label="input"]')?.innerHTML ?? '')).not.toBe(before);
}
