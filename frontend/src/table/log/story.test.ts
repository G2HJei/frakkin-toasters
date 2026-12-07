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

  it('has no line for the end of a skill check that discards nothing', () => {
    const story = logStory([scope(1, 'EndSkillCheckEvent', null, shown({ kind: 'SkillCheckFact.SkillCheckEnded' }))], CONTEXT);
    expect(story.flatMap((turn) => turn.steps.flatMap((step) => step.lines))).toEqual([]);
  });
});
