import { expect, test, type Browser, type BrowserContext, type Page } from '@playwright/test';
import { hostGame } from './games';

// Logs a new browser in through the dev login and opens the games. Its page shows the game once it opens one.
async function user(browser: Browser, name: string): Promise<{ context: BrowserContext; page: Page }> {
  const context = await browser.newContext();
  const page = await context.newPage();
  await page.goto('/login');
  await page.getByLabel('name').fill(name);
  await page.getByRole('button', { name: 'Log in (dev)' }).click();
  await expect(page.getByRole('link', { name: 'New sandbox' })).toBeVisible();
  // the seats ask before a hand-over, a ban or an abandon
  page.on('dialog', (dialog) => void dialog.accept());
  return { context, page };
}

function seat(page: Page, number: number) {
  return page.getByRole('region', { name: 'seats' }).locator(`[data-seat="${number}"]`);
}

// the seats and the host's undo are in the settings, behind the gear on the board
async function openSettings(page: Page) {
  const settings = page.getByRole('dialog', { name: 'settings' });
  if (!(await settings.isVisible())) {
    await page.getByRole('button', { name: /^Settings/ }).click();
  }
  await expect(settings).toBeVisible();
}

// the settings are a modal: the table under them takes no click until they close
async function closeSettings(page: Page) {
  await page.keyboard.press('Escape');
  await expect(page.getByRole('dialog', { name: 'settings' })).toBeHidden();
}

test('a session: presence, chat, a seat handed over to an observer, and an abandon', async ({ browser }) => {
  const suffix = `${Date.now()}`;
  const game = `Session ${suffix}`;
  const host = await user(browser, `Adama ${suffix}`);
  const roslin = await user(browser, `Roslin ${suffix}`);
  const starbuck = await user(browser, `Starbuck ${suffix}`);
  const dualla = await user(browser, `Dualla ${suffix}`);

  host.page = await hostGame(host.page, game);
  const url = host.page.url();
  for (const joiner of [roslin, starbuck]) {
    await joiner.page.goto(url);
    await joiner.page.getByRole('button', { name: 'Take a seat' }).click();
  }
  // opening the lobby makes her an observer
  await dualla.page.goto(url);
  await expect(host.page.locator('.observers')).toContainText(`Dualla ${suffix}`);
  // the room shows who is there: whoever has the game open
  await expect(host.page.getByRole('region', { name: 'seats' }).getByRole('img', { name: 'here' })).toHaveCount(4);
  // the game's chat starts in the lobby, and goes on at the table
  await roslin.page.getByLabel('message').fill('Good hunting');
  await roslin.page.getByLabel('message').press('Enter');
  for (const someone of [host, dualla]) {
    await expect(someone.page.getByRole('region', { name: 'chat' })).toContainText('Good hunting');
  }

  await host.page.getByRole('button', { name: 'Start with 3 players' }).click();
  for (const someone of [host, roslin, starbuck, dualla]) {
    await expect(someone.page.getByRole('region', { name: 'turn' })).toBeVisible();
  }
  await expect(host.page.locator('.player[data-player="3"]').getByRole('img', { name: 'connected' })).toBeVisible();

  // the host's undo takes the first character back: whoever chose it is asked again, and every log says the host undid
  const seated = [host, roslin, starbuck];
  const answers = (someone: { page: Page }) => someone.page.getByRole('region', { name: 'input' }).getByRole('group', { name: 'answers' });
  await expect.poll(async () => (await Promise.all(seated.map((someone) => answers(someone).count()))).join()).toMatch(/^(1,0,0|0,1,0|0,0,1)$/);
  const counts = await Promise.all(seated.map((someone) => answers(someone).count()));
  const first = seated[counts.indexOf(1)];
  await answers(first).getByRole('button', { name: 'William Adama', exact: true }).click();
  await answers(first).getByRole('button', { name: 'Confirm' }).click();
  await expect(answers(first)).toHaveCount(0);
  await openSettings(host.page);
  await host.page.getByRole('region', { name: 'host' }).getByRole('button', { name: 'Undo' }).click();
  for (const someone of [host, roslin, starbuck, dualla]) {
    await expect(someone.page.getByRole('region', { name: 'log' })).toContainText('Host used undo to rollback the game');
  }
  await closeSettings(host.page);
  await expect(answers(first).getByRole('button', { name: 'William Adama', exact: true })).toBeVisible();
  // only the host has the undo
  await openSettings(roslin.page);
  await expect(roslin.page.getByRole('region', { name: 'seats' })).toBeVisible();
  await expect(roslin.page.getByRole('region', { name: 'host' })).toHaveCount(0);
  await closeSettings(roslin.page);

  // one chat for everyone at the table: a player's message, then an observer's, reach all of them. What the host read
  // in the lobby isn't new to him
  await roslin.page.getByRole('button', { name: /^Chat/ }).click();
  await roslin.page.getByLabel('message').fill('So say we all');
  await roslin.page.getByLabel('message').press('Enter');
  await expect(host.page.getByRole('button', { name: /^Chat/ })).toContainText('1');
  await host.page.getByRole('button', { name: /^Chat/ }).click();
  await expect(host.page.getByRole('region', { name: 'chat' })).toContainText('Good hunting');
  await expect(host.page.getByRole('region', { name: 'chat' })).toContainText('So say we all');
  // the switch goes back to the log from the chat
  await expect(host.page.getByRole('button', { name: 'Logs' })).toBeVisible();
  await dualla.page.getByRole('button', { name: /^Chat/ }).click();
  await expect(dualla.page.getByRole('region', { name: 'chat' })).toContainText('So say we all');
  await dualla.page.getByLabel('message').fill('Starbuck looks nervous');
  await dualla.page.getByLabel('message').press('Enter');
  await expect(host.page.getByRole('region', { name: 'chat' })).toContainText('Starbuck looks nervous');
  await expect(roslin.page.getByRole('region', { name: 'chat' })).toContainText('observer');

  // Starbuck's notes: a drawer over the mats, as wide as they are and at most twice as high as wide, that closes once the
  // server has them, and saved ones are there after a reload
  const notesOf = (someone: { page: Page }) => someone.page.locator('.player .notes-open');
  const notes = starbuck.page.getByRole('dialog', { name: 'notes' });
  const mat = (await starbuck.page.locator('.player[data-player="3"]').boundingBox())!;
  await notesOf(starbuck).click();
  const drawer = (await notes.boundingBox())!;
  expect(Math.abs(drawer.width - mat.width)).toBeLessThanOrEqual(12);
  expect(Math.abs(drawer.x + drawer.width / 2 - (mat.x + mat.width / 2))).toBeLessThanOrEqual(1);
  expect(drawer.height).toBeLessThanOrEqual(2 * drawer.width);
  await notes.getByLabel('your notes').fill('Roslin knows\nsomething');
  await notes.getByRole('button', { name: 'Save' }).click();
  await expect(notes).toBeHidden();
  await starbuck.page.reload();
  await notesOf(starbuck).click();
  await expect(notes.getByLabel('your notes')).toHaveValue('Roslin knows\nsomething');
  await expect(notes.getByRole('status')).toHaveText('Saved');
  await expect(notesOf(dualla)).toHaveCount(0);

  // Starbuck looks at her other games: an envelope says that the chat of this one has something new, which is marked as
  // she is back, until she clicks the mark
  await starbuck.page.goto('/play');
  const row = starbuck.page.getByRole('region', { name: 'My games' }).getByRole('listitem').filter({ hasText: game });
  await expect(row).toBeVisible();
  await expect(row.getByRole('img', { name: 'new chat message' })).toHaveCount(0);
  await host.page.getByLabel('message').fill('Where is Starbuck?');
  await host.page.getByLabel('message').press('Enter');
  await expect(row.getByRole('img', { name: 'new chat message' })).toBeVisible({ timeout: 10_000 });
  await row.getByRole('link', { name: game }).click();
  await expect(starbuck.page.getByRole('button', { name: /^Chat/ })).toContainText('1');
  await starbuck.page.getByRole('button', { name: /^Chat/ }).click();
  const chat = starbuck.page.getByRole('region', { name: 'chat' });
  await expect(chat.locator('.last-seen + li')).toContainText('Where is Starbuck?');
  await chat.getByRole('button', { name: 'new' }).click();
  await expect(chat.locator('.last-seen')).toHaveCount(0);
  await expect(chat).toContainText('Where is Starbuck?');

  // Starbuck goes away: her mat says so, a vote and the host hand her seat to Dualla, who then sees it as her own
  await starbuck.context.close();
  await expect(host.page.locator('.player[data-player="3"]').locator('.presence-chip')).toHaveText('away', { timeout: 15_000 });
  await openSettings(roslin.page);
  await seat(roslin.page, 3).getByRole('button', { name: 'Vote to hand over' }).click();
  // the gear counts the open vote
  await expect(host.page.getByRole('button', { name: 'Settings: 1 vote' })).toBeVisible();
  await openSettings(host.page);
  await expect(seat(host.page, 3)).toContainText('1 of 2');
  await seat(host.page, 3).getByRole('button', { name: 'Hand over' }).click();
  await openSettings(dualla.page);
  await expect(seat(dualla.page, 3)).toContainText('vacant');
  await seat(dualla.page, 3).getByRole('button', { name: 'Take this seat' }).click();
  await expect(dualla.page.locator('.player[data-player="3"] .you')).toBeVisible();
  await expect(host.page.locator('.player[data-player="3"] .user')).toHaveText(`Dualla ${suffix}`);
  // the notes stay Starbuck's
  await closeSettings(dualla.page);
  await notesOf(dualla).click();
  await expect(dualla.page.getByLabel('your notes')).toHaveValue('');
  await dualla.page.keyboard.press('Escape');
  await expect(dualla.page.getByRole('dialog', { name: 'notes' })).toHaveCount(0);

  // the host abandons the game: everyone gets the results of a game without a winner
  await openSettings(host.page);
  await host.page.getByRole('button', { name: 'Abandon the game' }).click();
  for (const someone of [host, roslin, dualla]) {
    await expect(someone.page.getByRole('dialog', { name: 'results' }).getByRole('heading', { name: 'The game was abandoned' })).toBeVisible();
  }
  await expect(host.page.getByRole('dialog', { name: 'results' })).toContainText(`Starbuck ${suffix}, then Dualla ${suffix}`);
  for (const someone of [host, roslin, dualla]) {
    await someone.context.close();
  }
});

test('a banned player is told so, and the others see the seat vacant', async ({ browser }) => {
  const suffix = `${Date.now()}`;
  const host = await user(browser, `Adama ${suffix}`);
  const roslin = await user(browser, `Roslin ${suffix}`);
  const starbuck = await user(browser, `Starbuck ${suffix}`);

  host.page = await hostGame(host.page, `Ban ${suffix}`);
  for (const joiner of [roslin, starbuck]) {
    await joiner.page.goto(host.page.url());
    await joiner.page.getByRole('button', { name: 'Take a seat' }).click();
  }
  await host.page.getByRole('button', { name: 'Start with 3 players' }).click();
  for (const someone of [host, roslin, starbuck]) {
    await expect(someone.page.getByRole('region', { name: 'turn' })).toBeVisible();
  }

  await openSettings(host.page);
  await seat(host.page, 3).getByRole('button', { name: 'Ban' }).click();

  // the socket closes for good, with why
  await expect(starbuck.page.getByText('The host banned you from this game.')).toBeVisible();
  // the room comes over the others' sockets
  await openSettings(roslin.page);
  await expect(seat(roslin.page, 3)).toContainText('vacant');
  for (const someone of [host, roslin, starbuck]) {
    await someone.context.close();
  }
});
