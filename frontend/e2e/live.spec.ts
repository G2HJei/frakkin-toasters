import { expect, test, type Browser, type Page } from '@playwright/test';
import { hostGame } from './games';

async function user(browser: Browser, name: string): Promise<Page> {
  const page = await (await browser.newContext()).newPage();
  await page.goto('/login');
  await page.getByLabel('name').fill(name);
  await page.getByRole('button', { name: 'Log in (dev)' }).click();
  await expect(page.getByRole('link', { name: 'New sandbox' })).toBeVisible();
  // the added time asks first
  page.on('dialog', (dialog) => void dialog.accept());
  return page;
}

function timeOf(page: Page, seat: number) {
  return page.locator(`.players .player[data-player="${seat}"]`).getByRole('timer', { name: 'time left' });
}

test('a live game: a start with everyone here, a clock that runs for whoever is asked, and more time from the host', async ({ browser }) => {
  const suffix = `${Date.now()}`;
  const game = `Live ${suffix}`;
  const pages: Page[] = [];
  for (const name of ['Adama', 'Roslin', 'Starbuck']) {
    pages.push(await user(browser, `${name} ${suffix}`));
  }
  const [host, roslin, starbuck] = pages;
  await hostGame(host, game);
  const url = host.url();
  for (const joiner of [roslin, starbuck]) {
    await joiner.goto(url);
    await joiner.getByRole('button', { name: 'Take a seat' }).click();
  }
  await host.getByRole('radio', { name: 'Live' }).click();
  for (const each of ['1 hour', '2 hours', '3 hours']) {
    await host.getByRole('button', { name: `Time per player: ${each}.` }).click();
  }
  await expect(host.getByRole('button', { name: 'Time per player: 30 minutes.' })).toBeEnabled();
  await expect(roslin.getByRole('button', { name: 'Time per player: 30 minutes.' })).toBeDisabled();

  // the start waits for whoever is away
  const start = host.getByRole('button', { name: 'Start with 3 players' });
  await expect(start).toBeEnabled();
  await starbuck.goto('/play');
  await expect(start).toBeDisabled();
  await expect(host.getByText(`Away: Starbuck ${suffix}`)).toBeVisible();
  await starbuck.goto(url);
  await start.click();
  for (const page of pages) {
    await expect(page.getByRole('region', { name: 'turn' })).toBeVisible();
    await expect(page.getByRole('timer', { name: 'time left' })).toHaveCount(3);
  }

  // the first character is picked in public: that player's time runs on every table, the others' stand
  const asks = (page: Page) => page.getByRole('region', { name: 'input' }).getByRole('group', { name: 'answers' }).count();
  await expect.poll(async () => (await Promise.all(pages.map(asks))).join()).toMatch(/^(1,0,0|0,1,0|0,0,1)$/);
  const askedPage = pages[(await Promise.all(pages.map(asks))).indexOf(1)];
  const asked = Number(await askedPage.locator('.players .player').first().getAttribute('data-player'));
  const others = [1, 2, 3].filter((seat) => seat !== asked);
  for (const page of pages) {
    await expect(timeOf(page, asked)).toHaveText(/^0:29:/);
    const before = await timeOf(page, asked).textContent();
    await expect(timeOf(page, asked)).not.toHaveText(before!);
    for (const seat of others) {
      await expect(timeOf(page, seat)).toHaveText('0:30:00');
    }
  }

  // the others' times explain themselves, one's own needs no explanation
  const why = askedPage.getByRole('button', { name: 'Why this time is approximate' });
  await expect(why).toHaveCount(2);
  await why.first().hover();
  await expect(askedPage.getByRole('tooltip').filter({ hasText: 'nobody can tell who is asked' }).first()).toBeVisible();

  // the host's 30 minutes are on every mat and in every log
  await host.getByRole('button', { name: /^Settings/ }).click();
  await host.getByRole('button', { name: 'Add 30 minutes' }).click();
  await host.keyboard.press('Escape');
  for (const page of pages) {
    await expect(page.getByRole('region', { name: 'log' })).toContainText("Host added 30 minutes to everyone's time");
    await expect(timeOf(page, asked)).toHaveText(/^0:59:/);
    for (const seat of others) {
      await expect(timeOf(page, seat)).toHaveText('1:00:00');
    }
  }

  // the play page lists it first, as a live game
  await roslin.goto('/play');
  const first = roslin.getByRole('region', { name: 'All games' }).getByRole('listitem').filter({ hasText: 'running' }).first();
  await expect(first).toContainText(game);
  await expect(first.locator('.status-chip.live')).toHaveText('live');
});
