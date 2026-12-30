import { act, fireEvent, render, screen, within } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { useCardsForCheck } from '../../input/cardsForCheck';
import { useChatStore } from '../../live/chatStore';
import { useGameStore } from '../../live/gameStore';
import type { ChatLine, GameProjection, SkillCard } from '../../wire/types';
import { Table, tableContext } from '../tableContext';
import { ChatPanel } from './ChatPanel';
import { lineText } from './lines';

const card = (type: string, value: number) => ({ type, value }) as SkillCard;

// Saul Tigh holds "Jury Rigged" while Laura Roslin moves
function game(changes: object = {}, me: object = {}): GameProjection {
  return {
    viewer: { kind: 'PlayerViewer', playerNumber: 1 },
    turn: { step: 'MOVEMENT', actingPlayer: 2, currentPlayer: 2 },
    players: [
      { number: 1, character: 'SAUL_TIGH', location: 'COMMAND', skillCards: { count: 1, cards: [card('JURY_RIGGED', 2)] }, seenLoyaltyCards: [], ...me },
      { number: 2, character: 'LAURA_ROSLIN' },
      { number: 3, character: 'TORY_FOSTER', revealedCylon: true },
    ],
    galactica: { locations: [{ location: 'COMMAND' }, { location: 'SICKBAY' }, { location: 'ARMORY' }] },
    ...changes,
  } as unknown as GameProjection;
}

const CHECK = { step: 'CRISIS', skillCheck: { result: null, strength: null, colors: ['LEADERSHIP'] } };

function renderChat(shown: GameProjection = game()) {
  const send = vi.fn(() => true);
  const panel = (of: GameProjection) => (
    <Table.Provider value={tableContext(of, false, null)}>
      <ChatPanel head={null} writes myId="me" send={send} />
    </Table.Provider>
  );
  const { rerender } = render(panel(shown));
  return { send, show: (of: GameProjection) => rerender(panel(of)) };
}

const open = () => fireEvent.click(screen.getByRole('button', { name: 'Quick lines' }));
const helper = () => screen.getByRole('group', { name: 'quick lines' });
const line = (text: string) => within(helper()).getByRole('button', { name: text });
const forNow = () =>
  [...(within(helper()).queryByRole('list', { name: 'for now' })?.querySelectorAll('.quick-line') ?? [])].map((button) => button.textContent);
const choose = (name: string, value: string) => fireEvent.change(within(helper()).getByLabelText(name), { target: { value } });

beforeEach(() => {
  useChatStore.getState().reset();
  useGameStore.setState({ log: [] });
  useCardsForCheck.setState({ cards: [] });
});

describe('the quick lines', () => {
  it('say a line with one click, those that fit now first', () => {
    const { send } = renderChat();
    expect(screen.queryByRole('group', { name: 'quick lines' })).toBeNull();

    open();
    expect(forNow()).toEqual(['Give me an Executive Order']);
    fireEvent.click(line("I'm human"));

    expect(send).toHaveBeenCalledExactlyOnceWith("I'm human");
    expect(screen.queryByRole('group', { name: 'quick lines' })).toBeNull();
  });

  it('stay open while the server takes none', () => {
    const { send } = renderChat();
    send.mockReturnValue(false);
    open();

    fireEvent.click(line("I'm human"));

    expect(helper()).toBeVisible();
  });

  it('count the cards picked for the check, until he counts them himself', () => {
    const { send } = renderChat(game(CHECK));
    open();
    expect(line("I'll add …")).toBeDisabled();

    act(() => useCardsForCheck.setState({ cards: [card('EXECUTIVE_ORDER', 5), card('EXECUTIVE_ORDER', 1), card('JURY_RIGGED', 2)] }));
    expect(line("I'll add 1 high, 1 low")).toBeEnabled();
    const promised = within(screen.getByRole('group', { name: 'the cards you promise' }));
    fireEvent.click(promised.getByRole('button', { name: 'one mid card more' }));
    fireEvent.click(promised.getByRole('button', { name: 'one low card less' }));
    fireEvent.click(line("I'll add 1 high, 1 mid"));

    expect(send).toHaveBeenCalledWith("I'll add 1 high, 1 mid");
  });

  it('name every card he picked once the game asks for them', () => {
    const { send } = renderChat(game({ ...CHECK, input: { kind: 'Decide', player: 1, action: 'PlayCardsIntoSkillCheckEvent' } }));
    open();

    act(() => useCardsForCheck.setState({ cards: [card('EXECUTIVE_ORDER', 5), card('JURY_RIGGED', 2)] }));
    expect(forNow()[0]).toBe("I'm playing 1 high, 1 low");
    fireEvent.click(line("I'm playing 1 high, 1 low"));

    expect(send).toHaveBeenCalledExactlyOnceWith("I'm playing 1 high, 1 low");
  });

  it('name the card, the promise, the location and the character he chooses', () => {
    renderChat();
    open();

    choose('the card it takes', 'GUTS_AND_INITIATIVE');
    expect(line('I can solo pass this if somebody plays Guts and Initiative')).toBeVisible();
    // one he holds, to start from
    expect(line("I'll play Jury Rigged")).toBeVisible();
    choose('the card to play', 'STRATEGIC_PLANNING');
    expect(line("I'll play Strategic Planning")).toBeVisible();
    choose('what you promise', 'ORDER_ESCORT');
    expect(line("Give me an Executive Order: I'll escort the civilian ships")).toBeVisible();
    choose('what you promise', 'ORDER_USE_LOCATION');
    // where he stands, to start from
    expect(line("Give me an Executive Order: I'll use Command")).toBeVisible();
    choose('the location', 'ARMORY');
    expect(line("Give me an Executive Order: I'll use Armory")).toBeVisible();
    expect(line('Laura Roslin is a Cylon')).toBeVisible();
    choose('human or Cylon', 'HUMAN');
    expect(line('Laura Roslin is human')).toBeVisible();
    // a revealed Cylon needs no naming
    expect(within(within(helper()).getByLabelText('the character')).getAllByRole('option')).toHaveLength(1);
  });

  it('promise to leave "Sickbay" only from there', () => {
    const { show } = renderChat();
    open();
    expect(within(helper()).queryByRole('option', { name: "I'll leave Sickbay" })).toBeNull();

    show(game({}, { location: 'SICKBAY' }));

    expect(line("Give me an Executive Order: I'll leave Sickbay")).toBeVisible();
  });

  it('start from the card somebody asked for', () => {
    const asked = { id: 1, userId: 'u2', playerNumber: 2, text: lineText({ template: 'SOLO_WITH', card: 'JURY_RIGGED' }), at: null, admin: false, bot: true, seatChange: null, after: 0 } as ChatLine;
    useChatStore.setState({ messages: [asked] });
    renderChat(game(CHECK, { skillCards: { count: 2, cards: [card('GUTS_AND_INITIATIVE', 2), card('JURY_RIGGED', 2)] } }));

    open();

    expect(forNow()[0]).toBe("I'll play Jury Rigged");
  });

  it('are only for a player the bots listen to', () => {
    const { show } = renderChat();
    const offered = () => screen.queryByRole('button', { name: 'Quick lines' }) !== null;
    expect(offered()).toBe(true);

    show(game({ viewer: { kind: 'Observer' } }));
    expect(offered()).toBe(false);
    show(game({}, { revealedCylon: true }));
    expect(offered()).toBe(false);
    show(game({ outcome: { winner: 'HUMANS' } }));
    expect(offered()).toBe(false);
  });
});
