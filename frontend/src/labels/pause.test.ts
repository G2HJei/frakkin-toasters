import { describe, expect, it } from 'vitest';
import type { InputProjection, PublicOffer, Topic } from '../wire/types';
import { partsText } from './describe';
import { pauseOf, pauseTitles, type Pause } from './pause';

const CONTEXT = { playerName: (playerNumber: number) => `Player ${playerNumber}` };

function pauseLineText(pause: Pause): string | null {
  return pause.line ? partsText(pause.line) : null;
}

function topic(event: string): Topic {
  return { event, details: { kind: event } as unknown as Topic['details'] };
}

function waitingFor(action: string | null, about: Topic | null, offers: PublicOffer[] = []): InputProjection {
  return { kind: 'WaitingFor', players: [2], action, offers, topic: about };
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

  it('marks the word that tells the two plays of cards of a skill check apart', () => {
    const line = (action: string) => pauseOf({ kind: 'Decide', player: 2, action, constraints: [], answers: null, topic: null, passToggles: [], pass: null }, CONTEXT).line;

    expect(line('PlayCardsBeforeSkillCheckEvent')).toEqual([{ text: 'Play cards before the skill check', stage: 'before' }]);
    expect(line('PlayCardsIntoSkillCheckEvent')).toEqual([{ text: 'Play cards into the skill check', stage: 'into' }]);
    expect(line('DrawSkillCardsEvent')).toEqual([{ text: 'Draw Skill Cards' }]);
  });

  it('names the ability a choice comes from to whoever chooses, where the topic does not', () => {
    const single = (event: Record<string, unknown>) => ({ kind: 'Single', event }) as never;
    const adroit = single({ kind: 'PlayerDecisionEvent', playerNumber: 2, action: 'PoliticallyAdroitEvent', eventConstraints: [] });
    const pass = single({ kind: 'NoOpEvent', playerNumber: 2 });
    const chooses = (options: never[]): InputProjection => ({ kind: 'Choose', player: 2, options, answers: [], topic: topic('EndOfMovementStepEvent'), passToggles: [], pass: null }) as unknown as InputProjection;

    expect(said(chooses([adroit, pass]))).toEqual(['Player 2 chooses', 'Politically Adroit: The Movement step ends']);
    // with another option beside it, the line says only what all of them are about
    expect(said(chooses([adroit, single({ kind: 'PlayerDecisionEvent', playerNumber: 2, action: 'MoveEvent', eventConstraints: [] }), pass]))[1]).toBe('The Movement step ends');
  });

  it('says why a player picks his draw again', () => {
    const topic = { event: 'DrawPickedCardsEvent', details: { kind: 'DrawPickedCardsEvent' } } as unknown as Topic;
    const pause = pauseOf({ kind: 'WaitingFor', players: [2], action: 'DrawSkillCardsEvent', offers: null, topic }, CONTEXT);
    expect(partsText(pause.line ?? [])).toBe('Draw Skill Cards · Too few cards are left of the colors picked: pick again');
  });

  it('says how many characters a player bans, and to whoever waits only that the players ban', () => {
    const bans = { event: 'OpenBansEvent', details: { kind: 'OpenBansEvent', bansEach: 2 } } as unknown as Topic;

    expect(said({ kind: 'Decide', player: 2, action: 'BanCharacterEvent', constraints: [], answers: null, topic: bans, passToggles: [], pass: null })).toEqual([
      'Player 2 decides',
      'Ban a character · Everyone bans 2 characters in secret',
    ]);
    expect(said({ kind: 'Waiting', topic: bans })).toEqual(['Waiting', 'The players ban characters in secret']);
  });

  it('tells its own titles, which none under it repeats', () => {
    const decides: InputProjection = { kind: 'Decide', player: 2, action: 'DrawSkillCardsEvent', constraints: [], answers: null, topic: topic('ReceiveSkillsStepEvent'), passToggles: [], pass: null };

    expect(pauseTitles(decides, CONTEXT)).toEqual(['Draw Skill Cards', 'Receive Skills step']);
    expect(pauseTitles(null, CONTEXT)).toEqual([]);
  });

  it('says what a die roll is for, before it and after it, to the player asked and to whoever waits', () => {
    const window = (kind: string, rollFor: Record<string, unknown> | null = null): Topic =>
      ({ event: 'OpenInterruptWindowEvent', details: { kind: 'OpenInterruptWindowEvent', window: { kind, rollFor } } }) as unknown as Topic;
    const asked = (about: Topic, context: Parameters<typeof pauseOf>[1] = CONTEXT): string | null =>
      pauseLineText(pauseOf({ kind: 'Decide', player: 2, action: 'PlayInterruptCardEvent', constraints: [], answers: null, topic: about, passToggles: [], pass: null }, context));
    const waiting = (about: Topic, context: Parameters<typeof pauseOf>[1] = CONTEXT): string | null => pauseLineText(pauseOf({ kind: 'Waiting', topic: about }, context));
    const foodRationing = window('BeforeDieRoll', { kind: 'OTHER', steps: [6], source: 'FOOD_RATIONING' });

    expect(asked(foodRationing)).toBe('Play an interrupt card · Interrupt cards may be played before the die roll for Food Rationing');
    expect(waiting(foodRationing)).toBe('Someone may play an interrupt card or use an ability before the die roll for Food Rationing');
    expect(asked(window('BeforeDieRoll', { kind: 'OTHER', steps: [6], source: 'ARMORY' }))).toContain('before the die roll for the Armory');
    expect(asked(window('BeforeDieRoll', { kind: 'RAIDER_ATTACK', steps: [8], source: null }))).toContain("before the die roll for a raider's attack");
    // the window after the roll reads what it is for from the roll under way
    const underWay = { ...CONTEXT, rollFor: () => ({ kind: 'OTHER', source: 'NUKE' }) };
    expect(waiting(window('AfterDieRoll'), underWay)).toBe("Someone may play an interrupt card or use an ability after the die roll for the Admiral's nuke");
    // the window opened again for what is left after a play
    const again = { event: 'ReopenInterruptWindowEvent', details: { kind: 'ReopenInterruptWindowEvent', window: { kind: 'AfterDieRoll' } } } as unknown as Topic;
    expect(waiting(again, underWay)).toBe("Someone may still play an interrupt card or use an ability after the die roll for the Admiral's nuke");
    expect(asked(again, underWay)).toContain("Cards and abilities may still be played after the die roll for the Admiral's nuke");
    // his ability is in the same question as his cards
    const answers = { events: [null, 'ECO_OFFICER'].map((ability) => ({ kind: 'PlayInterruptCardEvent', playerNumber: 2, cards: [], calculationsModifier: null, ability, discard: null, result: null })), shapes: [] };
    const both = { kind: 'Decide', player: 2, action: 'PlayInterruptCardEvent', constraints: [], answers, topic: window('AfterDieRoll'), passToggles: [], pass: null } as unknown as InputProjection;
    expect(pauseLineText(pauseOf(both, underWay))).toBe("Play an interrupt card or use an ability · Interrupt cards may be played after the die roll for the Admiral's nuke");
    // a roll from a journal before the sources says only that it is one
    expect(asked(window('BeforeDieRoll', { kind: 'OTHER', steps: [], source: null }))).toBe('Play an interrupt card · Interrupt cards may be played before the die roll');
  });

  it('says who gave the other holders of Change of Plans their say again', () => {
    const takenBack = { event: 'TakeBackChangeOfPlansEvent', details: { kind: 'TakeBackChangeOfPlansEvent', playerNumber: 3 } } as unknown as Topic;
    const asked: InputProjection = { kind: 'Decide', player: 2, action: 'PlayInterruptCardEvent', constraints: [], answers: null, topic: takenBack, passToggles: [], pass: null };

    expect(said(asked)).toEqual(['Player 2 decides', 'Play an interrupt card · Player 3 takes Change of Plans back']);
    expect(said({ kind: 'Waiting', topic: takenBack })).toEqual(['Waiting', 'Someone may play Change of Plans']);
  });

  it('tells whoever waits for a choice that it is one, and what it asks where its topic is only the step', () => {
    expect(said(waitingFor(null, topic('MovementStepEvent')))).toEqual(['Waiting for Player 2 to choose', 'Move or pass']);
    expect(said(waitingFor(null, topic('ActionStepEvent')))).toEqual(['Waiting for Player 2 to choose', 'Take an action or pass']);
    expect(said(waitingFor(null, topic('ActivateRaiderEvent')))).toEqual(['Waiting for Player 2 to choose', "Choose the raider's target"]);
    expect(said(waitingFor(null, topic('DamageBattlestarEvent')))).toEqual(['Waiting for Player 2 to choose', 'A hit on the battlestars']);
    expect(said(waitingFor(null, null))).toEqual(['Waiting for Player 2 to choose', null]);
  });

  it('names the ability or the Quorum Card in play a choice offers, where the topic does not', () => {
    const chooses = (event: string, optional: boolean, about: Topic) => said(waitingFor(null, about, [{ event, optional }]))[1];

    expect(said(waitingFor(null, topic('CrisisStepEvent'), [{ event: 'SecretDestinyEvent', optional: true }]))).toEqual([
      'Waiting for Player 2 to choose',
      'May use Secret Destiny · Crisis step',
    ]);
    expect(chooses('BlindDevotionEvent', true, topic('ResolveCardsBeforeSkillCheckEvent'))).toBe('May use Blind Devotion · The skill check');
    expect(chooses('UseChiefOfStaffEvent', true, topic('ResolveCardsBeforeSkillCheckEvent'))).toBe('May use Assign Chief of Staff · The skill check');
    // she always uses it, and chooses how
    expect(chooses('ReligiousVisionsEvent', false, topic('CrisisStepEvent'))).toBe('Religious Visions · Crisis step');
    const forcedDiscard = { kind: 'ForcedDiscardEvent', discarderPlayerNumber: 1, discard: 'CHOSEN', count: 2, forLoveAsked: false };
    expect(chooses('ForLoveEvent', true, { event: 'ForcedDiscardEvent', details: forcedDiscard } as unknown as Topic)).toBe('For Love: Player 1 has to discard');
    expect(said(waitingFor(null, null, [{ event: 'EscortEvent', optional: true }]))[1]).toBe('May use Escort');
  });

  it("shows where the player stands in his Movement step, to him and to whoever waits, and nowhere else", () => {
    const standing = { ...CONTEXT, locationOf: (playerNumber: number) => (playerNumber === 2 ? 'HANGAR_DECK' : 'BRIG') };
    const located = (input: InputProjection) => pauseOf(input, standing).location;
    const choose = (about: Topic): InputProjection => ({ kind: 'Choose', player: 2, options: [], topic: about, passOption: null }) as unknown as InputProjection;
    const decide = (action: string, about: Topic): InputProjection => ({ kind: 'Decide', player: 2, action, constraints: [], answers: null, topic: about, passToggles: [], pass: null });

    expect(located(choose(topic('MovementStepEvent')))).toBe('HANGAR_DECK');
    expect(located(waitingFor(null, topic('MovementStepEvent')))).toBe('HANGAR_DECK');
    // the move the choice led to leaves it too
    expect(located(decide('MoveEvent', topic('MovementStepEvent')))).toBe('HANGAR_DECK');
    expect(located(waitingFor('MoveEvent', topic('MovementStepEvent')))).toBe('HANGAR_DECK');
    // the line keeps its words
    expect(pauseLineText(pauseOf(choose(topic('MovementStepEvent')), standing))).toBe('Movement step');

    expect(located(choose(topic('ActionStepEvent')))).toBeNull();
    expect(located(waitingFor('MoveEvent', null))).toBeNull();
    expect(located({ kind: 'Waiting', topic: topic('MovementStepEvent') })).toBeNull();
    // a context without the players' locations shows none
    expect(pauseOf(choose(topic('MovementStepEvent')), CONTEXT).location).toBeNull();
  });
});
