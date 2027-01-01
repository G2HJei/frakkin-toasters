import { act, fireEvent, render, screen, within } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { useCardsForCheck } from '../../input/cardsForCheck';
import { useChatStore } from '../../live/chatStore';
import { useGameStore } from '../../live/gameStore';
import type { ChatLine, GameProjection, LogEntry, SkillCard } from '../../wire/types';
import { Table, tableContext } from '../tableContext';
import { ChatPanel } from './ChatPanel';
import { lineText } from './lines';
import { QuickLinesDialog } from './QuickLines';
import { TableTalkProvider } from './tableTalk';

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

const CHECK = { turn: { step: 'CRISIS', actingPlayer: 2, currentPlayer: 2 }, skillCheck: { result: null, strength: null, colors: ['LEADERSHIP'] } };

const looked = () => ({ kind: 'ScopeLog', event: 'LookEvent', actor: 1, facts: [{ kind: 'Shown', fact: { kind: 'PlayerFact.LoyaltyCardSeen', playerNumber: 1 } }] }) as unknown as LogEntry;

function renderChat(shown: GameProjection = game(), seats: Partial<Record<number, 'bot'>> = {}) {
  const send = vi.fn(() => true);
  const panel = (of: GameProjection) => (
    <Table.Provider value={tableContext(of, false, null, {}, seats)}>
      <TableTalkProvider writes send={send}>
        <ChatPanel head={null} writes myId="me" send={send} />
        <QuickLinesDialog />
      </TableTalkProvider>
    </Table.Provider>
  );
  const { rerender } = render(panel(shown));
  return { send, show: (of: GameProjection) => rerender(panel(of)) };
}

const open = () => fireEvent.click(screen.getByRole('button', { name: 'Quick lines' }));
const isOpen = () => screen.queryByRole('dialog', { name: 'quick lines' }) !== null;
const helper = () => screen.getByRole('dialog', { name: 'quick lines' });
const line = (text: string) => within(helper()).getByRole('radio', { name: text });
const lists = () => within(helper()).getAllByRole('group', { name: /^(lines for now|questions)$/ });
const offered = () => lists().flatMap((list) => within(list).getAllByRole('radio').map((one) => one.getAttribute('aria-label')));
const sayIt = () => within(helper()).getByRole('button', { name: 'Say it' });
const preview = () => helper().querySelector('.quick-preview')?.textContent;
const choose = (name: string, value: string) => fireEvent.change(within(helper()).getByLabelText(name), { target: { value } });

beforeEach(() => {
  useChatStore.getState().reset();
  useGameStore.setState({ log: [] });
  useCardsForCheck.setState({ cards: [] });
});

describe('the quick lines', () => {
  it('are those that fit now, and an "Executive Order" to ask for at any time', () => {
    const { show } = renderChat();
    expect(isOpen()).toBe(false);

    open();
    expect(offered()).toEqual(['Give me an Executive Order']);
    show(game(CHECK));
    expect(offered()).toEqual([
      'I can solo pass this',
      "Let's save our cards: we can't pass this",
      "Let's save our cards: failing this costs little",
      'We can pass this',
      "I'll add …",
      "I'll play Jury Rigged",
      'Give me an Executive Order',
    ]);
    show(game({ turn: { step: 'RECEIVE_SKILLS', actingPlayer: 1, currentPlayer: 1 } }));
    expect(offered()).toEqual(['Give me an Executive Order']);
  });

  it('say the line he picked once he confirms it, and close', () => {
    const { send } = renderChat(game(CHECK));
    open();
    expect(sayIt()).toBeDisabled();

    fireEvent.click(line('We can pass this'));
    fireEvent.click(line('I can solo pass this'));
    expect(line('I can solo pass this')).toBeChecked();
    expect(line('We can pass this')).not.toBeChecked();
    expect(preview()).toBe('I can solo pass this');
    expect(send).not.toHaveBeenCalled();
    fireEvent.click(sayIt());

    expect(send).toHaveBeenCalledExactlyOnceWith('I can solo pass this');
    expect(isOpen()).toBe(false);
    open();
    expect(sayIt()).toBeDisabled();
  });

  it('pick the line whose choice he changes', () => {
    const { send } = renderChat(game(CHECK));
    open();
    fireEvent.click(line('We can pass this'));

    choose('the card it takes', 'JURY_RIGGED');

    expect(line('I can solo pass this if somebody plays Jury Rigged')).toBeChecked();
    fireEvent.click(sayIt());
    expect(send).toHaveBeenCalledExactlyOnceWith('I can solo pass this if somebody plays Jury Rigged');
  });

  it('say nothing that no longer fits', () => {
    const { show } = renderChat(game(CHECK));
    open();
    fireEvent.click(line('We can pass this'));

    show(game());

    expect(sayIt()).toBeDisabled();
    expect(preview()).toBe('Pick a line to say');
  });

  it('open and close with Q, but not where he types it', () => {
    const { show } = renderChat();
    const press = (on: Element) => fireEvent.keyDown(on, { key: 'q', code: 'KeyQ' });
    press(screen.getByLabelText('message'));
    expect(isOpen()).toBe(false);

    press(document.body);
    expect(isOpen()).toBe(true);
    fireEvent.click(line('Give me an Executive Order'));
    press(line('Give me an Executive Order'));
    expect(isOpen()).toBe(false);

    show(game({}, { revealedCylon: true }));
    press(document.body);
    show(game());
    expect(isOpen()).toBe(false);
  });

  it('end with the questions for the bots, where one is at the table', () => {
    renderChat(game(), { 2: 'bot' });
    open();

    expect(offered()).toEqual(['Give me an Executive Order', 'Who do you suspect?']);
  });

  it('stay open while the server takes none', () => {
    const { send } = renderChat();
    send.mockReturnValue(false);
    open();

    fireEvent.click(line('Give me an Executive Order'));
    fireEvent.click(sayIt());

    expect(isOpen()).toBe(true);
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
    expect(line("I'll add 1 high, 1 mid")).toBeChecked();
    fireEvent.click(sayIt());

    expect(send).toHaveBeenCalledWith("I'll add 1 high, 1 mid");
  });

  it('name every card he picked once the game asks for them', () => {
    const { send } = renderChat(game({ ...CHECK, input: { kind: 'Decide', player: 1, action: 'PlayCardsIntoSkillCheckEvent' } }));
    open();

    act(() => useCardsForCheck.setState({ cards: [card('EXECUTIVE_ORDER', 5), card('JURY_RIGGED', 2)] }));
    expect(offered()[0]).toBe("I'm playing 1 high, 1 low");
    fireEvent.click(line("I'm playing 1 high, 1 low"));
    fireEvent.click(sayIt());

    expect(send).toHaveBeenCalledExactlyOnceWith("I'm playing 1 high, 1 low");
  });

  it('name the card, the promise, the location and the character he chooses', () => {
    useGameStore.setState({ log: [looked()] });
    const { show } = renderChat(game(CHECK, { seenLoyaltyCards: [{ ownerPlayerNumber: 2, card: 'CYLON_SEND_TO_BRIG' }] }));
    open();

    choose('the card it takes', 'GUTS_AND_INITIATIVE');
    expect(line('I can solo pass this if somebody plays Guts and Initiative')).toBeInTheDocument();
    // one he holds, to start from
    expect(line("I'll play Jury Rigged")).toBeInTheDocument();
    choose('the card to play', 'GUTS_AND_INITIATIVE');
    expect(line("I'll play Guts and Initiative")).toBeInTheDocument();
    // the cards before the check are down
    show(game({ ...CHECK, skillCheck: { ...CHECK.skillCheck, playedBeforeRevealed: true } }));
    expect(line('I can solo pass this')).toBeInTheDocument();
    expect(within(helper()).queryByLabelText('the card it takes')).toBeNull();
    expect(within(helper()).queryByLabelText('the card to play')).toBeNull();

    show(game({}, { seenLoyaltyCards: [{ ownerPlayerNumber: 2, card: 'CYLON_SEND_TO_BRIG' }] }));
    choose('what you promise', 'ORDER_ESCORT');
    expect(line("Give me an Executive Order: I'll escort the civilian ships")).toBeInTheDocument();
    choose('what you promise', 'ORDER_USE_LOCATION');
    // where he stands, to start from
    expect(line("Give me an Executive Order: I'll use Command")).toBeInTheDocument();
    choose('the location', 'ARMORY');
    expect(line("Give me an Executive Order: I'll use Armory")).toBeInTheDocument();
    expect(line('Laura Roslin is a Cylon')).toBeInTheDocument();
    choose('human or Cylon', 'HUMAN');
    expect(line('Laura Roslin is human')).toBeInTheDocument();
    // a revealed Cylon needs no naming
    expect(within(within(helper()).getByLabelText('the character')).getAllByRole('option')).toHaveLength(1);
  });

  it('promise to leave "Sickbay" or the "Medical Center" only from there', () => {
    const { show } = renderChat();
    open();
    expect(within(helper()).queryByRole('option', { name: "I'll leave Sickbay" })).toBeNull();

    show(game({}, { location: 'SICKBAY' }));

    expect(line("Give me an Executive Order: I'll leave Sickbay")).toBeInTheDocument();

    show(game({}, { location: 'MEDICAL_CENTER' }));

    expect(line("Give me an Executive Order: I'll leave the Medical Center")).toBeInTheDocument();
    expect(within(helper()).queryByRole('option', { name: "I'll leave Sickbay" })).toBeNull();
  });

  it('start from the card somebody asked for', () => {
    const asked = { id: 1, userId: 'u2', playerNumber: 2, text: lineText({ template: 'SOLO_WITH', card: 'JURY_RIGGED' }), at: null, admin: false, bot: false, seatChange: null, after: 0 } as ChatLine;
    useChatStore.setState({ messages: [asked] });
    renderChat(game(CHECK, { skillCards: { count: 2, cards: [card('GUTS_AND_INITIATIVE', 2), card('JURY_RIGGED', 2)] } }));

    open();

    expect(offered()[0]).toBe("I'll play Jury Rigged");
  });

  it('are only for a player the bots listen to', () => {
    const { show } = renderChat();
    const button = () => screen.queryByRole('button', { name: 'Quick lines' }) !== null;
    expect(button()).toBe(true);

    show(game({ viewer: { kind: 'Observer' } }));
    expect(button()).toBe(false);
    show(game({}, { revealedCylon: true }));
    expect(button()).toBe(false);
    show(game({ outcome: { winner: 'HUMANS' } }));
    expect(button()).toBe(false);
  });
});

describe('the type-ahead', () => {
  const field = () => screen.getByLabelText('message');
  const type = (value: string) => fireEvent.change(field(), { target: { value } });
  const offer = () => document.querySelector('.type-ahead');

  it('completes the line on Tab, and Enter says it', () => {
    const { send } = renderChat(game(CHECK));
    type('hi 1');
    expect(offer()).toHaveTextContent("I'll add 1 high");

    // whether the key still moves the focus
    expect(fireEvent.keyDown(field(), { key: 'Tab' })).toBe(false);
    expect(field()).toHaveValue("I'll add 1 high");
    expect(offer()).toBeNull();
    expect(send).not.toHaveBeenCalled();
    expect(fireEvent.keyDown(field(), { key: 'Tab' })).toBe(true);

    fireEvent.keyDown(field(), { key: 'Enter' });
    expect(send).toHaveBeenCalledExactlyOnceWith("I'll add 1 high");
  });

  it('completes it on a tap, which leaves the focus in the box', () => {
    renderChat(game(CHECK));
    type('hi 1');

    expect(fireEvent.mouseDown(offer()!)).toBe(false);
    fireEvent.click(offer()!);

    expect(field()).toHaveValue("I'll add 1 high");
  });

  it('leaves what he typed alone on Enter and on Shift+Tab', () => {
    const { send } = renderChat(game(CHECK));
    type('hi 1');

    expect(fireEvent.keyDown(field(), { key: 'Tab', shiftKey: true })).toBe(true);
    fireEvent.keyDown(field(), { key: 'Enter' });

    expect(send).toHaveBeenCalledExactlyOnceWith('hi 1');
  });

  it('offers no line of another moment, and none to whom nobody listens to', () => {
    const { show } = renderChat();
    type('hi 1');
    expect(offer()).toBeNull();

    show(game(CHECK));
    expect(offer()).not.toBeNull();
    show(game(CHECK, { revealedCylon: true }));
    expect(offer()).toBeNull();
  });
});
