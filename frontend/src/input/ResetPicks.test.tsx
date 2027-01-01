import { act, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { AnswerPopover } from './AnswerPopover';
import { useSelection } from './selection';
import { Table, tableContext } from '../table/tableContext';
import type { GameProjection } from '../wire/types';

const game = { viewer: { kind: 'PlayerViewer', playerNumber: 1 }, players: [{ number: 1, character: 'WILLIAM_ADAMA' }] } as unknown as GameProjection;
const viper = { type: 'ship', id: 3 } as const;
const at = { x: 15, y: 15 };

const picked = () => useSelection.getState().picked;
const resetButton = () => screen.queryByRole('button', { name: 'Reset' });
const pick = (anchor: typeof at | null = at) => act(() => useSelection.getState().pick(viper, anchor ?? undefined));

describe('the picks of an answer that still wants a component', () => {
  beforeEach(() => {
    useSelection.getState().clear();
    // jsdom lays nothing out
    vi.spyOn(Element.prototype, 'getBoundingClientRect').mockImplementation(function (this: Element) {
      const at = Number(this.getAttribute('data-at') ?? 10);
      return new DOMRect(at, at, 20, 20);
    });
    render(
      <Table.Provider value={tableContext(game, false, 1)}>
        <div className="board-svg">
          <span className="picked" />
          <span className="picked" data-at="100" />
        </div>
        <input aria-label="chat" />
        <AnswerPopover onMove={vi.fn()} />
      </Table.Provider>,
    );
  });
  afterEach(() => vi.restoreAllMocks());

  it('are taken back by the button on the component', () => {
    expect(resetButton()).toBeNull();
    pick();
    fireEvent.click(resetButton()!);
    expect(picked()).toEqual([]);
    expect(resetButton()).toBeNull();
  });

  it('have the button on the component clicked last', () => {
    pick();
    const before = resetButton()!.style.left;
    act(() => useSelection.getState().pick({ type: 'player', playerNumber: 2 }, { x: 105, y: 105 }));
    expect(resetButton()!.style.left).not.toBe(before);
  });

  it('have no button while a click waits for its confirmation, nor without a component clicked', () => {
    pick(null);
    expect(resetButton()).toBeNull();
    pick();
    act(() => useSelection.setState({ asking: { move: { option: null, followup: null, event: null, submits: true, pick: null }, target: viper, anchor: at, id: 1 } }));
    expect(resetButton()).toBeNull();
  });

  it('are taken back by Escape, but not by one meant for the chat or an open dialog', () => {
    pick();
    fireEvent.keyDown(screen.getByRole('textbox', { name: 'chat' }), { key: 'Escape' });
    expect(picked()).toEqual([viper]);

    const dialog = document.body.appendChild(document.createElement('div'));
    dialog.setAttribute('aria-modal', 'true');
    fireEvent.keyDown(document.body, { key: 'Escape' });
    expect(picked()).toEqual([viper]);
    dialog.remove();

    fireEvent.keyDown(document.body, { key: 'Escape' });
    expect(picked()).toEqual([]);
  });

  it('stay when Escape closes the ships of a stack', () => {
    pick();
    act(() => useSelection.getState().chooseInStack([41, 47], at));
    fireEvent.keyDown(document.body, { key: 'Escape' });
    expect(useSelection.getState().stack).toBeNull();
    expect(picked()).toEqual([viper]);
  });
});
