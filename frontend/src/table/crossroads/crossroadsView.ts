// What the Crossroads board shows of the viewer's projection: its seats, its step and its stage. A pure function, so the
// board draws what it gets, and the hidden faces stay hidden as the projection hides them (a sandbox sees them all, and
// shows them as a live table does, but the asked player's own, on hover).
import type { CrossroadsCard, CrossroadsProjection, CrossroadsSeat, CrossroadsStep, GameProjection, InputProjection, PlayerProjection, TraumaToken } from '../../wire/types';
import type { LogLine, TurnStory } from '../log/story';
import { shownCharacter } from '../tableContext';

export type Side = 'upper' | 'lower';
export type SeatState = 'deciding' | 'ready' | 'resolving' | 'done';

// the token in front of a seat: none played yet, face down, face up, or none to play, as he had no trauma at the deal
// (he picks the result at his reveal, rule 15.3.3)
export type TokenSlot =
  | { kind: 'empty' }
  | { kind: 'down'; secret: TraumaToken | null }
  | { kind: 'face'; token: TraumaToken }
  | { kind: 'none'; chosen: boolean };

export interface SeatView {
  playerNumber: number;
  character: string | null;
  you: boolean;
  current: boolean;
  president: boolean;
  // a revealed Cylon, as his mat says
  cylon: boolean;
  // a Cylon Leader's side for the phase, from its start (rule 15.3.2)
  judged: 'human' | 'Cylon' | null;
  eliminated: boolean;
  // his trauma: the count, the faces the viewer sees, and those only a sandbox's hover shows
  stack: { count: number; faces: TraumaToken[] | null; secret: TraumaToken[] | null };
  card: { face: CrossroadsCard | null; secret: CrossroadsCard | null; result: Side | null } | null;
  token: TokenSlot | null;
  state: SeatState | null;
  // the Trial's count, from its second step on: his tokens shown less those discarded
  trial: { count: number; highest: boolean } | null;
}

export type Stage =
  | { kind: 'battle' }
  | { kind: 'picks'; playerNumber: number | null; card: CrossroadsCard | null; tokens: { token: TraumaToken; count: number }[]; played: TraumaToken | null }
  | { kind: 'reveal'; playerNumber: number; card: CrossroadsCard | null; token: TraumaToken | null; result: Side | null }
  | { kind: 'trial'; beat: number; tie: number[] }
  | { kind: 'over'; eliminated: number[] };

export interface CrossroadsView {
  step: CrossroadsStep;
  // in turn order, clockwise from the seat at the bottom: the viewer's, or the current player's
  seats: SeatView[];
  stage: Stage;
  // what the pending input asks of the viewer here, and of whom another waits
  asks: string | null;
  waitsFor: { player: number; action: string | null } | null;
}

// the inputs of the phase that answer on the main board: "Scanned"'s raiders, "Miraculous Return"'s basestar and viper
export const MAIN_BOARD_ACTIONS = ['ScanRaidersEvent', 'DamageChosenBasestarEvent', 'ReturnDestroyedViperEvent'];

const KINDS: TraumaToken[] = ['BENEVOLENT', 'ANTAGONISTIC', 'DISASTER'];

// a benevolent token picks a card's upper result, an antagonistic one its lower (rule 15.3.4)
export function sideOf(token: TraumaToken | null | undefined): Side | null {
  return token === 'BENEVOLENT' ? 'upper' : token === 'ANTAGONISTIC' ? 'lower' : null;
}

export function crossroadsView(game: GameProjection, sandbox: boolean, askedPlayer: number | null): CrossroadsView | null {
  const crossroads = game.ionianNebula?.crossroads;
  if (!crossroads?.step) {
    return null;
  }
  const step = crossroads.step;
  const players = game.players ?? [];
  const viewer = game.viewer?.kind === 'PlayerViewer' ? game.viewer.playerNumber : null;
  const current = game.turn?.currentPlayer ?? null;
  // a sandbox shows each seat as its player sees it, but the one it answers for
  const sees = (number: number) => !sandbox || askedPlayer === number;
  const bySeat = new Map((crossroads.seats ?? []).map((seat) => [seat.playerNumber, seat]));
  const numbers = players.map((player) => player.number).sort((a, b) => a - b);
  const resolving = step === 'REVEALS' ? resolvingSeat(crossroads, numbers, current) : null;
  const counts = new Map(numbers.map((number) => [number, trialCount(bySeat.get(number))]));
  const highest = Math.max(0, ...counts.values());
  const trialShown = (step === 'TRIAL' || step === 'OVER') && (crossroads.seats ?? []).some((seat) => (seat.shown ?? []).length > 0);

  const seatView = (player: PlayerProjection): SeatView => {
    const number = player.number;
    const seat = bySeat.get(number);
    const cards = player.trauma?.cards ?? null;
    const count = player.trauma?.count ?? 0;
    const remaining = seat ? left(seat) : [];
    const stack =
      trialShown && seat
        ? { count: remaining.length, faces: remaining, secret: null }
        : { count, faces: cards !== null && sees(number) ? sortKinds(cards) : null, secret: cards !== null && !sees(number) ? sortKinds(cards) : null };
    return {
      playerNumber: number,
      character: shownCharacter(player),
      you: viewer === number,
      current: current === number,
      president: !!player.character && game.titles?.president === player.character,
      cylon: player.revealedCylon,
      judged: (crossroads.humanLeaders ?? []).includes(number) ? 'human' : (crossroads.cylonLeaders ?? []).includes(number) ? 'Cylon' : null,
      eliminated: player.eliminated,
      stack,
      card: seat?.hasCard ? cardOf(seat, sees(number)) : null,
      token: seat?.hasCard ? tokenOf(seat, sees(number), step, count) : null,
      state: seat?.hasCard && !player.eliminated ? stateOf(step, seat, resolving, count) : null,
      trial: trialShown && seat ? { count: counts.get(number) ?? 0, highest: highest > 0 && counts.get(number) === highest } : null,
    };
  };

  const bottom = viewer ?? current ?? numbers[0];
  const from = Math.max(0, numbers.indexOf(bottom));
  const ordered = [...numbers.slice(from), ...numbers.slice(0, from)];
  const seats = ordered.flatMap((number) => {
    const player = players.find((candidate) => candidate.number === number);
    return player ? [seatView(player)] : [];
  });
  const { asks, waitsFor } = asking(game.input);
  return { step, seats, stage: stageOf(step, crossroads, players, seats, resolving, trialShown, sandbox ? askedPlayer : viewer), asks, waitsFor };
}

function stageOf(
  step: CrossroadsStep,
  crossroads: CrossroadsProjection,
  players: PlayerProjection[],
  seats: SeatView[],
  resolving: number | null,
  trialShown: boolean,
  knowing: number | null,
): Stage {
  switch (step) {
    case 'BATTLE':
      return { kind: 'battle' };
    case 'PICKS': {
      const seat = knowing === null ? undefined : crossroads.seats?.find((candidate) => candidate.playerNumber === knowing);
      const trauma = players.find((player) => player.number === knowing)?.trauma?.cards ?? [];
      return {
        kind: 'picks',
        playerNumber: seat?.hasCard ? knowing : null,
        card: seat?.card ?? null,
        tokens: KINDS.map((token) => ({ token, count: trauma.filter((held) => held === token).length })).filter(({ count }) => count > 0),
        played: seat?.token ?? null,
      };
    }
    case 'REVEALS': {
      const seat = crossroads.seats?.find((candidate) => candidate.playerNumber === resolving);
      if (!seat) {
        return { kind: 'battle' };
      }
      return { kind: 'reveal', playerNumber: seat.playerNumber, card: seat.card, token: seat.token, result: sideOf(seat.result) };
    }
    case 'TRIAL': {
      const top = seats.filter((seat) => seat.trial?.highest).map((seat) => seat.playerNumber);
      // the Trial pauses only for the President's pick among tied humans, at its fifth step
      return { kind: 'trial', beat: trialShown ? 5 : 1, tie: top.length > 1 ? top : [] };
    }
    case 'OVER':
      return { kind: 'over', eliminated: seats.filter((seat) => seat.eliminated).map((seat) => seat.playerNumber) };
  }
}

// The seat whose card resolves: the last revealed, in the reveal order from the current player (rule 15.3.4).
function resolvingSeat(crossroads: CrossroadsProjection, numbers: number[], current: number | null): number | null {
  const from = current === null ? 0 : Math.max(0, numbers.indexOf(current));
  const order = [...numbers.slice(from), ...numbers.slice(0, from)];
  const revealed = new Set((crossroads.seats ?? []).filter((seat) => seat.revealed).map((seat) => seat.playerNumber));
  return order.filter((number) => revealed.has(number)).pop() ?? null;
}

function cardOf(seat: CrossroadsSeat, sees: boolean): SeatView['card'] {
  const known = seat.revealed || sees;
  return { face: known ? seat.card : null, secret: known ? null : seat.card, result: sideOf(seat.result) };
}

function tokenOf(seat: CrossroadsSeat, sees: boolean, step: CrossroadsStep, trauma: number): TokenSlot {
  if (seat.playedToken) {
    if (seat.token && (seat.revealed || sees)) {
      return { kind: 'face', token: seat.token };
    }
    return { kind: 'down', secret: seat.token };
  }
  // a player with trauma at the deal plays a token; the others pick at the reveal, which the slot says from the deal on
  return step !== 'PICKS' || trauma === 0 ? { kind: 'none', chosen: !!seat.result } : { kind: 'empty' };
}

function stateOf(step: CrossroadsStep, seat: CrossroadsSeat, resolving: number | null, trauma: number): SeatState | null {
  switch (step) {
    case 'PICKS':
      return seat.playedToken || trauma === 0 ? 'ready' : 'deciding';
    case 'REVEALS':
      return seat.playerNumber === resolving ? 'resolving' : seat.revealed ? 'done' : 'ready';
    default:
      return null;
  }
}

// the tokens a player holds after the Trial's discards (rule 15.4.1)
function left(seat: CrossroadsSeat): TraumaToken[] {
  const out = [...(seat.discarded ?? [])];
  return sortKinds(
    (seat.shown ?? []).filter((token) => {
      const index = out.indexOf(token);
      if (index < 0) {
        return true;
      }
      out.splice(index, 1);
      return false;
    }),
  );
}

function trialCount(seat: CrossroadsSeat | undefined): number {
  return seat ? left(seat).length : 0;
}

function sortKinds(tokens: TraumaToken[]): TraumaToken[] {
  return [...tokens].sort((a, b) => KINDS.indexOf(a) - KINDS.indexOf(b));
}

function asking(input: InputProjection | null | undefined): Pick<CrossroadsView, 'asks' | 'waitsFor'> {
  switch (input?.kind) {
    case 'Decide':
      return { asks: input.action, waitsFor: null };
    case 'Choose': {
      // a choice among the events of one kind, e.g. the result of a player without a token
      const option = (input.options ?? []).find((followup) => followup.kind === 'Single');
      const event = option?.kind === 'Single' ? (option.event as { kind?: string } | null) : null;
      return { asks: event?.kind ?? null, waitsFor: null };
    }
    case 'WaitingFor': {
      const [player] = input.players ?? [];
      return { asks: null, waitsFor: player === undefined ? null : { player, action: input.action } };
    }
    default:
      return { asks: null, waitsFor: null };
  }
}

// Whether the viewer's pending input needs the main board, which the modal then steps aside for.
export function needsMainBoard(input: InputProjection | null | undefined): boolean {
  const { asks } = asking(input);
  return asks !== null && MAIN_BOARD_ACTIONS.includes(asks);
}

/**
 * The log's lines of a card's resolution, the newest last: those after the line that tells its reveal, up to the next
 * reveal or the Trial, which the log has shown. The stage lists them as the effects happen.
 */
export function revealLines(story: TurnStory[], hidden: ReadonlySet<string>, playerNumber: number, most = 6): LogLine[] {
  const lines = story.flatMap((turn) => turn.steps.flatMap((step) => step.lines));
  const isReveal = (line: LogLine, of?: number) =>
    line.told.some((fact) => fact.kind === 'Shown' && fact.fact?.kind === 'CrossroadsFact.CardRevealed' && (of === undefined || fact.fact.playerNumber === of));
  const ends = (line: LogLine) => isReveal(line) || line.told.some((fact) => fact.kind === 'Shown' && fact.fact?.kind === 'CrossroadsFact.TrialCleared');
  let start = -1;
  lines.forEach((line, index) => {
    if (isReveal(line, playerNumber)) {
      start = index;
    }
  });
  if (start < 0) {
    return [];
  }
  const after = lines.slice(start + 1);
  const end = after.findIndex(ends);
  return (end < 0 ? after : after.slice(0, end)).filter((line) => !hidden.has(line.key)).slice(-most);
}
