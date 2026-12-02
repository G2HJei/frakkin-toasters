import { describe, expect, it } from 'vitest';
import type { FactProjection, LogEntry, SkillCard } from '../wire/types';
import { flyingCards, spotKey, type FlightOptions } from './flights';
import { logStory, type LogLine } from './log/story';
import { beatsOf, gapOf, paceOf, storyLines, type Beat } from './playback';

const LIVE: FlightOptions = { sandbox: false, asked: [], president: null };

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

function played(beats: Beat[]): string[] {
  return beats.map((beat) => `${beat.line ?? '-'}: ${beat.cards.map((card) => `${spotKey(card.from)} > ${spotKey(card.to)}`).join(', ')}`);
}

const draw = (scopeId: number) =>
  scope(
    scopeId,
    'ReceiveSkillsStepEvent',
    shown({ kind: 'DeckFact.CardsDrawn', deck: 'POLITICS', cards: [POLITICS_2] }),
    shown({ kind: 'PlayerFact.CardsGained', playerNumber: 1, pile: 'SKILL', cards: [POLITICS_2] }),
  );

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
    expect(played(beatsOf(entries, lines, flyingCards(entries, LIVE)))).toEqual(['a: draw-POLITICS > pile-1-SKILL', 'b: pile-2-SKILL > discard-POLITICS']);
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
    expect(played(beatsOf(entries, lines, flyingCards(entries, LIVE)))).toEqual(['a: ', '-: pile-3-SKILL > check', 'd: ']);
  });

  it('gives a card that no line tells to the first line of the entry that put it', () => {
    const drawn = draw(1);
    const lines = [line('first', drawn, []), line('second', drawn, [])];
    expect(played(beatsOf([drawn], lines, flyingCards([drawn], LIVE)))).toEqual(['first: draw-POLITICS > pile-1-SKILL', 'second: ']);
  });

  it('ties a draw to the line the story tells it on', () => {
    const drawn = draw(1);
    const lines = storyLines(logStory([drawn], { playerName: (playerNumber) => `Player ${playerNumber}` }));
    const beats = beatsOf([drawn], lines, flyingCards([drawn], LIVE));
    expect(beats.map((beat) => beat.line)).toEqual(lines.map((one) => one.key));
    const telling = lines.find((one) => one.told.some((fact) => fact.kind === 'Shown' && (fact.fact as unknown as { kind: string }).kind === 'PlayerFact.CardsGained'));
    expect(beats.find((beat) => beat.line === telling?.key)?.cards).toHaveLength(1);
  });
});

describe('pacing', () => {
  it('gives a line a second, and a long run about five seconds in all, its cards flying faster', () => {
    expect([1, 5, 10, 20, 100].map(gapOf)).toEqual([1000, 1000, 500, 250, 100]);
    expect([1, 10, 100].map(paceOf)).toEqual([1, 0.5, 0.4]);
  });
});
