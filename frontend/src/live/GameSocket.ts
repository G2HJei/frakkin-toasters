import { tabUser } from '../api/devTab';
import { mayReloadFrom, pageBuild } from './build';
import { withEmptyValues } from '../wire/restore';
import type { ClientMessage, ServerMessage } from '../wire/types';

// reconnecting: the connection dropped and it tries again by itself; disconnected: those tries failed too, replaced: the
// user opened games in two other tabs or windows (a user has two connections), idle: he didn't use the page for long; each
// stays down until the page connects again. left, removed and banned: the user is out of the game; canceled: the host
// canceled the lobby; abandoned: its players abandoned the game, or its user the sandbox, which deleted it; deleted: the
// server deleted the game
export type ConnectionState =
  | 'connecting'
  | 'open'
  | 'reconnecting'
  | 'disconnected'
  | 'replaced'
  | 'idle'
  | 'closed'
  | 'left'
  | 'removed'
  | 'banned'
  | 'canceled'
  | 'abandoned'
  | 'deleted';

// a connection that is down until the user connects again
export type DownState = 'disconnected' | 'replaced' | 'idle';

export function isDown(state: ConnectionState): state is DownState {
  return state === 'disconnected' || state === 'replaced' || state === 'idle';
}

export interface SocketLike {
  readyState: number;
  onopen: ((event: Event) => void) | null;
  onclose: ((event: CloseEvent) => void) | null;
  onmessage: ((event: MessageEvent) => void) | null;
  send(data: string): void;
  close(code?: number, reason?: string): void;
}

export interface GameSocketOptions {
  createSocket?: (url: string) => SocketLike;
  setTimer?: (callback: () => void, delay: number) => unknown;
  clearTimer?: (timer: unknown) => void;
  // the heartbeat: a ping this often, and a connection that heard nothing for this long is given up
  pingEvery?: number;
  deadAfter?: number;
  // the waits before each try to connect again after a drop, as many as it tries; and how long a try has to open
  retryAfter?: readonly number[];
  openWithin?: number;
  now?: () => number;
  // the build the handshake names (pageBuild by default), and how the page reloads once the server serves another one
  build?: string | null;
  reload?: () => void;
  // calls back whenever the user uses the page, until the returned function stops it
  watchActivity?: (onActive: () => void) => () => void;
}

// what tells the server that the user is there: a connection whose user doesn't use the page for long is closed
const ACTIVITY = ['pointerdown', 'pointermove', 'keydown', 'wheel'] as const;

function watchPage(onActive: () => void): () => void {
  ACTIVITY.forEach((type) => window.addEventListener(type, onActive, { passive: true }));
  return () => ACTIVITY.forEach((type) => window.removeEventListener(type, onActive));
}

const OPEN = 1;
// a dropped connection tries again 3 times, a little later each time, before it stays down
export const RETRY_AFTER: readonly number[] = [1_000, 3_000, 6_000];
// how long a try has
export const OPEN_WITHIN = 10_000;
// the server can't open the game (e.g. saved by another version), and said why in a rejection before closing
const REFUSED = 1008;
// the user's seat changed, or the game started: the next connection gets the viewer of his seat, at once
const SEAT_CHANGED = 4001;
// the server serves another build than the page's, e.g. after a redeploy: the page reloads to get it
const NEW_BUILD = 4002;
// the user is out of the game: he left as an observer, the host removed or banned him or canceled the lobby, or the
// game is gone: abandoned, or deleted by the server (a lobby that didn't start, a game nobody plays)
const OUT: Partial<Record<number, ConnectionState>> = {
  4003: 'left',
  4004: 'removed',
  4005: 'banned',
  4006: 'canceled',
  4007: 'deleted',
  4010: 'abandoned',
};
// down until the user connects again: he opened a game elsewhere, or didn't use the page for long
const DOWN: Partial<Record<number, ConnectionState>> = { 4008: 'replaced', 4009: 'idle' };

/**
 * The web socket of one game's tab, from its lobby on. On a new connection the server sends the game, the whole log and
 * the room (in a lobby, only the room), so nothing is lost. A connection that drops tries again by itself a few times
 * (reconnecting), and then stays down: the page says so, and connect() opens it again when the user asks. One the
 * server closed for another tab or for a user who is away stays down at once. It opens again at once when the server
 * closed it to give the user the viewer of his new seat, or of the game that just started. A
 * connection to a server that serves another build than the page's, e.g. once the app is redeployed, reloads the page.
 * Messages sent while it is down are dropped: the caller sends again with the token of the latest game. A game the
 * server refuses, or one the user is out of, isn't tried again. It pings while open, so the server knows the page is
 * there, and a connection that hears nothing back for long has lost its network: it is given up. A ping says whether
 * the user used the page since the last one: the server closes the connection of a user who is away.
 */
export class GameSocket {
  private socket: SocketLike | null = null;
  private timer: unknown = null;
  private closed = false;
  private readonly createSocket: (url: string) => SocketLike;
  private readonly setTimer: (callback: () => void, delay: number) => unknown;
  private readonly clearTimer: (timer: unknown) => void;
  private readonly pingEvery: number;
  private readonly deadAfter: number;
  private readonly retryAfter: readonly number[];
  private readonly openWithin: number;
  private readonly now: () => number;
  // the next ping, or while the socket opens, the end of the time it has for that
  private heartbeat: unknown = null;
  // the tries since the connection dropped
  private retries = 0;
  private heardAt = 0;
  private build: string | null;
  private readonly reload: () => void;
  private readonly watchActivity: (onActive: () => void) => () => void;
  private stopWatching: (() => void) | null = null;
  private active = false;

  constructor(
    private readonly gameId: string,
    private readonly onMessage: (message: ServerMessage) => void,
    private readonly onState: (state: ConnectionState) => void,
    options: GameSocketOptions = {},
  ) {
    this.createSocket = options.createSocket ?? ((url) => new WebSocket(url));
    this.setTimer = options.setTimer ?? ((callback, delay) => setTimeout(callback, delay));
    this.clearTimer = options.clearTimer ?? ((timer) => clearTimeout(timer as ReturnType<typeof setTimeout>));
    this.pingEvery = options.pingEvery ?? 20_000;
    this.deadAfter = options.deadAfter ?? 50_000;
    this.retryAfter = options.retryAfter ?? RETRY_AFTER;
    this.openWithin = options.openWithin ?? OPEN_WITHIN;
    this.now = options.now ?? (() => Date.now());
    this.build = options.build === undefined ? pageBuild() : options.build;
    this.reload = options.reload ?? (() => window.location.reload());
    this.watchActivity = options.watchActivity ?? watchPage;
  }

  static url(gameId: string, build: string | null = null): string {
    const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
    const query = new URLSearchParams();
    // a tab with a dev user of its own names him: a handshake sends no header
    const devUser = tabUser();
    if (devUser) {
      query.set('devUser', devUser);
    }
    if (build) {
      query.set('build', build);
    }
    const search = query.toString();
    return `${protocol}//${window.location.host}/ws/games/${gameId}${search ? `?${search}` : ''}`;
  }

  // Opens the connection, or opens it again once it dropped.
  connect(): void {
    if (this.socket !== null || this.timer !== null) {
      return;
    }
    this.closed = false;
    this.retries = 0;
    this.stopWatching ??= this.watchActivity(() => {
      this.active = true;
    });
    this.open();
  }

  send(message: ClientMessage): boolean {
    if (this.socket?.readyState !== OPEN) {
      return false;
    }
    this.socket.send(JSON.stringify(message));
    return true;
  }

  close(): void {
    this.socket?.close(1000, 'Left the table');
    this.stop('closed');
  }

  private open(state: 'connecting' | 'reconnecting' = 'connecting'): void {
    this.onState(state);
    const socket = this.createSocket(GameSocket.url(this.gameId, this.build));
    this.socket = socket;
    // a try that doesn't open in time is given up, without waiting for the browser to give up on it
    this.heartbeat = this.setTimer(() => {
      this.heartbeat = null;
      if (!this.closed && this.socket === socket && socket.readyState !== OPEN) {
        this.giveUp(socket, 'Timed out');
      }
    }, this.openWithin);
    socket.onopen = () => {
      this.stopHeartbeat();
      this.heardAt = this.now();
      this.retries = 0;
      this.onState('open');
      this.beat(socket);
    };
    socket.onmessage = (event) => {
      this.heardAt = this.now();
      const message = withEmptyValues(JSON.parse(String(event.data)) as ServerMessage);
      if (message.type !== 'pong') {
        this.onMessage(message);
      }
    };
    socket.onclose = (event) => {
      if (this.closed || this.socket !== socket) {
        return;
      }
      this.stopHeartbeat();
      this.socket = null;
      if (event.code === NEW_BUILD && this.build !== null && mayReloadFrom(this.build)) {
        this.closed = true;
        this.reload();
        return;
      }
      if (event.code === NEW_BUILD) {
        // the reload brought this build again: it plays on as it is
        this.build = null;
        this.reopen();
        return;
      }
      if (event.code === SEAT_CHANGED) {
        this.reopen();
        return;
      }
      const state = event.code === REFUSED ? 'closed' : (OUT[event.code] ?? DOWN[event.code]);
      if (state) {
        this.stop(state);
      } else {
        this.dropped();
      }
    };
  }

  // the connection dropped: it tries again after a while, until it has tried enough
  private dropped(): void {
    if (this.retries >= this.retryAfter.length) {
      this.stop('disconnected');
      return;
    }
    const wait = this.retryAfter[this.retries];
    this.retries += 1;
    this.onState('reconnecting');
    this.timer = this.setTimer(() => {
      this.timer = null;
      if (!this.closed) {
        this.open('reconnecting');
      }
    }, wait);
  }

  // closes a socket that has lost its network, as a drop
  private giveUp(socket: SocketLike, reason: string): void {
    socket.onclose = null;
    socket.close(4000, reason);
    this.stopHeartbeat();
    this.socket = null;
    this.dropped();
  }

  // the server closed the connection for another one to open at once
  private reopen(): void {
    this.onState('connecting');
    this.timer = this.setTimer(() => {
      this.timer = null;
      if (!this.closed) {
        this.open();
      }
    }, 0);
  }

  private stop(state: ConnectionState): void {
    this.closed = true;
    this.stopHeartbeat();
    if (this.timer !== null) {
      this.clearTimer(this.timer);
      this.timer = null;
    }
    this.socket = null;
    this.stopWatching?.();
    this.stopWatching = null;
    this.onState(state);
  }

  // A ping while the socket is open; one that heard nothing for too long is given up, without waiting for its close.
  private beat(socket: SocketLike): void {
    this.heartbeat = this.setTimer(() => {
      this.heartbeat = null;
      if (this.closed || this.socket !== socket) {
        return;
      }
      if (this.now() - this.heardAt > this.deadAfter) {
        this.giveUp(socket, 'Silent');
        return;
      }
      if (socket.readyState === OPEN) {
        socket.send(JSON.stringify({ type: 'ping', active: this.active } satisfies ClientMessage));
        this.active = false;
      }
      this.beat(socket);
    }, this.pingEvery);
  }

  private stopHeartbeat(): void {
    if (this.heartbeat !== null) {
      this.clearTimer(this.heartbeat);
      this.heartbeat = null;
    }
  }
}
