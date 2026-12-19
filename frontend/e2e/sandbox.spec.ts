import { expect, test, type Page } from '@playwright/test';
import { openGame } from './games';

// A seeded sandbox from the start: the characters for every seat, a full turn with a stacked Crisis Card, undo, export,
// import, and the deletion of the imported one.
test('a seeded sandbox is played through a turn, undone, exported, imported and deleted', async ({ page: lobby }) => {
  await lobby.goto('/login');
  await lobby.getByLabel('name').fill(`E2E ${Date.now()}`);
  await lobby.getByRole('button', { name: 'Log in (dev)' }).click();
  await expect(lobby.getByRole('link', { name: 'New sandbox' })).toBeVisible();

  await lobby.getByRole('link', { name: 'New sandbox' }).click();
  await lobby.getByLabel('players').selectOption('4');
  await lobby.getByLabel('seed').fill('42');
  let page = await openGame(lobby, (from) => from.getByRole('button', { name: 'Start the sandbox' }).click());
  // the seed seats the first player, before anyone has a character
  await expect(input(page).getByRole('heading')).toHaveText(/^Player [1-4] decides$/);

  // the characters, one per seat, answered by the sandbox's one user
  for (const character of ['William Adama', 'Laura Roslin', 'Kara "Starbuck" Thrace', 'Saul Tigh']) {
    await answer(page, character);
    await answer(page, 'Confirm');
  }
  // the starting Skill Cards of everyone but the first player
  await draw(page, { POLITICS: 3 });
  await draw(page, { TACTICS: 2, PILOTING: 1 });
  await draw(page, { LEADERSHIP: 2, TACTICS: 1 });

  // turn 1: Adama draws, moves to the Research Lab, stacks a Crisis Card, draws there, and resolves the stacked card
  // his skill set leaves one draw, which the game takes for him and logs as taken
  await expectTurn(page, 'T1 · William Adama', 'Movement');
  // the line after its player's name
  const automatic = page.getByRole('region', { name: 'log' }).locator('.scope', { has: page.locator('.auto-icon') }).last();
  // the log plays the setup's lines one at a time, their cards flying (TablePlayback), and gets to the turn's line long
  // after the table shows the turn: a page opened shows its log at once
  await page.reload();
  await expectTurn(page, 'T1 · William Adama', 'Movement');
  await expect(automatic).toContainText('draws');
  await expect(automatic.locator('.actor')).toHaveText('William Adama');
  // the Movement step's move opens on a click: its destinations are the answers
  await openSection(page, 'Move');
  await answer(page, 'Research Lab');
  await openSettings(page);
  await page.getByRole('region', { name: 'sandbox' }).locator('summary', { hasText: 'Setup' }).click();
  await page.getByLabel('setup').selectOption('PutCrisisCardOnTopEvent');
  await page.getByRole('region', { name: 'sandbox' }).getByLabel('card').selectOption('RIOTS_NO_JUMP');
  await page.getByRole('button', { name: 'Inject' }).click();
  await closeSettings(page);
  // the decks lie in the decks dialog, where the sandbox shows the Crisis deck's draw pile on hover, top first
  await page.getByRole('button', { name: 'Decks', exact: true }).click();
  const decks = page.getByRole('dialog', { name: 'Decks' });
  // the discard pile covers the draw pile's right part: the pointer goes to its left edge
  await decks.locator('[data-reveal="deck-CRISIS"]').hover({ position: { x: 20, y: 60 } });
  await expect(page.locator('.reveal-pop ol.pile li img').first()).toHaveAttribute('alt', 'Riots No Jump');
  await page.keyboard.press('Escape');
  await expect(decks).toBeHidden();
  // the Action step's action opens on a click, and the Research Lab's row on another: its colors
  await openSection(page, 'Take an action');
  await openGroup(page, 'Research Lab');
  await answer(page, 'Engineering');
  // "Secret Destiny": Starbuck lets the revealed card resolve
  await input(page).getByRole('button', { name: /Let Riots No Jump resolve/ }).click();
  await input(page).getByRole('button', { name: /top option of Riots No Jump/ }).click();

  await expectTurn(page, 'T2 · Laura Roslin', 'Movement');
  await expect(resource(page, 'Food')).toHaveAttribute('aria-label', 'Food: 7');
  await expect(resource(page, 'Morale')).toHaveAttribute('aria-label', 'Morale: 9');

  // undo goes back to the section, and the same answer gives the same game
  await openSettings(page);
  await page.getByRole('region', { name: 'sandbox' }).getByRole('button', { name: 'Undo' }).click();
  await closeSettings(page);
  await expectTurn(page, 'T1 · William Adama', 'Crisis');
  await expect(resource(page, 'Food')).toHaveAttribute('aria-label', 'Food: 8');
  await input(page).getByRole('button', { name: /top option of Riots No Jump/ }).click();
  await expectTurn(page, 'T2 · Laura Roslin', 'Movement');
  await expect(resource(page, 'Food')).toHaveAttribute('aria-label', 'Food: 7');

  // export, then import as a new sandbox: the same game
  const id = page.url().split('/').pop();
  const exported = await page.request.get(`/api/games/${id}/journal`);
  expect(exported.ok()).toBeTruthy();
  await lobby.goto('/sandbox/new');
  const file = { name: 'sandbox.json', mimeType: 'application/json', buffer: await exported.body() };
  page = await openGame(lobby, (from) => from.getByLabel('journal file').setInputFiles(file));
  await expectTurn(page, 'T2 · Laura Roslin', 'Movement');
  await expect(resource(page, 'Food')).toHaveAttribute('aria-label', 'Food: 7');
  await expect(input(page).getByRole('heading')).toHaveText('Laura Roslin chooses');

  // abandoned and deleted, after the browser's confirm: the server closes the table, and the page says so
  await openSettings(page);
  page.once('dialog', (dialog) => dialog.accept());
  await page.getByRole('region', { name: 'sandbox' }).getByRole('button', { name: 'Abandon and delete' }).click();
  await expect(page.getByText('You deleted this sandbox.')).toBeVisible();
  const imported = page.url().split('/').pop();
  expect((await page.request.get(`/api/games/${imported}/journal`)).status()).toBe(404);
});

// the sandbox's tools are in the settings, behind the gear on the board
async function openSettings(page: Page) {
  await page.getByRole('button', { name: 'Settings' }).click();
  await expect(page.getByRole('dialog', { name: 'settings' })).toBeVisible();
}

async function closeSettings(page: Page) {
  await page.keyboard.press('Escape');
  await expect(page.getByRole('dialog', { name: 'settings' })).toBeHidden();
}

function input(page: Page) {
  return page.getByRole('region', { name: 'input' });
}

async function answer(page: Page, name: string) {
  const before = await page.evaluate(() => document.querySelector('[aria-label="input"]')?.innerHTML ?? '');
  await input(page).getByRole('group', { name: 'answers' }).getByRole('button', { name, exact: true }).click();
  await expect(input(page).getByRole('alert')).toHaveCount(0);
  await expect.poll(async () => page.evaluate(() => document.querySelector('[aria-label="input"]')?.innerHTML ?? '')).not.toBe(before);
}

// opens a choice's section, which starts closed, so its answers show. Its name has its icon's too, so its words find it
async function openSection(page: Page, name: string) {
  const head = input(page).getByRole('group', { name: 'answers' }).locator('button.section-head', { hasText: name });
  await expect(head).toHaveAttribute('aria-expanded', 'false');
  await head.click();
  await expect(head).toHaveAttribute('aria-expanded', 'true');
}

// opens a group's row among the answers: its answers come next
async function openGroup(page: Page, name: string) {
  await input(page).getByRole('group', { name: 'answers' }).locator('button.group-row').getByText(name, { exact: true }).click();
  await expect(input(page).locator('.answer-group .group-title', { hasText: name })).toBeVisible();
}

// a draw counts the cards of each color, from what every answer has (e.g. Laura Roslin's 1 Politics of 3), a click on
// its color per card more, then draws
async function draw(page: Page, counts: Record<string, number>) {
  const names: Record<string, string> = { POLITICS: 'Politics', LEADERSHIP: 'Leadership', TACTICS: 'Tactics', PILOTING: 'Piloting', ENGINEERING: 'Engineering' };
  for (const [color, count] of Object.entries(counts)) {
    const key = input(page).locator('.counts-widget').getByRole('button', { name: names[color], exact: true });
    await expect(key).toBeVisible();
    for (let at = await key.locator('.pip.on').count(); at < count; at++) {
      await key.click();
    }
  }
  await answer(page, 'Draw Skill Cards');
}

// the turn's line (its number, the current character and the acting one when it's another) and the step it is at
async function expectTurn(page: Page, line: string, step: string) {
  const turn = page.getByRole('region', { name: 'turn' });
  // the heading sets the turn and the character apart by their styles alone
  await expect(turn.getByRole('heading')).toHaveText(line.replace(' · ', ''));
  await expect(turn.locator('.steps [aria-current="step"]')).toHaveText(step);
}

function resource(page: Page, name: string) {
  return page.locator(`svg.board-svg [data-gauge="${name.toLowerCase()}"]`);
}
