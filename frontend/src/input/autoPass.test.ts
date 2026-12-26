import { beforeEach, describe, expect, it, vi } from 'vitest';
import type { ClientMessage, GameProjection, InputProjection } from '../wire/types';
import { abilityCharacter } from '../wire/schema';
import {
  abilityToggle,
  BEFORE_CHECK_CARDS,
  CARDS_INTO_CHECK,
  cardToggle,
  contextsOf,
  contextToggle,
  futurePassTitle,
  INTERRUPT_CARDS,
  OTHER_ROLL,
  passModeOf,
  QUORUM_CARDS,
  RECOMMENDED,
  RECOMMENDED_TITLE,
  skippableAbilities,
  skippableQuorumCards,
  toggleLabel,
  togglesToPass,
  MISSED,
  TIEBREAK_POLICY,
  useAutoPass,
} from './autoPass';

const strategic = cardToggle('STRATEGIC_PLANNING');
const onRaiders = contextToggle(strategic, 'RollKind:RAIDER_ATTACK');
const best = cardToggle('BEST_OF_THE_BEST');
// an input as the projection sends it, with the toggles that pass each card or ability it offers
const decide = (passToggles: string[][]) =>
  ({ kind: 'Decide', player: 1, action: 'PlayInterruptCardEvent', constraints: [], answers: null, topic: null, passToggles }) as unknown as InputProjection;

describe('the catalog', () => {
  // as the engine passes them (PassToggles in core), from the wire schema: nothing copied by hand
  it('holds the cards of the interrupt windows and those played before a check', () => {
    expect(INTERRUPT_CARDS).toContain('STRATEGIC_PLANNING');
    expect(INTERRUPT_CARDS).toHaveLength(9);
    expect(BEFORE_CHECK_CARDS).toContain('INVESTIGATIVE_COMMITTEE');
    expect(BEFORE_CHECK_CARDS).toHaveLength(8);
    expect(QUORUM_CARDS).toEqual(['ASSIGN_ARBITRATOR', 'ASSIGN_CHIEF_OF_STAFF', 'PROBATION']);
  });

  it('gives a card that reads the roll its narrower toggles, the most specific first', () => {
    expect(contextsOf(strategic)).toContain(onRaiders);
    expect(contextsOf(cardToggle('EVASIVE_MANOEUVRES'))).toEqual([contextToggle(cardToggle('EVASIVE_MANOEUVRES'), MISSED)]);
    expect(contextsOf(cardToggle('INVESTIGATIVE_COMMITTEE'))).toEqual([]);
  });

  // a check at a time: its "Pass once" ends with the check
  it('passes for good, but on the cards into a skill check only once', () => {
    expect(CARDS_INTO_CHECK).toBe('CardsIntoSkillCheck');
    expect(passModeOf(CARDS_INTO_CHECK)).toBe('PASS_ONCE');
    expect([strategic, onRaiders, abilityToggle('ECO_OFFICER')].map(passModeOf)).toEqual(['PASS', 'PASS', 'PASS']);
    expect(toggleLabel(CARDS_INTO_CHECK)).toBe('Cards into a skill check');
  });

  it('settles the ties of interrupt cards with a mode of its own', () => {
    expect(passModeOf(TIEBREAK_POLICY)).toBe('KEEP_FIRST');
    expect(toggleLabel(TIEBREAK_POLICY)).toBe('Tiebreak policy');
    expect(RECOMMENDED_TITLE.split('\n').slice(0, 2)).toEqual(['Tiebreak policy: Keep first', 'Pass, and ask about everything else:']);
    expect(RECOMMENDED_TITLE.match(/Tiebreak policy/g)).toHaveLength(1);
  });

  it('names when they pass', () => {
    expect(toggleLabel(onRaiders)).toBe("Strategic Planning on a raider's attack");
    expect(toggleLabel(contextToggle(cardToggle('EVASIVE_MANOEUVRES'), MISSED))).toBe('Evasive Maneuvers when the attack missed');
    expect(toggleLabel(contextToggle(strategic, 'RollKind:OTHER'))).toBe('Strategic Planning on any other roll');
    expect(toggleLabel(contextToggle(strategic, 'SkillCardType:LAUNCH_SCOUT'))).toBe('Strategic Planning on Launch Scout');
    expect(toggleLabel(contextToggle(strategic, 'Location:PEGASUS_CIC'))).toBe('Strategic Planning on Pegasus CIC');
  });

  // apart from any other roll, which comes last; both abilities of Basestar Bridge that roll share one
  it('gives some rolls toggles of their own, by what rolls them', () => {
    const rolls = ['SkillCardType:LAUNCH_SCOUT', 'Location:MAIN_BATTERIES', 'Location:PEGASUS_CIC', 'Location:BASESTAR_BRIDGE'];
    for (const toggle of [strategic, cardToggle('CALCULATIONS'), abilityToggle('ECO_OFFICER'), abilityToggle('HOTSHOT')]) {
      expect(contextsOf(toggle)).toEqual(expect.arrayContaining(rolls.map((roll) => contextToggle(toggle, roll))));
      expect(contextsOf(toggle).at(-1)).toBe(contextToggle(toggle, OTHER_ROLL));
      rolls.forEach((roll) => expect(RECOMMENDED[contextToggle(toggle, roll)]).toBe('PASS'));
    }
    expect(RECOMMENDED[contextToggle(strategic, OTHER_ROLL)]).toBeUndefined();
  });
});

describe('"Auto-pass in the future" on a Pass', () => {
  it('sets the most specific toggle of each offer that none of them passes yet', () => {
    const input = decide([[onRaiders, strategic], [best]]);

    expect(togglesToPass(input, {})).toEqual([onRaiders, best]);
    expect(togglesToPass(input, { [strategic]: 'PASS' })).toEqual([best]);
    expect(togglesToPass(input, { [onRaiders]: 'PASS', [best]: 'PASS' })).toEqual([]);
  });

  it('is not there for an input that offers nothing a toggle skips', () => {
    expect(togglesToPass(decide([]), {})).toEqual([]);
    expect(togglesToPass({ kind: 'Waiting', topic: null } as unknown as InputProjection, {})).toEqual([]);
    expect(togglesToPass(null, {})).toEqual([]);
  });

  // "Don't play cards into this skill check" passes them for a check at a time
  it('is not there for a toggle that passes only once', () => {
    expect(togglesToPass(decide([[CARDS_INTO_CHECK]]), {})).toEqual([]);
  });

  // it would pass the card on every roll that isn't an attack or the Cylon Fleet's placement, from one of them
  it('is not there for a toggle of any other roll', () => {
    const otherRoll = contextToggle(strategic, OTHER_ROLL);
    expect(togglesToPass(decide([[otherRoll, strategic]]), {})).toEqual([]);
    expect(togglesToPass(decide([[otherRoll, strategic], [best]]), {})).toEqual([]);
    expect(togglesToPass(decide([[otherRoll, strategic], [best]]), { [otherRoll]: 'PASS' })).toEqual([best]);
  });

  it('is there for a roll with toggles of its own', () => {
    const onLaunchScout = contextToggle(strategic, 'SkillCardType:LAUNCH_SCOUT');
    expect(togglesToPass(decide([[onLaunchScout, strategic]]), {})).toEqual([onLaunchScout]);
  });

  it('names what it passes, and where to change it', () => {
    expect(futurePassTitle([onRaiders])).toContain("sets Strategic Planning on a raider's attack to pass from now on");
    expect(futurePassTitle([onRaiders, best, cardToggle('CALCULATIONS')])).toContain(
      "sets Strategic Planning on a raider's attack, Best of the Best and Calculations to pass",
    );
    expect(futurePassTitle([best])).toContain('auto-pass settings');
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
    expect(contextsOf(abilityToggle('ECO_OFFICER'))).toContain(contextToggle(abilityToggle('ECO_OFFICER'), 'RollKind:BASESTAR_ATTACK'));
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
  const sent: ClientMessage[] = [];

  beforeEach(() => {
    sent.length = 0;
    useAutoPass.getState().reset();
    useAutoPass.getState().setSender(vi.fn((message: ClientMessage) => sent.push(message) > 0));
  });

  it("are the server's, which it sends at the table's connection and after each change", () => {
    useAutoPass.getState().received({ [CARDS_INTO_CHECK]: 'PASS_ONCE' });
    expect(useAutoPass.getState().modes).toEqual({ [CARDS_INTO_CHECK]: 'PASS_ONCE' });

    // its pass used the "Pass once" up
    useAutoPass.getState().received({});
    expect(useAutoPass.getState().modes).toEqual({});
    expect(sent).toEqual([]);
  });

  it('show a change at once and send all of them, without the ones that ask', () => {
    useAutoPass.getState().set(strategic, 'PASS');
    useAutoPass.getState().set(TIEBREAK_POLICY, 'KEEP_FIRST');
    useAutoPass.getState().set(strategic, 'ASK');

    expect(useAutoPass.getState().modes).toEqual({ [TIEBREAK_POLICY]: 'KEEP_FIRST' });
    expect(sent).toEqual([
      { type: 'autoPass', modes: { [strategic]: 'PASS' } },
      { type: 'autoPass', modes: { [strategic]: 'PASS', [TIEBREAK_POLICY]: 'KEEP_FIRST' } },
      { type: 'autoPass', modes: { [TIEBREAK_POLICY]: 'KEEP_FIRST' } },
    ]);
  });

  it("are set a section at once, leaving the other sections' as they are", () => {
    const calculations = cardToggle('CALCULATIONS');
    const committee = cardToggle('INVESTIGATIVE_COMMITTEE');
    useAutoPass.getState().set(committee, 'PASS');

    useAutoPass.getState().setAll([strategic, calculations], 'PASS');
    expect(useAutoPass.getState().modes).toEqual({ [strategic]: 'PASS', [calculations]: 'PASS', [committee]: 'PASS' });

    useAutoPass.getState().setAll([strategic, calculations], 'ASK');
    expect(sent.at(-1)).toEqual({ type: 'autoPass', modes: { [committee]: 'PASS' } });
  });
});
