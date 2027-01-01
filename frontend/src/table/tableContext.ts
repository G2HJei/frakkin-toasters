import { createContext, useContext } from 'react';
import { resurrectionLocation } from '../labels/places';
import { constantLabel, NO_CONTEXT, playerLabel, shortName, type LabelContext } from '../labels/describe';
import type { Character, GameProjection, PlayerProjection, ShipProjection, SkillCard } from '../wire/types';

// whether the user who holds a seat is there, a bot holds it, or nobody; unknown in a sandbox
export type SeatState = 'online' | 'away' | 'vacant' | 'bot';

/**
 * What the widgets of the table need to know of the game: its names, the players and ships, and the Skill Cards the
 * sandbox's setup offers. The UI only narrows a picker to plausible answers; the engine judges them.
 */
export interface TableContext extends LabelContext {
  game: GameProjection | null;
  // the viewer sees every card, as a sandbox's user and its observers do: the table shows them as a live table does,
  // but the asked player's own (sandboxUser: the one who answers)
  sandbox: boolean;
  // whom the input asks: the viewer's own seat, the seat a sandbox's user answers for, or that its observer waits for
  askedPlayer: number | null;
  // the name of the user in a seat, which only the players panel shows: everywhere else a player is his character
  userName(playerNumber: number): string | null;
  seatState(playerNumber: number): SeatState | null;
  // the seat of the game's host; null when he watches, or in a sandbox
  hostSeat: number | null;
  players():{ number: number; label: string }[];
  ship(id: number): ShipProjection | null;
  // where a ship is, which tells it from another of its type: its space area, the Reserves, a centurion's step
  shipPlace(id: number): string | null;
  // a civilian ship's place in its space area's pile, from 1, as the board lays it (by id) and its popover numbers it,
  // so a player who looked at one can name it to whoever decides; null for any other ship
  civilianNumber(id: number): number | null;
  // the Skill Cards of the draw piles, which a sandbox sees
  deckSkillCards(): SkillCard[];
}

/** Who a player is at the table: one the Trial eliminated stays the last character he played. */
export function shownCharacter(player: PlayerProjection | undefined): Character | null {
  return player?.character ?? player?.eliminatedCharacter ?? null;
}

export function tableContext(
  game: GameProjection | null,
  sandbox: boolean,
  askedPlayer: number | null,
  userNames: Partial<Record<number, string>> = {},
  seatStates: Partial<Record<number, SeatState>> = {},
  hostSeat: number | null = null,
): TableContext {
  const players = game?.players ?? [];
  const playerName = (playerNumber: number) => playerLabel(playerNumber, shownCharacter(players.find((candidate) => candidate.number === playerNumber)));
  const allShips = [
    ...(game?.galactica?.ships ?? []),
    ...(game?.galactica?.reserves ?? []),
    ...(game?.galactica?.damagedVipers ?? []),
    ...(game?.cylonFleet?.ships ?? []),
    ...(game?.cylonSupply?.ships ?? []),
    ...(game?.destroyedShips ?? []),
  ];
  const centurions = game?.galactica?.boardingParty ?? [];
  // a centurion on the Boarding Party track is no ShipType
  const shipType = (id: number) => allShips.find((candidate) => candidate.id === id)?.type ?? (centurions.some((centurion) => centurion.id === id) ? 'CENTURION' : null);
  // the id means nothing on the table, so a ship is its type
  const shipName = (id: number) => {
    const type = shipType(id);
    return type ? constantLabel('ShipType', type) : 'a ship';
  };
  const shipPlace = (id: number) => {
    const has = (ships: ShipProjection[] | null | undefined) => (ships ?? []).some((candidate) => candidate.id === id);
    const located = allShips.find((candidate) => candidate.id === id)?.location;
    const centurion = centurions.find((candidate) => candidate.id === id)?.position;
    if (located) {
      return constantLabel('Location', located);
    }
    if (centurion) {
      return `Boarding Party, ${constantLabel('BoardingParty', centurion).toLowerCase()}`;
    }
    return has(game?.galactica?.reserves) ? 'Reserves' : has(game?.galactica?.damagedVipers) ? 'Damaged' : null;
  };
  const civilianNumber = (id: number) => {
    const inSpace = game?.galactica?.ships ?? [];
    const ship = inSpace.find((candidate) => candidate.id === id);
    if (ship?.type !== 'CIVILIAN' || !ship.location) {
      return null;
    }
    const pile = inSpace.filter((candidate) => candidate.type === 'CIVILIAN' && candidate.location === ship.location).map((candidate) => candidate.id);
    return pile.sort((a, b) => a - b).indexOf(id) + 1;
  };
  return {
    game,
    objective: game?.objective ?? null,
    sandbox,
    askedPlayer,
    playerName,
    shipName,
    shipType,
    ship: (id) => allShips.find((candidate) => candidate.id === id) ?? null,
    shipPlace,
    civilianNumber,
    userName: (playerNumber) => userNames[playerNumber] ?? null,
    seatState: (playerNumber) => seatStates[playerNumber] ?? null,
    hostSeat,
    players: () => players.map((player) => ({ number: player.number, label: playerName(player.number) })),
    locationOf: (playerNumber) => players.find((candidate) => candidate.number === playerNumber)?.location ?? null,
    resurrectionLocation: () =>
      resurrectionLocation(game?.newCaprica?.step === 'OCCUPIED', (game?.galactica?.locations ?? []).some(({ location }) => location === 'HUB_DESTROYED')),
    leftOnNewCaprica: () => {
      const newCaprica = game?.newCaprica;
      if (!newCaprica?.step) {
        return null;
      }
      const there = new Set((newCaprica.locations ?? []).map((location) => location.location));
      return {
        ships: (newCaprica.lockedShips?.size ?? 0) + (newCaprica.preparedShips?.size ?? 0),
        humans: players.filter((player) => !player.revealedCylon && !player.eliminated && !!player.location && there.has(player.location)).length,
      };
    },
    rollFor: () => game?.turn?.dieRoll ?? null,
    deckSkillCards: () =>
      (game?.decks ?? [])
        .filter((deck) => ['POLITICS', 'LEADERSHIP', 'TACTICS', 'PILOTING', 'ENGINEERING', 'TREACHERY', 'DESTINY'].includes(deck.deck ?? ''))
        .flatMap((deck) => (deck.drawPile ?? []) as SkillCard[]),
  };
}

export const Table = createContext<TableContext>({
  ...NO_CONTEXT,
  game: null,
  sandbox: false,
  askedPlayer: null,
  userName: () => null,
  seatState: () => null,
  hostSeat: null,
  players: () => [],
  ship: () => null,
  shipPlace: () => null,
  civilianNumber: () => null,
  deckSkillCards: () => [],
});

export function useTable(): TableContext {
  return useContext(Table);
}

/** A civilian ship in space by its number in its area's pile: "Civilian ship #2". */
export function numberedCivilian(number: number): string {
  return `${constantLabel('ShipType', 'CIVILIAN')} #${number}`;
}

/** A civilian ship in space by its number and its area, "Civilian ship #2 in Space 7–8"; null for any other ship. */
export function placedCivilian(table: Pick<TableContext, 'civilianNumber' | 'shipPlace'>, id: number): string | null {
  const number = table.civilianNumber(id);
  return number === null ? null : `${numberedCivilian(number)} in ${table.shipPlace(id)}`;
}

// What sets a ship apart from the others of its type: its pilot and its damage tokens.
export function shipMarks(ship: ShipProjection): string[] {
  const damage = ship.damage ?? [];
  return [
    ...(ship.pilot ? [shortName(constantLabel('Character', ship.pilot))] : []),
    ...(damage.length > 0 ? [damage.map((token) => constantLabel('BasestarDamage', token)).join(', ')] : []),
  ];
}

/** The sandbox's user, who answers for every seat and has its tools: its observers see as much, and answer nothing. */
export function sandboxUser(table: Pick<TableContext, 'game'>): boolean {
  return table.game?.viewer?.kind === 'Sandbox';
}

/**
 * The player whose own knowledge the table shows: the viewer, or the asked player in a sandbox, which answers for him as
 * he would. Nobody for an observer.
 */
export function knowingPlayer(table: Pick<TableContext, 'game' | 'sandbox' | 'askedPlayer'>): PlayerProjection | null {
  const viewer = table.game?.viewer;
  const number = table.sandbox ? table.askedPlayer : viewer?.kind === 'PlayerViewer' ? viewer.playerNumber : null;
  return number === null ? null : (table.game?.players?.find((player) => player.number === number) ?? null);
}
