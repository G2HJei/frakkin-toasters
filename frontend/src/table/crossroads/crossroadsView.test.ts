import { describe, expect, it } from 'vitest';
import type { CrossroadsSeat, CrossroadsStep, GameProjection, InputProjection, PlayerProjection, TraumaToken } from '../../wire/types';
import type { LogLine, TurnStory } from '../log/story';
import { seatPlaces } from './crossroads.layout';
import { crossroadsView, needsMainBoard, revealLines } from './crossroadsView';

const CHARACTERS = ['WILLIAM_ADAMA', 'LAURA_ROSLIN', 'GAIUS_BALTAR', 'SAUL_TIGH'];

function player(number: number, trauma: TraumaToken[] | null, count = trauma?.length ?? 0, eliminated = false): PlayerProjection {
  return { number, character: CHARACTERS[number - 1], trauma: { count, revealed: null, cards: trauma }, eliminated } as unknown as PlayerProjection;
}

function seat(playerNumber: number, fields: Partial<CrossroadsSeat> = {}): CrossroadsSeat {
  return { playerNumber, hasCard: true, card: null, playedToken: false, token: null, revealed: false, result: null, shown: [], discarded: [], ...fields };
}

// a four-player game in the Crossroads phase, player 3 the current player and Laura Roslin the President
function game(fields: {
  step: CrossroadsStep;
  seats: CrossroadsSeat[];
  players: PlayerProjection[];
  viewer?: GameProjection['viewer'];
  input?: InputProjection | null;
  humanLeaders?: number[];
}): GameProjection {
  return {
    viewer: fields.viewer ?? { kind: 'PlayerViewer', playerNumber: 2 },
    objective: 'IONIAN_NEBULA',
    titles: { president: 'LAURA_ROSLIN', admiral: 'WILLIAM_ADAMA', cag: null },
    turn: { currentPlayer: 3, actingPlayer: 3 },
    players: fields.players,
    input: fields.input ?? null,
    ionianNebula: {
      traumaPool: 20,
      locationTrauma: [],
      allies: [],
      alliesOut: [],
      crossroads: { step: fields.step, humanLeaders: fields.humanLeaders ?? [], cylonLeaders: [], seats: fields.seats },
    },
  } as unknown as GameProjection;
}

describe('crossroadsView', () => {
  it('seats the viewer at the bottom, the others clockwise in turn order, each with what he shows at the picks', () => {
    const view = crossroadsView(
      game({
        step: 'PICKS',
        players: [player(1, null, 2), player(2, ['BENEVOLENT', 'ANTAGONISTIC', 'BENEVOLENT']), player(3, null, 0), player(4, null, 1)],
        seats: [seat(1, { playedToken: true }), seat(2, { card: 'TESTIMONY' }), seat(3), seat(4)],
        input: { kind: 'Decide', player: 2, action: 'PlayCrossroadsTokenEvent', constraints: null, answers: null, topic: null, passToggles: null, pass: null },
      }),
      false,
      2,
    )!;

    expect(view.seats.map((one) => one.playerNumber)).toEqual([2, 3, 4, 1]);
    const [you, current, other, ready] = view.seats;
    expect(you).toMatchObject({ you: true, president: true, card: { face: 'TESTIMONY', secret: null }, token: { kind: 'empty' }, state: 'deciding' });
    expect(you.stack).toEqual({ count: 3, faces: ['BENEVOLENT', 'BENEVOLENT', 'ANTAGONISTIC'], secret: null });
    // no trauma: he picks at the reveal, and waits for nothing
    expect(current).toMatchObject({ current: true, token: { kind: 'none', chosen: false }, state: 'ready', card: { face: null } });
    expect(other).toMatchObject({ state: 'deciding', stack: { count: 1, faces: null } });
    expect(ready).toMatchObject({ state: 'ready', token: { kind: 'down', secret: null } });
    expect(view.stage).toEqual({ kind: 'picks', playerNumber: 2, card: 'TESTIMONY', tokens: [{ token: 'BENEVOLENT', count: 2 }, { token: 'ANTAGONISTIC', count: 1 }], played: null });
    expect(view.asks).toBe('PlayCrossroadsTokenEvent');
  });

  it("puts an observer's current player at the bottom, and a sandbox shows the hidden faces only on hover, but its asked player's", () => {
    const projection = game({
      step: 'PICKS',
      viewer: { kind: 'SandboxObserver' } as GameProjection['viewer'],
      players: [player(1, ['ANTAGONISTIC']), player(2, ['BENEVOLENT']), player(3, []), player(4, ['BENEVOLENT'])],
      seats: [seat(1, { card: 'PERJURY', playedToken: true, token: 'ANTAGONISTIC' }), seat(2, { card: 'TESTIMONY' }), seat(3, { card: 'SCANNED' }), seat(4, { card: 'STRANGE_MUSIC' })],
    });

    const view = crossroadsView(projection, true, 4)!;

    expect(view.seats.map((one) => one.playerNumber)).toEqual([3, 4, 1, 2]);
    const first = view.seats[2];
    expect(first.card).toEqual({ face: null, secret: 'PERJURY', result: null });
    expect(first.token).toEqual({ kind: 'down', secret: 'ANTAGONISTIC' });
    expect(first.stack).toEqual({ count: 1, faces: null, secret: ['ANTAGONISTIC'] });
    expect(view.seats[1].card).toEqual({ face: 'STRANGE_MUSIC', secret: null, result: null });
    expect(view.stage).toMatchObject({ kind: 'picks', playerNumber: 4, card: 'STRANGE_MUSIC' });
  });

  it('lights the last card revealed from the current player on, with its token and result', () => {
    const view = crossroadsView(
      game({
        step: 'REVEALS',
        players: [player(1, null, 1), player(2, ['BENEVOLENT']), player(3, null, 0), player(4, null, 2)],
        seats: [
          seat(1, { playedToken: true }),
          seat(2, { card: 'TESTIMONY', playedToken: true, token: 'BENEVOLENT' }),
          seat(3, { card: 'SCANNED', revealed: true, result: 'ANTAGONISTIC' }),
          seat(4, { card: 'PERJURY', playedToken: true, token: 'BENEVOLENT', revealed: true, result: 'BENEVOLENT' }),
        ],
      }),
      false,
      null,
    )!;

    expect(view.seats.map((one) => [one.playerNumber, one.state])).toEqual([
      [2, 'ready'],
      [3, 'done'],
      [4, 'resolving'],
      [1, 'ready'],
    ]);
    expect(view.seats[1]).toMatchObject({ card: { face: 'SCANNED', result: 'lower' }, token: { kind: 'none', chosen: true } });
    expect(view.seats[2]).toMatchObject({ card: { face: 'PERJURY', result: 'upper' }, token: { kind: 'face', token: 'BENEVOLENT' } });
    expect(view.stage).toEqual({ kind: 'reveal', playerNumber: 4, card: 'PERJURY', token: 'BENEVOLENT', result: 'upper' });
  });

  it("counts the Trial's stacks, rings the highest, and names a tie at the fifth step", () => {
    const view = crossroadsView(
      game({
        step: 'TRIAL',
        players: [player(1, null, 4), player(2, ['ANTAGONISTIC', 'ANTAGONISTIC', 'ANTAGONISTIC']), player(3, null, 1), player(4, null, 5)],
        seats: [
          seat(1, { shown: ['ANTAGONISTIC', 'BENEVOLENT', 'ANTAGONISTIC', 'ANTAGONISTIC'], discarded: ['BENEVOLENT'] }),
          seat(2, { shown: ['ANTAGONISTIC', 'ANTAGONISTIC', 'ANTAGONISTIC'] }),
          seat(3, { shown: ['BENEVOLENT'], discarded: ['BENEVOLENT'] }),
          seat(4, { shown: ['BENEVOLENT', 'BENEVOLENT', 'ANTAGONISTIC', 'ANTAGONISTIC', 'BENEVOLENT'], discarded: ['BENEVOLENT', 'BENEVOLENT', 'BENEVOLENT', 'ANTAGONISTIC', 'ANTAGONISTIC'] }),
        ],
        input: { kind: 'WaitingFor', player: 2, action: 'ChooseTrialEliminationEvent', offers: [], topic: null },
      }),
      false,
      null,
    )!;

    expect(view.seats.map((one) => [one.playerNumber, one.trial])).toEqual([
      [2, { count: 3, highest: true }],
      [3, { count: 0, highest: false }],
      [4, { count: 0, highest: false }],
      [1, { count: 3, highest: true }],
    ]);
    expect(view.seats[3].stack).toEqual({ count: 3, faces: ['ANTAGONISTIC', 'ANTAGONISTIC', 'ANTAGONISTIC'], secret: null });
    expect(view.stage).toEqual({ kind: 'trial', beat: 5, tie: [2, 1] });
    expect(view.waitsFor).toEqual({ player: 2, action: 'ChooseTrialEliminationEvent' });
  });

  it('keeps the last picture after the phase: the results, the counts and the eliminated', () => {
    const view = crossroadsView(
      game({
        step: 'OVER',
        players: [player(1, [], 0, true), player(2, []), player(3, []), { ...player(4, []), revealedCylon: true }],
        seats: [
          seat(1, { card: 'SCANNED', revealed: true, playedToken: true, token: 'ANTAGONISTIC', result: 'ANTAGONISTIC', shown: ['ANTAGONISTIC', 'ANTAGONISTIC', 'ANTAGONISTIC'] }),
          seat(2, { card: 'TESTIMONY', revealed: true, result: 'BENEVOLENT' }),
          seat(3),
          seat(4),
        ],
        humanLeaders: [3],
      }),
      false,
      2,
    )!;

    expect(view.stage).toEqual({ kind: 'over', eliminated: [1] });
    const eliminated = view.seats.find((one) => one.playerNumber === 1)!;
    expect(eliminated).toMatchObject({ eliminated: true, state: null, trial: { count: 3, highest: true }, card: { face: 'SCANNED', result: 'lower' } });
    expect(view.seats.find((one) => one.playerNumber === 3)!.judged).toBe('human');
    expect(view.seats.filter((one) => one.cylon).map((one) => one.playerNumber)).toEqual([4]);
  });

  it('asks for the main board for the raiders and the basestar its results name, never for another input', () => {
    const decide = (action: string): InputProjection => ({ kind: 'Decide', player: 1, action, constraints: null, answers: null, topic: null, passToggles: null, pass: null });
    expect(needsMainBoard(decide('ScanRaidersEvent'))).toBe(true);
    expect(needsMainBoard(decide('DamageChosenBasestarEvent'))).toBe(true);
    expect(needsMainBoard(decide('CrossroadsTargetEvent'))).toBe(false);
    expect(needsMainBoard({ kind: 'WaitingFor', player: 1, action: 'ScanRaidersEvent', offers: [], topic: null })).toBe(false);
    expect(needsMainBoard(null)).toBe(false);
  });
});

describe('revealLines', () => {
  const told = (kind: string, playerNumber?: number) => [{ kind: 'Shown', fact: { kind, playerNumber }, revealed: null }] as unknown as LogLine['told'];
  const line = (key: string, facts: LogLine['told'] = []): LogLine => ({ key, entry: {} as LogLine['entry'], actor: null, character: null, words: [{ text: key }], source: null, told: facts, art: [], automatic: false }) as LogLine;
  const story: TurnStory[] = [
    {
      turn: 4,
      player: 3,
      character: null,
      steps: [
        {
          step: null,
          at: null,
          lines: [
            line('reveal-3', told('CrossroadsFact.CardRevealed', 3)),
            line('morale'),
            line('reveal-4', told('CrossroadsFact.CardRevealed', 4)),
            line('fuel'),
            line('draws'),
            line('trial', told('CrossroadsFact.TrialCleared')),
          ],
        },
      ],
    },
  ] as TurnStory[];

  it("lists the lines of a card's resolution, those the log has shown", () => {
    expect(revealLines(story, new Set(), 3).map((one) => one.key)).toEqual(['morale']);
    expect(revealLines(story, new Set(['draws']), 4).map((one) => one.key)).toEqual(['fuel']);
    expect(revealLines(story, new Set(), 1)).toEqual([]);
  });
});

describe('seatPlaces', () => {
  it('lays out 3 to 7 seats from the bottom middle, apart from each other', () => {
    for (let count = 3; count <= 7; count++) {
      const places = seatPlaces(count);
      expect(places).toHaveLength(count);
      expect(places[0].x).toBe(50);
      expect(places[0].y).toBeGreaterThan(80);
      // the next seat clockwise sits to the left of the bottom one
      expect(places[1].x).toBeLessThan(50);
      const apart = places.every((one, index) => places.slice(index + 1).every((other) => Math.hypot(one.x - other.x, one.y - other.y) > 20));
      expect(apart).toBe(true);
    }
  });
});
