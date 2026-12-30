import { describe, expect, it } from 'vitest';
import { constantLabel } from '../../labels/describe';
import type { ChatLine, Fact, GameProjection, LogEntry, PlayerProjection, SkillCard } from '../../wire/types';
import { lineText, momentOf, pledgeOf, TALK, type TalkLine } from './lines';

// the texts the bots read back come from core with the schema, a sample of each line
describe('lineText', () => {
  it('writes every line as the bots do', () => {
    expect(TALK.samples.map((sample) => sample.template)).toEqual(Object.keys(TALK.templates));
    expect(TALK.samples.map((sample) => lineText(sample as unknown as TalkLine))).toEqual(TALK.samples.map((sample) => sample.text));
  });

  it('names the characters, locations and cards as the table does', () => {
    const shown = (enumName: string, names: Record<string, string>) => Object.fromEntries(Object.keys(names).map((constant) => [constant, constantLabel(enumName, constant)]));

    expect(TALK.characters).toEqual(shown('Character', TALK.characters));
    expect(TALK.locations).toEqual(shown('Location', TALK.locations));
    expect(TALK.cards).toEqual(shown('SkillCardType', TALK.cards));
  });
});

const card = (type: string, value: number) => ({ type, value }) as SkillCard;

describe('pledgeOf', () => {
  it('counts the picked cards that count for the check by their strength', () => {
    const picked = [card('CONSOLIDATE_POWER', 0), card('CONSOLIDATE_POWER', 2), card('EXECUTIVE_ORDER', 3), card('EXECUTIVE_ORDER', 4), card('EXECUTIVE_ORDER', 5), card('LAUNCH_SCOUT', 5)];

    expect(pledgeOf(picked, { colors: ['POLITICS', 'LEADERSHIP'] } as GameProjection['skillCheck'])).toEqual({ high: 1, mid: 2, low: 2 });
    // all he puts in, whatever it counts for
    expect(pledgeOf(picked, null)).toEqual({ high: 2, mid: 2, low: 2 });
    expect(pledgeOf([], null)).toEqual({ high: 0, mid: 0, low: 0 });
  });
});

describe('momentOf', () => {
  const ME = { number: 1, character: 'SAUL_TIGH', skillCards: { count: 1, cards: [card('GUTS_AND_INITIATIVE', 2)] }, seenLoyaltyCards: [] } as unknown as PlayerProjection;
  const OTHER = { number: 2, character: 'LAURA_ROSLIN' } as unknown as PlayerProjection;
  const CHECK = { result: null, strength: null, colors: ['POLITICS'] } as unknown as GameProjection['skillCheck'];

  function game(step: string, actingPlayer: number, skillCheck: GameProjection['skillCheck'] = null, me = ME): GameProjection {
    return { players: [me, OTHER], turn: { step, actingPlayer, currentPlayer: actingPlayer }, skillCheck } as unknown as GameProjection;
  }

  const entry = (event: string, actor: number, ...facts: object[]) =>
    ({ kind: 'ScopeLog', event, actor, facts: facts.map((fact) => ({ kind: 'Shown', fact: fact as Fact, revealed: null })) }) as unknown as LogEntry;
  const TURN = entry('TurnEvent', 1, { kind: 'GameFact.TurnStarted' });
  const drawn = (crisis: string) => entry('CrisisEvent', 1, { kind: 'GameFact.CrisisCardPlayed', card: crisis });
  const STARTS = entry('StartEvent', 1, { kind: 'SkillCheckFact.SkillCheckStarted' });
  const ENDS = entry('EndEvent', 1, { kind: 'SkillCheckFact.SkillCheckEnded' });
  const into = (player: number) => entry('PlayCardsIntoSkillCheckEvent', player);
  const looked = (player: number) => entry('LookEvent', player, { kind: 'PlayerFact.LoyaltyCardSeen', playerNumber: player, targetPlayerNumber: 2 });

  let id = 0;
  const said = (playerNumber: number, line: TalkLine, after: number | null): ChatLine =>
    ({ id: ++id, userId: `u${playerNumber}`, playerNumber, text: lineText(line), admin: false, bot: playerNumber !== 1, seatChange: null, after }) as ChatLine;

  it("fits the turn: his own roll, or the order he asks another for", () => {
    expect(momentOf(game('ACTION', 1), ME, [TURN], []).fits).toEqual(['ROLL']);
    expect(momentOf(game('MOVEMENT', 2), ME, [TURN], []).fits).toEqual(['ORDER']);
    expect(momentOf(game('RECEIVE_SKILLS', 2), ME, [TURN], []).fits).toEqual([]);
  });

  it("fits a skill check from its Crisis Card on, until the viewer's cards are in", () => {
    const before = ['SOLO', 'SAVE', 'PLEDGE'];
    expect(momentOf(game('CRISIS', 2), ME, [TURN, drawn('ADMIRAL_GRILLED')], []).fits).toEqual(before);
    expect(momentOf(game('CRISIS', 2), ME, [TURN, drawn('FOOD_SHORTAGE')], []).fits).toEqual([]);
    expect(momentOf(game('CRISIS', 2, CHECK), ME, [TURN, drawn('ADMIRAL_GRILLED'), STARTS], []).fits).toEqual(before);
    expect(momentOf(game('CRISIS', 2, CHECK), ME, [TURN, STARTS, into(2)], []).fits).toEqual(['PLEDGE', 'SOLO', 'SAVE']);
    expect(momentOf(game('CRISIS', 2, CHECK), ME, [TURN, STARTS, into(2), into(1)], []).fits).toEqual([]);
    expect(momentOf(game('CRISIS', 2), ME, [TURN, drawn('ADMIRAL_GRILLED'), STARTS, ENDS], []).fits).toEqual([]);
  });

  it('names the cards he plays as he is asked for them', () => {
    const asks = (action: string) => ({ ...game('CRISIS', 2, CHECK), input: { kind: 'Decide', player: 1, action } }) as unknown as GameProjection;

    expect(momentOf(asks('PlayCardsIntoSkillCheckEvent'), ME, [TURN, STARTS, into(2)], []).fits).toEqual(['PLAYING', 'SOLO', 'SAVE']);
    expect(momentOf(asks('PlayCardsBeforeSkillCheckEvent'), ME, [TURN, STARTS], []).fits).toEqual(['SOLO', 'SAVE', 'PLEDGE']);
  });

  it('offers the card somebody asked for, while the viewer holds it and nobody else plays it', () => {
    const asks = (after: number | null) => said(2, { template: 'SOLO_WITH', card: 'GUTS_AND_INITIATIVE' }, after);
    const at = (messages: ChatLine[], me = ME) => momentOf(game('CRISIS', 2, CHECK, me), me, [TURN, ENDS, drawn('ADMIRAL_GRILLED'), STARTS], messages);

    expect(at([asks(3)])).toMatchObject({ asked: 'GUTS_AND_INITIATIVE', fits: ['OFFER', 'SOLO', 'SAVE', 'PLEDGE'] });
    // for the check before it, and before an undo
    expect(at([asks(1)]).asked).toBeNull();
    expect(at([asks(null)]).asked).toBeNull();
    expect(at([asks(3), said(3, { template: 'OFFER', card: 'GUTS_AND_INITIATIVE' }, 3)]).asked).toBeNull();
    expect(at([said(2, { template: 'SOLO_WITH', card: 'JURY_RIGGED' }, 3)]).asked).toBeNull();
    const planner = { ...ME, skillCards: { count: 1, cards: [card('STRATEGIC_PLANNING', 3)] } } as PlayerProjection;
    expect(momentOf(game('ACTION', 2, null, planner), planner, [TURN], [said(2, { template: 'ROLL' }, 1)])).toMatchObject({ asked: 'STRATEGIC_PLANNING', fits: ['OFFER', 'ORDER'] });
  });

  it('tells of the Loyalty Card he saw this turn, until he said it', () => {
    const me = { ...ME, seenLoyaltyCards: [{ ownerPlayerNumber: 2, card: 'CYLON_SEND_TO_BRIG' }] } as unknown as PlayerProjection;
    const at = (log: LogEntry[], messages: ChatLine[] = []) => momentOf(game('ACTION', 2, null, me), me, log, messages);

    expect(at([TURN, looked(1)])).toMatchObject({ fits: ['CLAIM', 'ORDER'], seen: { character: 'LAURA_ROSLIN', cylon: true } });
    expect(at([looked(1), TURN]).fits).toEqual(['ORDER']);
    expect(at([TURN, looked(2)]).fits).toEqual(['ORDER']);
    expect(at([TURN, looked(1)], [said(1, { template: 'HUMAN', character: 'LAURA_ROSLIN' }, 2)]).fits).toEqual(['ORDER']);
  });

  it('answers who calls him a Cylon', () => {
    const accused = said(2, { template: 'CYLON', character: 'SAUL_TIGH' }, 1);
    const at = (messages: ChatLine[]) => momentOf(game('ACTION', 2), ME, [TURN], messages).fits;

    expect(at([accused])).toEqual(['DENIAL', 'ORDER']);
    expect(at([accused, said(1, { template: 'DENIAL' }, 1)])).toEqual(['ORDER']);
    expect(at([said(2, { template: 'CYLON', character: 'LEE_ADAMA' }, 1)])).toEqual(['ORDER']);
  });
});
