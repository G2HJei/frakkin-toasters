import { describe, expect, it } from 'vitest';
import type { MoveGroup } from '../input/answers';
import { groupTitle } from '../input/moveLabels';
import { tableContext } from '../table/tableContext';
import type { GameProjection } from '../wire/types';
import { eventLabel, factLabel, type LabelContext } from './describe';

const context = { playerName: (player: number) => `Player ${player}` } as unknown as LabelContext;
const standing = (where: Record<number, string>): LabelContext => ({ ...context, locationOf: (player) => where[player] ?? null });

describe('the words of a send under New Caprica', () => {
  const onNewCaprica = standing({ 2: 'RESISTANCE_HQ' });
  const onGalactica = standing({ 2: 'COMMAND' });

  it.each([
    [{ kind: 'SendToSickbayEvent', targetPlayerNumber: 2 }, 'the Medical Center', 'Sickbay'],
    [{ kind: 'SendToBrigEvent', targetPlayerNumber: 2, location: null }, 'Detention', 'the Brig'],
    [{ kind: 'CylonPowerSendToBrigEvent', playerNumber: 1, targetPlayerNumber: 2 }, 'Detention', 'the Brig'],
    [{ kind: 'CylonPowerSendToSickbayEvent', playerNumber: 1, targetPlayerNumber: 2 }, 'the Medical Center', 'Sickbay'],
    [{ kind: 'AdmiralsQuartersEvent', playerNumber: 1, targetPlayer: 2 }, 'Detention', 'the Brig'],
    [{ kind: 'KleptomaniaBrigEvent', playerNumber: 2 }, 'Detention', 'the Brig'],
  ])('name "Detention" and the "Medical Center" for a target on New Caprica, the "Brig" and "Sickbay" elsewhere: $kind', (event, there, elsewhere) => {
    expect(eventLabel(event, onNewCaprica)).toContain(`to ${there}`);
    expect(eventLabel(event, onGalactica)).toContain(`to ${elsewhere}`);
    expect(eventLabel(event, context)).toContain(`to ${elsewhere}`);
  });

  it('say the same of the send a turn ends with', () => {
    const fact = { kind: 'Shown', fact: { kind: 'GameFact.SentToBrigAtEndOfTurn', playerNumber: 2 }, revealed: null } as unknown as Parameters<typeof factLabel>[0];
    expect(factLabel(fact, onNewCaprica)).toBe('Player 2 goes to Detention at the end of the turn');
    expect(factLabel(fact, onGalactica)).toBe('Player 2 goes to the Brig at the end of the turn');
  });

  it('free a prisoner from where he is', () => {
    const inDetention = standing({ 2: 'DETENTION' });
    const inBrig = standing({ 2: 'BRIG' });
    const freed = { kind: 'MoveFromBrigEvent', targetPlayerNumber: 2, destination: 'SHIPYARD' };
    const pardoned = { kind: 'PresidentialPardonEvent', playerNumber: 1, targetPlayerNumber: 2, destination: 'SHIPYARD' };

    expect([eventLabel(freed, inDetention), eventLabel(pardoned, inDetention)]).toEqual([
      'Player 2 leaves Detention for the Shipyard',
      'Player 1 plays Presidential Pardon: Player 2 leaves Detention for the Shipyard',
    ]);
    expect(eventLabel(freed, inBrig)).toBe('Player 2 leaves the Brig for the Shipyard');
  });
});

describe('the check of a prison from afar', () => {
  it.each([
    ['BrigEvent', 'LeaveBrigEvent', 'BRIG', 'the Brig'],
    ['DetentionEvent', 'MoveFromDetentionEvent', 'DETENTION', 'Detention'],
  ])('frees nobody from it: %s', (check, leave, prison, name) => {
    const words = (at: string) => [
      eventLabel({ kind: check, playerNumber: 1 }, standing({ 1: at })),
      eventLabel({ kind: leave, playerNumber: 1, destination: 'COMMAND', constraints: null }, standing({ 1: at })),
    ];
    expect(words(prison)).toEqual([`Player 1 tries to leave ${name}`, `Player 1 leaves ${name} for Command`]);
    expect(words('ARMORY')).toEqual([`Player 1 activates ${name}`, 'Player 1 moves to Command']);
  });
});

describe('the "Resurrection Ship"', () => {
  const table = (step: string | null, cylonLocation: string) =>
    tableContext(
      {
        players: [
          { number: 1, character: 'CAVIL', location: 'ARMORY' },
          { number: 2, character: 'TOM_ZAREK', location: step ? 'DETENTION' : 'BRIG' },
        ],
        galactica: { locations: [{ location: 'ARMORY' }, { location: cylonLocation }] },
        newCaprica: { step },
      } as unknown as GameProjection,
      false,
      1,
    );
  const group = (event: Record<string, unknown>) => ({ key: 'group', kind: event.kind, moves: [{ event }] }) as unknown as MoveGroup;

  it.each([
    [null, 'RESURRECTION_SHIP', 'the Resurrection Ship'],
    [null, 'HUB_DESTROYED', 'Hub Destroyed'],
    ['OCCUPIED', 'RESURRECTION_SHIP', 'the Medical Center'],
    ['GALACTICA_IN_ORBIT', 'RESURRECTION_SHIP', 'the Resurrection Ship'],
  ])('is where the return leads: step %s, %s', (step, cylonLocation, place) => {
    const returns = { kind: 'ReturnToResurrectionShipEvent', playerNumber: 1 };
    expect(groupTitle(group(returns), table(step, cylonLocation))).toBe(`Return to ${place}`);
    expect(eventLabel(returns, table(step, cylonLocation))).toBe(`Cavil ends the Infiltration at ${place}`);
    expect(eventLabel({ kind: 'FinishCylonRevealEvent', playerNumber: 1, drawsSuperCrisisCard: true }, table(step, cylonLocation))).toBe(`Cavil goes to ${place}`);
  });

  it('has the title of a release name the prison', () => {
    const frees = { kind: 'MoveFromBrigEvent', targetPlayerNumber: 2, destination: 'SHIPYARD' };
    expect(groupTitle(group(frees), table('OCCUPIED', 'RESURRECTION_SHIP'))).toBe('Free someone from Detention');
    expect(groupTitle(group(frees), table(null, 'RESURRECTION_SHIP'))).toBe('Free someone from the Brig');
  });
});
