import { beforeEach, describe, expect, it } from 'vitest';
import type { DieRollProjection, GameProjection, InputProjection, PlayerProjection, RollKind } from '../wire/types';
import { abilityCharacter } from '../wire/schema';
import {
  abilityToggle,
  cardToggle,
  contextToggle,
  MISSED,
  passOf,
  quorumToggle,
  skippableAbilities,
  skippableQuorumCards,
  skippedPass,
  toggleLabel,
  UNCHANGED,
  useAutoPass,
} from './autoPass';

const card = (type: string, value: number) => ({ type, value });
const player = (miracleTokens: number) => ({ number: 1, miracleTokens }) as unknown as PlayerProjection;
const decide = (action: string, events: unknown[], shapes: unknown[] = []) =>
  ({ kind: 'Decide', player: 1, action, constraints: [], answers: { events, shapes } }) as unknown as InputProjection;
const choose = (...events: unknown[]) =>
  ({ kind: 'Choose', player: 1, options: events.map((event) => ({ kind: 'Single', event })), answers: [], topic: null }) as unknown as InputProjection;
// the input as the event that queued it left it
const queuedBy = (input: InputProjection, event: string) => ({ ...input, topic: { event, details: null } }) as InputProjection;
const noOp = { kind: 'NoOpEvent', playerNumber: 1 };

const interrupt = (type: string | null, calculationsModifier: number | null = null) => ({
  kind: 'PlayInterruptCardEvent',
  playerNumber: 1,
  card: type ? card(type, 3) : null,
  calculationsModifier,
});

describe('the pass of an input', () => {
  it('of an interrupt window is the answer without a card, for each card offered', () => {
    const input = decide('PlayInterruptCardEvent', [interrupt(null), interrupt('STRATEGIC_PLANNING'), interrupt('CALCULATIONS', 1), interrupt('CALCULATIONS', -1)]);

    const pass = passOf(input, player(0), null);

    expect(pass?.event).toEqual(interrupt(null));
    expect(pass?.offers).toEqual([cardToggle('STRATEGIC_PLANNING'), cardToggle('CALCULATIONS')].map((toggle) => ({ toggle, contexts: [] })));
  });

  it('before a skill check is the shape filled with no cards, for each card it picks among', () => {
    const example = { kind: 'PlayCardsBeforeSkillCheckEvent', playerNumber: 1, skillCards: [card('SCIENTIFIC_RESEARCH', 1)] };
    const pick = { kind: 'SkillCardPick', component: 'skillCards', cards: [card('SCIENTIFIC_RESEARCH', 1), card('RESTORE_ORDER', 2)], min: 0, max: 2, ordered: false, minStrength: 0 };
    const input = decide('PlayCardsBeforeSkillCheckEvent', [], [{ example, pick }]);

    const pass = passOf(input, player(0), null);

    expect(pass?.event).toEqual({ ...example, skillCards: [] });
    expect(pass?.offers).toEqual([cardToggle('SCIENTIFIC_RESEARCH'), cardToggle('RESTORE_ORDER')].map((toggle) => ({ toggle, contexts: [] })));
  });

  it('of a miracle ability is the one other way on: the event that follows, or nothing', () => {
    const secretDestiny = choose({ kind: 'SecretDestinyEvent', playerNumber: 1, card: 'RIOTS_NO_JUMP' }, { kind: 'ResolveCrisisCardEvent', card: 'RIOTS_NO_JUMP' });
    const commandAuthority = choose({ kind: 'CommandAuthorityEvent', playerNumber: 1 }, { kind: 'NoOpEvent', playerNumber: 1 });

    expect(passOf(secretDestiny, player(1), null)).toMatchObject({ move: { option: 1 }, offers: [{ toggle: abilityToggle('SECRET_DESTINY') }] });
    expect(passOf(commandAuthority, player(1), null)).toMatchObject({ move: { option: 1 }, event: { kind: 'NoOpEvent' } });
  });

  it('of "Longshot" is the answer without an ability', () => {
    const longshot = (result: number) => ({ kind: 'UseRollAbilityEvent', playerNumber: 1, ability: 'LONGSHOT', card: null, result });
    const none = { kind: 'UseRollAbilityEvent', playerNumber: 1, ability: null, card: null, result: null };

    const pass = passOf(decide('UseRollAbilityEvent', [none, longshot(1), longshot(8)]), player(1), null);

    expect(pass).toMatchObject({ event: none, offers: [{ toggle: abilityToggle('LONGSHOT') }] });
  });

  it("is none where an ability is one of several ways on, is taken as an action, or is a miracle without a token left", () => {
    const differentPath = choose(
      { kind: 'ChooseCrisisSectionEvent', playerNumber: 1, card: 'RIOTS_NO_JUMP', section: 'TOP' },
      { kind: 'ChooseCrisisSectionEvent', playerNumber: 1, card: 'RIOTS_NO_JUMP', section: 'BOTTOM' },
      { kind: 'ChooseADifferentPathEvent', playerNumber: 1, card: 'RIOTS_NO_JUMP' },
    );
    const skilledPolitician = choose({ kind: 'SkilledPoliticianChoiceEvent', playerNumber: 1 }, noOp);
    const commandAuthority = choose({ kind: 'CommandAuthorityEvent', playerNumber: 1 }, noOp);

    expect(passOf(differentPath, player(1), null)).toBeNull();
    expect(passOf(skilledPolitician, player(1), null)).toBeNull();
    expect(passOf(commandAuthority, player(0), null)).toBeNull();
  });

  it('of an ability offered when something happens is the way on without it, a miracle one or not', () => {
    const alertViperPilot = queuedBy(choose({ kind: 'AlertViperPilotEvent', playerNumber: 1, viperId: 4 }, noOp), 'OfferAlertViperPilotEvent');
    const friends = choose({ kind: 'FriendsInLowPlacesEvent', playerNumber: 1, adjustment: -2 }, { kind: 'FriendsInLowPlacesEvent', playerNumber: 1, adjustment: 2 }, noOp);
    const hotshot = decide('UseRollAbilityEvent', [
      { kind: 'UseRollAbilityEvent', playerNumber: 1, ability: null, card: null, result: null },
      { kind: 'UseRollAbilityEvent', playerNumber: 1, ability: 'HOTSHOT', card: card('EVASIVE_MANOEUVRES', 2), result: null },
    ]);

    expect(passOf(alertViperPilot, player(0), null)).toMatchObject({ event: noOp, offers: [{ toggle: abilityToggle('ALERT_VIPER_PILOT') }] });
    expect(passOf(friends, player(0), null)).toMatchObject({ event: noOp, offers: [{ toggle: abilityToggle('FRIENDS_IN_LOW_PLACES') }] });
    expect(passOf(hotshot, player(0), null)).toMatchObject({ offers: [{ toggle: abilityToggle('HOTSHOT') }] });
  });

  it('of a Quorum Card held in play is the way on without it', () => {
    const arbitrator = choose({ kind: 'UseArbitratorEvent', playerNumber: 1, adjustment: 3 }, { kind: 'UseArbitratorEvent', playerNumber: 1, adjustment: -3 }, noOp);

    expect(passOf(arbitrator, player(0), null)).toMatchObject({ event: noOp, offers: [{ toggle: quorumToggle('ASSIGN_ARBITRATOR') }] });
    expect(toggleLabel(quorumToggle('ASSIGN_ARBITRATOR'))).toBe('Assign Arbitrator');
  });

  it('is none for what a use itself queued, even with miracle tokens left', () => {
    // after "Fast Learner" took its cards: they go into the check or stay in the hand
    const intoCheck = queuedBy(choose({ kind: 'FastLearnerIntoCheckEvent', playerNumber: 1, cards: [] }, noOp), 'FastLearnerEvent');

    expect(passOf(intoCheck, player(1), null)).toBeNull();
    expect(passOf(intoCheck, player(0), null)).toBeNull();
  });

  it('is skipped only while every toggle it takes skips', () => {
    const input = decide('PlayInterruptCardEvent', [interrupt(null), interrupt('STRATEGIC_PLANNING'), interrupt('BEST_OF_THE_BEST')]);
    const strategic = cardToggle('STRATEGIC_PLANNING');
    const best = cardToggle('BEST_OF_THE_BEST');

    expect(skippedPass(input, {}, player(0), null)).toBeNull();
    expect(skippedPass(input, { [strategic]: 'PASS' }, player(0), null)).toBeNull();
    expect(skippedPass(input, { [strategic]: 'PASS', [best]: 'PASS_ONCE' }, player(0), null)?.event).toEqual(interrupt(null));
  });
});

// a raider's attack on Galactica, which hits from 8 on
const roll = (kind: RollKind, value: number | null = null, more: Partial<DieRollProjection> = {}): DieRollProjection => ({
  value,
  cards: [],
  modifier: 0,
  result: value,
  abilities: [],
  fixed: false,
  kind,
  steps: [8],
  outcome: value === null ? null : value >= 8 ? 1 : 0,
  changedByOne: value === null ? null : value >= 7,
  ...more,
});

describe('the toggles for some rolls', () => {
  const strategic = cardToggle('STRATEGIC_PLANNING');
  const calculations = cardToggle('CALCULATIONS');
  const evasive = cardToggle('EVASIVE_MANOEUVRES');
  const onRaiders = contextToggle(strategic, 'RollKind:RAIDER_ATTACK');
  const unchanged = contextToggle(calculations, UNCHANGED);
  const before = decide('PlayInterruptCardEvent', [interrupt(null), interrupt('STRATEGIC_PLANNING')]);
  const after = decide('PlayInterruptCardEvent', [interrupt(null), interrupt('CALCULATIONS', 1), interrupt('CALCULATIONS', -1)]);
  const evade = decide('PlayInterruptCardEvent', [interrupt(null), interrupt('EVASIVE_MANOEUVRES')]);

  it('offer a card on a roll with those that apply to it, the most specific first', () => {
    expect(passOf(before, player(0), roll('RAIDER_ATTACK'))?.offers).toEqual([{ toggle: strategic, contexts: [onRaiders] }]);
    expect(passOf(after, player(0), roll('RAIDER_ATTACK', 3))?.offers).toEqual([
      { toggle: calculations, contexts: [unchanged, contextToggle(calculations, 'RollKind:RAIDER_ATTACK')] },
    ]);
    expect(passOf(after, player(0), roll('RAIDER_ATTACK', 7))?.offers).toEqual([
      { toggle: calculations, contexts: [contextToggle(calculations, 'RollKind:RAIDER_ATTACK')] },
    ]);
  });

  it('pass on their kind of roll only', () => {
    const modes = { [onRaiders]: 'PASS' } as const;

    expect(skippedPass(before, modes, player(0), roll('RAIDER_ATTACK'))?.toggles).toEqual([onRaiders]);
    expect(skippedPass(before, modes, player(0), roll('ATTACK_ON_BASESTAR'))).toBeNull();
    expect(skippedPass(before, modes, player(0), null)).toBeNull();
  });

  it('pass "Calculations" while one more or less changes nothing', () => {
    const modes = { [unchanged]: 'PASS' } as const;

    expect(skippedPass(after, modes, player(0), roll('RAIDER_ATTACK', 3))?.toggles).toEqual([unchanged]);
    expect(skippedPass(after, modes, player(0), roll('RAIDER_ATTACK', 7))).toBeNull();
    expect(skippedPass(after, modes, player(0), roll('OTHER', 4, { steps: null, outcome: null, changedByOne: null }))).toBeNull();
  });

  it('pass "Evasive Maneuvers" after an attack that missed', () => {
    const missed = contextToggle(evasive, MISSED);
    const modes = { [missed]: 'PASS' } as const;
    const onViper = (value: number) => roll('RAIDER_ATTACK', value, { steps: [5, 8], outcome: value >= 8 ? 2 : value >= 5 ? 1 : 0 });

    expect(skippedPass(evade, modes, player(0), onViper(4))?.toggles).toEqual([missed]);
    expect(skippedPass(evade, modes, player(0), onViper(5))).toBeNull();
  });

  it("are covered by their card's toggle, and the most specific that doesn't ask decides", () => {
    expect(skippedPass(before, { [strategic]: 'PASS' }, player(0), roll('ATTACK_ON_BASESTAR'))?.toggles).toEqual([strategic]);
    expect(skippedPass(before, { [strategic]: 'PASS', [onRaiders]: 'PASS_ONCE' }, player(0), roll('RAIDER_ATTACK'))?.toggles).toEqual([onRaiders]);
  });

  it('name when they pass', () => {
    expect(toggleLabel(onRaiders)).toBe("Strategic Planning on a raider's attack");
    expect(toggleLabel(unchanged)).toBe('Calculations when ±1 can’t change the outcome');
    expect(toggleLabel(contextToggle(strategic, 'RollKind:OTHER'))).toBe('Strategic Planning on any other roll');
  });
});

describe('the abilities a toggle skips', () => {
  it('are those offered when something happens, a miracle one or not, not the "Action:" ones nor those always in effect', () => {
    expect(skippableAbilities(abilityCharacter('SECRET_DESTINY'))).toEqual(['SECRET_DESTINY']);
    expect(skippableAbilities(abilityCharacter('ALERT_VIPER_PILOT'))).toContain('ALERT_VIPER_PILOT');
    expect(skippableAbilities(abilityCharacter('SKILLED_POLITICIAN'))).not.toContain('SKILLED_POLITICIAN');
    expect(skippableAbilities(abilityCharacter('INSPIRATIONAL_LEADER'))).not.toContain('INSPIRATIONAL_LEADER');
    expect(skippableAbilities(null)).toEqual([]);
  });

  it('of a roll get the toggles per kind of roll', () => {
    const eco = abilityToggle('ECO_OFFICER');
    const reroll = decide('UseRollAbilityEvent', [
      { kind: 'UseRollAbilityEvent', playerNumber: 1, ability: null, card: null, result: null },
      { kind: 'UseRollAbilityEvent', playerNumber: 1, ability: 'ECO_OFFICER', card: null, result: null },
    ]);

    expect(passOf(reroll, player(0), roll('BASESTAR_ATTACK', 3))?.offers).toEqual([{ toggle: eco, contexts: [contextToggle(eco, 'RollKind:BASESTAR_ATTACK')] }]);
    expect(skippedPass(reroll, { [contextToggle(eco, 'RollKind:BASESTAR_ATTACK')]: 'PASS' }, player(0), roll('RAIDER_ATTACK', 3))).toBeNull();
  });
});

describe('the Quorum Cards a toggle skips', () => {
  const game = (president: string, inPlay: { card: string; holderPlayerNumber: number }[]) =>
    ({
      players: [
        { number: 1, character: 'LAURA_ROSLIN' },
        { number: 2, character: 'WILLIAM_ADAMA' },
      ],
      titles: { president, admiral: null, cag: null },
      quorumCardsInPlay: inPlay,
    }) as unknown as GameProjection;

  it('are those held by the players, and "Probation" for the President', () => {
    const inPlay = [
      { card: 'ASSIGN_ARBITRATOR', holderPlayerNumber: 1 },
      { card: 'ASSIGN_CHIEF_OF_STAFF', holderPlayerNumber: 2 },
      { card: 'PROBATION', holderPlayerNumber: 2 },
    ];

    expect(skippableQuorumCards(game('LAURA_ROSLIN', inPlay), [1])).toEqual(['ASSIGN_ARBITRATOR', 'PROBATION']);
    expect(skippableQuorumCards(game('LAURA_ROSLIN', inPlay), [2])).toEqual(['ASSIGN_CHIEF_OF_STAFF']);
    expect(skippableQuorumCards(game('LAURA_ROSLIN', []), [1])).toEqual([]);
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
    const pass = skippedPass(input, useAutoPass.getState().modes, player(0), null)!;

    useAutoPass.getState().passed(7, pass);

    expect(useAutoPass.getState().modes).toEqual({ [best]: 'PASS' });
    expect(useAutoPass.getState().sent).toEqual({ version: 7, pass });
  });

  it('use up only the "Pass once" that decided', () => {
    const onRaiders = contextToggle(strategic, 'RollKind:RAIDER_ATTACK');
    useAutoPass.getState().set(strategic, 'PASS_ONCE');
    useAutoPass.getState().set(onRaiders, 'PASS_ONCE');
    const input = decide('PlayInterruptCardEvent', [interrupt(null), interrupt('STRATEGIC_PLANNING')]);
    const pass = skippedPass(input, useAutoPass.getState().modes, player(0), roll('RAIDER_ATTACK'))!;

    useAutoPass.getState().passed(3, pass);

    expect(useAutoPass.getState().modes).toEqual({ [strategic]: 'PASS_ONCE' });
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
