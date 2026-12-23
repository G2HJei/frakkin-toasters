import { expect, test, type Browser, type BrowserContext, type Page } from '@playwright/test';
import { hostGame, openGame } from './games';

// Logs a new browser in through the dev login, as the login page does, and opens the games. Its page shows the game
// once it opens one.
async function user(browser: Browser, name: string): Promise<{ context: BrowserContext; page: Page }> {
  const context = await browser.newContext();
  const page = await context.newPage();
  await page.goto('/login');
  await page.getByLabel('name').fill(name);
  await page.getByRole('button', { name: 'Log in (dev)' }).click();
  await expect(page.getByRole('link', { name: 'New sandbox' })).toBeVisible();
  return { context, page };
}

function lobbyEntry(page: Page, list: string, game: string) {
  return page.getByRole('region', { name: list }).getByRole('listitem').filter({ hasText: game });
}

test('players host, join, observe, leave and start a game, and nobody sees another player\'s cards', async ({ browser }) => {
  const suffix = `${Date.now()}`;
  const game = `Lobby ${suffix}`;
  const host = await user(browser, `Adama ${suffix}`);
  const second = await user(browser, `Roslin ${suffix}`);
  const third = await user(browser, `Starbuck ${suffix}`);
  const observer = await user(browser, `Dualla ${suffix}`);
  const watcher = await user(browser, `Gaeta ${suffix}`);

  host.page = await hostGame(host.page, game);
  await expect(host.page.getByRole('heading', { name: game })).toBeVisible();

  // the others find it among the open lobbies, which poll, and open it by its name: the game's page makes them observers
  // over its socket, until they take a seat
  for (const joiner of [second, third]) {
    await joiner.page.goto('/play');
    joiner.page = await openGame(joiner.page, (lobby) => lobbyEntry(lobby, 'All games', game).getByRole('link', { name: game, exact: true }).click());
    await expect(joiner.page.getByRole('heading', { name: game })).toBeVisible();
    await joiner.page.getByRole('button', { name: 'Take a seat' }).click();
    await expect(joiner.page.getByRole('button', { name: 'Take a seat' })).toBeHidden();
  }
  // a player who leaves his seat observes the lobby
  await third.page.getByRole('button', { name: 'Leave' }).click();
  await expect(host.page.locator('.seats')).not.toContainText(`Starbuck ${suffix}`);
  await expect(host.page.locator('.observers')).toContainText(`Starbuck ${suffix}`);
  await third.page.getByRole('button', { name: 'Take a seat' }).click();
  await observer.page.goto('/play');
  observer.page = await openGame(observer.page, (lobby) => lobbyEntry(lobby, 'All games', game).getByRole('link', { name: game, exact: true }).click());
  await expect(host.page.locator('.observers')).toContainText(`Dualla ${suffix}`);

  // the host picks the objective, and picks again. The pick shows once the room comes back with it, and the others see
  // it but can't pick
  await host.page.getByRole('radio', { name: 'Earth' }).click();
  await expect(host.page.getByRole('radio', { name: 'Earth' })).toBeChecked();
  await host.page.getByRole('radio', { name: 'New Caprica' }).click();
  await expect(host.page.getByRole('radio', { name: 'New Caprica' })).toBeChecked();
  for (const seat of [second, observer]) {
    const settings = seat.page.getByRole('region', { name: 'game settings' });
    await expect(settings.getByRole('img', { name: 'New Caprica Objective Card' })).toBeVisible();
    await expect(settings.getByRole('radio', { name: 'New Caprica' })).toBeChecked();
    await expect(settings.getByRole('radio', { name: 'New Caprica' })).toBeDisabled();
  }

  // the options as well: the others see them, disabled, and the game starts with them
  const options = host.page.getByRole('region', { name: 'game settings' });
  await options.getByRole('checkbox', { name: 'The Final Five' }).check();
  await options.getByRole('button', { name: 'Fuel starts at 8' }).click();
  await options.getByRole('button', { name: 'Character bans' }).click();
  await options.getByRole('button', { name: 'Ban all Cylon Leaders' }).click();
  for (const seat of [second, observer]) {
    const read = seat.page.getByRole('region', { name: 'game settings' });
    await expect(read.getByRole('checkbox', { name: 'The Final Five' })).toBeChecked();
    await expect(read.getByRole('button', { name: 'Fuel starts at 8, +1' })).toBeDisabled();
    await expect(read.getByRole('checkbox', { name: /^Ban /, checked: true })).toHaveCount(7);
    await expect(read.locator('input:enabled, button:enabled')).toHaveCount(0);
  }

  await host.page.getByRole('button', { name: 'Start with 3 players' }).click();
  for (const seat of [host, second, third, observer]) {
    await expect(seat.page.getByRole('region', { name: 'turn' })).toBeVisible();
    // a New Caprica game: its Objective Card heads the distance's column, and Colonial One lies in its place until the
    // phase, with no Demetrius
    const board = seat.page.locator('svg.board-svg');
    await expect(board.locator('[data-slot="distance"] [data-art="ObjectiveCard/NEW_CAPRICA"]')).toHaveCount(1);
    await expect(board.locator('[data-piece="colonial-one"]')).toBeVisible();
    await expect(seat.page.locator('.ship-box[data-ship-board="DEMETRIUS"]')).toHaveCount(0);
  }
  // a running game shows under the open lobbies for everyone, its players too, and opening it makes anyone else its
  // observer, without a word in the address
  await watcher.page.goto('/play');
  const running = lobbyEntry(watcher.page, 'Running games', game).getByRole('link', { name: game, exact: true });
  await expect(running).toHaveAttribute('href', /\/games\/[0-9a-f-]+$/);
  watcher.page = await openGame(watcher.page, () => running.click());
  await expect(watcher.page.getByRole('region', { name: 'turn' })).toBeVisible();

  // the characters, picked by whoever is asked, through the UI
  const players = [host, second, third];
  const characters = ['WILLIAM_ADAMA', 'LAURA_ROSLIN', 'KARA_STARBUCK_THRACE'];
  for (const character of characters) {
    const asked = await whoIsAsked(players);
    for (const other of players.filter((player) => player !== asked)) {
      await expect(other.page.getByRole('region', { name: 'input' }).getByRole('heading')).toContainText('Waiting for');
    }
    await asked.page.getByRole('region', { name: 'input' }).getByRole('button', { name: answerName(character), exact: true }).click();
    await asked.page.getByRole('region', { name: 'input' }).getByRole('button', { name: 'Confirm' }).click();
    // a mat names its character first: the user names, e.g. "Starbuck …", show under it
    await expect(asked.page.getByRole('region', { name: 'players' }).locator('.who strong', { hasText: characterName(character) })).toHaveCount(1);
  }

  // after the starting Skill Cards, each player sees his own cards and only how many the others hold, not their colors
  const asked = await whoIsAsked(players);
  await expect(asked.page.getByRole('region', { name: 'input' })).toContainText(/\d of 3/);
  for (const [index, seat] of players.entries()) {
    const others = seat.page.locator(`.player:not([data-player="${index + 1}"])`);
    await expect(others.locator('.tile:not(.back)')).toHaveCount(0);
    await expect(others.locator('.hand [class*=" back-"]')).toHaveCount(0);
  }
  // an observer never gets an input
  await expect(observer.page.getByRole('region', { name: 'input' }).getByRole('button')).toHaveCount(0);
  await expect(observer.page.getByRole('region', { name: 'input' }).locator('select, input')).toHaveCount(0);

  for (const seat of [host, second, third, observer, watcher]) {
    await seat.context.close();
  }
});

test('the host seats bots in the free seats, removes one, and starts an Ionian Nebula game with two', async ({ browser }) => {
  const suffix = `${Date.now()}`;
  const game = `Bots ${suffix}`;
  const host = await user(browser, `Cain ${suffix}`);
  host.page = await hostGame(host.page, game);
  const seats = host.page.getByRole('region', { name: 'seats' });

  // the first free seat each time: 2, then 2 again once the bot left it, then 3
  await seats.getByLabel('Add a bot').selectOption('BOLD');
  const bold = seats.locator('li.taken').filter({ hasText: 'Bold Bot' });
  await expect(bold.getByRole('img', { name: 'bot' })).toBeVisible();
  await bold.getByRole('button', { name: 'Remove' }).click();
  await expect(seats.locator('li.taken')).toHaveCount(1);
  await seats.getByLabel('Add a bot').selectOption('STEADY');
  await expect(seats.locator('li.taken')).toHaveCount(2);
  await seats.getByLabel('Add a bot').selectOption('WARY');
  await host.page.getByRole('radio', { name: 'Ionian Nebula' }).click();
  await expect(host.page.getByRole('radio', { name: 'Ionian Nebula' })).toBeChecked();

  await host.page.getByRole('button', { name: 'Start with 3 players (2 bots)' }).click();
  await expect(host.page.getByRole('region', { name: 'turn' })).toBeVisible();
  // its Objective Card heads the distance's column
  await expect(host.page.locator('svg.board-svg [data-slot="distance"] [data-art="ObjectiveCard/IONIAN_NEBULA"]')).toHaveCount(1);
  await expect(host.page.getByRole('region', { name: 'players' }).getByRole('img', { name: 'bot' })).toHaveCount(2);
  await host.context.close();
});

test('two users race for the last seat, and one of them gets it', async ({ browser }) => {
  const suffix = `${Date.now()}`;
  const game = `Race ${suffix}`;
  const host = await user(browser, `Host ${suffix}`);
  host.page = await hostGame(host.page, game);
  await expect(host.page.getByRole('heading', { name: game })).toBeVisible();
  const gameUrl = host.page.url();
  for (let seat = 2; seat <= 6; seat++) {
    const player = await user(browser, `Pilot ${seat} ${suffix}`);
    await player.page.goto(gameUrl);
    await player.page.getByRole('button', { name: 'Take a seat' }).click();
    await expect(host.page.getByRole('region', { name: 'seats' })).toContainText(`Pilot ${seat} ${suffix}`);
    await player.context.close();
  }
  const racers = [await user(browser, `Kat ${suffix}`), await user(browser, `Hotdog ${suffix}`)];
  // While they click, their pages hear nothing from the server: a page that learned of the other's seat would disable
  // its button, and its join would never reach the server.
  let holding = false;
  const held: (() => void)[] = [];
  for (const racer of racers) {
    await racer.page.routeWebSocket(/\/ws\/games\//, (page) => {
      const server = page.connectToServer();
      server.onMessage((message) => (holding ? held.push(() => page.send(message)) : page.send(message)));
    });
    await racer.page.goto(gameUrl);
    await expect(racer.page.getByRole('button', { name: 'Take a seat' })).toBeEnabled();
  }

  holding = true;
  await Promise.all(racers.map((racer) => racer.page.getByRole('button', { name: 'Take a seat' }).click()));
  holding = false;
  held.splice(0).forEach((send) => send());

  await expect(host.page.locator('.seats li.taken')).toHaveCount(7);
  // the other racer is told why
  await expect
    .poll(async () => (await Promise.all(racers.map((racer) => racer.page.getByText('The game is full').count()))).reduce((a, b) => a + b, 0))
    .toBe(1);
  const refused = await Promise.all(racers.map((racer) => racer.page.getByText('The game is full').count()));
  expect(refused.sort()).toEqual([0, 1]);
  for (const seat of [host, ...racers]) {
    await seat.context.close();
  }
});

async function whoIsAsked<T extends { page: Page }>(players: T[]): Promise<T> {
  await expect
    .poll(async () => {
      for (const player of players) {
        if ((await player.page.getByRole('region', { name: 'input' }).getByRole('group', { name: 'answers' }).count()) > 0) {
          return true;
        }
      }
      return false;
    })
    .toBeTruthy();
  for (const player of players) {
    if ((await player.page.getByRole('region', { name: 'input' }).getByRole('group', { name: 'answers' }).count()) > 0) {
      return player;
    }
  }
  throw new Error('Nobody is asked');
}

function answerName(constant: string): string {
  return { WILLIAM_ADAMA: 'William Adama', LAURA_ROSLIN: 'Laura Roslin', KARA_STARBUCK_THRACE: 'Kara "Starbuck" Thrace' }[constant] ?? constant;
}

function characterName(constant: string): string {
  return { WILLIAM_ADAMA: 'William Adama', LAURA_ROSLIN: 'Laura Roslin', KARA_STARBUCK_THRACE: 'Starbuck' }[constant] ?? constant;
}
