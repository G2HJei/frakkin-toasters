import { create } from 'zustand';
import type { ConnectionState } from './GameSocket';
import type { ClientMessage, Event, GameProjection, GameReport, InterimProjection, LogEntry, RejectedMessage, ServerMessage } from '../wire/types';

export interface Intent {
  player: number;
  event: Event | Record<string, unknown>;
  // the game it was chosen in: only a later one can ask for it
  afterVersion: number;
  // submitted: it waits for the game that answers it
  sent?: boolean;
}

export interface GameState {
  connection: ConnectionState;
  token: string | null;
  // the latest game: the table plays up to it line by line (table/playback.ts)
  game: GameProjection | null;
  log: LogEntry[];
  // the log entries that came with the latest game, and the games between their lines: an update comes before its game
  fresh: LogEntry[];
  interim: InterimProjection[];
  // the entries of an update whose game hasn't come yet, and the games between them
  arriving: LogEntry[];
  arrivingInterim: InterimProjection[];
  rejected: RejectedMessage | null;
  // how many game messages came, so a view can tell a new game from the same one: none for a reveal's or added time's
  version: number;
  // the version the viewer was asked what he is asked: a game that only shows what another player picked, of those who
  // pick at once, asks him the same as before, so he keeps what he picked so far
  asked: number;
  // an answer to send once the option just chosen asks its decision (answers.ts)
  intent: Intent | null;
  // a move went out and its game or its rejection hasn't come yet: the input it answered is no longer the game's
  awaiting: boolean;
  report: GameReport | null;
  receive(message: ServerMessage): void;
  setIntent(intent: Intent | null): void;
  moveSent(): void;
  setConnection(state: ConnectionState): void;
  reset(): void;
}

const initial = {
  connection: 'connecting' as ConnectionState,
  token: null,
  game: null,
  log: [] as LogEntry[],
  fresh: [] as LogEntry[],
  interim: [] as InterimProjection[],
  arriving: [] as LogEntry[],
  arrivingInterim: [] as InterimProjection[],
  rejected: null,
  version: 0,
  asked: 0,
  intent: null,
  awaiting: false,
  report: null as GameReport | null,
};

/**
 * The last rejection stays until the next game. Commands always carry the token of the latest game.
 */
export const useGameStore = create<GameState>((set) => ({
  ...initial,
  receive: (message) =>
    set((state) => {
      switch (message.type) {
        case 'game': {
          // a reveal and added time only add a line to the log: the game stays the one the table has, and whoever it
          // asks keeps what he picked so far
          const same = state.game !== null && onlyTraces(state.arriving);
          const version = same ? state.version : state.version + 1;
          const asksOn = asksTheSame(state.game, message.game);
          return {
            token: message.token,
            game: same ? state.game : message.game,
            fresh: state.arriving,
            interim: state.arrivingInterim,
            arriving: [],
            arrivingInterim: [],
            rejected: null,
            // his own move may still be on its way
            awaiting: asksOn && state.awaiting,
            version,
            asked: same || asksOn ? state.asked : version,
            // a sandbox's undo can take the ending back
            report: message.game?.outcome ? state.report : null,
          };
        }
        case 'update': {
          const entries = message.update?.entries ?? [];
          // a second update before the game, which the server never sends, counts its entries on from the first
          const interim = (message.interim ?? []).map((step) => ({ ...step, entry: step.entry + state.arriving.length }));
          return {
            log: [...state.log, ...entries],
            arriving: [...state.arriving, ...entries],
            arrivingInterim: [...state.arrivingInterim, ...interim],
            intent: answeredByTheServer(state.intent, entries) ? null : state.intent,
          };
        }
        case 'log':
          return { log: goneOn(state.log, message.log?.entries ?? []), arriving: [], arrivingInterim: [] };
        case 'rejected':
          return { rejected: message, intent: null, awaiting: false };
        case 'report':
          return { report: message.report ?? null };
        default:
          return {};
      }
    }),
  setConnection: (connection) => set({ connection }),
  setIntent: (intent) => set({ intent }),
  moveSent: () => set({ awaiting: true }),
  reset: () => set({ ...initial }),
}));

/** Whether a game asks the viewer the same pick as the one before it, another player having made his meanwhile. */
export function asksTheSame(before: GameProjection | null, after: GameProjection | null | undefined): boolean {
  return !!before?.picks && !!after?.picks && before.input?.kind === 'Decide' && JSON.stringify(before.input) === JSON.stringify(after.input);
}

function onlyTraces(entries: LogEntry[]): boolean {
  return entries.length > 0 && entries.every((entry) => entry.kind === 'WaitRevealedLog' || entry.kind === 'TimeAddedLog');
}

// The whole log that came, with the entries the page had where it only goes on from them, as after a reconnect: by them
// the table knows that it can play on (TablePlayback).
function goneOn(had: LogEntry[], whole: LogEntry[]): LogEntry[] {
  const goesOn = had.length > 0 && had.length <= whole.length && had.every((entry, at) => JSON.stringify(entry) === JSON.stringify(whole[at]));
  return goesOn ? [...had, ...whole.slice(had.length)] : [...whole];
}

// The server answers a decision itself: its only answer, or the pass the player's auto-pass toggles take, which logs as
// his own. An option that asks a decision runs nothing before it, so a scope of the intent's player before the intent
// went out answered that decision already: the intent must not answer a later one that takes the same event.
function answeredByTheServer(intent: Intent | null, entries: LogEntry[]): boolean {
  return intent !== null && !intent.sent && entries.some((entry) => entry.kind === 'ScopeLog' && entry.actor === intent.player);
}

export function submitMessage(token: string | null, event: Event | Record<string, unknown>): ClientMessage {
  return { type: 'submit', token, event: event as Event };
}

export function chooseMessage(token: string | null, option: number): ClientMessage {
  return { type: 'choose', token, option };
}

export function undoMessage(token: string | null): ClientMessage {
  return { type: 'undo', token };
}

// the host has the log name whom the secret pause waits for
export function revealWaitedForMessage(token: string | null): ClientMessage {
  return { type: 'revealWaitedFor', token };
}

export function injectMessage(token: string | null, event: Event | Record<string, unknown>): ClientMessage {
  return { type: 'inject', token, event: event as Event };
}

// the cards the engine puts into the skill check for the player once it asks him, as his answer; null takes them back
export function cardsAheadMessage(event: Event | Record<string, unknown> | null): ClientMessage {
  return { type: 'cardsAhead', event: event as Event | null };
}
