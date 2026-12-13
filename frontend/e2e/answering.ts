import { expect, type Locator, type Page } from '@playwright/test';

// Answers any input through the table's answers, as a player would, at random from a seeded generator: the options,
// the answers by kind, the counters and the pickers (playthrough.spec.ts, crossroads.spec.ts).
export function input(page: Page): Locator {
  return page.getByRole('region', { name: 'input' });
}

// what changes when the game moves on, or refuses an answer: the log too, because the next input can look like the
// last, e.g. the second hit of "A Verdict of Guilty" asks again which battlestar
export async function signature(page: Page): Promise<string> {
  return page.evaluate(() => {
    const panel = document.querySelector('[aria-label="input"]');
    const entries = document.querySelectorAll('[aria-label="log"] li.scope, [aria-label="log"] li.choice').length;
    return `${panel?.getAttribute('aria-busy')}|${entries}|${panel?.innerHTML ?? ''}`;
  });
}

// mulberry32, in exact 32-bit integers: a float LCG loses its low bits past 2^53, and then gives the same number for
// every n that is a small power of 2, e.g. the same one of 8 picker values over and over
export function generator(seed: number): (n: number) => number {
  let state = (seed * 7919 + 17) >>> 0;
  return (n) => {
    state = (state + 0x6d2b79f5) >>> 0;
    let t = Math.imul(state ^ (state >>> 15), state | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return Math.floor((((t ^ (t >>> 14)) >>> 0) / 4294967296) * n);
  };
}

// One answer: a section of a choice opened at random while all are closed, as they start, and now and then another,
// then an answer at random, or a group's row that opens its answers; a counter is counted up to an answer, an answer of
// parts built part by part, a picker filled until it may be sent and cards put back on a deck until they all have
// their place.
export async function answer(page: Page, random: (n: number) => number) {
  await closeCrossroads(page);
  const answers = input(page).getByRole('group', { name: 'answers' });
  const placing = answers.locator('.place-widget');
  if ((await placing.count()) > 0) {
    await place(placing.first(), random);
    return;
  }
  // a skill check's play of cards opens its picker at once, its pass under it: one or the other at random
  const atOnce = answers.locator('.pick-widget');
  if ((await atOnce.count()) > 0) {
    const pass = atOnce.locator('button.pass');
    if ((await pass.count()) > 0 && random(2) === 0) {
      await pass.click();
    } else {
      await fill(atOnce.first(), random);
    }
    return;
  }
  const heads = answers.locator('button.section-head');
  const headCount = await heads.count();
  const opened = await answers.locator('button.section-head[aria-expanded="true"]').count();
  if (headCount > 0 && (opened === 0 || (headCount > 1 && random(3) === 0))) {
    const head = heads.nth(random(headCount));
    if ((await head.getAttribute('aria-expanded')) === 'false') {
      await head.click();
    }
  }
  // a part's value only picks, it sends nothing; a decision's pass stands after its groups; a group's row opens its
  // answers, which the next pause picks from; a card of the hand or of a choice among cards sends its answer
  const candidates = answers.locator(
    'button.answer, button.chip:not(.part-value), button.hand-card, button.choice-card, button.pass, button.group-row, .options > button.option:not(.section-head)',
  );
  const count = await candidates.count();
  const counters = answers.locator('.counts-widget');
  if ((await counters.count()) > 0 && (count === 0 || random(2) === 0)) {
    await countUp(counters.first(), random);
    return;
  }
  const builders = answers.locator('.parts-widget');
  const builderCount = await builders.count();
  if (builderCount > 0 && (count === 0 || random(2) === 0)) {
    await build(builders.nth(random(builderCount)), random);
    await fillPicker(answers, random);
    return;
  }
  if (count === 0) {
    // every section is closed: open the first
    await heads.first().click();
    return answer(page, random);
  }
  await candidates.nth(random(count)).click();
  await fillPicker(answers, random);
}

// The openings of the Crossroads board met, per page: it opens by itself over the panel as the cards are dealt (a moment
// after the phase begins) and as the Trial begins.
const crossroadsMet = new WeakMap<Page, Set<string>>();

// The Crossroads board closes before an answer in the panel, once it has opened if its step says it is about to: its
// button opens it again. Its board stays in the page while closed, with its step. An opening that finds the main board
// needed steps aside instead, and shows as an answer changes that, before the next one.
export async function closeCrossroads(page: Page) {
  const dialog = page.getByRole('dialog', { name: 'The Crossroads' });
  const met = crossroadsMet.get(page) ?? new Set<string>();
  crossroadsMet.set(page, met);
  const openings = [
    ['deal', '.crossroads-board.step-picks, .crossroads-board.step-reveals'],
    ['trial', '.crossroads-board.step-trial, .crossroads-board.step-over'],
  ];
  for (const [opening, steps] of openings) {
    if (!met.has(opening) && (await page.locator(steps).count()) > 0) {
      met.add(opening);
      await dialog.waitFor({ state: 'visible', timeout: 5_000 }).catch(() => undefined);
    }
  }
  if (await dialog.isVisible()) {
    await page.keyboard.press('Escape');
    await expect(dialog).toBeHidden();
  }
}

async function fillPicker(answers: Locator, random: (n: number) => number) {
  const picker = answers.locator('.pick-widget');
  if ((await picker.count()) > 0) {
    await fill(picker, random);
  }
  const placing = answers.locator('.place-widget');
  if ((await placing.count()) > 0) {
    await place(placing.first(), random);
  }
}

// cards to put back on a deck: a card not placed yet at random, clicked once (on top, or at the bottom where that is
// its only place) and now and then twice (at the bottom where it may go there, otherwise back, so once more), until as
// many are placed as it takes
async function place(widget: Locator, random: (n: number) => number) {
  const send = widget.getByRole('button', { name: 'Send' });
  const cards = widget.locator('.place-card');
  for (let step = 0; step < 40 && !(await send.isEnabled()); step++) {
    const places = await cards.evaluateAll((all) => all.map((card) => ((card as HTMLButtonElement).disabled ? 'closed' : card.getAttribute('data-place'))));
    const free = places.flatMap((place, at) => (place === 'none' ? [at] : []));
    if (free.length === 0) {
      await widget.getByRole('button', { name: 'Clear' }).click();
      continue;
    }
    // by its position, which a click doesn't change
    const card = cards.nth(free[random(free.length)]);
    await card.click();
    if (random(2) === 0) {
      await card.click();
      if ((await card.getAttribute('data-place')) === 'none') {
        await card.click();
      }
    }
  }
  await send.click();
}

// an answer of parts: an open value at random until the answer may be sent, or until the answers the picks name differ
// only in a shape, one of which is picked; a dead end starts over
async function build(builder: Locator, random: (n: number) => number) {
  const send = builder.locator('.actions button.primary');
  for (let step = 0; step < 40 && !(await send.isEnabled()); step++) {
    const named = builder.locator('.part-moves button.chip');
    const namedCount = await named.count();
    if (namedCount > 0) {
      await named.nth(random(namedCount)).click();
      return;
    }
    const open = builder.locator('button.part-value[aria-pressed="false"]:enabled');
    const n = await open.count();
    if (n === 0) {
      await builder.getByRole('button', { name: 'Clear' }).click();
      continue;
    }
    await open.nth(random(n)).click();
  }
  // the picks changed the panel: an answer not sent yet is asked again
  if (await send.isEnabled()) {
    await send.click();
  }
}

// the counts per color: a click at random on a color that takes one more, until the counts are an answer
async function countUp(counter: Locator, random: (n: number) => number) {
  const send = counter.locator('button.primary');
  for (let step = 0; step < 20 && !(await send.isEnabled()); step++) {
    const more = counter.locator('.count-key:enabled:not([data-full])');
    const n = await more.count();
    if (n === 0) {
      await counter.getByRole('button', { name: 'Clear' }).click();
      continue;
    }
    await more.nth(random(n)).click();
  }
  await send.click();
}

// a picker: tiles at random until it may be sent; one that can't be filled passes where its pass lies under it, and goes
// back to the answers otherwise
async function fill(picker: Locator, random: (n: number) => number) {
  const send = picker.getByRole('button', { name: 'Send' });
  const tiles = picker.locator('.card-pick');
  for (let step = 0; step < 40 && !(await send.isEnabled()); step++) {
    const free = picker.locator('.card-pick[aria-pressed="false"]');
    const n = await free.count();
    if (n === 0) {
      break;
    }
    await free.nth(random(n)).click();
    // once the bounds are met, stop at random so the counts vary
    if ((await send.isEnabled()) && random(2) === 0) {
      break;
    }
  }
  if (await send.isEnabled()) {
    await send.click();
  } else if ((await picker.locator('button.pass').count()) > 0) {
    await picker.locator('button.pass').click();
  } else {
    await tiles.first().page().getByRole('button', { name: 'Back to the answers' }).click();
  }
}
