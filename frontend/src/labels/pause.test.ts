import { describe, expect, it } from 'vitest';
import type { InputProjection, Topic } from '../wire/types';
import { pauseLineText, pauseOf } from './pause';

const CONTEXT = { playerName: (playerNumber: number) => `Player ${playerNumber}` };

function topic(event: string): Topic {
  return { event, details: { kind: event } as unknown as Topic['details'] };
}

function waitingFor(action: string | null, about: Topic | null): InputProjection {
  return { kind: 'WaitingFor', player: 2, action, topic: about };
}

function said(input: InputProjection): [string, string | null] {
  const pause = pauseOf(input, CONTEXT);
  return [pause.heading, pauseLineText(pause)];
}

describe('pauseOf', () => {
  it('tells whoever waits for a player what he decides, as it tells him', () => {
    const decides: InputProjection = { kind: 'Decide', player: 2, action: 'DrawSkillCardsEvent', constraints: [], answers: null, topic: topic('ReceiveSkillsStepEvent'), passToggles: [], pass: null };

    expect(said(decides)).toEqual(['Player 2 decides', 'Draw Skill Cards · Receive Skills step']);
    expect(said(waitingFor('DrawSkillCardsEvent', topic('ReceiveSkillsStepEvent')))).toEqual(['Waiting for Player 2', 'Draw Skill Cards · Receive Skills step']);
    expect(said(waitingFor('PlayCardsIntoSkillCheckEvent', topic('ResolveCardsBeforeSkillCheckEvent')))).toEqual([
      'Waiting for Player 2',
      'Play cards into the skill check · The skill check',
    ]);
    // a topic the viewer may not know of: another player's secret event queued it
    expect(said(waitingFor('MoveEvent', null))).toEqual(['Waiting for Player 2', 'Move']);
  });

  it('tells whoever waits for a choice that it is one, and what it asks where its topic is only the step', () => {
    expect(said(waitingFor(null, topic('MovementStepEvent')))).toEqual(['Waiting for Player 2 to choose', 'Move or pass']);
    expect(said(waitingFor(null, topic('ActionStepEvent')))).toEqual(['Waiting for Player 2 to choose', 'Take an action or pass']);
    expect(said(waitingFor(null, topic('ActivateRaiderEvent')))).toEqual(['Waiting for Player 2 to choose', "Choose the raider's target"]);
    expect(said(waitingFor(null, topic('DamageBattlestarEvent')))).toEqual(['Waiting for Player 2 to choose', 'A hit on the battlestars']);
    expect(said(waitingFor(null, null))).toEqual(['Waiting for Player 2 to choose', null]);
  });
});
