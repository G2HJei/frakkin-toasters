import { expect, test, type Page } from '@playwright/test';
import { answer, generator, input, signature } from './answering';
import { openGame } from './games';

// The table plays what happened line by line (table/playback.ts), which the other specs switch off by asking for less
// motion: each line comes with what it changed, the answers come with the last one, and nothing but the button, or L,
// goes to the live game before that. A pause holds the line that plays, and a line of the log replays from itself on.
test.use({ contextOptions: { reducedMotion: 'no-preference' } });

const LINES = '[aria-label="log"] .scope';

test('a move plays line by line, then asks, and the button goes to the live game', async ({ page: lobby }) => {
  test.setTimeout(120_000);
  await lobby.goto('/login');
  await lobby.getByLabel('name').fill(`Playback ${Date.now()}`);
  await lobby.getByRole('button', { name: 'Log in (dev)' }).click();
  await lobby.getByRole('link', { name: 'New sandbox' }).click();
  await lobby.getByLabel('players').selectOption('4');
  await lobby.getByLabel('seed').fill('7');
  const page = await openGame(lobby, (from) => from.getByRole('button', { name: 'Start the sandbox' }).click());
  const random = generator(7);

  const first = await toAMoveOfLines(page, random, 3);
  // every line comes by itself, none before its time, and the answers with the last
  const lines = await page.locator(LINES).count();
  await expect(input(page).getByRole('group', { name: 'answers' })).toHaveCount(0);
  await expect(page.locator('.to-come')).toContainText(`${first - 1} line`);
  await expect(page.locator(LINES)).toHaveCount(lines + 1);
  await expect(input(page).getByRole('group', { name: 'answers' })).toBeVisible({ timeout: 30_000 });
  await expect(page.locator('.to-come')).toHaveCount(0);

  await toAMoveOfLines(page, random, 2);
  await page.getByRole('button', { name: 'Jump to live' }).click();
  await expect(page.locator('.to-come')).toHaveCount(0);
  await expect(input(page).getByRole('group', { name: 'answers' })).toBeVisible();

  await toAMoveOfLines(page, random, 2);
  await page.keyboard.press('l');
  await expect(page.locator('.to-come')).toHaveCount(0);
  await expect(input(page).getByRole('group', { name: 'answers' })).toBeVisible();
});

test('a move pauses, and replays from a line of the log', async ({ page: lobby }) => {
  test.setTimeout(120_000);
  await lobby.goto('/login');
  await lobby.getByLabel('name').fill(`Replay ${Date.now()}`);
  await lobby.getByRole('button', { name: 'Log in (dev)' }).click();
  await lobby.getByRole('link', { name: 'New sandbox' }).click();
  await lobby.getByLabel('players').selectOption('4');
  await lobby.getByLabel('seed').fill('7');
  const page = await openGame(lobby, (from) => from.getByRole('button', { name: 'Start the sandbox' }).click());
  const random = generator(7);

  await toAMoveOfLines(page, random, 2);
  await page.getByRole('button', { name: 'Pause' }).click();
  const lines = await page.locator(LINES).count();
  await page.waitForTimeout(3000);
  await expect(page.locator(LINES)).toHaveCount(lines);
  await expect(page.locator('.to-come')).toContainText('Paused');
  expect(await page.evaluate(() => document.getAnimations().filter((one) => one.playState === 'running' && one.effect?.getTiming().iterations !== Infinity && !(one instanceof CSSTransition)).length)).toBe(0);
  await page.getByRole('button', { name: 'Play on' }).click();
  await expect(input(page).getByRole('group', { name: 'answers' })).toBeVisible({ timeout: 30_000 });
  await expect(page.locator('.to-come')).toHaveCount(0);

  // back by two lines, which go and come again, and then the answers
  const all = await page.locator(LINES).count();
  const from = page.locator(LINES).nth(all - 2);
  const words = await from.innerText();
  await from.hover();
  await from.getByRole('button', { name: 'Replay from here' }).click();
  await expect(page.locator('.to-come')).toContainText('2 lines');
  await expect(input(page).getByRole('group', { name: 'answers' })).toHaveCount(0);
  await expect(page.locator(LINES)).toHaveCount(all - 2);
  await expect(page.locator(LINES)).toHaveCount(all, { timeout: 30_000 });
  expect(await page.locator(LINES).nth(all - 2).innerText()).toBe(words);
  await expect(input(page).getByRole('group', { name: 'answers' })).toBeVisible({ timeout: 30_000 });
});

// Answers until a move has so many lines to come, going to the live game after the others. Returns how many.
async function toAMoveOfLines(page: Page, random: (n: number) => number, atLeast: number): Promise<number> {
  for (let pauses = 0; pauses < 200; pauses++) {
    await expect(input(page).getByRole('group', { name: 'answers' })).toBeVisible();
    const before = await signature(page);
    await answer(page, random);
    await expect.poll(() => signature(page)).not.toBe(before);
    await expect(input(page)).toHaveAttribute('aria-busy', 'false');
    const toCome = /^(\d+) lines? to come/.exec((await page.locator('.to-come').allTextContents())[0] ?? '');
    if (toCome && Number(toCome[1]) >= atLeast) {
      return Number(toCome[1]);
    }
    await page.keyboard.press('l');
    await expect(page.locator('.to-come')).toHaveCount(0);
  }
  throw new Error(`No move of ${atLeast} lines`);
}
