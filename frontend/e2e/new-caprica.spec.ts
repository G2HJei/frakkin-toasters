import { expect, test, type Locator, type Page } from '@playwright/test';
import { answer, generator, input, signature } from './answering';
import { openGame } from './games';

// New Caprica on the table (frontend-table.md, "New Caprica"): a seeded sandbox at 7 distance settles on New Caprica,
// whose board takes Colonial One's place with Galactica and Pegasus away; the occupation forces and the two stacks show
// on it; the sandbox brings Galactica back into orbit, and the Admiral's order to leave, an answer that says what it
// leaves behind, ends the game with the leaving in the results.
const SEED = 7;
const MAX_PAUSES = 200;

test.use({ actionTimeout: 20_000, trace: 'off' });

test('a sandbox settles on New Caprica, Galactica returns, and the Admiral orders it to leave', async ({ page: lobby }) => {
  test.setTimeout(15 * 60_000);
  await lobby.goto('/login');
  await lobby.getByLabel('name').fill(`New Caprica ${Date.now()}`);
  await lobby.getByRole('button', { name: 'Log in (dev)' }).click();
  await lobby.getByRole('link', { name: 'New sandbox' }).click();
  await lobby.getByLabel('players').selectOption('4');
  await lobby.getByLabel('objective').selectOption('NEW_CAPRICA');
  await lobby.getByLabel('seed').fill(String(SEED));
  const page = await openGame(lobby, (from) => from.getByRole('button', { name: 'Start the sandbox' }).click());
  const random = generator(SEED);

  const turn = page.getByRole('region', { name: 'turn' }).getByRole('heading');
  for (let pauses = 0; !(await turn.textContent())?.startsWith('T1'); pauses++) {
    expect(pauses).toBeLessThan(400);
    await step(page, () => answer(page, random));
  }

  // before the phase: Colonial One in its place, and the New Caprica Crisis deck set aside beside the Crisis deck
  const board = page.locator('svg.board-svg');
  await expect(board.locator('[data-piece="colonial-one"]')).toBeVisible();
  await expect(board.locator('[data-piece="new-caprica"]')).toHaveCount(0);
  const decks = await openDecks(page);
  await expect(decks.locator('[data-deck="NEW_CAPRICA_CRISIS"]')).toBeVisible();
  await closeDecks(page);

  await reach(page, 'ASTEROID_FIELD', 3);
  await reach(page, 'CYLON_AMBUSH', 6);
  await reach(page, 'ICY_MOON', 7);

  // the phase: New Caprica's board in Colonial One's place, Galactica and Pegasus away under their plates, the jump
  // track's end bringing Galactica back, the civilian ships locked
  await expect(board.locator('[data-piece="new-caprica"]')).toBeVisible();
  await expect(board.locator('[data-piece="colonial-one"]')).toHaveCount(0);
  await expect(board.locator('[data-label="newCaprica"]')).toBeVisible();
  await expect(board.locator('[data-away="galactica"]')).toBeVisible();
  await expect(board.locator('[data-away="pegasus"]')).toBeVisible();
  await expect(board.locator('[data-jump-end="OCCUPIED"]')).toHaveText('GALACTICARETURNS');
  await expect(board.locator('[data-stack="LOCKED"]')).not.toHaveAttribute('data-pile-size', '0');
  await expect(board.locator('[data-location="RESISTANCE_HQ"]')).toBeVisible();
  // the Crisis deck is New Caprica's now, with its back
  const phaseDecks = await openDecks(page);
  await expect(phaseDecks.locator('[data-deck="NEW_CAPRICA_CRISIS"]')).toHaveCount(0);
  await expect(phaseDecks.locator('[data-deck="CRISIS"] [data-art="DeckId/NEW_CAPRICA_CRISIS"]').first()).toBeVisible();
  await closeDecks(page);

  // the occupation forces stand on their slots; the sandbox sees the Locked stack top first
  await inject(page, 'SetOccupationForcesEvent', { location: 'OCCUPATION_AUTHORITY', count: '2' });
  await expect(board.locator('[data-forces="OCCUPATION_AUTHORITY"]')).toHaveAttribute('aria-label', '2 occupation forces at Occupation Authority');
  await board.locator('[data-reveal="stack-LOCKED"]').hover();
  await expect(page.getByText(/Locked Civilian Ships: top first/)).toBeVisible();
  await page.mouse.move(0, 0);

  // Galactica back in orbit: no plates, the jump track done
  await inject(page, 'BringGalacticaBackEvent', {});
  await expect(board.locator('[data-jump-end="GALACTICA_IN_ORBIT"]')).toHaveText('INORBIT');
  await expect(board.locator('.away-plate')).toHaveCount(0);

  // the current player made the Admiral, his Action step offers the order, which says what it leaves behind
  const current = ((await turn.textContent()) ?? '').replace(/^T\d+\s*/, '').trim();
  await inject(page, 'AssignTitleEvent', { title: 'ADMIRAL', character: { label: current } });
  const order = input(page).locator('button[data-kind="OrderGalacticaToLeaveEvent"]');
  const takeAction = input(page).getByRole('button', { name: /^Take an action/ });
  const back = input(page).getByRole('button', { name: 'Back to the answers' });
  for (let pauses = 0; ; pauses++) {
    expect(pauses).toBeLessThan(MAX_PAUSES);
    // while an answer is on its way, the panel still shows the last game's order
    await expect(input(page)).toHaveAttribute('aria-busy', 'false');
    // a picker a random answer opened hides the other answers; the Action step's answers start closed
    if (await back.isVisible()) {
      await back.click();
    }
    if ((await takeAction.count()) > 0 && (await takeAction.first().getAttribute('aria-expanded')) === 'false') {
      await takeAction.first().click();
    }
    if ((await order.count()) > 0) {
      break;
    }
    await step(page, () => answer(page, random));
  }
  await expect(order).toHaveAttribute('aria-label', /leaves (\d+ ships?|no one)( and \d+ humans?)? on New Caprica$/);
  await order.click();

  // the end, after the executions of those left behind ask what they ask: the results tell the leaving
  const results = page.getByRole('dialog', { name: 'results' });
  const over = input(page).getByRole('heading', { name: 'The game is over' });
  // a step ends as the panel turns busy: the game's end shows only once it is idle again
  for (let pauses = 0; ; pauses++) {
    await expect(input(page)).toHaveAttribute('aria-busy', 'false');
    if (await over.isVisible()) {
      break;
    }
    expect(pauses).toBeLessThan(MAX_PAUSES);
    await step(page, () => answer(page, random));
  }
  if (!(await results.isVisible())) {
    await input(page).getByRole('button', { name: 'Results' }).click();
  }
  await expect(results).toBeVisible();
  await expect(results.getByText(/orders Galactica to leave New Caprica, leaving/)).toBeVisible();
});

// one answer, and the game's next pause: the panel busy until the answer's game comes, then changed
async function step(page: Page, act: () => Promise<unknown>) {
  await expect(input(page)).toHaveAttribute('aria-busy', 'false');
  const before = await signature(page);
  await act();
  await expect.poll(() => signature(page), { timeout: 15_000 }).not.toBe(before);
}

async function openSetup(page: Page): Promise<Locator> {
  await page.getByRole('button', { name: 'Settings' }).click();
  const sandbox = page.getByRole('region', { name: 'sandbox' });
  const setup = sandbox.locator('details', { has: page.locator('summary', { hasText: 'Setup' }) });
  if ((await setup.getAttribute('open')) === null) {
    await setup.locator('summary').click();
  }
  return sandbox;
}

async function closeSetup(page: Page) {
  await page.keyboard.press('Escape');
  await expect(page.getByRole('dialog', { name: 'settings' })).toBeHidden();
}

// a setup event through the sandbox's form, until the game takes it: the form starts afresh at each game
async function inject(page: Page, setup: string, fields: Record<string, string | { label: string }>) {
  await expect(async () => {
    const sandbox = await openSetup(page);
    await sandbox.getByLabel('setup').selectOption(setup);
    for (const [label, value] of Object.entries(fields)) {
      const field = sandbox.getByLabel(label, { exact: true });
      if ((await field.evaluate((element) => element.tagName)) === 'SELECT') {
        await field.selectOption(value);
      } else {
        await field.fill(value as string);
      }
    }
    const before = await signature(page);
    await sandbox.getByRole('button', { name: 'Inject' }).click();
    await expect.poll(() => signature(page), { timeout: 5_000 }).not.toBe(before);
  }).toPass({ timeout: 30_000 });
  await closeSetup(page);
}

// a Destination Card among those reached, until the board counts the distance it makes
async function reach(page: Page, card: string, distance: number) {
  const sandbox = await openSetup(page);
  const total = page.locator('svg.board-svg [data-slot="distance"]');
  await expect(async () => {
    await sandbox.getByLabel('setup').selectOption('AddReachedDestinationEvent');
    await sandbox.getByLabel('card').selectOption(card);
    await sandbox.getByRole('button', { name: 'Inject' }).click();
    await expect(total).toHaveText(new RegExp(`\\D${distance}$`), { timeout: 3_000 });
  }).toPass({ timeout: 30_000 });
  await closeSetup(page);
}

async function openDecks(page: Page): Promise<Locator> {
  await page.locator('svg.board-buttons').getByRole('button', { name: 'Decks' }).click();
  const dialog = page.getByRole('dialog', { name: 'Decks' });
  await expect(dialog).toBeVisible();
  return dialog;
}

async function closeDecks(page: Page) {
  await page.keyboard.press('Escape');
  await expect(page.getByRole('dialog', { name: 'Decks' })).toBeHidden();
}
