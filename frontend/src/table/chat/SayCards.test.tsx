import { fireEvent, render, screen, within } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { InputPanel } from '../../input/InputPanel';
import { useSelection } from '../../input/selection';
import { useChatStore } from '../../live/chatStore';
import { useGameStore } from '../../live/gameStore';
import type { GameProjection, SkillCard } from '../../wire/types';
import { Table, tableContext, type SeatState } from '../tableContext';
import { useSayCardsChoice } from './SayCards';
import { TableTalkProvider } from './tableTalk';

const KEY = 'frakkin:say-cards';
const CARDS = [
  { type: 'EXECUTIVE_ORDER', value: 5 },
  { type: 'EXECUTIVE_ORDER', value: 3 },
  { type: 'LAUNCH_SCOUT', value: 1 },
] as unknown as SkillCard[];

const into = (skillCards: SkillCard[]) => ({ kind: 'PlayCardsIntoSkillCheckEvent', playerNumber: 1, skillCards });
const answers = { events: [into([])], shapes: [{ example: into([CARDS[0]]), pick: { kind: 'SkillCardPick', component: 'skillCards', cards: CARDS, min: 1, max: 3, ordered: false, minStrength: 0 } }] };
const NOW = { input: { kind: 'Decide', player: 1, action: 'PlayCardsIntoSkillCheckEvent', constraints: [], answers }, cardsAhead: null };
const AHEAD = { input: { kind: 'Waiting', players: [2], action: 'PlayCardsIntoSkillCheckEvent' }, cardsAhead: { cards: [], answers } };

function game(changes: object, me: object = {}): GameProjection {
  return {
    viewer: { kind: 'PlayerViewer', playerNumber: 1 },
    turn: { step: 'CRISIS', actingPlayer: 2, currentPlayer: 2 },
    skillCheck: { result: null, strength: null, colors: ['LEADERSHIP'], cards: null },
    players: [{ number: 1, character: 'SAUL_TIGH', skillCards: { count: 3, cards: CARDS }, ...me }, { number: 2, character: 'LAURA_ROSLIN' }],
    anytime: [],
    ...changes,
  } as unknown as GameProjection;
}

function renderInput(shown: GameProjection, seat: SeatState = 'bot') {
  const calls: unknown[] = [];
  const say = vi.fn((text: string) => {
    calls.push(text);
    return true;
  });
  const plays = vi.fn((...args: unknown[]) => calls.push(args.at(-1)));
  render(
    <Table.Provider value={tableContext(shown, false, 1, {}, { 2: seat })}>
      <TableTalkProvider writes send={say}>
        <InputPanel onMove={plays} onCardsAhead={plays} />
      </TableTalkProvider>
    </Table.Provider>,
  );
  return { say, calls };
}

const pick = (name: string) => fireEvent.click(screen.getByRole('button', { name }));
const box = () => screen.queryByRole('checkbox', { name: 'Say it in the chat' });
const line = (text: string) => screen.queryByText(text);

beforeEach(() => {
  useSelection.getState().clear();
  window.localStorage.clear();
  useSayCardsChoice.setState({ says: true });
  useChatStore.getState().reset();
  useGameStore.setState({ log: [] });
});

describe('saying the cards for a skill check', () => {
  it('names them as he confirms them, before they go in', () => {
    const { calls } = renderInput(game(NOW));
    expect(box()).toBeChecked();

    pick('Executive Order 5');
    pick('Launch Scout 1');
    expect(line("I'm playing 1 high, 1 low")).toBeInTheDocument();
    pick('Confirm');

    expect(calls).toEqual(["I'm playing 1 high, 1 low", into([CARDS[0], CARDS[2]])]);
  });

  it('says nothing once he unchecks it, here and in the next game', () => {
    const { calls } = renderInput(game(NOW));
    fireEvent.click(box()!);
    expect(window.localStorage.getItem(KEY)).toBe('NO');

    pick('Executive Order 5');
    expect(line("I'm playing 1 high")).toBeNull();
    pick('Confirm');
    expect(calls).toEqual([into([CARDS[0]])]);

    fireEvent.click(box()!);
    expect(window.localStorage.getItem(KEY)).toBe('YES');
  });

  it.each([[null, true], ['YES', true], ['NO', false]])('starts from what he last chose: %s', async (kept, says) => {
    if (kept !== null) {
      window.localStorage.setItem(KEY, kept);
    }
    vi.resetModules();
    const { useSayCardsChoice: fresh } = await import('./SayCards');

    expect(fresh.getState().says).toBe(says);
  });

  it('says the words he changes them to, which hold for these cards only', () => {
    const { say } = renderInput(game(NOW));
    pick('Executive Order 5');
    pick('Change the words');
    const counts = within(screen.getByRole('group', { name: 'the cards you name' }));
    fireEvent.click(counts.getByRole('button', { name: 'one high card less' }));
    fireEvent.click(counts.getByRole('button', { name: 'one low card more' }));

    expect(line("I'm playing 1 low")).toBeInTheDocument();
    expect(screen.getByText(/^Your cards are 1 high\. Only you see this\./)).toBeInTheDocument();
    pick('Executive Order 3');
    expect(line("I'm playing 1 high, 1 mid")).toBeInTheDocument();
    pick('Executive Order 3');

    pick('Confirm');
    expect(say).toHaveBeenLastCalledWith("I'm playing 1 low");
  });

  it('says them from the cards at full size too', () => {
    const { calls } = renderInput(game(NOW));
    pick('Full size');
    const dialog = within(screen.getByRole('dialog'));
    fireEvent.click(dialog.getByRole('button', { name: 'Launch Scout 1' }));

    expect(dialog.getByText("I'm playing 1 low")).toBeInTheDocument();
    fireEvent.click(dialog.getByRole('button', { name: 'Confirm' }));

    expect(calls).toEqual(["I'm playing 1 low", into([CARDS[2]])]);
  });

  it('goes back to what the cards are', () => {
    renderInput(game(NOW));
    pick('Executive Order 5');
    pick('Change the words');
    pick('one mid card more');
    expect(line("I'm playing 1 high, 1 mid")).toBeInTheDocument();

    pick('Say what they are');

    expect(line("I'm playing 1 high")).toBeInTheDocument();
  });

  it('promises the cards he chooses ahead, those that count for the check', () => {
    const { calls } = renderInput(game(AHEAD));
    pick('Auto-play cards into the skill check');
    pick('Launch Scout 1');
    expect(screen.getByRole('button', { name: 'Confirm' })).toBeEnabled();
    pick('Executive Order 3');
    pick('Confirm');

    expect(calls).toEqual(["I'll add 1 mid", into([CARDS[2], CARDS[1]])]);
  });

  it('is offered only where a bot listens to him', () => {
    renderInput(game(NOW), 'online');
    pick('Executive Order 5');
    expect(box()).toBeNull();
    expect(screen.getByRole('button', { name: 'Confirm' })).toBeEnabled();
  });

  it('is not offered to a revealed Cylon', () => {
    renderInput(game(NOW, { revealedCylon: true }));

    expect(box()).toBeNull();
  });
});
