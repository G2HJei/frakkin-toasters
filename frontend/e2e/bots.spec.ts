import { expect, test, type Browser, type BrowserContext, type Page } from '@playwright/test';
import { hostGame, openGame } from './games';

// Logs a new browser in through the dev login and opens the games. Every confirmation is accepted, and kept to be read.
async function user(browser: Browser, name: string): Promise<{ context: BrowserContext; page: Page; asked: string[] }> {
  const context = await browser.newContext();
  const page = await context.newPage();
  await page.goto('/login');
  await page.getByLabel('name').fill(name);
  await page.getByRole('button', { name: 'Log in (dev)' }).click();
  await expect(page.getByRole('link', { name: 'New sandbox' })).toBeVisible();
  const asked: string[] = [];
  page.on('dialog', (dialog) => {
    asked.push(dialog.message());
    void dialog.accept();
  });
  return { context, page, asked };
}

function seat(page: Page, number: number) {
  return page.getByRole('region', { name: 'seats' }).locator(`[data-seat="${number}"]`);
}

// the seats are in the settings, behind the gear on the board
async function openSettings(page: Page) {
  const settings = page.getByRole('dialog', { name: 'settings' });
  if (!(await settings.isVisible())) {
    await page.getByRole('button', { name: /^Settings/ }).click();
  }
  await expect(settings).toBeVisible();
}

// The bots answer at once, but may think for a while on a busy machine.
const BOTS_TIME = 30_000;

test('a practice game: the bots answer by themselves, and its last person who leaves abandons it', async ({ browser }) => {
  const suffix = `${Date.now()}`;
  const kara = await user(browser, `Kara ${suffix}`);
  const myGames = kara.page.getByRole('region', { name: 'My games' });
  await myGames.getByRole('button', { name: 'Practice vs bots' }).click();
  // she names it: nothing is suggested
  const practice = kara.page.getByRole('dialog', { name: 'Practice vs bots' });
  const name = practice.getByLabel('Game name');
  await expect(name).toHaveValue('');
  await name.fill(`Practice ${suffix}`);
  kara.page = await openGame(kara.page, () => practice.getByRole('button', { name: 'Practice', exact: true }).click());
  // a lobby of hers and two bots, which she starts
  await expect(kara.page.getByRole('heading', { level: 1 })).toHaveText(`Practice ${suffix}`);
  await kara.page.getByRole('button', { name: 'Start with 3 players (2 bots)' }).click();
  await expect(kara.page.getByRole('region', { name: 'players' }).getByRole('img', { name: 'bot' })).toHaveCount(2);

  // she picks her character when the game asks her, and the bots theirs, until the game asks her again
  const input = kara.page.getByRole('region', { name: 'input' });
  const answers = input.getByRole('group', { name: 'answers' });
  await expect(answers).toBeVisible({ timeout: BOTS_TIME });
  // from the types the bots left her, a character other than Apollo and Helena Cain: his launch or her two start
  // locations would ask her again before the bots
  const pools = answers.getByRole('group');
  await pools.getByRole('button', { name: /^(?!Lee "Apollo" Adama$|Helena Cain$)/ }).first().click();
  await answers.getByRole('button', { name: 'Confirm' }).click();
  await expect(kara.page.getByRole('region', { name: 'players' }).getByText('no character yet')).toHaveCount(0, { timeout: BOTS_TIME });
  await expect(answers).toBeVisible({ timeout: BOTS_TIME });

  // the last person's leave abandons the game, which she was told
  await openSettings(kara.page);
  await seat(kara.page, 1).getByRole('button', { name: 'Leave my seat' }).click();
  await expect(kara.page.getByRole('dialog', { name: 'results' }).getByRole('heading', { name: 'The game was abandoned' })).toBeVisible();
  expect(kara.asked.at(-1)).toContain('the game is abandoned for everyone');
  await kara.context.close();
});

test('a player leaves his seat to a bot, the host removes the bot, and the player takes the seat back', async ({ browser }) => {
  const suffix = `${Date.now()}`;
  const game = `Hand-over ${suffix}`;
  const host = await user(browser, `Adama ${suffix}`);
  const roslin = await user(browser, `Roslin ${suffix}`);
  host.page = await hostGame(host.page, game);
  await roslin.page.goto(host.page.url());
  await roslin.page.getByRole('button', { name: 'Take a seat' }).click();
  // the bot takes the first free seat the host sees: seat 3, once Roslin's is taken
  const seats = host.page.getByRole('region', { name: 'seats' });
  await expect(seats.locator('li.taken')).toHaveCount(2);
  await seats.getByLabel('Add a bot').selectOption('STEADY');
  await host.page.getByRole('button', { name: 'Start with 3 players (1 bot)' }).click();
  await expect(roslin.page.getByRole('region', { name: 'turn' })).toBeVisible();

  await openSettings(roslin.page);
  await seat(roslin.page, 2).getByLabel('Leave and let a bot play').selectOption('BOLD');
  expect(roslin.asked.at(-1)).toContain('only the host can take the bot out again');
  await openSettings(host.page);
  await expect(seat(host.page, 2)).toContainText('Bold Bot');
  await expect(seat(host.page, 2).getByRole('img', { name: 'bot' })).toBeVisible();
  await expect(seat(host.page, 2).getByRole('button', { name: 'Hand over' })).toHaveCount(0);

  await seat(host.page, 2).getByRole('button', { name: 'Remove bot' }).click();
  await expect(seat(host.page, 2)).toContainText('vacant');
  await openSettings(roslin.page);
  await seat(roslin.page, 2).getByRole('button', { name: 'Take this seat' }).click();
  await expect(roslin.page.locator('.player[data-player="2"] .you')).toBeVisible();
  for (const someone of [host, roslin]) {
    await someone.context.close();
  }
});
