import { describe, expect, it } from 'vitest';
import { skillBackArt } from '../art/images';
import type { FactProjection, GameProjection, InterimProjection, LogEntry, SkillCard } from '../wire/types';
import { flyingCards, spotKey, type FlightOptions } from './flights';
import { logStory, type LogLine } from './log/story';
import { beatsOf, storyLines, type Beat } from './playback';
import type { FlyingCard } from './flights';

const LIVE: FlightOptions = { sandbox: false, asked: [], president: null, mission: null };

const POLITICS_2 = { type: 'CONSOLIDATE_POWER', value: 2 } as unknown as SkillCard;

function shown(fact: Record<string, unknown>): FactProjection {
  return { kind: 'Shown', fact, revealed: null } as unknown as FactProjection;
}

function hidden(fact: string, fields: { playerNumber?: number; deck?: string; pile?: string; skillCheckPile?: string; count: number }): FactProjection {
  return { kind: 'Hidden', fact, playerNumber: null, otherPlayerNumber: null, deck: null, pile: null, skillCheckPile: null, ...fields } as unknown as FactProjection;
}

function scope(scopeId: number, event: string, ...facts: FactProjection[]): LogEntry {
  return { kind: 'ScopeLog', scopeId, parentId: 0, actor: 1, event, details: null, facts, automatic: false } as LogEntry;
}

function line(key: string, entry: LogEntry, told: FactProjection[]): LogLine {
  return { key, entry, told } as unknown as LogLine;
}

const BEFORE = { nukes: 2, distanceTraveled: 0, input: { kind: 'Choose' } } as unknown as GameProjection;
const AFTER = { nukes: 1, distanceTraveled: 2 } as unknown as GameProjection;

function beatsFor(entries: LogEntry[], lines: LogLine[], cards: FlyingCard[], interim: InterimProjection[] = []): Beat[] {
  return beatsOf({ entries, interim, game: AFTER }, BEFORE, lines, cards);
}

function played(beats: Beat[]): string[] {
  return beats.map((beat) => `${beat.line?.key ?? '-'}: ${beat.cards.map((card) => `${spotKey(card.from)} > ${spotKey(card.to)}`).join(', ')}`);
}

const draw = (scopeId: number) =>
  scope(
    scopeId,
    'ReceiveSkillsStepEvent',
    shown({ kind: 'DeckFact.CardsDrawn', deck: 'POLITICS', cards: [POLITICS_2] }),
    shown({ kind: 'PlayerFact.CardsGained', playerNumber: 1, pile: 'SKILL', cards: [POLITICS_2] }),
  );

describe('flyingCards', () => {
  it('flies the Destiny cards of a check from the Destiny deck, also when drawing them builds it anew', () => {
    const rebuilt = ['POLITICS', 'TREACHERY'].flatMap((deck) => [
      hidden('DeckFact.CardsDrawn', { deck, count: 2 }),
      hidden('DeckFact.CardsAddedOnTop', { deck: 'DESTINY', count: 2 }),
    ]);
    const intoCheck = scope(
      1,
      'PlayFromDestinyDeckEvent',
      hidden('DeckFact.CardsDrawn', { deck: 'DESTINY', count: 1 }),
      ...rebuilt,
      hidden('DeckFact.CardsDrawn', { deck: 'DESTINY', count: 1 }),
      hidden('SkillCheckFact.CardsPlaced', { skillCheckPile: 'CARDS', count: 2 }),
    );
    const cards = flyingCards([intoCheck], LIVE);
    expect(cards.map((card) => `${spotKey(card.from)} > ${spotKey(card.to)}`)).toEqual(['draw-DESTINY > check', 'draw-DESTINY > check']);
    expect(cards.map((card) => card.back)).toEqual([skillBackArt(), skillBackArt()]);
  });
});

describe('beatsOf', () => {
  it('gives each line the cards whose move it tells, in the order of the lines', () => {
    const drawn = draw(1);
    const discarded = scope(
      2,
      'DiscardSkillCardsEvent',
      hidden('PlayerFact.CardsLost', { playerNumber: 2, pile: 'SKILL', count: 1 }),
      shown({ kind: 'DeckFact.CardsDiscarded', deck: 'POLITICS', cards: [POLITICS_2] }),
    );
    const entries = [drawn, discarded];
    const lines = [line('a', drawn, drawn.kind === 'ScopeLog' ? (drawn.facts ?? []) : []), line('b', discarded, discarded.kind === 'ScopeLog' ? (discarded.facts ?? []) : [])];
    expect(played(beatsFor(entries, lines, flyingCards(entries, LIVE)))).toEqual(['a: draw-POLITICS > pile-1-SKILL', 'b: pile-2-SKILL > discard-POLITICS']);
  });

  it('flies the cards of an entry without a line where its line would be, and leaves out one that moves nothing', () => {
    const step = scope(1, 'MovementStepEvent', shown({ kind: 'GameFact.StepChanged', step: 'MOVEMENT' }));
    const secret = scope(
      2,
      'PlayCardsBeforeSkillCheckEvent',
      hidden('PlayerFact.CardsLost', { playerNumber: 3, pile: 'SKILL', count: 1 }),
      hidden('SkillCheckFact.CardsPlayedBefore', { count: 1 }),
    );
    const quiet = scope(3, 'NoOpEvent');
    const moved = scope(4, 'MoveEvent');
    const entries = [step, secret, quiet, moved];
    const lines = [line('a', step, []), line('d', moved, [])];
    expect(played(beatsFor(entries, lines, flyingCards(entries, LIVE)))).toEqual(['a: ', '-: pile-3-SKILL > check', 'd: ']);
  });

  it('gives a card that no line tells to the first line of the entry that put it', () => {
    const drawn = draw(1);
    const lines = [line('first', drawn, []), line('second', drawn, [])];
    expect(played(beatsFor([drawn], lines, flyingCards([drawn], LIVE)))).toEqual(['first: draw-POLITICS > pile-1-SKILL', 'second: ']);
  });

  it('ties a draw to the line the story tells it on', () => {
    const drawn = draw(1);
    const lines = storyLines(logStory([drawn], { playerName: (playerNumber) => `Player ${playerNumber}` }));
    const beats = beatsFor([drawn], lines, flyingCards([drawn], LIVE));
    expect(beats.map((beat) => beat.line?.key)).toEqual(lines.map((one) => one.key));
    const telling = lines.find((one) => one.told.some((fact) => fact.kind === 'Shown' && (fact.fact as unknown as { kind: string }).kind === 'PlayerFact.CardsGained'));
    expect(beats.find((beat) => beat.line?.key === telling?.key)?.cards).toHaveLength(1);
  });

  const nuke = shown({ kind: 'BoardFact.NukeUsed' });
  const loss = shown({ kind: 'GameFact.ResourceDecreased', resource: 'FOOD', amount: 1 });
  const jump = shown({ kind: 'GameFact.StepChanged', step: 'CRISIS' });
  const between = (entry: number, facts: number, values: Record<string, unknown>): InterimProjection =>
    ({ entry, facts, changed: Object.keys(values), game: values }) as unknown as InterimProjection;

  it("shows each line with the game after the facts it tells, and the last one with the message's", () => {
    const hit = scope(1, 'AttackGalacticaEvent', nuke, loss);
    const step = scope(2, 'CrisisStepEvent', jump);
    const lines = [line('nuke', hit, [nuke]), line('loss', hit, [loss]), line('step', step, [jump])];
    const beats = beatsFor([hit, step], lines, [], [between(0, 1, { nukes: 1 }), between(0, 2, { distanceTraveled: 1 })]);

    expect(beats.map(({ game }) => [game.nukes, game.distanceTraveled])).toEqual([
      [1, 0],
      [1, 1],
      [1, 2],
    ]);
    expect(beats[2].game).toBe(AFTER);
    expect(beats.map(({ facts }) => facts)).toEqual([[nuke], [loss], [jump]]);
  });

  it('keeps what a line changed for the lines after it, and what no line tells comes with the next one', () => {
    const quiet = scope(1, 'NoOpEvent', nuke);
    const told = scope(2, 'MoveEvent', loss);
    const last = scope(3, 'CrisisStepEvent', jump);
    const beats = beatsFor([quiet, told, last], [line('told', told, [loss]), line('last', last, [jump])], [], [between(0, 1, { nukes: 1 }), between(1, 1, { distanceTraveled: 1 })]);

    expect(beats.map(({ game }) => [game.nukes, game.distanceTraveled])).toEqual([
      [1, 1],
      [1, 2],
    ]);
    expect(beats[0].facts).toEqual([nuke, loss]);
  });

  it('never takes back what a line before it showed, also where the lines tell the facts in another order', () => {
    const hit = scope(1, 'AttackGalacticaEvent', nuke, loss);
    const step = scope(2, 'CrisisStepEvent', jump);
    const lines = [line('loss', hit, [loss]), line('nuke', hit, [nuke]), line('step', step, [jump])];
    const beats = beatsFor([hit, step], lines, [], [between(0, 1, { nukes: 1 }), between(0, 2, { distanceTraveled: 1 })]);

    expect(beats.slice(0, 2).map(({ game }) => [game.nukes, game.distanceTraveled])).toEqual([
      [1, 1],
      [1, 1],
    ]);
  });

  it('keeps what the game asked last until the message has played', () => {
    const moved = scope(1, 'MoveEvent', nuke);
    const step = scope(2, 'CrisisStepEvent', jump);
    const beats = beatsFor([moved, step], [line('moved', moved, [nuke]), line('step', step, [jump])], []);

    expect(beats[0].game.input).toBe(BEFORE.input);
    expect(beats[1].game).toBe(AFTER);
  });

  it('is one beat for a message without a line', () => {
    const quiet = scope(1, 'NoOpEvent', nuke);
    expect(beatsFor([quiet], [], [])).toEqual([{ line: null, besides: [], cards: [], facts: [nuke], game: AFTER }]);
  });
});
