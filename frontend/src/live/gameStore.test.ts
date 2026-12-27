import { beforeEach, describe, expect, it } from 'vitest';
import { GameSocket, type SocketLike } from './GameSocket';
import { chooseMessage, useGameStore } from './gameStore';
import { useSelection } from '../input/selection';
import type { GameProjection, LogEntry, ServerMessage } from '../wire/types';

class FakeSocket implements SocketLike {
  readyState = 0;
  sent: string[] = [];
  onopen: ((event: Event) => void) | null = null;
  onclose: ((event: CloseEvent) => void) | null = null;
  onmessage: ((event: MessageEvent) => void) | null = null;

  constructor(readonly url: string) {}

  send(data: string) {
    this.sent.push(data);
  }

  close() {
    this.readyState = 3;
  }

  open() {
    this.readyState = 1;
    this.onopen?.(new Event('open'));
  }

  receive(message: ServerMessage) {
    this.onmessage?.(new MessageEvent('message', { data: JSON.stringify(message) }));
  }

  drop(code?: number) {
    this.readyState = 3;
    this.onclose?.(new CloseEvent('close', { code }));
  }
}

const game = (step: string) => ({ turn: { step } }) as unknown as GameProjection;
const scope = (scopeId: number) => ({ kind: 'ScopeLog', scopeId, parentId: 0, actor: 1, event: 'NoOpEvent', details: null, facts: [], automatic: false, at: null }) as LogEntry;

describe('the game store, fed by a socket', () => {
  let sockets: FakeSocket[];
  // the pending timers in the order they were set; a cleared one is gone
  let timers: (() => void)[];
  let waits: Map<() => void, number>;
  const waitOf = (timer: () => void) => waits.get(timer);
  let clock: number;
  let socket: GameSocket;
  // the user's use of the page, while the socket watches it
  let use: (() => void) | null;

  beforeEach(() => {
    useGameStore.getState().reset();
    sockets = [];
    timers = [];
    waits = new Map();
    clock = 0;
    use = null;
    socket = new GameSocket(
      'g1',
      (message) => useGameStore.getState().receive(message),
      (state) => useGameStore.getState().setConnection(state),
      {
        createSocket: (url) => {
          const fake = new FakeSocket(url);
          sockets.push(fake);
          return fake;
        },
        setTimer: (callback, delay) => {
          timers.push(callback);
          waits.set(callback, delay);
          return callback;
        },
        clearTimer: (timer) => {
          timers = timers.filter((pending) => pending !== timer);
        },
        pingEvery: 20,
        deadAfter: 50,
        retryAfter: [1, 3, 6],
        openWithin: 10,
        now: () => clock,
        watchActivity: (onActive) => {
          use = onActive;
          return () => {
            use = null;
          };
        },
      },
    );
    socket.connect();
    sockets[0].open();
  });

  it('takes the game, then the log, then the updates in the order they come', () => {
    sockets[0].receive({ type: 'game', token: 't1', game: game('SETUP') });
    sockets[0].receive({ type: 'log', log: { entries: [scope(1), scope(2)] } });
    sockets[0].receive({ type: 'update', update: { entries: [scope(3)] }, interim: [] });
    sockets[0].receive({ type: 'game', token: 't2', game: game('MOVEMENT') });

    const state = useGameStore.getState();
    expect(state.token).toBe('t2');
    expect(state.game?.turn?.step).toBe('MOVEMENT');
    expect(state.log.map((entry) => (entry as { scopeId: number }).scopeId)).toEqual([1, 2, 3]);
    expect(state.connection).toBe('open');
  });

  it('hands the table the log entries that came with each game, whose update comes before it', () => {
    const fresh = () => useGameStore.getState().fresh.map((entry) => (entry as { scopeId: number }).scopeId);
    sockets[0].receive({ type: 'game', token: 't1', game: game('SETUP') });
    sockets[0].receive({ type: 'update', update: { entries: [scope(3)] }, interim: [] });
    sockets[0].receive({ type: 'update', update: { entries: [scope(4)] }, interim: [] });
    expect(fresh()).toEqual([]);

    sockets[0].receive({ type: 'game', token: 't2', game: game('MOVEMENT') });
    expect(fresh()).toEqual([3, 4]);

    sockets[0].receive({ type: 'game', token: 't3', game: game('ACTION') });
    expect(fresh()).toEqual([]);
  });

  it('hands the table the games between the lines with the game that ends them', () => {
    const between = { entry: 0, facts: 1, changed: ['nukes'], game: game('SETUP') };
    sockets[0].receive({ type: 'game', token: 't1', game: game('SETUP') });
    sockets[0].receive({ type: 'update', update: { entries: [scope(3)] }, interim: [between] });
    expect(useGameStore.getState().interim).toEqual([]);

    sockets[0].receive({ type: 'game', token: 't2', game: game('MOVEMENT') });
    expect(useGameStore.getState().interim).toMatchObject([{ entry: 0, facts: 1, changed: ['nukes'] }]);

    sockets[0].receive({ type: 'game', token: 't3', game: game('ACTION') });
    expect(useGameStore.getState().interim).toEqual([]);
  });

  it("keeps the game it has, and what the viewer picked in it, as a host's reveal comes, whose line it hands the table", () => {
    const reveal = { kind: 'WaitRevealedLog', playerNumber: 1, waitedFor: [2], at: null } as LogEntry;
    sockets[0].receive({ type: 'game', token: 't1', game: game('SETUP') });
    const { game: had, version } = useGameStore.getState();
    useSelection.getState().pick({ type: 'kind', kind: 'SacrificeEvent' });

    sockets[0].receive({ type: 'update', update: { entries: [reveal] }, interim: [] });
    sockets[0].receive({ type: 'game', token: 't2', game: game('SETUP') });

    expect(useGameStore.getState()).toMatchObject({ token: 't2', version, fresh: [reveal], log: [reveal] });
    expect(useGameStore.getState().game).toBe(had);
    expect(useSelection.getState().picked).toHaveLength(1);

    sockets[0].receive({ type: 'game', token: 't3', game: game('MOVEMENT') });
    expect(useSelection.getState().picked).toEqual([]);
  });

  it('keeps the game and the picks as time is added, whose line it hands the table, but not with a move', () => {
    const added = { kind: 'TimeAddedLog', playerNumber: null, voted: true, minutes: 30, at: null } as LogEntry;
    sockets[0].receive({ type: 'game', token: 't1', game: game('SETUP') });
    const { game: had, version } = useGameStore.getState();
    useSelection.getState().pick({ type: 'kind', kind: 'SacrificeEvent' });

    sockets[0].receive({ type: 'update', update: { entries: [added] }, interim: [] });
    sockets[0].receive({ type: 'game', token: 't2', game: game('SETUP') });

    expect(useGameStore.getState()).toMatchObject({ token: 't2', version, fresh: [added], log: [added] });
    expect(useGameStore.getState().game).toBe(had);
    expect(useSelection.getState().picked).toHaveLength(1);

    sockets[0].receive({ type: 'update', update: { entries: [added, scope(1)] }, interim: [] });
    sockets[0].receive({ type: 'game', token: 't3', game: game('MOVEMENT') });
    expect(useGameStore.getState().version).toBe(version + 1);
  });

  it('keeps what the viewer picked so far as another player makes his pick, of those who pick at once', () => {
    const picking = (picked: boolean, action = 'PickDrawEvent') =>
      ({
        ...game('ACTION'),
        input: { kind: 'Decide', player: 1, action },
        picks: { action, players: [{ player: 1, picked: false, draws: null, discards: null }, { player: 2, picked, draws: picked ? ['TACTICS'] : null, discards: null }] },
      }) as unknown as GameProjection;
    sockets[0].receive({ type: 'game', token: 't1', game: picking(false) });
    const { asked, version } = useGameStore.getState();
    useSelection.getState().pick({ type: 'kind', kind: 'PickDrawEvent' });

    sockets[0].receive({ type: 'game', token: 't2', game: picking(true) });

    expect(useGameStore.getState()).toMatchObject({ token: 't2', version: version + 1, asked });
    expect(useGameStore.getState().game?.picks?.players?.[1]?.draws).toEqual(['TACTICS']);
    expect(useSelection.getState().picked).toHaveLength(1);

    sockets[0].receive({ type: 'game', token: 't3', game: picking(false, 'PickDiscardEvent') });
    expect(useGameStore.getState().asked).toBe(version + 2);
    expect(useSelection.getState().picked).toEqual([]);
  });

  it('replaces the log when a whole log comes, e.g. after an undo', () => {
    sockets[0].receive({ type: 'log', log: { entries: [scope(1), scope(2), scope(3)] } });
    sockets[0].receive({ type: 'log', log: { entries: [scope(1)] } });

    expect(useGameStore.getState().log).toHaveLength(1);
  });

  it('keeps the entries it had when the whole log goes on from them, as after a reconnect', () => {
    sockets[0].receive({ type: 'log', log: { entries: [scope(1), scope(2)] } });
    const had = useGameStore.getState().log;

    sockets[0].receive({ type: 'log', log: { entries: [scope(1), scope(2), scope(3)] } });
    const log = useGameStore.getState().log;
    expect(log).toHaveLength(3);
    expect(log.slice(0, 2).every((entry, at) => entry === had[at])).toBe(true);

    // another one at the same place: an undo in between
    sockets[0].receive({ type: 'log', log: { entries: [scope(1), scope(4), scope(3)] } });
    expect(useGameStore.getState().log[0]).not.toBe(had[0]);
  });

  it('keeps a rejection until the next game, which a stale command gets right after it', () => {
    sockets[0].receive({ type: 'game', token: 't1', game: game('SETUP') });
    sockets[0].receive({ type: 'rejected', reason: 'INVALID', message: 'Invalid action!' });
    expect(useGameStore.getState().rejected?.message).toBe('Invalid action!');

    sockets[0].receive({ type: 'rejected', reason: 'STALE', message: 'The game has moved on' });
    sockets[0].receive({ type: 'game', token: 't9', game: game('ACTION') });
    expect(useGameStore.getState().rejected).toBeNull();
    expect(useGameStore.getState().token).toBe('t9');
  });

  it('waits from a move sent until its game or its rejection, not for the update that comes before the game', () => {
    sockets[0].receive({ type: 'game', token: 't1', game: game('SETUP') });
    useGameStore.getState().moveSent();
    sockets[0].receive({ type: 'update', update: { entries: [scope(1)] }, interim: [] });
    expect(useGameStore.getState().awaiting).toBe(true);
    sockets[0].receive({ type: 'game', token: 't2', game: game('ACTION') });
    expect(useGameStore.getState().awaiting).toBe(false);

    useGameStore.getState().moveSent();
    sockets[0].receive({ type: 'rejected', reason: 'INVALID', message: 'Invalid action!' });
    expect(useGameStore.getState().awaiting).toBe(false);
  });

  it('sends commands with the token of the latest game', () => {
    sockets[0].receive({ type: 'game', token: 't7', game: game('ACTION') });

    socket.send(chooseMessage(useGameStore.getState().token, 2));

    expect(JSON.parse(sockets[0].sent[0])).toEqual({ type: 'choose', token: 't7', option: 2 });
  });

  it('tries again 3 times, a little later each time, when the connection drops, then stays down until connect opens it again', () => {
    sockets[0].drop(1006);
    expect(useGameStore.getState().connection).toBe('reconnecting');
    expect(socket.send(chooseMessage('t', 0))).toBe(false); // nothing goes out while it is down
    expect(timers.map(waitOf)).toEqual([1]); // the next try, and no heartbeat

    timers.shift()?.();
    expect(sockets).toHaveLength(2);
    expect(useGameStore.getState().connection).toBe('reconnecting');
    sockets[1].drop(1006);
    expect(timers.map(waitOf)).toEqual([3]);
    timers.shift()?.();
    sockets[2].drop(1006);
    expect(timers.map(waitOf)).toEqual([6]);
    timers.shift()?.();
    sockets[3].drop(1006);

    expect(useGameStore.getState().connection).toBe('disconnected');
    expect(timers).toHaveLength(0);
    expect(sockets).toHaveLength(4);

    socket.connect();
    expect(sockets).toHaveLength(5);
    expect(sockets[4].url).toContain('/ws/games/g1');
    sockets[4].open();
    sockets[4].receive({ type: 'game', token: 't3', game: game('CRISIS') });
    sockets[4].receive({ type: 'log', log: { entries: [scope(1)] } });

    expect(useGameStore.getState().connection).toBe('open');
    expect(useGameStore.getState().token).toBe('t3');
    expect(useGameStore.getState().log).toHaveLength(1);
  });

  it('keeps the reason and stops when the server refuses the game, e.g. one saved by another version', () => {
    sockets[0].receive({ type: 'rejected', reason: 'UNAVAILABLE', message: 'The game was saved by another version (format 2)' });
    sockets[0].drop(1008);

    expect(timers).toHaveLength(0); // no reconnect, and no heartbeat
    expect(useGameStore.getState().connection).toBe('closed');
    expect(useGameStore.getState().rejected?.message).toContain('format 2');
  });

  // The server answers a decision itself: its only answer, or the pass of the player's auto-pass toggles, which logs as
  // his own answer without a mark. An option that asks a decision runs nothing before it, so his scope before the intent
  // went out is that answer.
  it("drops an intent once the server answered its player's decision itself", () => {
    const by = (actor: number, automatic = false) => ({ ...scope(4), actor, automatic }) as LogEntry;
    const intent = { player: 1, event: { kind: 'NoOpEvent', playerNumber: 1 }, afterVersion: 1 };
    useGameStore.getState().setIntent(intent);

    sockets[0].receive({ type: 'update', update: { entries: [by(2), by(2, true)] }, interim: [] });
    expect(useGameStore.getState().intent).not.toBeNull();

    sockets[0].receive({ type: 'update', update: { entries: [by(1)] }, interim: [] });
    expect(useGameStore.getState().intent).toBeNull();

    // once it went out, the scope is its own answer
    useGameStore.getState().setIntent({ ...intent, sent: true });
    sockets[0].receive({ type: 'update', update: { entries: [by(1)] }, interim: [] });
    expect(useGameStore.getState().intent).not.toBeNull();
  });

  it('counts its tries anew once a connection opens', () => {
    sockets[0].drop(1006);
    timers.shift()?.();
    sockets[1].open();
    expect(useGameStore.getState().connection).toBe('open');

    sockets[1].drop(1006);

    expect(useGameStore.getState().connection).toBe('reconnecting');
    expect(timers.map(waitOf)).toEqual([1]);
  });

  it('gives up a try that does not open in time, and tries again', () => {
    sockets[0].drop(1006);
    timers.shift()?.();
    expect(timers.map(waitOf)).toEqual([10]);

    timers.shift()?.();

    expect(sockets[1].readyState).toBe(3);
    expect(useGameStore.getState().connection).toBe('reconnecting');
    expect(timers.map(waitOf)).toEqual([3]);
  });

  it('stops reconnecting once closed', () => {
    socket.close();
    sockets[0].drop();

    expect(timers).toHaveLength(0);
    expect(useGameStore.getState().connection).toBe('closed');
  });

  it('stops trying again once closed while it waits', () => {
    sockets[0].drop(1006);
    socket.close();

    expect(timers).toHaveLength(0);
    expect(sockets).toHaveLength(1);
    expect(useGameStore.getState().connection).toBe('closed');
  });

  it('pings while open, and the pong stays with the socket', () => {
    clock = 20;
    timers.shift()?.(); // the heartbeat

    expect(JSON.parse(sockets[0].sent.at(-1) ?? '')).toEqual({ type: 'ping', active: false });
    sockets[0].receive({ type: 'pong' });
    expect(useGameStore.getState().version).toBe(0);
    expect(timers).toHaveLength(1); // the next beat
  });

  it('says in its next ping that the user used the page, once', () => {
    use?.();
    clock = 20;
    timers.shift()?.();
    expect(JSON.parse(sockets[0].sent.at(-1) ?? '')).toEqual({ type: 'ping', active: true });

    sockets[0].receive({ type: 'pong' });
    clock = 40;
    timers.shift()?.();
    expect(JSON.parse(sockets[0].sent.at(-1) ?? '')).toEqual({ type: 'ping', active: false });
  });

  it.each([
    [4008, 'replaced'],
    [4009, 'idle'],
  ])('stays down when the server closes it for another tab or for a user who is away (%i), until connect opens it again', (code, state) => {
    sockets[0].drop(code);

    expect(useGameStore.getState().connection).toBe(state);
    expect(timers).toHaveLength(0);
    expect(use).toBeNull(); // nothing to tell while it is down

    socket.connect();
    expect(sockets).toHaveLength(2);
    expect(use).not.toBeNull();
  });

  it('gives up a connection that heard nothing for too long, and tries again', () => {
    clock = 20;
    timers.shift()?.();
    clock = 60;
    timers.shift()?.();

    expect(sockets[0].readyState).toBe(3);
    expect(useGameStore.getState().connection).toBe('reconnecting');
    expect(timers.map(waitOf)).toEqual([1]);
    expect(sockets).toHaveLength(1);
  });

  it('reconnects at once when the seat changed', () => {
    sockets[0].drop(4001);
    expect(timers).toHaveLength(1);
    socket.connect(); // the one it opens is enough
    expect(sockets).toHaveLength(1);

    timers.shift()?.();

    expect(sockets).toHaveLength(2);
  });

  it.each([
    [4003, 'left'],
    [4004, 'removed'],
    [4005, 'banned'],
    [4006, 'canceled'],
    [4007, 'deleted'],
    [4010, 'abandoned'],
  ])('stays closed and says why once the user is out of the game (%i)', (code, state) => {
    sockets[0].drop(code);

    expect(useGameStore.getState().connection).toBe(state);
    expect(timers).toHaveLength(0);
  });
});

describe('a page of another build than the server serves', () => {
  let sockets: FakeSocket[];
  let timers: (() => void)[];
  let reloads: number;

  // a page of build b1, opening its table
  const page = () => {
    const socket = new GameSocket('g1', () => {}, () => {}, {
      createSocket: (url) => {
        const fake = new FakeSocket(url);
        sockets.push(fake);
        return fake;
      },
      setTimer: (callback) => {
        timers.push(callback);
        return callback;
      },
      clearTimer: (timer) => {
        timers = timers.filter((pending) => pending !== timer);
      },
      build: 'b1',
      reload: () => {
        reloads += 1;
      },
    });
    socket.connect();
    sockets[sockets.length - 1].open();
  };

  beforeEach(() => {
    sockets = [];
    timers = [];
    reloads = 0;
    window.sessionStorage.clear();
  });

  it('names its build and reloads once the server closes for a new one', () => {
    page();
    expect(sockets[0].url).toContain('build=b1');

    sockets[0].drop(4002);

    expect(reloads).toBe(1);
    expect(timers).toHaveLength(0); // no reconnect, and no heartbeat: the page goes
  });

  it('plays on without naming its build when the reload brought the same build again', () => {
    page();
    sockets[0].drop(4002);
    page();

    sockets[1].drop(4002);

    expect(reloads).toBe(1);
    expect(timers).toHaveLength(1);
    timers.shift()?.();
    expect(sockets).toHaveLength(3);
    expect(sockets[2].url).not.toContain('build=');
  });
});
