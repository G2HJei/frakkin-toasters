import { beforeEach, describe, expect, it } from 'vitest';
import type { InputProjection, PlayerProjection } from '../wire/types';
import { abilityCharacter } from '../wire/schema';
import { abilityToggle, cardToggle, passOf, skippableMiracles, skippedPass, useAutoPass } from './autoPass';

const card = (type: string, value: number) => ({ type, value });
const player = (miracleTokens: number) => ({ number: 1, miracleTokens }) as unknown as PlayerProjection;
const decide = (action: string, events: unknown[], shapes: unknown[] = []) =>
  ({ kind: 'Decide', player: 1, action, constraints: [], answers: { events, shapes } }) as unknown as InputProjection;
const choose = (...events: unknown[]) =>
  ({ kind: 'Choose', player: 1, options: events.map((event) => ({ kind: 'Single', event })), answers: [] }) as unknown as InputProjection;

const interrupt = (type: string | null, calculationsModifier: number | null = null) => ({
  kind: 'PlayInterruptCardEvent',
  playerNumber: 1,
  card: type ? card(type, 3) : null,
  calculationsModifier,
});

describe('the pass of an input', () => {
  it('of an interrupt window is the answer without a card, for each card offered', () => {
    const input = decide('PlayInterruptCardEvent', [interrupt(null), interrupt('STRATEGIC_PLANNING'), interrupt('CALCULATIONS', 1), interrupt('CALCULATIONS', -1)]);

    const pass = passOf(input, player(0));

    expect(pass?.event).toEqual(interrupt(null));
    expect(pass?.toggles).toEqual([cardToggle('STRATEGIC_PLANNING'), cardToggle('CALCULATIONS')]);
  });

  it('before a skill check is the shape filled with no cards, for each card it picks among', () => {
    const example = { kind: 'PlayCardsBeforeSkillCheckEvent', playerNumber: 1, skillCards: [card('SCIENTIFIC_RESEARCH', 1)] };
    const pick = { kind: 'SkillCardPick', component: 'skillCards', cards: [card('SCIENTIFIC_RESEARCH', 1), card('RESTORE_ORDER', 2)], min: 0, max: 2, ordered: false, minStrength: 0 };
    const input = decide('PlayCardsBeforeSkillCheckEvent', [], [{ example, pick }]);

    const pass = passOf(input, player(0));

    expect(pass?.event).toEqual({ ...example, skillCards: [] });
    expect(pass?.toggles).toEqual([cardToggle('SCIENTIFIC_RESEARCH'), cardToggle('RESTORE_ORDER')]);
  });

  it('of a miracle ability is the one other way on: the event that follows, or nothing', () => {
    const secretDestiny = choose({ kind: 'SecretDestinyEvent', playerNumber: 1, card: 'RIOTS_NO_JUMP' }, { kind: 'ResolveCrisisCardEvent', card: 'RIOTS_NO_JUMP' });
    const commandAuthority = choose({ kind: 'CommandAuthorityEvent', playerNumber: 1 }, { kind: 'NoOpEvent', playerNumber: 1 });

    expect(passOf(secretDestiny, player(1))).toMatchObject({ move: { option: 1 }, toggles: [abilityToggle('SECRET_DESTINY')] });
    expect(passOf(commandAuthority, player(1))).toMatchObject({ move: { option: 1 }, event: { kind: 'NoOpEvent' } });
  });

  it('of "Longshot" is the answer without an ability', () => {
    const longshot = (result: number) => ({ kind: 'UseRollAbilityEvent', playerNumber: 1, ability: 'LONGSHOT', card: null, result });
    const none = { kind: 'UseRollAbilityEvent', playerNumber: 1, ability: null, card: null, result: null };

    const pass = passOf(decide('UseRollAbilityEvent', [none, longshot(1), longshot(8)]), player(1));

    expect(pass).toMatchObject({ event: none, toggles: [abilityToggle('LONGSHOT')] });
  });

  it("is none where a miracle ability is one of several ways on, isn't a miracle, or has no token left", () => {
    const differentPath = choose(
      { kind: 'ChooseCrisisSectionEvent', playerNumber: 1, card: 'RIOTS_NO_JUMP', section: 'TOP' },
      { kind: 'ChooseCrisisSectionEvent', playerNumber: 1, card: 'RIOTS_NO_JUMP', section: 'BOTTOM' },
      { kind: 'ChooseADifferentPathEvent', playerNumber: 1, card: 'RIOTS_NO_JUMP' },
    );
    const hotshot = decide('UseRollAbilityEvent', [
      { kind: 'UseRollAbilityEvent', playerNumber: 1, ability: null, card: null, result: null },
      { kind: 'UseRollAbilityEvent', playerNumber: 1, ability: 'HOTSHOT', card: card('EVASIVE_MANOEUVRES', 2), result: null },
    ]);
    // after "Fast Learner" took its cards: they go into the check or stay in the hand
    const intoCheck = choose({ kind: 'FastLearnerIntoCheckEvent', playerNumber: 1, cards: [] }, { kind: 'NoOpEvent', playerNumber: 1 });

    expect(passOf(differentPath, player(1))).toBeNull();
    expect(passOf(hotshot, player(1))).toBeNull();
    expect(passOf(intoCheck, player(0))).toBeNull();
  });

  it('is skipped only while every toggle it takes skips', () => {
    const input = decide('PlayInterruptCardEvent', [interrupt(null), interrupt('STRATEGIC_PLANNING'), interrupt('BEST_OF_THE_BEST')]);
    const strategic = cardToggle('STRATEGIC_PLANNING');
    const best = cardToggle('BEST_OF_THE_BEST');

    expect(skippedPass(input, {}, player(0))).toBeNull();
    expect(skippedPass(input, { [strategic]: 'PASS' }, player(0))).toBeNull();
    expect(skippedPass(input, { [strategic]: 'PASS', [best]: 'PASS_ONCE' }, player(0))?.event).toEqual(interrupt(null));
  });
});

describe('the miracle abilities a toggle skips', () => {
  it('are those offered when they can be used, not the "Action:" ones', () => {
    expect(skippableMiracles(abilityCharacter('SECRET_DESTINY'))).toEqual(['SECRET_DESTINY']);
    expect(skippableMiracles(abilityCharacter('SKILLED_POLITICIAN'))).not.toContain('SKILLED_POLITICIAN');
    expect(skippableMiracles(null)).toEqual([]);
  });
});

describe('the toggles', () => {
  const strategic = cardToggle('STRATEGIC_PLANNING');
  const key = 'frakkin:autoPass:game-1:user-1';

  beforeEach(() => {
    window.localStorage.clear();
    useAutoPass.getState().load('game-1', 'user-1');
  });

  it('are kept per game and user, without the ones that ask', () => {
    useAutoPass.getState().set(strategic, 'PASS');
    expect(JSON.parse(window.localStorage.getItem(key)!)).toEqual({ [strategic]: 'PASS' });

    useAutoPass.getState().load('game-2', 'user-1');
    expect(useAutoPass.getState().modes).toEqual({});
    useAutoPass.getState().load('game-1', 'user-1');
    expect(useAutoPass.getState().modes).toEqual({ [strategic]: 'PASS' });

    useAutoPass.getState().set(strategic, 'ASK');
    expect(window.localStorage.getItem(key)).toBeNull();
  });

  it("are set a section at once, leaving the other sections' as they are", () => {
    const calculations = cardToggle('CALCULATIONS');
    const committee = cardToggle('INVESTIGATIVE_COMMITTEE');
    useAutoPass.getState().set(committee, 'PASS_ONCE');

    useAutoPass.getState().setAll([strategic, calculations], 'PASS');
    expect(useAutoPass.getState().modes).toEqual({ [strategic]: 'PASS', [calculations]: 'PASS', [committee]: 'PASS_ONCE' });

    useAutoPass.getState().setAll([strategic, calculations], 'ASK');
    expect(JSON.parse(window.localStorage.getItem(key)!)).toEqual({ [committee]: 'PASS_ONCE' });
  });

  it('ask again after a pass that "Pass once" sent, and keep that pass as the answer to its game', () => {
    const best = cardToggle('BEST_OF_THE_BEST');
    useAutoPass.getState().set(strategic, 'PASS_ONCE');
    useAutoPass.getState().set(best, 'PASS');
    const input = decide('PlayInterruptCardEvent', [interrupt(null), interrupt('STRATEGIC_PLANNING'), interrupt('BEST_OF_THE_BEST')]);
    const pass = skippedPass(input, useAutoPass.getState().modes, player(0))!;

    useAutoPass.getState().passed(7, pass);

    expect(useAutoPass.getState().modes).toEqual({ [best]: 'PASS' });
    expect(useAutoPass.getState().sent).toEqual({ version: 7, pass });
  });

  it('ignore what the storage holds that is no mode', () => {
    window.localStorage.setItem(key, JSON.stringify({ [strategic]: 'PASS', other: 'MAYBE' }));
    useAutoPass.getState().load('game-1', 'user-1');
    expect(useAutoPass.getState().modes).toEqual({ [strategic]: 'PASS' });

    window.localStorage.setItem(key, 'not json');
    useAutoPass.getState().load('game-1', 'user-1');
    expect(useAutoPass.getState().modes).toEqual({});
  });
});
