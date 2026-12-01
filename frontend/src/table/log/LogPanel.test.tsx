import { act, cleanup, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { LogPanel } from './LogPanel';
import { useFlash } from '../flash';
import { useGameStore } from '../../live/gameStore';
import { Table, tableContext } from '../tableContext';
import type { FactProjection, GameProjection, LogEntry } from '../../wire/types';

const scope = (scopeId: number) => ({ kind: 'ScopeLog', scopeId, parentId: 0, actor: 1, event: 'NoOpEvent', details: null, facts: [], automatic: false }) as LogEntry;
const turnStarted = (scopeId: number, turn: number) =>
  ({ ...scope(scopeId), event: 'StartTurnEvent', facts: [{ kind: 'Shown', fact: { kind: 'GameFact.TurnStarted', turn } }] }) as LogEntry;

// jsdom lays nothing out: the log body is 100px high and its content as high as the test says, with a scroll position
// that clamps like a browser's
const layout = { scrollHeight: 500 };
const positions = new WeakMap<Element, number>();
const clientHeight = 100;
const patched = ['scrollHeight', 'clientHeight', 'scrollTop'] as const;
const originals = new Map<string, PropertyDescriptor | undefined>();

beforeEach(() => {
  layout.scrollHeight = 500;
  for (const name of patched) originals.set(name, Object.getOwnPropertyDescriptor(HTMLElement.prototype, name));
  Object.defineProperty(HTMLElement.prototype, 'scrollHeight', { configurable: true, get: () => layout.scrollHeight });
  Object.defineProperty(HTMLElement.prototype, 'clientHeight', { configurable: true, get: () => clientHeight });
  Object.defineProperty(HTMLElement.prototype, 'scrollTop', {
    configurable: true,
    get(this: Element) {
      return positions.get(this) ?? 0;
    },
    set(this: Element, value: number) {
      positions.set(this, Math.max(0, Math.min(value, layout.scrollHeight - clientHeight)));
    },
  });
});

afterEach(() => {
  for (const name of patched) {
    const original = originals.get(name);
    if (original) Object.defineProperty(HTMLElement.prototype, name, original);
    else delete (HTMLElement.prototype as unknown as Record<string, unknown>)[name];
  }
  useGameStore.getState().reset();
});

function renderLog(entries: LogEntry[], players = [{ number: 1, character: 'WILLIAM_ADAMA' }], sandbox = false, userNames: Partial<Record<number, string>> = {}) {
  useGameStore.setState({ log: entries });
  const game = { viewer: { kind: 'PlayerViewer', playerNumber: 1 }, players } as unknown as GameProjection;
  const container = render(
    <Table.Provider value={tableContext(game, sandbox, 1, userNames)}>
      <LogPanel />
    </Table.Provider>,
  ).container;
  return container.querySelector('.log-body') as HTMLElement;
}

function lines(body: HTMLElement): string[] {
  return [...body.querySelectorAll('.lines > li .event')].map((line) => line.textContent ?? '');
}

function rows(body: HTMLElement): [string | null, string][] {
  return [...body.querySelectorAll('.lines > li')].map((line) => [line.querySelector('.actor')?.textContent ?? null, line.querySelector('.event')?.textContent ?? '']);
}

function addEntry(entry: LogEntry, scrollHeight: number) {
  layout.scrollHeight = scrollHeight;
  act(() => useGameStore.setState((state) => ({ log: [...state.log, entry] })));
}

function scrollTo(body: HTMLElement, top: number) {
  body.scrollTop = top;
  fireEvent.scroll(body);
}

describe('the log', () => {
  it('names the cards played before the skill check once they are revealed, by who played them', () => {
    // the viewer gets only his own answer, secret to the others, and the reveal tells it
    const committee = { type: 'INVESTIGATIVE_COMMITTEE', value: 3 };
    const played = {
      ...scope(2),
      event: 'PlayCardsBeforeSkillCheckEvent',
      details: { kind: 'PlayCardsBeforeSkillCheckEvent', playerNumber: 1, skillCards: [committee] },
      facts: [{ kind: 'Shown', fact: { kind: 'SkillCheckFact.CardsPlayedBefore', playerNumber: 1, cards: [committee] }, revealed: null }],
    } as LogEntry;
    const revealed = {
      ...scope(4),
      event: 'RevealCardsBeforeSkillCheckEvent',
      facts: [
        {
          kind: 'Shown',
          fact: { kind: 'SkillCheckFact.PlayedBeforeRevealed' },
          revealed: [
            { player: 1, cards: [committee] },
            { player: 2, cards: [{ type: 'SCIENTIFIC_RESEARCH', value: 2 }, { type: 'DECLARE_EMERGENCY', value: 4 }] },
          ],
        },
      ],
    } as LogEntry;
    const body = renderLog([played, revealed], [
      { number: 1, character: 'WILLIAM_ADAMA' },
      { number: 2, character: 'LAURA_ROSLIN' },
    ]);

    expect(lines(body)).toEqual([
      "The cards played before the skill check are revealed: William Adama's Investigative Committee 3 and Laura Roslin's Scientific Research 2 and Declare Emergency 4",
    ]);
    // each player's portrait in front of his name
    expect(body.querySelectorAll('.lines > li:last-child .event img')).toHaveLength(2);
  });

  it('tells a card offered in secret once it is played, and nothing of a pass', () => {
    const emergency = { type: 'DECLARE_EMERGENCY', value: 4 };
    // the viewer's own pass, which only he gets, then the card another player played
    const declined = {
      ...scope(2),
      event: 'DeclareEmergencyEvent',
      details: { kind: 'DeclareEmergencyEvent', playerNumber: 1, declareEmergencyCard: null },
    } as LogEntry;
    const played = {
      ...scope(3),
      actor: 2,
      event: 'DeclareEmergencyEvent',
      details: { kind: 'DeclareEmergencyEvent', playerNumber: 2, declareEmergencyCard: emergency },
    } as LogEntry;
    const body = renderLog([declined, played], [
      { number: 1, character: 'WILLIAM_ADAMA' },
      { number: 2, character: 'LAURA_ROSLIN' },
    ]);

    expect(rows(body)).toEqual([['Laura Roslin', 'plays Declare Emergency 4']]);
  });

  it('leaves out the reveal when nobody played a card before the skill check', () => {
    const revealed = {
      ...scope(2),
      event: 'RevealCardsBeforeSkillCheckEvent',
      facts: [{ kind: 'Shown', fact: { kind: 'SkillCheckFact.PlayedBeforeRevealed' }, revealed: [] }],
    } as LogEntry;

    expect(lines(renderLog([revealed]))).toEqual([]);
  });

  it('counts the cards another player puts into the skill check face down, and leaves out a play of none', () => {
    const hidden = { kind: 'Hidden', otherPlayerNumber: null, deck: null, count: 1 };
    // each card leaves the hand and goes into the face down pile, as the viewer gets it
    const putIn = (scopeId: number, playerNumber: number, cards: number) =>
      ({
        ...scope(scopeId),
        actor: playerNumber,
        event: 'PlayCardsIntoSkillCheckEvent',
        facts: Array.from({ length: cards }, () => [
          { ...hidden, fact: 'PlayerFact.CardsLost', playerNumber, pile: 'SKILL', skillCheckPile: null },
          { ...hidden, fact: 'SkillCheckFact.CardsPlaced', playerNumber: null, pile: null, skillCheckPile: 'CARDS' },
        ]).flat(),
      }) as LogEntry;
    const body = renderLog([putIn(2, 2, 2), putIn(3, 3, 1), putIn(4, 2, 0)], [
      { number: 1, character: 'WILLIAM_ADAMA' },
      { number: 2, character: 'LAURA_ROSLIN' },
      { number: 3, character: 'FELIX_GAETA' },
    ]);

    expect(rows(body)).toEqual([
      ['Laura Roslin', 'puts 2 cards into the skill check'],
      ['Felix Gaeta', 'puts 1 card into the skill check'],
    ]);
  });

  it('has no title and keeps every turn open', () => {
    const body = renderLog([scope(1), turnStarted(2, 1), scope(3), turnStarted(4, 2), scope(5)]);
    const turns = [...body.querySelectorAll<HTMLDetailsElement>('details.turn')];

    expect(document.querySelector('.log .tab')).toBeNull();
    expect(turns.map((turn) => turn.querySelector('summary')?.textContent)).toEqual(['Setup', 'Turn 1 · William Adama', 'Turn 2 · William Adama']);
    expect(turns.every((turn) => turn.open)).toBe(true);
  });

  it('starts at the newest entry and follows the new ones', () => {
    const body = renderLog([scope(1), scope(2)]);

    expect(body.scrollTop).toBe(400);

    addEntry(scope(3), 600);

    expect(body.scrollTop).toBe(500);
    expect(screen.queryByRole('button', { name: 'Go to bottom' })).toBeNull();
  });

  it('stays where the user scrolled up to, and goes to the bottom on the button', () => {
    const body = renderLog([scope(1), scope(2)]);
    scrollTo(body, 120);

    addEntry(scope(3), 600);

    expect(body.scrollTop).toBe(120);

    fireEvent.click(screen.getByRole('button', { name: 'Go to bottom' }));

    expect(body.scrollTop).toBe(500);
    expect(screen.queryByRole('button', { name: 'Go to bottom' })).toBeNull();

    addEntry(scope(4), 700);

    expect(body.scrollTop).toBe(600);
  });

  it('keeps following when the end moves before the event of its own scroll arrives', () => {
    const body = renderLog([scope(1), scope(2)]);
    addEntry(scope(3), 600);

    // an image of the new entry loads before the browser reports the scroll to the end
    layout.scrollHeight = 650;
    fireEvent.scroll(body);

    expect(screen.queryByRole('button', { name: 'Go to bottom' })).toBeNull();

    addEntry(scope(4), 700);

    expect(body.scrollTop).toBe(600);
  });

  it('lights the arrow once new entries come below, until the user is at the end again', () => {
    const body = renderLog([scope(1), scope(2)]);
    scrollTo(body, 120);

    expect(screen.getByRole('button', { name: 'Go to bottom' })).not.toHaveClass('unseen');

    addEntry(scope(3), 600);

    expect(screen.getByRole('button', { name: 'Go to bottom' })).toHaveClass('unseen');

    fireEvent.click(screen.getByRole('button', { name: 'Go to bottom' }));
    scrollTo(body, 120);

    expect(screen.getByRole('button', { name: 'Go to bottom' })).not.toHaveClass('unseen');
  });

  it('follows again once the user scrolls back down to the end', () => {
    const body = renderLog([scope(1), scope(2)]);
    scrollTo(body, 0);

    expect(screen.getByRole('button', { name: 'Go to bottom' })).toBeInTheDocument();

    scrollTo(body, 396);

    expect(screen.queryByRole('button', { name: 'Go to bottom' })).toBeNull();

    addEntry(scope(3), 600);

    expect(body.scrollTop).toBe(500);
  });

  it('groups a turn by its steps, and shows a sandbox the facts under their line, what changes the table first', () => {
    const step = (scopeId: number, name: string) => ({ ...scope(scopeId), event: 'MovementStepEvent', facts: [{ kind: 'Shown', fact: { kind: 'GameFact.StepChanged', step: name } }] }) as LogEntry;
    const move = {
      ...scope(7),
      event: 'MoveEvent',
      details: { kind: 'MoveEvent', playerNumber: 1, destination: 'ARMORY', discardCard: null },
      facts: [
        { kind: 'Shown', fact: { kind: 'GameFact.TurnLimitUsed', playerNumber: 1, limit: 'CAG_PILOT_ACTION' } },
        { kind: 'Shown', fact: { kind: 'PlayerFact.CardsSeen', playerNumber: 1, deck: 'CRISIS', cards: ['RIOTS_NO_JUMP'] } },
        { kind: 'Shown', fact: { kind: 'PlayerFact.CharacterMoved', character: 'WILLIAM_ADAMA', to: 'ARMORY' } },
        { kind: 'Shown', fact: { kind: 'BoardFact.PursuitAdvanced' } },
      ],
    } as LogEntry;
    const entries = [turnStarted(1, 1), step(2, 'MOVEMENT'), move, step(8, 'ACTION')];

    const body = renderLog(entries, undefined, true);
    // a step without a line has no header
    expect([...body.querySelectorAll('.step-name')].map((name) => name.textContent)).toEqual(['Movement']);
    expect(lines(body)).toEqual(['moves to the Armory']);
    // hidden until the sandbox asks for them
    expect(body.querySelector('.facts')).toBeNull();

    fireEvent.click(screen.getByRole('button', { name: 'Facts' }));

    // the move says what its line says, the turn limit keeps the books
    expect([...body.querySelectorAll('.facts li')].map((fact) => fact.textContent)).toEqual(['The Cylon pursuit advances', 'looks at Riots No Jump']);
    // the destination's card shows on hover
    expect(body.querySelector('.event .named')?.textContent).toBe('Armory');
  });

  it('shows the facts only in a sandbox, through a switch outside the lines', () => {
    const lost = {
      ...scope(2),
      event: 'DrawMutinyCardEvent',
      details: { kind: 'DrawMutinyCardEvent', playerNumber: 1 },
      facts: [{ kind: 'Shown', fact: { kind: 'BoardFact.PursuitAdvanced' } }],
    } as LogEntry;

    const game = renderLog([lost]);
    expect(screen.queryByRole('button', { name: 'Facts' })).toBeNull();
    expect(game.querySelector('.facts')).toBeNull();
    cleanup();

    const sandbox = renderLog([lost], undefined, true);
    const toggle = screen.getByRole('button', { name: 'Facts' });
    // over the log, not in its body, so it pushes no line down
    expect(sandbox.contains(toggle)).toBe(false);
    expect(toggle).toHaveAttribute('aria-pressed', 'false');

    fireEvent.click(toggle);

    expect(toggle).toHaveAttribute('aria-pressed', 'true');
    expect([...sandbox.querySelectorAll('.facts li')].map((fact) => fact.textContent)).toEqual(['The Cylon pursuit advances']);

    fireEvent.click(toggle);

    expect(sandbox.querySelector('.facts')).toBeNull();
  });

  it('shows the switch to the chat over the log, and the facts switch in its place in a sandbox', () => {
    const renderWithToggle = (sandbox: boolean) => {
      const game = { viewer: { kind: 'PlayerViewer', playerNumber: 1 }, players: [] } as unknown as GameProjection;
      render(
        <Table.Provider value={tableContext(game, sandbox, 1, {})}>
          <LogPanel toggle={<button type="button">Chat</button>} />
        </Table.Provider>,
      );
    };

    renderWithToggle(false);
    expect(screen.getByRole('button', { name: 'Chat' })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Facts' })).toBeNull();
    cleanup();

    renderWithToggle(true);
    expect(screen.getByRole('button', { name: 'Facts' })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Chat' })).toBeNull();
  });

  it('tells what the fleet loses with a line of its own, outside a sandbox too', () => {
    const executed = {
      ...scope(2),
      event: 'ExecuteEvent',
      details: { kind: 'ExecuteEvent', playerNumber: 1, withoutMoraleLoss: false },
      facts: [
        { kind: 'Shown', fact: { kind: 'BoardFact.ResourceDecreased', resource: 'MORALE', amount: 1 } },
        { kind: 'Shown', fact: { kind: 'BoardFact.PursuitAdvanced' } },
      ],
    } as LogEntry;

    const body = renderLog([executed]);

    expect(rows(body)).toEqual([
      ['William Adama', 'is executed'],
      [null, 'The fleet loses 1 morale'],
    ]);
    expect(body.querySelector('.facts')).toBeNull();
  });

  it('tells each civilian ship drawn and destroyed with what the fleet loses for it', () => {
    const drawn = (scopeId: number, count: number, shipId: number | null, losses: [string, number][]) =>
      ({
        ...scope(scopeId),
        event: 'DrawAndDestroyCivilianShipsEvent',
        details: { kind: 'DrawAndDestroyCivilianShipsEvent', count },
        facts: [
          ...(shipId ? [{ kind: 'Shown', fact: { kind: 'ShipFact.ShipMoved', shipId, from: 'CIVILIAN_DECK', to: 'REMOVED', location: null } }] : []),
          ...losses.map(([resource, amount]) => ({ kind: 'Shown', fact: { kind: 'BoardFact.ResourceDecreased', resource, amount } })),
        ],
      }) as LogEntry;
    const body = renderLog([
      drawn(2, 2, 2005, [
        ['FUEL', 1],
        ['POPULATION', 1],
      ]),
      drawn(3, 1, 2003, [['MORALE', 1]]),
      drawn(4, 0, null, []),
    ]);

    // each ship once with its own losses, not "2 civilian ships" and then "1 civilian ship"
    expect(rows(body)).toEqual([
      [null, 'Civilian ship is drawn and destroyed'],
      [null, 'The fleet loses 1 fuel'],
      [null, 'The fleet loses 1 population'],
      [null, 'Civilian ship is drawn and destroyed'],
      [null, 'The fleet loses 1 morale'],
    ]);
  });

  it("names the player in front of each of his lines, and nobody in front of the game's", () => {
    const draw = (scopeId: number, player: number) =>
      ({ ...scope(scopeId), actor: player, event: 'DrawMutinyCardEvent', details: { kind: 'DrawMutinyCardEvent', playerNumber: player } }) as LogEntry;
    const loss = { ...scope(4), event: 'LoseResourceEvent', facts: [{ kind: 'Shown', fact: { kind: 'BoardFact.ResourceDecreased', resource: 'MORALE', amount: 1 } }] } as LogEntry;
    const body = renderLog([draw(1, 1), draw(2, 1), draw(3, 2), loss, draw(5, 2)], [
      { number: 1, character: 'WILLIAM_ADAMA' },
      { number: 2, character: 'KARL_HELO_AGATHON_ALT' },
    ]);

    expect(rows(body)).toEqual([
      ['William Adama', 'draws a Mutiny Card'],
      ['William Adama', 'draws a Mutiny Card'],
      ['Karl "Helo" Agathon', 'draws a Mutiny Card'],
      [null, 'The fleet loses 1 morale'],
      ['Karl "Helo" Agathon', 'draws a Mutiny Card'],
    ]);
    // the token, then the name and the words on the same row
    const first = body.querySelector('.lines > li')!;
    expect(first.querySelector('.line-token img')?.getAttribute('data-art')).toBe('Character/player-token/WILLIAM_ADAMA');
    expect(first.querySelector('.actor')?.parentElement).toBe(first.querySelector('.event')?.parentElement);
    expect(body.querySelectorAll('.lines > li.game .line-token, .lines > li.game .actor')).toHaveLength(0);
  });

  it('tells a choice by the event it picked, under the player who picked it', () => {
    const area = { kind: 'ActivateRaiderAreaEvent', area: 'GALACTICA_SPACE_9_OCLOCK', raiderShipIds: [] };
    const choice = { kind: 'ChoiceLog', scopeId: 3, chooser: 1, option: { kind: 'Single', event: area } } as LogEntry;
    const picked = { ...scope(4), parentId: 3, event: 'ActivateRaiderAreaEvent', details: area } as LogEntry;
    const body = renderLog([choice, picked]);

    expect(rows(body)).toEqual([['William Adama', "activates the raiders at Space 9 o'clock"]]);
  });

  it('leaves out a pass on a card every player is asked about, and says what other passes passed on', () => {
    const total = { ...scope(10), event: 'TotalSkillCheckStrengthEvent' } as LogEntry;
    const movement = { ...scope(20), event: 'MovementStepEvent' } as LogEntry;
    const pass = (scopeId: number, parentId: number) => ({ ...scope(scopeId), parentId, details: { kind: 'NoOpEvent', playerNumber: 1 } }) as LogEntry;
    const body = renderLog([total, pass(11, 10), movement, pass(21, 20)]);

    expect(rows(body)).toEqual([['William Adama', "doesn't move"]]);
  });

  it('tells an event about the game by its facts, and joins ships that moved alike', () => {
    const raider = (scopeId: number, shipId: number) =>
      ({
        ...scope(scopeId),
        event: 'ActivateRaiderEvent',
        details: { kind: 'ActivateRaiderEvent', raiderShipId: shipId },
        facts: [{ kind: 'Shown', fact: { kind: 'ShipFact.ShipMoved', shipId, from: 'GALACTICA_SPACE', to: 'GALACTICA_SPACE', location: 'GALACTICA_SPACE_7_OCLOCK' } }],
      }) as LogEntry;
    const body = renderLog([raider(1, 31), raider(2, 32)]);

    // the table doesn't show them, but the activations named them as raiders
    expect(rows(body)).toEqual([[null, "2 raiders move to Space 7 o'clock"]]);
    expect([...body.querySelectorAll('.event .part-icon')].map((icon) => icon.getAttribute('data-icon'))).toEqual(['ShipType/RAIDER']);
  });

  it('shows every line, and lights what a line touched on a click', () => {
    const other = { ...scope(2), actor: 2 } as LogEntry;
    const body = renderLog([scope(1), other]);

    expect(body.querySelectorAll('.lines > li')).toHaveLength(2);

    fireEvent.click(body.querySelector('.lines > li')!);
    expect([...useFlash.getState().keys]).toEqual([]);
  });

  it('marks an answer the server took because it was the only one', () => {
    const taken = { ...scope(2), automatic: true } as LogEntry;
    const body = renderLog([scope(1), taken]);

    const icons = body.querySelectorAll('.auto-icon');
    expect(icons).toHaveLength(1);
    // after the name, in front of the words it marks
    const line = body.querySelectorAll('.lines > li')[1];
    expect(icons[0].previousElementSibling).toBe(line.querySelector('.actor'));
    expect(icons[0].nextElementSibling).toBe(line.querySelector('.event'));
    expect(icons[0].getAttribute('aria-label')).toBe('automatic');
    expect(icons[0].getAttribute('title')).toBe('The only answer, taken automatically');
    // the answers' pass icon: it skipped ahead
    expect(icons[0].querySelector('svg path')?.getAttribute('d')).toBe('M3 5.5 11 12l-8 6.5zM11 5.5l8 6.5-8 6.5z');
  });

  it('words what happened to a ship, a Cylon ship destroyed as good news', () => {
    const destroyed = {
      ...scope(3),
      event: 'DestroyRaidersEvent',
      facts: [{ kind: 'Shown', fact: { kind: 'ShipFact.ShipMoved', shipId: 34, from: 'GALACTICA_SPACE', to: 'CYLON_SUPPLY', location: null } }],
    } as LogEntry;
    const body = renderLog([destroyed]);

    expect(lines(body)).toEqual(['A ship is destroyed']);
    expect(body.querySelector('.event .tone-good')?.textContent).toBe('destroyed');
  });

  it("puts a resource's icon in front of it, green when the fleet gains it and red when it loses it", () => {
    const resource = (scopeId: number, kind: string, resource: string) =>
      ({ ...scope(scopeId), event: 'LoseResourceEvent', facts: [{ kind: 'Shown', fact: { kind, resource, amount: 1 } }] }) as LogEntry;
    const body = renderLog([resource(1, 'BoardFact.ResourceDecreased', 'FOOD'), resource(2, 'BoardFact.ResourceIncreased', 'MORALE')]);
    const [lost, gained] = body.querySelectorAll('.lines > li');

    expect(lines(body)).toEqual(['The fleet loses 1 food', 'The fleet gains 1 morale']);
    expect([...lost.querySelectorAll('.tone-bad')].map((part) => part.textContent)).toEqual(['1 ', 'food']);
    expect(lost.querySelector('.tone-bad .part-icon.tint')?.getAttribute('data-icon')).toBe('ResourceIcon/FOOD');
    expect(gained.querySelector('.tone-good .part-icon.tint')?.getAttribute('data-icon')).toBe('ResourceIcon/MORALE');
  });

  it("colors a skill check's result: a pass or a partial pass green, a fail red", () => {
    const result = (scopeId: number, value: string) =>
      ({ ...scope(scopeId), event: 'DetermineSkillCheckResultEvent', facts: [{ kind: 'Shown', fact: { kind: 'SkillCheckFact.ResultDetermined', result: value } }] }) as LogEntry;
    const body = renderLog([result(1, 'PASS'), result(2, 'PARTIAL_PASS'), result(3, 'FAIL')]);

    expect([...body.querySelectorAll('.lines > li')].map((line) => [line.querySelector('.tone-good, .tone-bad')?.className, line.querySelector('.tone-good, .tone-bad')?.textContent])).toEqual([
      ['tone-good', 'passes'],
      ['tone-good', 'partially passes'],
      ['tone-bad', 'fails'],
    ]);
  });

  it('shows the die with the number it rolled', () => {
    const roll = { ...scope(1), event: 'RollDieEvent', facts: [{ kind: 'Shown', fact: { kind: 'GameFact.DieRolled', value: 6 } }] } as LogEntry;
    const body = renderLog([roll]);

    expect(lines(body)).toEqual(['The die shows 6']);
    expect(body.querySelector('.event img.part-icon.icon-die')?.getAttribute('data-icon')).toBe('Die/6');
  });

  it('shows no image after a line that its words name already', () => {
    const move = {
      ...scope(1),
      event: 'MoveEvent',
      details: { kind: 'MoveEvent', playerNumber: 1, destination: 'ARMORY', discardCard: { type: 'REPAIR', value: 1 } },
      facts: [{ kind: 'Shown', fact: { kind: 'PlayerFact.CardsSeen', playerNumber: 1, deck: 'CRISIS', cards: ['RIOTS_NO_JUMP'] } }],
    } as LogEntry;
    const body = renderLog([move]);
    const strip = [...body.querySelectorAll('.art-strip img')].map((image) => image.getAttribute('data-art'));

    expect([...body.querySelectorAll('.event .named')].map((name) => name.textContent)).toEqual(['Armory', 'Repair 1']);
    // the Crisis Card it looked at isn't in its words
    expect(strip).toEqual(['CrisisCard/RIOTS_NO_JUMP']);
  });

  it("shows no player's token after a line that it leads", () => {
    const admiral = { ...scope(1), event: 'MakeAdmiralEvent', facts: [{ kind: 'Shown', fact: { kind: 'TitleFact.AdmiralAssigned', character: 'WILLIAM_ADAMA' } }] } as LogEntry;
    const body = renderLog([admiral]);

    expect(rows(body)).toEqual([['William Adama', 'becomes Admiral']]);
    expect(body.querySelector('.line-token img')?.getAttribute('data-art')).toBe('Character/player-token/WILLIAM_ADAMA');
    expect(body.querySelector('.event .part-icon')?.getAttribute('data-icon')).toBe('TitleIcon/ADMIRAL');
    expect(body.querySelector('.art-strip')).toBeNull();
  });

  it('names the user in his seat when he chooses a character, and his seat without one', () => {
    const choose = { ...scope(1), event: 'SelectCharacterEvent', details: { kind: 'SelectCharacterEvent', playerNumber: 1, selectedCharacter: 'WILLIAM_ADAMA' } } as LogEntry;

    expect(rows(renderLog([choose], undefined, false, { 1: 'User123' }))).toEqual([['User123', 'chooses William Adama']]);

    cleanup();

    // a sandbox has nobody in its seats
    expect(rows(renderLog([choose], undefined, true))).toEqual([['Player 1', 'chooses William Adama']]);
  });

  it("puts the portrait of another player in front of his name, with his sheet on hover, and not the line's own", () => {
    const players = [
      { number: 1, character: 'WILLIAM_ADAMA' },
      { number: 2, character: 'LAURA_ROSLIN' },
    ];
    const moved = { kind: 'Shown', fact: { kind: 'PlayerFact.CharacterMoved', character: 'LAURA_ROSLIN', to: 'ARMORY' } };
    const leaves = { ...scope(1), event: 'MoveFromBrigEvent', details: { kind: 'MoveFromBrigEvent', targetPlayerNumber: 2, destination: 'ARMORY' }, facts: [moved] } as LogEntry;
    const sends = { ...scope(2), event: 'ChooseCharacterForBrigEvent', details: { kind: 'ChooseCharacterForBrigEvent', playerNumber: 1, targetPlayerNumber: 2 } } as LogEntry;
    const extra = { ...scope(3), event: 'ChooseExtraLoyaltyCardEvent', details: { kind: 'ChooseExtraLoyaltyCardEvent', playerNumber: 1, targetPlayerNumber: 1 } } as LogEntry;
    const body = renderLog([leaves, sends, extra], players);
    const portraits = (line: Element) => [...line.querySelectorAll('.event img.icon-portrait')].map((image) => image.getAttribute('data-icon'));
    const named = (line: Element) => [...line.querySelectorAll('.event .named')].map((name) => name.textContent);
    const [left, sent, own] = [...body.querySelectorAll('.lines > li')];

    expect(rows(body)).toEqual([
      [null, 'Laura Roslin leaves the Brig for the Armory'],
      ['William Adama', 'sends Laura Roslin to the Brig'],
      ['William Adama', 'has William Adama draw another Loyalty Card'],
    ]);
    expect(portraits(left)).toEqual(['Character/player-token/LAURA_ROSLIN']);
    expect(named(left)).toEqual(['Laura Roslin', 'Brig', 'Armory']);
    expect(portraits(sent)).toEqual(['Character/player-token/LAURA_ROSLIN']);
    expect(named(sent)).toEqual(['Laura Roslin', 'Brig']);
    // his portrait leads the line already; his name keeps his sheet on hover
    expect(portraits(own)).toEqual([]);
    expect(named(own)).toEqual(['William Adama']);
    // a name keeps the color of the words around it
    expect(left.querySelector('.event .named')?.className).toBe('named');
  });

  it("leaves an undo's trace under the host, led by the portrait of his seat, or none in a sandbox", () => {
    const players = [
      { number: 1, character: 'WILLIAM_ADAMA' },
      { number: 2, character: 'LAURA_ROSLIN' },
    ];
    const seated = { kind: 'UndoLog', playerNumber: 2 } as LogEntry;
    const unseated = { kind: 'UndoLog', playerNumber: null } as LogEntry;
    const body = renderLog([scope(1), seated, unseated], players);
    const [, host, sandbox] = [...body.querySelectorAll('.lines > li')];

    expect(rows(body).slice(1)).toEqual([
      ['Host', 'used undo to rollback the game'],
      [null, 'Host used undo to rollback the game'],
    ]);
    expect(host.querySelector('.line-token img')?.getAttribute('data-art')).toBe('Character/player-token/LAURA_ROSLIN');
    expect(sandbox.querySelector('.line-token')).toBeNull();
  });

  it("keeps the portrait of a title the line's own player holds, as its words don't name him", () => {
    const players = [
      { number: 1, character: 'SAUL_TIGH' },
      { number: 2, character: 'LAURA_ROSLIN' },
    ];
    const admiral = { ...scope(1), event: 'MakeAdmiralEvent', details: null, facts: [{ kind: 'Shown', fact: { kind: 'TitleFact.AdmiralAssigned', character: 'SAUL_TIGH' } }] } as LogEntry;
    const martialLaw = { ...scope(2), event: 'DeclareMartialLawEvent', details: { kind: 'DeclareMartialLawEvent', playerNumber: 1 } } as LogEntry;
    const line = [...renderLog([admiral, martialLaw], players).querySelectorAll('.lines > li')].at(-1);

    expect(line?.querySelector('.event')?.textContent).toBe('makes the Admiral President');
    expect(line?.querySelector('.event img.icon-portrait')?.getAttribute('data-icon')).toBe('Character/player-token/SAUL_TIGH');
    // "Admiral" is a name to hover, the title's card
    expect(line?.querySelector('.event .named')?.textContent).toBe('Admiral');
    expect(line?.querySelector('.source-tag')?.textContent).toBe('Declare Martial Law');
  });

  it('colors a type of Skill Cards by its deck, and keeps a card a name to hover', () => {
    const selection = { kind: 'DrawSkillCardsEvent', playerNumber: 1, selection: { POLITICS: 1, TACTICS: 2 }, drawLimit: null };
    const draw = { ...scope(1), event: 'DrawSkillCardsEvent', details: selection } as LogEntry;
    const hidden = { kind: 'Hidden', playerNumber: 1, otherPlayerNumber: null, skillCheckPile: null };
    const unseen = {
      ...scope(2),
      event: 'ResolveCrisisSectionThenEvent',
      facts: [
        { ...hidden, fact: 'DeckFact.CardsDrawn', deck: 'PILOTING', pile: null, count: 2 },
        { ...hidden, fact: 'PlayerFact.CardsGained', deck: null, pile: 'SKILL', count: 2 },
      ],
    } as LogEntry;
    const played = {
      ...scope(3),
      event: 'ConsolidatePowerEvent',
      details: { kind: 'ConsolidatePowerEvent', playerNumber: 1, card: { type: 'CONSOLIDATE_POWER', value: 1 } },
    } as LogEntry;
    const body = renderLog([draw, unseen, played]);
    const colored = (line: Element) => [...line.querySelectorAll('.event [class*="skill-type-"]')].map((type) => [type.className, type.textContent]);
    const [drew, drewUnseen, play] = [...body.querySelectorAll('.lines > li')];

    expect(rows(body)).toEqual([
      ['William Adama', 'draws 1 Politics and 2 Tactics cards'],
      ['William Adama', 'draws 2 Piloting cards'],
      ['William Adama', 'plays Consolidate Power 1'],
    ]);
    expect(colored(drew)).toEqual([
      ['skill-type-politics', 'Politics'],
      ['skill-type-tactics', 'Tactics'],
    ]);
    expect(colored(drewUnseen)).toEqual([['skill-type-piloting', 'Piloting']]);
    expect(colored(play)).toEqual([]);
    expect(play.querySelector('.event .named')?.textContent).toBe('Consolidate Power 1');
  });

  it('tells a tiebreak nobody was asked about under the current player', () => {
    const players = [
      { number: 1, character: 'WILLIAM_ADAMA' },
      { number: 2, character: 'LAURA_ROSLIN' },
    ];
    const kept = { kind: 'TiebreakCardsBeforeSkillCheckEvent', keptCards: [{ playerNumber: 2, skillCard: { type: 'INVESTIGATIVE_COMMITTEE', value: 3 } }] };
    const body = renderLog([turnStarted(1, 4), { ...scope(2), event: 'TiebreakCardsBeforeSkillCheckEvent', details: kept } as LogEntry], players);

    expect(rows(body)).toEqual([['William Adama', "keeps Laura Roslin's Investigative Committee 3"]]);
  });

  describe('an interrupt window', () => {
    const players = [
      { number: 1, character: 'WILLIAM_ADAMA' },
      { number: 2, character: 'HELENA_CAIN' },
      { number: 3, character: 'FELIX_GAETA' },
      { number: 4, character: 'LOUANNE_KAT_KATRAINE' },
    ];
    const card = (type: string, value: number) => ({ type, value });
    const played = (playerNumber: number, skillCard: { type: string; value: number }) => ({ playerNumber, card: skillCard, calculationsModifier: null });
    const used = (playerNumber: number, ability: string, skillCard: { type: string; value: number } | null = null) => ({ playerNumber, ability, card: skillCard, result: null });
    const shown = (fact: Record<string, unknown>) => ({ kind: 'Shown', fact, revealed: null }) as unknown as FactProjection;
    // the viewer's own answers: the log gets their scopes, but not what they hold
    const answers = [
      {
        ...scope(2),
        event: 'PlayInterruptCardEvent',
        facts: [
          shown({ kind: 'PlayerFact.CardsLost', playerNumber: 1, pile: 'SKILL', cards: [card('STRATEGIC_PLANNING', 3)] }),
          shown({ kind: 'InterruptFact.InterruptCardPlayed', card: played(1, card('STRATEGIC_PLANNING', 3)) }),
        ],
      },
      { ...scope(3), event: 'UseRollAbilityEvent' },
    ] as LogEntry[];

    it("tells nobody's answer while it is secret, and each card once the window closes as its player's play", () => {
      const closed = {
        ...scope(5),
        event: 'CloseInterruptWindowEvent',
        details: { kind: 'CloseInterruptWindowEvent' },
        facts: [
          shown({ kind: 'InterruptFact.InterruptCardResolved', card: played(2, card('STRATEGIC_PLANNING', 4)) }),
          shown({ kind: 'DeckFact.CardsDiscarded', deck: 'TACTICS', cards: [card('STRATEGIC_PLANNING', 4)] }),
          shown({ kind: 'GameFact.DieRollCardPlayed', card: 'STRATEGIC_PLANNING', modifier: 2 }),
          shown({ kind: 'InterruptFact.RollAbilityResolved', ability: used(4, 'HOTSHOT', card('LAUNCH_SCOUT', 2)) }),
          shown({ kind: 'PlayerFact.AbilityUsed', playerNumber: 4, ability: 'HOTSHOT' }),
          shown({ kind: 'GameFact.DieRollAbilityUsed', ability: 'HOTSHOT' }),
          shown({ kind: 'InterruptFact.InterruptWindowClosed' }),
        ],
      } as LogEntry;
      const body = renderLog([turnStarted(1, 4), ...answers, closed], players);

      expect(rows(body)).toEqual([
        ['Helena Cain', 'plays Strategic Planning 4, changing the roll by +2'],
        ['Louanne "Kat" Katraine', 'uses Hotshot'],
      ]);
    });

    it('tells a card that goes back to the hand and an ability that waits for the next roll as played', () => {
      const kept = { kind: 'TiebreakInterruptCardsEvent', keptCards: [played(2, card('STRATEGIC_PLANNING', 4))] };
      const tiebreak = {
        ...scope(4),
        event: 'TiebreakInterruptCardsEvent',
        details: kept,
        facts: [
          shown({ kind: 'InterruptFact.InterruptCardReturned', card: played(1, card('STRATEGIC_PLANNING', 3)) }),
          shown({ kind: 'PlayerFact.CardsGained', playerNumber: 1, pile: 'SKILL', cards: [card('STRATEGIC_PLANNING', 3)] }),
        ],
      } as LogEntry;
      const closed = {
        ...scope(5),
        event: 'CloseInterruptWindowEvent',
        details: { kind: 'CloseInterruptWindowEvent' },
        facts: [
          shown({ kind: 'InterruptFact.InterruptCardResolved', card: played(2, card('STRATEGIC_PLANNING', 4)) }),
          shown({ kind: 'DeckFact.CardsDiscarded', deck: 'TACTICS', cards: [card('STRATEGIC_PLANNING', 4)] }),
          shown({ kind: 'GameFact.DieRollCardPlayed', card: 'STRATEGIC_PLANNING', modifier: 2 }),
          shown({ kind: 'InterruptFact.RollAbilityWithdrawn', ability: used(3, 'FTL_OPERATOR') }),
          shown({ kind: 'InterruptFact.InterruptWindowClosed' }),
        ],
      } as LogEntry;
      const body = renderLog([turnStarted(1, 4), ...answers, tiebreak, closed], players);

      expect(rows(body)).toEqual([
        ['William Adama', "keeps Helena Cain's Strategic Planning 4"],
        ['William Adama', 'plays Strategic Planning 3, which goes back to the hand'],
        ['Helena Cain', 'plays Strategic Planning 4, changing the roll by +2'],
        ['Felix Gaeta', 'uses FTL Operator'],
      ]);
    });
  });

  it('says what damage a player chose for Galactica, in red, and pictures no damage token', () => {
    const players = [
      { number: 1, character: 'WILLIAM_ADAMA' },
      { number: 2, character: 'LAURA_ROSLIN' },
    ];
    const damaged = { kind: 'Shown', fact: { kind: 'BoardFact.LocationDamaged', location: 'ARMORY' } };
    const chose = {
      ...scope(1),
      event: 'ChooseGalacticaDamageTokensEvent',
      details: { kind: 'ChooseGalacticaDamageTokensEvent', playerNumber: 2, resolved: ['ARMORY', 'FUEL'], returned: ['COMMAND'] },
      facts: [damaged],
    } as LogEntry;
    const body = renderLog([chose], players);

    expect(rows(body)).toEqual([['Laura Roslin', 'chooses to damage the Armory and lose 1 fuel']]);
    expect([...body.querySelectorAll('.event .tone-bad')].map((part) => part.textContent)).toEqual(['damage', '1 ', 'fuel']);
    expect([...body.querySelectorAll('.art-strip img')].map((image) => image.getAttribute('data-art')).filter((art) => art?.startsWith('GalacticaDamage/'))).toEqual([]);
  });

  it('shows the President who held the title when a line happened', () => {
    const players = [
      { number: 1, character: 'WILLIAM_ADAMA' },
      { number: 2, character: 'LAURA_ROSLIN' },
      { number: 3, character: 'KARA_STARBUCK_THRACE' },
    ];
    const assigned = (scopeId: number, character: string) =>
      ({ ...scope(scopeId), event: 'MakePresidentEvent', details: null, facts: [{ kind: 'Shown', fact: { kind: 'TitleFact.PresidentAssigned', character } }] }) as LogEntry;
    const gained = { kind: 'Hidden', fact: 'TitleFact.PresidentQuorumCardGained', playerNumber: null, otherPlayerNumber: null, deck: null, pile: null, skillCheckPile: null, count: 1 };
    const draws = (scopeId: number) => ({ ...scope(scopeId), event: 'DrawQuorumCardEvent', details: { kind: 'DrawQuorumCardEvent' }, facts: [gained] }) as LogEntry;
    const body = renderLog([assigned(1, 'LAURA_ROSLIN'), draws(2), assigned(3, 'KARA_STARBUCK_THRACE'), draws(4)], players);
    const drawn = [...body.querySelectorAll('.lines > li')].filter((line) => line.querySelector('.actor') === null);

    expect(drawn.map((line) => line.querySelector('.event')?.textContent)).toEqual(['The President draws a Quorum Card', 'The President draws a Quorum Card']);
    expect(drawn.map((line) => line.querySelector('.event img.icon-portrait')?.getAttribute('data-icon'))).toEqual([
      'Character/player-token/LAURA_ROSLIN',
      'Character/player-token/KARA_STARBUCK_THRACE',
    ]);
    // "President" is a name to hover, the title's card
    expect(drawn[0].querySelector('.event .named')?.textContent).toBe('President');
  });

  it('draws a red line above the first entry after the last decision, which a click clears', () => {
    useGameStore.setState({ log: [turnStarted(1, 1), scope(2), scope(3), scope(4)] });
    const game = { viewer: { kind: 'PlayerViewer', playerNumber: 1 }, players: [{ number: 1, character: 'WILLIAM_ADAMA' }] } as unknown as GameProjection;
    let seen = 0;
    render(
      <Table.Provider value={tableContext(game, false, 1)}>
        <LogPanel seenBefore={3} onSeen={() => (seen += 1)} />
      </Table.Provider>,
    );

    const marker = screen.getByLabelText('new since your last move');
    expect(marker.nextElementSibling?.classList.contains('scope')).toBe(true);
    expect(document.querySelectorAll('.last-seen')).toHaveLength(1);
    fireEvent.click(screen.getByRole('button', { name: 'new since your last move' }));
    expect(seen).toBe(1);
  });

  it('draws no red line once everything was seen', () => {
    useGameStore.setState({ log: [turnStarted(1, 1), scope(2)] });
    render(
      <Table.Provider value={tableContext(null, false, 1)}>
        <LogPanel seenBefore={2} />
      </Table.Provider>,
    );

    expect(document.querySelector('.last-seen')).toBeNull();
  });
});
