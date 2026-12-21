import { describe, expect, it } from 'vitest';
import { moveDetail } from '../input/moveLabels';
import type { Move } from '../input/answers';
import { deckRows, stackSections } from '../table/board/decks';
import { tableContext } from '../table/tableContext';
import type { GameProjection, InputProjection, Moment } from '../wire/types';
import { eventLabel, type LabelContext } from './describe';
import { leftBehindText, sentTo } from './newCaprica';
import { momentLabel } from './results';
import { rule, ruleFor } from './rules';

const context = { playerName: (player: number) => `Player ${player}` } as unknown as LabelContext;
const standing = (where: Record<number, string>): LabelContext => ({ ...context, locationOf: (player) => where[player] ?? null });

describe("the Admiral's order to leave New Caprica", () => {
  it('says what it leaves behind', () => {
    expect(leftBehindText({ ships: 3, humans: 2 })).toBe('leaves 3 ships and 2 humans on New Caprica');
    expect(leftBehindText({ ships: 1, humans: 0 })).toBe('leaves 1 ship on New Caprica');
    expect(leftBehindText({ ships: 0, humans: 1 })).toBe('leaves 1 human on New Caprica');
    expect(leftBehindText({ ships: 0, humans: 0 })).toBe('leaves no one on New Caprica');
  });

  it('counts the ships of both stacks and the humans still on New Caprica, not a Cylon there', () => {
    const game = {
      objective: 'NEW_CAPRICA',
      players: [
        { number: 1, character: 'WILLIAM_ADAMA', location: 'COMMAND', revealedCylon: false, eliminated: false },
        { number: 2, character: 'LAURA_ROSLIN', location: 'RESISTANCE_HQ', revealedCylon: false, eliminated: false },
        { number: 3, character: 'SAUL_TIGH', location: 'DETENTION', revealedCylon: false, eliminated: false },
        { number: 4, character: 'CAVIL', location: 'OCCUPATION_AUTHORITY', revealedCylon: true, eliminated: false },
      ],
      newCaprica: {
        step: 'GALACTICA_IN_ORBIT',
        locations: ['DETENTION', 'MEDICAL_CENTER', 'RESISTANCE_HQ', 'OCCUPATION_AUTHORITY', 'BREEDERS_CANYON', 'SHIPYARD'].map((location) => ({ location })),
        lockedShips: { size: 4, known: null, ships: null },
        preparedShips: { size: 1, known: null, ships: null },
      },
    } as unknown as GameProjection;
    const table = tableContext(game, false, 1);
    const order = { event: { kind: 'OrderGalacticaToLeaveEvent', playerNumber: 1 } } as unknown as Move;

    expect(table.leftOnNewCaprica?.()).toEqual({ ships: 5, humans: 2 });
    expect(moveDetail(order, ['playerNumber'], table)).toBe('leaves 5 ships and 2 humans on New Caprica');
    expect(tableContext({ ...game, newCaprica: { ...game.newCaprica, step: null } } as GameProjection, false, 1).leftOnNewCaprica?.()).toBeNull();
  });
});

describe('the words of a send under New Caprica', () => {
  it('name "Detention" and the "Medical Center" for a target on New Caprica, the "Brig" and "Sickbay" elsewhere', () => {
    const onNewCaprica = standing({ 2: 'RESISTANCE_HQ' });
    const onGalactica = standing({ 2: 'COMMAND' });

    expect(eventLabel({ kind: 'SendToSickbayEvent', targetPlayerNumber: 2 }, onNewCaprica)).toContain('Medical Center');
    expect(eventLabel({ kind: 'SendToBrigEvent', targetPlayerNumber: 2, location: null }, onNewCaprica)).toContain('Detention');
    expect(eventLabel({ kind: 'CylonPowerSendToBrigEvent', playerNumber: 1, targetPlayerNumber: 2 }, onNewCaprica)).toContain('Detention');
    expect(eventLabel({ kind: 'SendToSickbayEvent', targetPlayerNumber: 2 }, onGalactica)).toContain('Sickbay');
    expect(eventLabel({ kind: 'SendToBrigEvent', targetPlayerNumber: 2, location: null }, onGalactica)).toContain('Brig');
  });

  it('leave the other words alone', () => {
    const template = '{playerNumber} leaves {Location:BRIG}';
    expect(sentTo(template, 'LeaveBrigEvent', { playerNumber: 2 }, () => 'DETENTION')).toBe(template);
  });
});

describe('the end of a New Caprica game', () => {
  it('ends without a final jump in the log', () => {
    expect(eventLabel({ kind: 'EndGameEvent' }, { ...context, objective: 'NEW_CAPRICA' })).toBe('The game ends');
    expect(eventLabel({ kind: 'EndGameEvent' }, { ...context, objective: 'KOBOL' })).toBe('The fleet makes its final jump');
  });

  const moment = (of: Partial<Moment>) =>
    ({ turn: 9, playerNumber: null, character: null, distance: null, early: false, losses: {}, causes: [], destroyed: {}, depleted: [], ...of }) as Moment;

  it('tells in the results who ordered Galactica away, the ships it left and what they cost', () => {
    expect(momentLabel(moment({ kind: 'LEFT_NEW_CAPRICA', character: 'WILLIAM_ADAMA', destroyed: { CIVILIAN: 3 }, losses: { MORALE: 1, POPULATION: 2 } }), context)).toBe(
      'William Adama orders Galactica to leave New Caprica, leaving 3 civilian ships behind, which cost 1 morale and 2 population',
    );
    expect(momentLabel(moment({ kind: 'LEFT_NEW_CAPRICA', playerNumber: 2, destroyed: {} }), context)).toBe(
      'Player 2 orders Galactica to leave New Caprica, leaving no civilian ship behind',
    );
  });

  it('says the humans won by leaving New Caprica, not by reaching it', () => {
    expect(momentLabel(moment({ kind: 'GAME_ENDED', winner: 'HUMANS', ending: 'OBJECTIVE_REACHED', objective: 'NEW_CAPRICA' }), context)).toBe(
      'The humans win: Galactica led the fleet away from New Caprica',
    );
  });
});

describe("New Caprica's rules and decks", () => {
  it('indexes its articles and points its inputs at them', () => {
    expect(rule('9.8')?.page).toBe(23);
    expect(rule('14.6')?.page).toBe(35);
    const decide = (action: string) => ({ kind: 'Decide', action, topic: null }) as unknown as InputProjection;
    expect(ruleFor(decide('OrderGalacticaToLeaveEvent'))?.article).toBe('14.6');
    expect(ruleFor(decide('ShipyardEvent'))?.article).toBe('9.8');
    expect(ruleFor(decide('PrepareCivilianShipEvent'))?.article).toBe('14.3');
  });

  const decks = (step: string | null) =>
    ({
      decks: [
        { deck: 'CRISIS', size: 40 },
        { deck: 'NEW_CAPRICA_CRISIS', size: 30 },
      ],
      newCaprica: { step },
    }) as unknown as GameProjection;

  it('shows the set-aside deck beside the Crisis deck until the phase makes it the Crisis deck', () => {
    expect(deckRows(decks(null))[0].map((deck) => deck.deck)).toEqual(['CRISIS', 'NEW_CAPRICA_CRISIS']);
    expect(deckRows(decks('OCCUPIED'))[0].map((deck) => deck.deck)).toEqual(['CRISIS']);
  });

  it('shows a stack top first to whoever sees everything, else the ships the viewer looked at', () => {
    const ship = (id: number) => ({ id, type: 'CIVILIAN', cargo: { fuel: 1, morale: 0, population: 0 } });
    const seen = stackSections('Locked', { size: 3, known: [ship(1)], ships: null } as never);
    expect(seen.map((section) => section.title)).toEqual(['Locked: looked at', 'Locked: top first']);
    expect(seen[0].cards.map((card) => card.label)).toEqual(['Civilian ship: 1 fuel']);

    const unseen = stackSections('Locked', { size: 3, known: [], ships: null } as never);
    expect(unseen[0].cards[0].label).toBe('3 face down; you have looked at none of them.');

    const all = stackSections('Locked', { size: 2, known: [], ships: [ship(1), ship(2)] } as never);
    expect(all).toHaveLength(1);
    expect(all[0]).toMatchObject({ title: 'Locked: top first', hidden: true });
    expect(all[0].cards).toHaveLength(2);
  });
});
