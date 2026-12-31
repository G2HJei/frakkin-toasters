import { act, fireEvent, render, screen, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { useChatStore } from '../../live/chatStore';
import { useGameStore } from '../../live/gameStore';
import type { ChatLine, Fact, GameProjection, LogEntry, PlayerProjection, SkillCard } from '../../wire/types';
import { idlePlayback, usePlayback } from '../playback';
import { Table, tableContext } from '../tableContext';
import { useBotLines } from './botLines';
import { ChatPanel } from './ChatPanel';
import { lineText, type TalkLine } from './lines';
import { QuickLinesDialog } from './QuickLines';
import { questionsNow, repliesTo } from './replies';
import { TableTalkProvider } from './tableTalk';

const ME = {
  number: 1,
  character: 'SAUL_TIGH',
  skillCards: { count: 3, cards: ['EXECUTIVE_ORDER', 'JURY_RIGGED', 'STRATEGIC_PLANNING'].map((type) => ({ type, value: 2 }) as SkillCard) },
} as unknown as PlayerProjection;
const PLAYERS = [
  ME,
  { number: 2, character: 'LAURA_ROSLIN' },
  { number: 3, character: 'KARA_STARBUCK_THRACE' },
  { number: 4, character: 'TORY_FOSTER', revealedCylon: true },
  { number: 5, character: 'LEOBEN_CONOY' },
  { number: 6, character: 'LOUIS_HOSHI' },
] as unknown as PlayerProjection[];
const CHECK = { result: null, strength: null, colors: ['POLITICS'], playedBeforeRevealed: false };

function game(step: string, currentPlayer: number, skillCheck: object | null = null, me: object = ME): GameProjection {
  return {
    viewer: { kind: 'PlayerViewer', playerNumber: 1 },
    turn: { step, actingPlayer: currentPlayer, currentPlayer },
    players: [me, ...PLAYERS.slice(1)],
    skillCheck,
  } as unknown as GameProjection;
}

const entry = (event: string, actor: number, ...facts: object[]) =>
  ({ kind: 'ScopeLog', event, actor, facts: facts.map((fact) => ({ kind: 'Shown', fact: fact as Fact, revealed: null })) }) as unknown as LogEntry;
const TURN = entry('TurnEvent', 1, { kind: 'GameFact.TurnStarted' });
const CRISIS = entry('CrisisEvent', 1, { kind: 'GameFact.CrisisCardPlayed', card: 'ADMIRAL_GRILLED' });
const STARTS = entry('StartEvent', 1, { kind: 'SkillCheckFact.SkillCheckStarted' });
const INTO = entry('PlayCardsIntoSkillCheckEvent', 1);

let id = 0;
const says = (playerNumber: number, line: TalkLine, after: number | null = 1): ChatLine =>
  ({ id: ++id, userId: `u${playerNumber}`, playerNumber, text: lineText(line), at: '2026-12-30T12:00:00Z', admin: false, bot: playerNumber !== 1, understood: true, seatChange: null, after });

const replies = (shown: GameProjection, log: LogEntry[], messages: ChatLine[], me: PlayerProjection = ME) =>
  messages.map((line) => (repliesTo(shown, me, log, messages).get(line.id) ?? []).map(lineText));

const ORDER: TalkLine = { template: 'ORDER_ESCORT' };
const GIVE_ROSLIN = "I'll give Laura Roslin an Executive Order";
const GIVE_KARA = 'I\'ll give Kara "Starbuck" Thrace an Executive Order';
const NO_ORDER = "I won't give an Executive Order";

describe('repliesTo', () => {
  it('gives the order a bot asks for in his own turn, and refuses all of them under the last', () => {
    const asks = [says(2, ORDER), says(3, { template: 'ORDER_USE_LOCATION', location: 'COMMAND' })];

    expect(replies(game('MOVEMENT', 1), [TURN], asks)).toEqual([[GIVE_ROSLIN], [GIVE_KARA, NO_ORDER]]);
    expect(replies(game('ACTION', 2), [TURN], asks)).toEqual([[], []]);
    expect(replies(game('CRISIS', 1), [TURN], asks)).toEqual([[], []]);
    const withoutCard = { ...ME, skillCards: { count: 0, cards: [] } } as unknown as PlayerProjection;
    expect(replies(game('ACTION', 1, null, withoutCard), [TURN], asks, withoutCard)).toEqual([[], []]);
  });

  it('has no more to say of the order once he told anybody', () => {
    const asks = [says(2, ORDER), says(3, ORDER)];

    expect(replies(game('ACTION', 1), [TURN], [...asks, says(1, { template: 'GIVE_ORDER', character: 'LAURA_ROSLIN' })])).toEqual([[], [], []]);
    expect(replies(game('ACTION', 1), [TURN], [...asks, says(1, { template: 'WONT_GIVE_ORDER' })])).toEqual([[], [], []]);
  });

  it('plays the card a bot asks for where he holds it and nobody offered one since', () => {
    const solo = says(2, { template: 'SOLO_WITH', card: 'JURY_RIGGED' });
    const ask = says(3, { template: 'ASK_PLAY', card: 'JURY_RIGGED' });
    const other = says(3, { template: 'ASK_PLAY', card: 'SCIENTIFIC_RESEARCH' });
    const check = game('CRISIS', 2, CHECK);

    expect(replies(check, [TURN, CRISIS, STARTS], [solo, other, ask])).toEqual([[], [], ["I'll play Jury Rigged"]]);
    expect(replies(check, [TURN, CRISIS, STARTS], [solo, says(2, { template: 'OFFER', card: 'JURY_RIGGED' })])).toEqual([[], []]);
    expect(replies(game('CRISIS', 2), [TURN, CRISIS], [solo])).toEqual([["I'll play Jury Rigged"]]);
    // the cards before the check are down
    expect(replies(game('CRISIS', 2, { ...CHECK, playedBeforeRevealed: true }), [TURN, CRISIS, STARTS], [solo])).toEqual([[]]);
  });

  it("plays Strategic Planning on a bot's roll in its turn", () => {
    const roll = says(2, { template: 'ROLL' });

    expect(replies(game('ACTION', 2), [TURN], [roll])).toEqual([["I'll play Strategic Planning"]]);
    expect(replies(game('CRISIS', 2), [TURN], [roll])).toEqual([[]]);
  });

  it('answers who accuses or suspects him, once', () => {
    const accused = says(2, { template: 'CYLON', character: 'SAUL_TIGH' });
    const suspected = says(3, { template: 'SUSPECT', character: 'SAUL_TIGH' });
    const another = says(3, { template: 'CYLON', character: 'LAURA_ROSLIN' });

    expect(replies(game('ACTION', 2), [TURN], [accused, another])).toEqual([["I'm human", 'Laura Roslin is a Cylon'], []]);
    expect(replies(game('ACTION', 2), [TURN], [accused, suspected])).toEqual([['Laura Roslin is a Cylon'], ["I'm human", 'Kara "Starbuck" Thrace is a Cylon']]);
    expect(replies(game('ACTION', 2), [TURN], [accused, says(1, { template: 'DENIAL' }), { ...suspected, id: ++id }])).toEqual([[], [], ["I'm human", 'Kara "Starbuck" Thrace is a Cylon']]);
  });

  it('answers an accusation of an earlier turn', () => {
    const accused = says(2, { template: 'CYLON', character: 'SAUL_TIGH' }, 1);
    const denied = says(1, { template: 'DENIAL' }, 1);

    expect(replies(game('ACTION', 2), [TURN, TURN, TURN], [accused])).toEqual([["I'm human", 'Laura Roslin is a Cylon']]);
    expect(replies(game('ACTION', 2), [TURN, TURN, TURN], [accused, denied])).toEqual([[], []]);
  });

  it('has the order of a new turn open again', () => {
    const before = says(1, { template: 'WONT_GIVE_ORDER' }, 1);

    expect(replies(game('ACTION', 1), [TURN, TURN, TURN], [before, says(2, ORDER, 3)])).toEqual([[], [GIVE_ROSLIN, NO_ORDER]]);
  });

  it('disagrees with saving the cards until his own are in', () => {
    const save = says(2, { template: 'SAVE_CANT_PASS' });
    const check = game('CRISIS', 2, CHECK);

    expect(replies(check, [TURN, CRISIS, STARTS], [save])).toEqual([['We can pass this']]);
    expect(replies(check, [TURN, CRISIS, STARTS], [save, says(1, { template: 'CAN_PASS' })])).toEqual([[], []]);
    expect(replies(check, [TURN, CRISIS, STARTS, INTO], [save])).toEqual([[]]);
  });

  it("answers neither people, revealed Cylons and Cylon Leaders, nor what came before the turn or lost its place", () => {
    const person = { ...says(2, ORDER), bot: false };
    const older = says(2, ORDER, 1);
    const undone = says(2, ORDER, null);

    expect(replies(game('ACTION', 1), [TURN], [person, says(4, ORDER), says(5, ORDER), undone])).toEqual([[], [], [], []]);
    expect(replies(game('ACTION', 1), [TURN, TURN, TURN], [older])).toEqual([[]]);
    expect(replies(game('ACTION', 2), [TURN, TURN, TURN], [says(2, { template: 'ROLL' }, 1)])).toEqual([[]]);
  });
});

describe('questionsNow', () => {
  it('asks about a skill check only while it can be helped', () => {
    expect(questionsNow(game('ACTION', 1))).toEqual(['SUSPECT']);
    expect(questionsNow(game('CRISIS', 1, CHECK))).toEqual(['ADD', 'SAVE', 'PLAY', 'SUSPECT']);
    expect(questionsNow(game('CRISIS', 1, { ...CHECK, playedBeforeRevealed: true }))).toEqual(['ADD', 'SAVE', 'SUSPECT']);
    expect(questionsNow(game('CRISIS', 1, { ...CHECK, strength: 9, result: 'PASS' }))).toEqual(['SUSPECT']);
  });
});

describe('talking to the bots', () => {
  beforeEach(() => {
    vi.useFakeTimers();
    useChatStore.getState().reset();
    usePlayback.setState(idlePlayback);
    useBotLines.getState().set('SHOWN');
    useGameStore.setState({ log: [TURN] });
  });

  afterEach(() => vi.useRealTimers());

  const BOTS = { 2: 'bot', 3: 'bot', 4: 'bot', 5: 'bot', 6: 'online' } as const;

  function renderChat(shown: GameProjection, seats: Partial<Record<number, 'bot' | 'online'>> = BOTS) {
    const send = vi.fn(() => true);
    render(
      <Table.Provider value={tableContext(shown, false, null, {}, seats)}>
        <TableTalkProvider writes send={send}>
          <ChatPanel head={null} writes myId="u1" send={send} />
          <QuickLinesDialog />
        </TableTalkProvider>
      </Table.Provider>,
    );
    return send;
  }

  // the bots' show after a moment
  const arrives = (...messages: ChatLine[]) => {
    act(() => messages.forEach((message) => useChatStore.getState().receive({ type: 'chat', message })));
    act(() => {
      vi.advanceTimersByTime(5000);
    });
  };
  const answers = () => screen.queryByRole('group', { name: 'your answers' });

  it('answers under the line with one click', () => {
    const send = renderChat(game('ACTION', 1));
    arrives(says(2, ORDER));

    fireEvent.click(within(answers()!).getByRole('button', { name: GIVE_ROSLIN }));

    expect(send).toHaveBeenCalledExactlyOnceWith(GIVE_ROSLIN);
    expect(answers()).toBeNull();
  });

  it('keeps the answers while the server takes none', () => {
    const send = renderChat(game('ACTION', 1));
    send.mockReturnValue(false);
    arrives(says(2, ORDER));

    fireEvent.click(within(answers()!).getByRole('button', { name: NO_ORDER }));

    expect(answers()).toBeInTheDocument();
  });

  it('marks the lines the bots understand, whoever said them', () => {
    renderChat(game('ACTION', 2));
    arrives(says(1, { template: 'DENIAL' }), { ...says(1, { template: 'DENIAL' }), text: 'Good hunting', understood: false }, says(2, { template: 'SUSPECT_NOBODY' }));

    const marked = screen.getAllByRole('img', { name: 'The bots understand this line' }).map((mark) => mark.parentElement?.textContent);
    expect(marked).toEqual(["I'm human", 'I suspect nobody']);
  });

  it('tells what a mark or a button is for as the mouse comes, and on a tap only what does nothing else', () => {
    renderChat(game('ACTION', 2));
    arrives(says(1, { template: 'DENIAL' }));
    const mark = screen.getByRole('img', { name: 'The bots understand this line' });
    const lines = screen.getByRole('button', { name: 'Quick lines' });
    const tip = () => screen.queryByRole('tooltip', { hidden: true })?.textContent ?? null;
    // jsdom's pointer events have no pointerType; React takes its enter and leave from over and out
    const pointer = (type: string, pointerType: string, element: Element) => {
      const event = new MouseEvent(type, { bubbles: true });
      Object.defineProperty(event, 'pointerType', { value: pointerType });
      fireEvent(element, event);
    };

    pointer('pointerover', 'mouse', lines);
    expect(tip()).toContain('The bots understand them');
    pointer('pointerout', 'mouse', lines);
    expect(tip()).toBeNull();

    const tap = (element: Element) => ['pointerover', 'pointerup', 'pointerout'].forEach((type) => pointer(type, 'touch', element));
    tap(lines);
    expect(tip()).toBeNull();
    tap(mark);
    expect(tip()).toBe('The bots understand this line');
  });

  const open = () => fireEvent.click(screen.getByRole('button', { name: 'Quick lines' }));
  const asking = () => within(screen.getByRole('group', { name: 'ask the bots' }));
  const whom = () => within(asking().getByRole('radiogroup', { name: 'whom to ask' })).getAllByRole('radio').map((option) => option.parentElement?.textContent);
  const questions = () => within(asking().getByRole('group', { name: 'questions' })).getAllByRole('radio').map((question) => question.getAttribute('aria-label'));

  it('asks everyone, or the bot he picks by name', () => {
    const send = renderChat(game('CRISIS', 2, CHECK));
    open();

    expect(whom()).toEqual(['Everyone', 'Roslin', 'Starbuck']);
    expect(asking().getByRole('radio', { name: 'Everyone' })).toBeChecked();
    expect(questions()).toEqual(['Can anyone add more?', 'Should we save our cards?', expect.stringMatching(/^Can somebody play /), 'Who do you suspect?']);

    fireEvent.click(asking().getByRole('radio', { name: 'Roslin' }));
    fireEvent.change(asking().getByLabelText('the card to ask for'), { target: { value: 'JURY_RIGGED' } });
    expect(questions()).toEqual([
      'Laura Roslin, can you add more?',
      'Laura Roslin, should we save our cards?',
      'Laura Roslin, can you play Jury Rigged?',
      'Laura Roslin, who do you suspect?',
    ]);

    // the one whose card he chose
    expect(asking().getByRole('radio', { name: 'Laura Roslin, can you play Jury Rigged?' })).toBeChecked();
    fireEvent.click(screen.getByRole('button', { name: 'Say it' }));
    expect(send).toHaveBeenCalledExactlyOnceWith('Laura Roslin, can you play Jury Rigged?');
    expect(screen.queryByRole('group', { name: 'ask the bots' })).toBeNull();
  });

  it('names two bots with the same last name in full', () => {
    const tighs = [ME, { number: 2, character: 'ELLEN_TIGH' }, { number: 3, character: 'SAUL_TIGH' }, { number: 6, character: 'LAURA_ROSLIN' }];
    const me = { ...ME, character: 'TOM_ZAREK' };
    renderChat({ ...game('ACTION', 2), players: [me, ...tighs.slice(1)] } as unknown as GameProjection, { 2: 'bot', 3: 'bot', 6: 'bot' });
    open();

    expect(whom()).toEqual(['Everyone', 'Ellen Tigh', 'Saul Tigh', 'Roslin']);
  });

  it('asks a bot from its portrait in the chat', () => {
    renderChat(game('ACTION', 2));
    useGameStore.setState({ log: [entry('SelectEvent', 3, { kind: 'PlayerFact.CharacterSelected', playerNumber: 3, character: 'KARA_STARBUCK_THRACE' }), TURN] });
    arrives({ ...says(3, { template: 'SUSPECT_NOBODY' }), after: 2 });

    fireEvent.click(screen.getByRole('button', { name: 'Ask Kara "Starbuck" Thrace' }));

    expect(questions()).toEqual(['Kara "Starbuck" Thrace, who do you suspect?']);
    expect(asking().getByRole('radio', { name: 'Starbuck' })).toBeChecked();
  });

  it('offers no question where no bot answers', () => {
    renderChat(game('ACTION', 2), { 2: 'online', 4: 'bot', 5: 'bot' });
    open();

    expect(screen.getByRole('dialog', { name: 'quick lines' })).toBeVisible();
    expect(screen.queryByRole('group', { name: 'ask the bots' })).toBeNull();
  });
});
