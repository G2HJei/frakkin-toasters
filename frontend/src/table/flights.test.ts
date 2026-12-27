import { describe, expect, it } from 'vitest';
import type { FactProjection, LogEntry, SkillCard } from '../wire/types';
import { flightGroups, flyingCards, spotKey, type FlightOptions, type FlyingCard } from './flights';

const LIVE: FlightOptions = { sandbox: false, asked: [], president: null, mission: null };

const POLITICS_2 = { type: 'CONSOLIDATE_POWER', value: 2 } as unknown as SkillCard;
const LEADERSHIP_2 = { type: 'EXECUTIVE_ORDER', value: 2 } as unknown as SkillCard;

function shown(fact: Record<string, unknown>): FactProjection {
  return { kind: 'Shown', fact, revealed: null } as unknown as FactProjection;
}

function hidden(fact: string, fields: { playerNumber?: number; deck?: string; pile?: string; skillCheckPile?: string; count: number }): FactProjection {
  return { kind: 'Hidden', fact, playerNumber: null, otherPlayerNumber: null, deck: null, pile: null, skillCheckPile: null, ...fields } as unknown as FactProjection;
}

function scope(...facts: FactProjection[]): LogEntry {
  return { kind: 'ScopeLog', scopeId: 1, parentId: 0, actor: 1, event: null, details: null, facts, automatic: false } as LogEntry;
}

function grouped(entries: LogEntry[], options: FlightOptions): FlyingCard[][] {
  return flightGroups(flyingCards(entries, options));
}

function legs(groups: FlyingCard[][]): string[][] {
  return groups.map((group) => group.map((card) => `${spotKey(card.from)} > ${spotKey(card.to)}: ${(card.face ?? card.back)?.key}`));
}

describe('flightGroups', () => {
  it('flies the cards a player draws, face up to him, together from their decks to his hand', () => {
    const groups = grouped(
      [
        scope(
          shown({ kind: 'DeckFact.CardsDrawn', deck: 'POLITICS', cards: [POLITICS_2] }),
          shown({ kind: 'PlayerFact.CardsGained', playerNumber: 1, pile: 'SKILL', cards: [POLITICS_2] }),
          shown({ kind: 'DeckFact.CardsDrawn', deck: 'LEADERSHIP', cards: [LEADERSHIP_2] }),
          shown({ kind: 'PlayerFact.CardsGained', playerNumber: 1, pile: 'SKILL', cards: [LEADERSHIP_2] }),
        ),
      ],
      LIVE,
    );
    expect(legs(groups)).toEqual([
      ['draw-POLITICS > pile-1-SKILL: SkillCardType/CONSOLIDATE_POWER_2', 'draw-LEADERSHIP > pile-1-SKILL: SkillCardType/EXECUTIVE_ORDER_2'],
    ]);
  });

  it("shows the backs of the decks in their colors to whoever doesn't see the cards", () => {
    const groups = grouped(
      [
        scope(
          hidden('DeckFact.CardsDrawn', { deck: 'POLITICS', count: 1 }),
          hidden('PlayerFact.CardsGained', { playerNumber: 2, pile: 'SKILL', count: 1 }),
          hidden('DeckFact.CardsDrawn', { deck: 'LEADERSHIP', count: 1 }),
          hidden('PlayerFact.CardsGained', { playerNumber: 2, pile: 'SKILL', count: 1 }),
        ),
      ],
      LIVE,
    );
    expect(legs(groups)).toEqual([['draw-POLITICS > pile-2-SKILL: SkillCardColor/POLITICS', 'draw-LEADERSHIP > pile-2-SKILL: SkillCardColor/LEADERSHIP']]);
    expect(groups[0].every((card) => card.face === null)).toBe(true);
  });

  it('flies the cards a hidden hand discards face up, as their discard piles show them', () => {
    const groups = grouped(
      [
        scope(
          hidden('PlayerFact.CardsLost', { playerNumber: 2, pile: 'SKILL', count: 2 }),
          shown({ kind: 'DeckFact.CardsDiscarded', deck: 'POLITICS', cards: [POLITICS_2] }),
          shown({ kind: 'DeckFact.CardsDiscarded', deck: 'LEADERSHIP', cards: [LEADERSHIP_2] }),
        ),
      ],
      LIVE,
    );
    expect(legs(groups)).toEqual([
      ['pile-2-SKILL > discard-POLITICS: SkillCardType/CONSOLIDATE_POWER_2', 'pile-2-SKILL > discard-LEADERSHIP: SkillCardType/EXECUTIVE_ORDER_2'],
    ]);
  });

  it('flies the cards played face down into a skill check as plain backs, a move apart from the draw before it', () => {
    const groups = grouped(
      [
        scope(
          hidden('DeckFact.CardsDrawn', { deck: 'LEADERSHIP', count: 1 }),
          hidden('PlayerFact.CardsGained', { playerNumber: 2, pile: 'SKILL', count: 1 }),
        ),
        scope(
          hidden('PlayerFact.CardsLost', { playerNumber: 3, pile: 'SKILL', count: 1 }),
          hidden('SkillCheckFact.CardsPlaced', { skillCheckPile: 'CARDS', count: 1 }),
        ),
      ],
      LIVE,
    );
    expect(legs(groups)).toEqual([['draw-LEADERSHIP > pile-2-SKILL: SkillCardColor/LEADERSHIP'], ['pile-3-SKILL > check: Back/SKILL']]);
  });

  it("flies nothing at a skill check's shuffle, and at its end the cards of its piles together to their discard piles", () => {
    const groups = grouped(
      [
        scope(
          hidden('SkillCheckFact.CardsDrawn', { skillCheckPile: 'CARDS', count: 2 }),
          shown({ kind: 'SkillCheckFact.CardsPlaced', pile: 'MATCHING', cards: [POLITICS_2], onTop: false }),
          shown({ kind: 'SkillCheckFact.CardsPlaced', pile: 'NON_MATCHING', cards: [LEADERSHIP_2], onTop: false }),
        ),
        scope(
          shown({ kind: 'SkillCheckFact.CardsDrawn', pile: 'MATCHING', cards: [POLITICS_2] }),
          shown({ kind: 'SkillCheckFact.CardsDrawn', pile: 'NON_MATCHING', cards: [LEADERSHIP_2] }),
          shown({ kind: 'DeckFact.CardsDiscarded', deck: 'POLITICS', cards: [POLITICS_2] }),
          shown({ kind: 'DeckFact.CardsDiscarded', deck: 'LEADERSHIP', cards: [LEADERSHIP_2] }),
        ),
      ],
      LIVE,
    );
    expect(legs(groups)).toEqual([
      ['check > discard-POLITICS: SkillCardType/CONSOLIDATE_POWER_2', 'check > discard-LEADERSHIP: SkillCardType/EXECUTIVE_ORDER_2'],
    ]);
  });

  it("flies a Crisis Card from its deck to the turn, and no deck's cards into another deck", () => {
    const groups = grouped(
      [
        scope(
          shown({ kind: 'DeckFact.CardsDrawn', deck: 'POLITICS', cards: [POLITICS_2] }),
          shown({ kind: 'DeckFact.CardsAddedOnTop', deck: 'DESTINY', cards: [POLITICS_2] }),
          shown({ kind: 'DeckFact.CardsDrawn', deck: 'CRISIS', cards: ['WATER_SABOTAGED'] }),
          shown({ kind: 'GameFact.CrisisCardPlayed', card: 'WATER_SABOTAGED' }),
        ),
      ],
      LIVE,
    );
    expect(legs(groups)).toEqual([['draw-CRISIS > crisis: CrisisCard/WATER_SABOTAGED']]);
  });

  it('flies the Destination Card the fleet reaches from FTL Control to the distance strips, and not the others drawn', () => {
    const drawn = scope(shown({ kind: 'DeckFact.CardsDrawn', deck: 'DESTINATION', cards: ['GAS_GIANT', 'TYLIUM_PLANET'] }));
    const reached = scope(shown({ kind: 'GameFact.DestinationReached', card: 'TYLIUM_PLANET' }));
    const flight = [['ftl-control > distance: DestinationCard/TYLIUM_PLANET']];
    expect(legs(grouped([drawn, reached], LIVE))).toEqual(flight);
    expect(legs(grouped([reached], LIVE))).toEqual(flight);
  });

  it('flies a discarded "Misjump" to the distance strips too, face up to everyone, before the destination that replaces it', () => {
    const misjump = scope(hidden('DeckFact.CardsDiscarded', { deck: 'DESTINATION', count: 1 }), hidden('DeckFact.CardsDrawn', { deck: 'DESTINATION', count: 1 }));
    const reached = scope(shown({ kind: 'GameFact.DestinationReached', card: 'DEEP_SPACE' }));
    expect(legs(grouped([misjump, reached], LIVE))).toEqual([
      ['ftl-control > distance: DestinationCard/MISJUMP', 'ftl-control > distance: DestinationCard/DEEP_SPACE'],
    ]);
  });

  it('flies a Mission Card from its deck to the turn, and at the jump from the Bridge to where it goes, but one in the distance pile', () => {
    const drawn = grouped(
      [scope(shown({ kind: 'DeckFact.CardsDrawn', deck: 'MISSION', cards: ['RESCUE_HERA'] }), shown({ kind: 'MissionFact.Activated', card: 'RESCUE_HERA' }))],
      LIVE,
    );
    expect(legs(drawn)).toEqual([['draw-MISSION > crisis: MissionCard/RESCUE_HERA']]);

    const jumps = [
      { kind: 'MissionFact.Reached', card: 'THE_SEARCH_FOR_HOME' },
      { kind: 'MissionFact.Discarded', card: 'RESCUE_HERA' },
      { kind: 'MissionFact.ShuffledBack', card: 'DESTROY_THE_HUB', drawOrder: ['DESTROY_THE_HUB'] },
    ].map((fact) => legs(grouped([scope(shown(fact))], LIVE)));
    // a mission that counts as distance lies in the distance pile from its result on
    expect(jumps).toEqual([
      [],
      [['mission > discard-MISSION: MissionCard/RESCUE_HERA']],
      [['mission > draw-MISSION: MissionCard/DESTROY_THE_HUB']],
    ]);
  });

  it('flies a passed distance mission from the turn to the distance strips at its result, and no other result', () => {
    const resolved = (outcome: string, mission: string) =>
      legs(grouped([scope(shown({ kind: 'MissionFact.Resolved', outcome }))], { ...LIVE, mission }));
    expect(resolved('PASSED', 'THE_SEARCH_FOR_HOME')).toEqual([['crisis > distance: MissionCard/THE_SEARCH_FOR_HOME']]);
    expect(resolved('FAILED', 'THE_SEARCH_FOR_HOME')).toEqual([]);
    expect(resolved('PASSED', 'RESCUE_HERA')).toEqual([]);
  });

  it('flies a Crisis Card kept in play from the turn to the free space, "Legendary Discovery" to the distance strips', () => {
    const kept = (type: string) => legs(grouped([scope(shown({ kind: 'GameFact.CrisisCardKeptInPlay', type }))], LIVE));
    expect(kept('LEGENDARY_DISCOVERY')).toEqual([['crisis > distance: CrisisCard/LEGENDARY_DISCOVERY']]);
    expect(kept('DETECTOR_SABOTAGE')).toEqual([['crisis > in-play: CrisisCard/DETECTOR_SABOTAGE']]);
  });

  it("shows in a sandbox only what the table shows face up: the cards of the player it answers for", () => {
    const draw = (player: number) =>
      scope(
        shown({ kind: 'DeckFact.CardsDrawn', deck: 'POLITICS', cards: [POLITICS_2] }),
        shown({ kind: 'PlayerFact.CardsGained', playerNumber: player, pile: 'SKILL', cards: [POLITICS_2] }),
      );
    const sandbox = { sandbox: true, asked: [1], president: null, mission: null };
    expect(grouped([draw(1)], sandbox)[0][0].face?.key).toBe('SkillCardType/CONSOLIDATE_POWER_2');
    expect(grouped([draw(2)], sandbox)[0][0].face).toBeNull();
  });
});
