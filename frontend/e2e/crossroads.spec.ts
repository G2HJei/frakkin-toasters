import { expect, test, type Locator, type Page } from '@playwright/test';
import { answer, generator, input, signature } from './answering';
import { openGame } from './games';

// The Ionian Nebula's Crossroads phase through its board (frontend-table.md, "The Crossroads"): a seeded sandbox is brought to
// 7 distance by the setups, the next destination takes it past 8, and the phase plays out with the answers the board
// offers (the tokens, a result, a player, the President's pick), the others in the turn panel. The board takes the main
// board's place by itself as the cards are dealt and as the Trial begins, and its switch swaps the two.
const SEED = 7;
const MAX_PAUSES = 400;

test.use({ actionTimeout: 20_000, trace: 'off' });

test('a sandbox at 7 distance goes into the Crossroads phase and plays it through its board', async ({ page: lobby }) => {
  test.setTimeout(15 * 60_000);
  await lobby.goto('/login');
  await lobby.getByLabel('name').fill(`Crossroads ${Date.now()}`);
  await lobby.getByRole('button', { name: 'Log in (dev)' }).click();
  await lobby.getByRole('link', { name: 'New sandbox' }).click();
  await lobby.getByLabel('players').selectOption('4');
  await lobby.getByLabel('objective').selectOption('IONIAN_NEBULA');
  await lobby.getByLabel('seed').fill(String(SEED));
  const page = await openGame(lobby, (from) => from.getByRole('button', { name: 'Start the sandbox' }).click());
  const random = generator(SEED);

  // the setup, through the answers, to the first turn
  const turn = page.getByRole('region', { name: 'turn' }).getByRole('heading');
  for (let pauses = 0; !(await turn.textContent())?.startsWith('T1'); pauses++) {
    expect(pauses).toBeLessThan(MAX_PAUSES);
    await step(page, () => answer(page, random));
  }

  await reach(page, 'ASTEROID_FIELD', 3);
  await reach(page, 'CYLON_AMBUSH', 6);
  await reach(page, 'ICY_MOON', 7);
  await expect(crossroadsButton(page)).toHaveCount(0);

  await reach(page, 'DESOLATE_MOON', 10);
  // the battle's ships land on the board, the current player placing the last ones where too few are left for both areas
  // (rule 13.4), and the Crossroads board takes its place by itself as the cards are dealt
  const board = crossroads(page);
  const places = input(page).getByRole('button', { name: /arrive: / }).first();
  await expect(board.or(places)).toBeVisible();
  while (await places.isVisible()) {
    await step(page, () => places.click());
    await expect(input(page)).toHaveAttribute('aria-busy', 'false');
  }
  await expect(board).toBeVisible();
  await expect(page.locator('svg.board-svg')).toBeHidden();
  await expect(board.locator('.cr-seat')).toHaveCount(4);
  await expect(board.locator('.cr-plate[aria-current="step"]')).toContainText('Crossroads');
  await expect(crossroadsButton(page)).toBeVisible();

  let onTheBoard = 0;
  for (let pauses = 0; !(await board.locator('.crossroads-board.step-over').isVisible()); pauses++) {
    expect(pauses).toBeLessThan(MAX_PAUSES);
    // the panel turns busy as an answer goes, so the board is read once the answer's game has come
    await expect(input(page)).toHaveAttribute('aria-busy', 'false');
    const own = board.locator('.cr-button:enabled, .cr-pick');
    if ((await board.isVisible()) && (await own.count()) > 0) {
      const at = random(await own.count());
      await step(page, async () => {
        await own.nth(at).click();
        await page.locator('.confirm-move .primary').click();
      });
      onTheBoard++;
    } else {
      await step(page, () => answer(page, random));
    }
  }
  expect(onTheBoard).toBeGreaterThan(0);

  // the last picture: the Trial's six steps done, each seat's result, the switch swapping it with the main board, and
  // its button after the phase going to the main board
  await expect(board.locator('.cr-beats li.done')).toHaveCount(6);
  await expect(board.locator('.cr-summary')).toHaveText(/^(Eliminated: .+\.|Nobody was eliminated\.)$/);
  await expect(crossroadsButton(page)).toHaveAttribute('aria-pressed', 'true');
  await crossroadsButton(page).click();
  await expect(board).toBeHidden();
  await expect(page.locator('svg.board-svg')).toBeVisible();
  await expect(crossroadsButton(page)).toHaveAttribute('aria-pressed', 'false');
  await crossroadsButton(page).click();
  await expect(board).toBeVisible();
  await board.getByRole('button', { name: 'Go to main board' }).click();
  await expect(board).toBeHidden();
  await expect(page.locator('svg.board-svg')).toBeVisible();
});

// one answer, and the game's next pause: the panel busy until the answer's game comes, then changed
async function step(page: Page, act: () => Promise<unknown>) {
  await expect(input(page)).toHaveAttribute('aria-busy', 'false');
  const before = await signature(page);
  await act();
  await expect.poll(() => signature(page), { timeout: 15_000 }).not.toBe(before);
}

// a Destination Card among those reached, through the sandbox's setup, until the board counts the distance it makes:
// the form starts afresh at each game, which can come between the card's pick and the injection
async function reach(page: Page, card: string, distance: number) {
  await page.getByRole('button', { name: 'Settings' }).click();
  const sandbox = page.getByRole('region', { name: 'sandbox' });
  const setup = sandbox.locator('details', { has: page.locator('summary', { hasText: 'Setup' }) });
  if ((await setup.getAttribute('open')) === null) {
    await setup.locator('summary').click();
  }
  const total = page.locator('svg.board-svg [data-slot="distance"]');
  await expect(async () => {
    await sandbox.getByLabel('setup').selectOption('AddReachedDestinationEvent');
    await sandbox.getByLabel('card').selectOption(card);
    await sandbox.getByRole('button', { name: 'Inject' }).click();
    await expect(total).toHaveText(new RegExp(`\\D${distance}$`), { timeout: 3_000 });
  }).toPass({ timeout: 30_000 });
  await page.keyboard.press('Escape');
  await expect(page.getByRole('dialog', { name: 'settings' })).toBeHidden();
}

function crossroads(page: Page): Locator {
  return page.getByRole('region', { name: 'The Crossroads' });
}

function crossroadsButton(page: Page): Locator {
  return page.locator('svg.board-buttons').getByRole('button', { name: 'Crossroads' });
}
