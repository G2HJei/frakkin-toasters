import { act, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { Glyph } from '../../art/Glyph';
import { useChatStore } from '../../live/chatStore';
import { useGameStore } from '../../live/gameStore';
import type { ChatLine, LogEntry, SkillCard } from '../../wire/types';
import { usePlayback } from '../playback';
import { RevealLayer, useReveal } from '../reveal';
import { LogPanel, type LogPanelProps } from './LogPanel';
import type { CheckStory, LogLine, TurnStory } from './story';

function entry(at: string): LogEntry {
  return { kind: 'ScopeLog', scopeId: 1, parentId: 0, actor: 1, event: 'NoOpEvent', details: null, facts: [], automatic: false, at };
}

const DRAWS = entry('2026-12-07T13:45:00Z');
const MOVES = entry('2026-12-07T13:50:00Z');

function line(key: string, of: LogEntry, words: string): LogLine {
  return { key, entry: of, actor: null, character: null, words: [{ text: words }], source: null, told: [], art: [], automatic: false };
}

const STORY: TurnStory[] = [
  { turn: 1, player: 1, character: null, steps: [{ step: null, at: null, lines: [line('draws', DRAWS, 'Draws 2 cards'), line('moves', MOVES, 'Moves to the Armory')] }] },
];

function message(id: number, at: string, text: string, userId = 'u2'): ChatLine {
  return { id, userId, playerNumber: null, text, at, admin: false, seatChange: null };
}

// what the log shows, top to bottom
function items(): string[] {
  return [...document.querySelectorAll('.lines > li')].map((item) => item.textContent?.trim() ?? '');
}

function renderLog(props: LogPanelProps = {}) {
  const send = vi.fn(() => true);
  render(<LogPanel chat={{ writes: true, send, myId: 'u1' }} {...props} />);
  return send;
}

beforeEach(() => {
  useGameStore.setState({ log: [DRAWS, MOVES] });
  usePlayback.setState({ story: STORY, hidden: new Set<string>(), entering: null });
  useChatStore.getState().reset();
});

describe('LogPanel with the chat in it', () => {
  it('shows each message after the lines recorded before it, and sends from the box under them', () => {
    useChatStore.setState({ messages: [message(1, '2026-12-07T13:40:00Z', 'Good luck'), message(2, '2026-12-07T13:47:00Z', 'Frak')] });
    const send = renderLog();

    expect(items()).toEqual([
      expect.stringContaining('Good luck'),
      expect.stringContaining('Draws 2 cards'),
      expect.stringContaining('Frak'),
      expect.stringContaining('Moves to the Armory'),
    ]);
    const field = screen.getByLabelText('message');
    fireEvent.change(field, { target: { value: 'So say we all' } });
    fireEvent.keyDown(field, { key: 'Enter' });
    expect(send).toHaveBeenCalledWith('So say we all');
  });

  it("shows a writer's messages in a row under his name once, but again after a line of the log", () => {
    useChatStore.setState({
      messages: [message(1, '2026-12-07T13:46:00Z', 'Frak'), message(2, '2026-12-07T13:47:00Z', 'Frak again'), message(3, '2026-12-07T13:51:00Z', 'And again')],
    });
    renderLog();

    const heads = [...document.querySelectorAll('.lines > li.chat-line')].map((item) => item.querySelector('.chat-head') !== null);
    expect(heads).toEqual([true, false, true]);
  });

  it('shows a message said after a line still to come at the end, until the line comes before it', () => {
    usePlayback.setState({ hidden: new Set(['moves']) });
    useChatStore.setState({ messages: [message(1, '2026-12-07T13:51:00Z', 'Nice move')] });
    renderLog();

    expect(items()).toEqual([expect.stringContaining('Draws 2 cards'), expect.stringContaining('Nice move')]);

    act(() => usePlayback.setState({ hidden: new Set<string>() }));
    expect(items()).toEqual([expect.stringContaining('Draws 2 cards'), expect.stringContaining('Moves to the Armory'), expect.stringContaining('Nice move')]);
  });

  it('puts the red line above what someone else said that is new to the viewer, not above his own words', () => {
    useChatStore.setState({ messages: [message(1, '2026-12-07T13:46:00Z', 'Mine', 'u1'), message(2, '2026-12-07T13:47:00Z', 'Theirs')], seen: 0 });
    renderLog({ seenBefore: 1 });

    expect(items()).toEqual([
      expect.stringContaining('Draws 2 cards'),
      expect.stringContaining('Mine'),
      'new',
      expect.stringContaining('Theirs'),
      expect.stringContaining('Moves to the Armory'),
    ]);
  });

  it('puts the red line above the first new line of the log when that comes before what is new in the chat', () => {
    useChatStore.setState({ messages: [message(1, '2026-12-07T13:46:00Z', 'Read already'), message(2, '2026-12-07T13:51:00Z', 'Nice move')], seen: 1 });
    const onSeen = vi.fn();
    renderLog({ seenBefore: 1, onSeen });

    expect(items()).toEqual([
      expect.stringContaining('Draws 2 cards'),
      expect.stringContaining('Read already'),
      'new',
      expect.stringContaining('Moves to the Armory'),
      expect.stringContaining('Nice move'),
    ]);

    fireEvent.click(screen.getByRole('button', { name: 'new' }));
    expect(onSeen).toHaveBeenCalledOnce();
  });

  it('keeps the red line under the last message the viewer has seen, whatever of the log before it is new', () => {
    const messages = [message(1, '2026-12-07T13:47:00Z', 'Frak')];
    useChatStore.setState({ messages, seen: 1 });
    renderLog({ seenBefore: 0 });
    const marked = [expect.stringContaining('Draws 2 cards'), expect.stringContaining('Frak'), 'new', expect.stringContaining('Moves to the Armory')];
    expect(items()).toEqual(marked);

    act(() => useChatStore.setState({ messages: [...messages, message(2, '2026-12-07T13:51:00Z', 'Nice move')] }));
    expect(items()).toEqual([...marked, expect.stringContaining('Nice move')]);

    act(() => useChatStore.setState({ seen: 2 }));
    expect(items()).not.toContain('new');
  });

  it('keeps the red line under the last line of the log the viewer has seen, whatever was said before it', () => {
    useChatStore.setState({ messages: [message(1, '2026-12-07T13:40:00Z', 'Good luck'), message(2, '2026-12-07T13:47:00Z', 'Frak')], seen: 0 });
    renderLog({ seenBefore: 1 });
    expect(items()).toEqual([
      expect.stringContaining('Good luck'),
      expect.stringContaining('Draws 2 cards'),
      'new',
      expect.stringContaining('Frak'),
      expect.stringContaining('Moves to the Armory'),
    ]);
  });

  it('puts the red line above a new message when the viewer has seen the whole log', () => {
    useChatStore.setState({ messages: [message(1, '2026-12-07T13:51:00Z', 'Nice move')], seen: 0 });
    renderLog({ seenBefore: 2 });

    expect(items().slice(-2)).toEqual(['new', expect.stringContaining('Nice move')]);
  });

  it('shows neither the messages nor the box with the chat apart', () => {
    useChatStore.setState({ messages: [message(1, '2026-12-07T13:47:00Z', 'Frak')], seen: 0 });
    render(<LogPanel seenBefore={2} />);

    expect(items()).toEqual([expect.stringContaining('Draws 2 cards'), expect.stringContaining('Moves to the Armory')]);
    expect(screen.queryByLabelText('message')).toBeNull();
  });
});

describe('LogPanel with a skill check', () => {
  const LAUNCH_SCOUT_2 = { type: 'LAUNCH_SCOUT', value: 2 } as unknown as SkillCard;
  const check = (over: boolean): CheckStory => ({
    key: 'check-1',
    title: [{ text: 'Skill check: Crash Landing' }],
    over,
    target: null,
    before: [],
    faceUp: [],
    faceDown: [],
    matching: [LAUNCH_SCOUT_2],
    notMatching: [],
    interrupts: [],
    strength: 2,
    result: 'FAIL',
    outcome: [{ text: 'fails', tone: 'bad' }],
  });
  const story = (over: boolean): TurnStory[] => {
    const of = check(over);
    const inCheck = (key: string, words: string, checkPart?: 'start' | 'effect'): LogLine => ({ ...line(key, DRAWS, words), check: of, checkPart });
    return [
      {
        turn: 1,
        player: 1,
        character: null,
        steps: [
          {
            step: null,
            at: null,
            lines: [
              inCheck('begins', 'The skill check of Crash Landing begins', 'start'),
              inCheck('total', 'The cards total 2'),
              inCheck('fails', 'The skill check fails'),
              inCheck('loses', 'The fleet loses 1 morale', 'effect'),
              inCheck('discarded', 'The skill check cards are discarded'),
              line('moves', MOVES, 'Moves to the Armory'),
            ],
          },
        ],
      },
    ];
  };
  const title = () => screen.getByRole('button', { name: /Skill check: Crash Landing/ });
  const shows = (words: string) => items().some((item) => item === words);
  const renderWithReveal = () =>
    render(
      <>
        <LogPanel />
        <RevealLayer />
      </>,
    );
  // the groups of a row's cards: whose portrait leads them, if any, and how many cards follow
  const groups = (row: Element) =>
    [...row.querySelectorAll('.check-by')].map((group) => [group.querySelector('.check-player img')?.getAttribute('alt') ?? null, group.querySelectorAll('.check-cards > *').length]);
  // the popover a row opens on hover: each section's heading, the portrait that leads it, and its cards
  const hover = (row: Element) => {
    act(() => {
      fireEvent.pointerEnter(row.querySelector('dd')!, { clientX: 10, clientY: 10 });
    });
    return [...document.querySelectorAll('.reveal-pop .reveal-section')].map((section) => [
      section.querySelector('.reveal-section-title')?.textContent ?? '',
      section.querySelector('.reveal-portrait')?.getAttribute('alt') ?? null,
      [...section.querySelectorAll('ol img')].map((image) => image.getAttribute('alt')),
    ]);
  };

  afterEach(() => {
    vi.useRealTimers();
    useReveal.getState().hide();
  });

  it('folds a check that is over into what it came to, and what its result did, and opens to all its lines on a click', () => {
    usePlayback.setState({ story: story(true) });
    render(<LogPanel />);

    expect(title().getAttribute('aria-expanded')).toBe('false');
    expect(screen.getByText('Matching')).toBeTruthy();
    expect(screen.getByText('fails')).toBeTruthy();
    expect(shows('The fleet loses 1 morale')).toBe(true);
    expect(shows('The cards total 2')).toBe(false);

    fireEvent.click(title());
    expect(title().getAttribute('aria-expanded')).toBe('true');
    expect(screen.queryByText('Matching')).toBeNull();
    expect(['The cards total 2', 'The skill check fails', 'The fleet loses 1 morale', 'The skill check cards are discarded'].every(shows)).toBe(true);
    // its title says it begins
    expect(shows('The skill check of Crash Landing begins')).toBe(false);

    fireEvent.click(title());
    expect(title().getAttribute('aria-expanded')).toBe('false');
    expect(shows('Moves to the Armory')).toBe(true);
  });

  it('names in its piles who put a card in face up, after the cards nobody played, and shows a pile whole on hover', () => {
    const destiny = { type: 'EXECUTIVE_ORDER', value: 1 } as unknown as SkillCard;
    const [turn] = story(true);
    const faceUp: CheckStory = { ...check(true), faceUp: [{ player: 3, character: 'LAURA_ROSLIN', cards: [LAUNCH_SCOUT_2] }], matching: [LAUNCH_SCOUT_2, destiny] };
    const lines = turn.steps[0].lines.map((one) => (one.check ? { ...one, check: faceUp } : one));
    usePlayback.setState({ story: [{ ...turn, steps: [{ ...turn.steps[0], lines }] }] });
    renderWithReveal();

    expect(screen.queryByText('Face up')).toBeNull();
    const row = document.querySelector('.check-overview .matching')!;
    expect(groups(row)).toEqual([
      [null, 1],
      ['Laura Roslin', 1],
    ]);
    // the popover names him, not a tooltip of his portrait
    expect(row.querySelector('.check-player')?.getAttribute('title')).toBeNull();
    expect(hover(row)).toEqual([
      ['Put in face down · 1', null, ['Executive Order 1']],
      ['Laura Roslin · 1', 'Laura Roslin', ['Launch Scout 2']],
    ]);
  });

  it('shows a pile nobody is known to have put a card in face up whole on hover, without headings', () => {
    const destiny = { type: 'EXECUTIVE_ORDER', value: 1 } as unknown as SkillCard;
    const [turn] = story(true);
    const lines = turn.steps[0].lines.map((one) => (one.check ? { ...one, check: { ...check(true), matching: [LAUNCH_SCOUT_2, destiny] } } : one));
    usePlayback.setState({ story: [{ ...turn, steps: [{ ...turn.steps[0], lines }] }] });
    renderWithReveal();

    expect(hover(document.querySelector('.check-overview .matching')!)).toEqual([['', null, ['Launch Scout 2', 'Executive Order 1']]]);
  });

  it('shows the cards played before it and the interrupts together on hover, by player', () => {
    const strategic = { type: 'STRATEGIC_PLANNING', value: 4 } as unknown as SkillCard;
    const [turn] = story(true);
    const played: CheckStory = {
      ...check(true),
      before: [{ player: 2, character: 'WILLIAM_ADAMA', cards: [LAUNCH_SCOUT_2] }],
      interrupts: [{ player: 3, character: 'LAURA_ROSLIN', cards: [strategic] }],
    };
    const lines = turn.steps[0].lines.map((one) => (one.check ? { ...one, check: played } : one));
    usePlayback.setState({ story: [{ ...turn, steps: [{ ...turn.steps[0], lines }] }] });
    renderWithReveal();

    const row = (name: string) => screen.getByText(name, { selector: 'dt' }).parentElement!;
    expect(hover(row('Played before'))).toEqual([['William Adama · 1', 'William Adama', ['Launch Scout 2']]]);
    expect(hover(row('Interrupts'))).toEqual([['Laura Roslin · 1', 'Laura Roslin', ['Strategic Planning 4']]]);
  });

  it('counts who put how many cards in face down, the Destiny cards first, apart from the piles, and shows the backs by player on hover', () => {
    const [turn] = story(true);
    const faceDown: CheckStory = {
      ...check(true),
      faceDown: [
        { player: null, character: null, count: 2 },
        { player: 2, character: 'LAURA_ROSLIN', count: 1 },
        { player: 3, character: 'WILLIAM_ADAMA', count: 2 },
      ],
    };
    const lines = turn.steps[0].lines.map((one) => (one.check ? { ...one, check: faceDown } : one));
    usePlayback.setState({ story: [{ ...turn, steps: [{ ...turn.steps[0], lines }] }] });
    renderWithReveal();

    const rows = [...document.querySelectorAll('.check-overview > *')].map((row) => row.className);
    expect(rows.slice(0, 3)).toEqual(['face-down', 'piles-rule', 'matching']);
    const row = document.querySelector('.check-overview .face-down')!;
    const counted = [...row.querySelectorAll('.check-by')];
    expect(counted.map((group) => [group.querySelector('.check-player img')?.getAttribute('alt') ?? null, group.querySelector('.check-cards')?.getAttribute('aria-label')])).toEqual([
      [null, '2 Skill Cards'],
      ['Laura Roslin', '1 Skill Card'],
      ['William Adama', '2 Skill Cards'],
    ]);
    expect(hover(row)).toEqual([
      ['Destiny · 2', null, ['Skill Card', 'Skill Card']],
      ['Laura Roslin · 1', 'Laura Roslin', ['Skill Card']],
      ['William Adama · 2', 'William Adama', ['Skill Card', 'Skill Card']],
    ]);
  });

  it("shows the shuffle's piles as the overview's rows, who put a card in face up after the cards nobody played", () => {
    const destiny = { type: 'EXECUTIVE_ORDER', value: 1 } as unknown as SkillCard;
    const redTape = { type: 'RED_TAPE', value: 0 } as unknown as SkillCard;
    const shuffle: LogLine = {
      ...line('shuffle', DRAWS, ''),
      words: [],
      piles: [
        { matching: true, cards: [{ player: null, character: null, cards: [destiny] }, { player: 3, character: 'LAURA_ROSLIN', cards: [LAUNCH_SCOUT_2] }] },
        { matching: false, cards: [{ player: null, character: null, cards: [redTape] }] },
      ],
    };
    usePlayback.setState({ story: [{ turn: 1, player: 1, character: null, steps: [{ step: null, at: null, lines: [shuffle] }] }] });
    renderWithReveal();

    const rows = [...document.querySelectorAll('.lines > li.piles .check-overview > div')];
    expect(rows.map((row) => [row.className, row.querySelector('dt')?.textContent])).toEqual([
      ['matching', 'Matching'],
      ['not-matching', 'Not matching'],
    ]);
    expect(groups(rows[0])).toEqual([
      [null, 1],
      ['Laura Roslin', 1],
    ]);
    expect(hover(rows[0])).toEqual([
      ['Put in face down · 1', null, ['Executive Order 1']],
      ['Laura Roslin · 1', 'Laura Roslin', ['Launch Scout 2']],
    ]);
  });

  it('keeps a check under way open, and it cannot be closed', () => {
    usePlayback.setState({ story: story(false) });
    render(<LogPanel />);

    expect(title().getAttribute('aria-expanded')).toBe('true');
    expect((title() as HTMLButtonElement).disabled).toBe(true);
    expect(shows('The cards total 2')).toBe(true);
  });

  it('folds a check on its own once its last line has come in', () => {
    vi.useFakeTimers();
    usePlayback.setState({ story: story(true), hidden: new Set(['discarded', 'moves']) });
    render(<LogPanel />);
    expect(title().getAttribute('aria-expanded')).toBe('true');

    act(() => usePlayback.setState({ hidden: new Set(['moves']), entering: 'discarded' }));
    expect(shows('The skill check cards are discarded')).toBe(true);
    expect(title().getAttribute('aria-expanded')).toBe('true');

    act(() => void vi.advanceTimersByTime(2000));
    expect(title().getAttribute('aria-expanded')).toBe('false');
    expect(screen.getByText('Matching')).toBeTruthy();
  });
});

describe('LogPanel leading each line', () => {
  it("leads a player's line with his portrait, the game's with an empty token as wide and the host's undo, reveal and added time with their glyphs, in a seat or not", () => {
    const undo = { kind: 'UndoLog', playerNumber: null, at: '2026-12-07T13:55:00Z' } as unknown as LogEntry;
    const seatedUndo = { kind: 'UndoLog', playerNumber: 1, at: '2026-12-07T13:56:00Z' } as unknown as LogEntry;
    const reveal = { kind: 'WaitRevealedLog', playerNumber: 1, waitedFor: [2], at: '2026-12-07T13:57:00Z' } as unknown as LogEntry;
    const added = (playerNumber: number | null, voted: boolean) =>
      ({ kind: 'TimeAddedLog', playerNumber, voted, minutes: 30, at: '2026-12-07T13:58:00Z' }) as unknown as LogEntry;
    const lines = [
      { ...line('moves', MOVES, 'moves to the Armory'), actor: 1, character: 'WILLIAM_ADAMA' },
      line('morale', DRAWS, 'The fleet loses 1 morale'),
      line('undo', undo, 'Host used undo to rollback the game'),
      { ...line('seated-undo', seatedUndo, 'used undo to rollback the game'), actor: 1, character: 'WILLIAM_ADAMA', namedAs: 'Host' },
      { ...line('reveal', reveal, 'revealed that the game waits for Laura Roslin'), actor: 1, character: 'WILLIAM_ADAMA', namedAs: 'Host' },
      { ...line('time', added(1, false), "added 30 minutes to everyone's time"), actor: 1, character: 'WILLIAM_ADAMA', namedAs: 'Host' },
      line('voted-time', added(null, true), "The players voted to add 30 minutes to everyone's time"),
    ];
    usePlayback.setState({ story: [{ turn: 1, player: 1, character: 'WILLIAM_ADAMA', steps: [{ step: null, at: null, lines }] }] });
    render(<LogPanel />);

    const tokens = [...document.querySelectorAll('.lines > li.scope')].map((item) => item.querySelector('.line-token')!);
    const [undone, revealed, timer] = (['UNDO', 'REVEAL', 'TIMER'] as const).map((name) => {
      const { container, unmount } = render(<Glyph name={name} />);
      const markup = container.querySelector('svg')!.innerHTML;
      unmount();
      return markup;
    });
    const glyphs = new Map([
      [undone, 'undo'],
      [revealed, 'eye'],
      [timer, 'timer'],
    ]);
    expect(tokens.map((token) => (token.querySelector('img') ? 'portrait' : (glyphs.get(token.querySelector('svg.glyph')?.innerHTML ?? '') ?? 'empty')))).toEqual([
      'portrait',
      'empty',
      'undo',
      'undo',
      'eye',
      'timer',
      'timer',
    ]);
    expect(screen.getAllByText('Host').length).toBe(3);
  });
});
