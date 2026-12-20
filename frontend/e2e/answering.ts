import type { Locator, Page } from '@playwright/test';

// Answers any input through the table's answers, as a player would, at random from a seeded generator: the options,
// the answers by kind, the counters and the pickers (playthrough.spec.ts, crossroads.spec.ts).
export function input(page: Page): Locator {
  return page.getByRole('region', { name: 'input' });
}

// what changes when the game moves on, or refuses an answer: the answers' element too, which each game mounts anew
// (InputPanel), because the next input can look like the last, e.g. the second hit of "A Verdict of Guilty" asks again
// which battlestar. Not the log, whose lines come on their own time and fold into runs.
export async function signature(page: Page): Promise<string> {
  return page.evaluate(() => {
    const panel = document.querySelector('[aria-label="input"]');
    const answers = panel?.querySelector('[aria-label="answers"]');
    const marks = window as unknown as { e2eMounts?: WeakMap<Element, number>; e2eMounted?: number };
    marks.e2eMounts ??= new WeakMap();
    if (answers && !marks.e2eMounts.has(answers)) {
      marks.e2eMounted = (marks.e2eMounted ?? 0) + 1;
      marks.e2eMounts.set(answers, marks.e2eMounted);
    }
    const mount = answers ? marks.e2eMounts.get(answers) : 0;
    return `${panel?.getAttribute('aria-busy')}|${mount}|${panel?.innerHTML ?? ''}`;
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
// their place. A click that opens a picker leaves it to the next pause: one that sent an answer may already show the
// next game's, and how soon depends on the server, which would play another game on a slower machine.
export async function answer(page: Page, random: (n: number) => number) {
  const answers = input(page).getByRole('group', { name: 'answers' });
  const placing = answers.locator('.place-widget');
  if ((await placing.count()) > 0) {
    await place(placing.first(), random);
    return;
  }
  // a picker the last pause's answer opened, or a skill check's play of cards, which opens its picker at once with its
  // pass under it: one or the other at random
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
  // answers, which the next pause picks from; a card of the hand, of a choice among cards or a character is picked, and
  // its picker's button sends it; a pass is disabled while a picker the last pause left holds a pick
  const candidates = answers.locator(
    'button.answer, button.chip:not(.part-value), button.hand-card, button.choice-card, button.pass:enabled, button.group-row, .options > button.option:not(.section-head)',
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
    return;
  }
  if (count === 0) {
    // every section is closed: open the first
    await heads.first().click();
    return answer(page, random);
  }
  const candidate = candidates.nth(random(count));
  const picks = (await candidate.getAttribute('aria-pressed')) !== null;
  await press(candidate);
  if (picks) {
    await answers.locator('.answer-group', { has: page.locator('[aria-pressed="true"]') }).locator('.actions button.primary:enabled').first().click();
  }
}

// a click on the middle of an answer, a card or a key, which is scrolled into view by itself: the turn's panel gives
// way down to 12rem (styles.css, `.turn-input`), and what shows of it under its tab can be lower than a card. Playwright,
// which scrolls a whole element into view, then leaves its middle under the tab or the panel below, wherever it
// scrolls it to, while a player clicks the part that shows
async function press(target: Locator) {
  const box = await target.boundingBox();
  await target.click(box ? { position: { x: box.width / 2, y: box.height / 2 } } : undefined);
}

// cards to put back on a deck: a card not placed yet at random, clicked once (on top, or at the bottom where that is
// its only place) and now and then twice (at the bottom where it may go there, otherwise back, so once more), until as
// many are placed as it takes
async function place(widget: Locator, random: (n: number) => number) {
  const send = widget.locator('.actions button.primary');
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
    await press(card);
    if (random(2) === 0) {
      await press(card);
      if ((await card.getAttribute('data-place')) === 'none') {
        await press(card);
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
    await press(open.nth(random(n)));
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
    await press(more.nth(random(n)));
  }
  await send.click();
}

// a picker: tiles at random until it may be sent; one that can't be filled passes where its pass lies under it, goes back
// to the answers where others are, and starts over where it is the only one
async function fill(picker: Locator, random: (n: number) => number) {
  const send = picker.locator('.actions button.primary');
  const back = picker.page().getByRole('button', { name: 'Back to the answers' });
  for (let step = 0; step < 40 && !(await send.isEnabled()); step++) {
    const free = picker.locator('.card-pick[aria-pressed="false"]');
    const n = await free.count();
    if (n === 0) {
      break;
    }
    await press(free.nth(random(n)));
    // once the bounds are met, stop at random so the counts vary
    if ((await send.isEnabled()) && random(2) === 0) {
      break;
    }
  }
  if (await send.isEnabled()) {
    await send.click();
  } else if ((await back.count()) > 0) {
    await back.click();
  } else {
    // nothing picked: the pass opens again
    await picker.getByRole('button', { name: 'Clear' }).click();
    if ((await picker.locator('button.pass').count()) > 0) {
      await picker.locator('button.pass').click();
    }
  }
}
