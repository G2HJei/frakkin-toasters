import { describe, expect, it } from 'vitest';
import { partsText } from '../../labels/describe';
import type { FactProjection, LogEntry, SkillCard } from '../../wire/types';
import { lineText, logStory } from './story';

const CONTEXT = { playerName: (playerNumber: number) => `Player ${playerNumber}` };

const POLITICS_2 = { type: 'CONSOLIDATE_POWER', value: 2 } as unknown as SkillCard;
const LEADERSHIP_3 = { type: 'EXECUTIVE_ORDER', value: 3 } as unknown as SkillCard;

function shown(fact: Record<string, unknown>): FactProjection {
  return { kind: 'Shown', fact, revealed: null } as unknown as FactProjection;
}

function scope(scopeId: number, event: string, at: string | null, ...facts: FactProjection[]): LogEntry {
  return { kind: 'ScopeLog', scopeId, parentId: 0, actor: 1, event, details: null, facts, automatic: false, at } as LogEntry;
}

describe('logStory', () => {
  it('gives a step the time of the scope that began it', () => {
    const story = logStory(
      [
        scope(1, 'PrepareForJumpStepEvent', '2026-12-07T13:45:00Z', shown({ kind: 'GameFact.StepChanged', step: 'PREPARE_FOR_JUMP' }), shown({ kind: 'BoardFact.JumpPreparationIncreased' })),
        scope(2, 'DiscardStepEvent', null, shown({ kind: 'GameFact.StepChanged', step: 'DISCARD' }), shown({ kind: 'BoardFact.JumpPreparationIncreased' })),
      ],
      CONTEXT,
    );
    expect(story.flatMap((turn) => turn.steps).map((step) => [step.step, step.at])).toEqual([
      ['PREPARE_FOR_JUMP', '2026-12-07T13:45:00Z'],
      ['DISCARD', null],
    ]);
  });

  it("tells the end of a skill check in one line, which flies all its cards and pictures none", () => {
    const facts = [
      shown({ kind: 'DeckFact.CardsDiscarded', deck: 'POLITICS', cards: [POLITICS_2] }),
      shown({ kind: 'DeckFact.CardsDiscarded', deck: 'LEADERSHIP', cards: [LEADERSHIP_3] }),
      shown({ kind: 'SkillCheckFact.SkillCheckEnded' }),
    ];
    const lines = logStory([scope(1, 'EndSkillCheckEvent', null, ...facts)], CONTEXT).flatMap((turn) => turn.steps.flatMap((step) => step.lines));
    expect(lines.map(lineText)).toEqual(['The skill check cards are discarded']);
    expect(lines[0].actor).toBeNull();
    expect(lines[0].told).toEqual(facts);
    expect(lines[0].art).toEqual([]);
    // a sandbox's facts under it still name the cards
    expect(lines[0].facts.map(partsText)).toEqual(['Consolidate Power 2 and Executive Order 3 are discarded']);
  });

  describe('cards put back on a deck', () => {
    const hidden = (fact: string, count: number) =>
      ({ kind: 'Hidden', fact, playerNumber: null, otherPlayerNumber: null, deck: 'CRISIS', pile: null, skillCheckPile: null, count }) as unknown as FactProjection;
    const line = (entry: LogEntry) => logStory([entry], CONTEXT).flatMap((turn) => turn.steps.flatMap((step) => step.lines)).map(lineText)[0];
    const placed = (top: string[], bottom: string[]) => ({ ...scope(1, 'PlaceCrisisCardsEvent', null), details: { kind: 'PlaceCrisisCardsEvent', playerNumber: 1, top, bottom } }) as LogEntry;

    it('name each place and its cards to the one who placed them', () => {
      expect(line(placed(['FOOD_SHORTAGE', 'DETENTE'], ['RIOTS_NO_JUMP']))).toBe('puts Food Shortage and Détente back on top of the Crisis deck, and Riots No Jump at the bottom');
      expect(line(placed([], ['RIOTS_NO_JUMP']))).toBe('puts Riots No Jump at the bottom of the Crisis deck');
    });

    it('count them for the others, by place', () => {
      const put = (...facts: FactProjection[]) => line(scope(1, 'PlaceCrisisCardsEvent', null, ...facts));

      expect(put(hidden('DeckFact.CardsAddedOnTop', 2), hidden('DeckFact.CardsAddedToBottom', 1))).toBe('puts 2 cards back on top of the Crisis deck, and 1 at the bottom');
      expect(put(hidden('DeckFact.CardsAddedOnTop', 1))).toBe('puts 1 card back on top of the Crisis deck');
      expect(put(hidden('DeckFact.CardsAddedToBottom', 3))).toBe('puts 3 cards at the bottom of the Crisis deck');
    });
  });

  it('has no line for a pass, nor a header for a step where nobody did anything', () => {
    const story = logStory(
      [
        scope(1, 'MovementStepEvent', null, shown({ kind: 'GameFact.StepChanged', step: 'MOVEMENT' })),
        { ...scope(2, 'NoOpEvent', null), parentId: 1 } as LogEntry,
        scope(3, 'ActionStepEvent', null, shown({ kind: 'GameFact.StepChanged', step: 'ACTION' }), shown({ kind: 'BoardFact.JumpPreparationIncreased' })),
        { ...scope(4, 'NoOpEvent', null), parentId: 3 } as LogEntry,
      ],
      CONTEXT,
    );
    expect(story.flatMap((turn) => turn.steps).map((step) => [step.step, step.lines.map((line) => line.entry)])).toEqual([['ACTION', [expect.objectContaining({ scopeId: 3 })]]]);
  });

  it('has no line for the end of a skill check that discards nothing', () => {
    const story = logStory([scope(1, 'EndSkillCheckEvent', null, shown({ kind: 'SkillCheckFact.SkillCheckEnded' }))], CONTEXT);
    expect(story.flatMap((turn) => turn.steps.flatMap((step) => step.lines))).toEqual([]);
  });
});
