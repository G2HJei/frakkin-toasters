import { expect, test, type Page } from '@playwright/test';
import { answer, generator, input, signature } from './answering';
import { openGame } from './games';
import { unanimated } from './unanimated';

// The exit of the roadmap's milestone C (the table's inputs): a seeded four-player sandbox plays from setup to an ending through the
// answers alone (the options, the answers by kind, the counters and the pickers), once per objective. An input without
// answers can't be answered, so it fails the run. The answers are picked at random from a seeded generator, so a run is
// the same game every time. PLAYTHROUGH_SEED plays another seed, `--grep Earth` one objective.
// Nothing on the table may change without an animation, which the run checks after every answer (unanimated.ts).
const GAMES = [
  { objective: 'Kobol', seed: 7 },
  { objective: 'Earth', seed: 7 },
  { objective: 'Ionian Nebula', seed: 7 },
  // random answers lose before the phase at 7 distance, which new-caprica.spec.ts plays
  { objective: 'New Caprica', seed: 7 },
];
const MAX_PAUSES = 4000;

// A click that never finds its element fails the run instead of waiting for the test's timeout. No trace: a whole game
// is thousands of actions on a large page, and writing their snapshots takes longer than the game.
test.use({ actionTimeout: 20_000, trace: 'off' });

for (const game of GAMES) {
  const seed = Number(process.env.PLAYTHROUGH_SEED ?? game.seed);
  test(`a seeded ${game.objective} sandbox plays to an ending through the answers alone`, async ({ page: lobby }) => {
    test.setTimeout(30 * 60_000);
    await lobby.goto('/login');
    await lobby.getByLabel('name').fill(`Playthrough ${Date.now()}`);
    await lobby.getByRole('button', { name: 'Log in (dev)' }).click();
    await lobby.getByRole('link', { name: 'New sandbox' }).click();
    await lobby.getByLabel('players').selectOption('4');
    await lobby.getByLabel('objective').selectOption({ label: game.objective });
    await lobby.getByLabel('seed').fill(String(seed));
    const page = await openGame(lobby, (from) => from.getByRole('button', { name: 'Start the sandbox' }).click());
    await play(page, seed, `${game.objective} seed ${seed}`);
  });
}

async function play(page: Page, seed: number, name: string) {
  const random = generator(seed);
  let rejected = 0;
  let pauses = 0;
  const changes: Record<string, string> = {};
  for (; pauses < MAX_PAUSES; pauses++) {
    // busy while an answer sent waits for its game or its rejection: until then the panel shows the last game's input
    await expect(input(page)).toHaveAttribute('aria-busy', 'false');
    if ((await input(page).getByRole('heading').textContent()) === 'The game is over') {
      break;
    }
    Object.assign(changes, await unanimated(page));
    const before = await signature(page);
    await answer(page, random);
    await expect.poll(() => signature(page), { timeout: 15_000 }).not.toBe(before);
    if ((await input(page).getByRole('alert').count()) > 0) {
      // a picker's filling the engine refused: the same input asks again
      rejected++;
    }
  }

  await expect(input(page).getByRole('heading')).toHaveText('The game is over');
  await expect(input(page).locator('.outcome')).toHaveText(/^The (humans|Cylons) win/);
  console.log(`${name}: ${pauses} pauses, ${rejected} refused fillings, ${await input(page).locator('.outcome').textContent()}`);
  expect(rejected).toBeLessThan(pauses / 10 + 5);
  expect(changes, 'changes without an animation').toEqual({});
  // the log has followed its newest line all along
  await expect(page.getByRole('button', { name: 'Go to bottom' })).toHaveCount(0);
}
