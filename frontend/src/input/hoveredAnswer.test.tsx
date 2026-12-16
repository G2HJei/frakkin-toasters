import { fireEvent, render, screen } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AnswerPanel } from './AnswerPanel';
import { useHoverRelease } from './boardAnswers';
import { useSelection } from './selection';
import { Table, tableContext } from '../table/tableContext';
import type { GameProjection } from '../wire/types';

const move = (location: string) => ({ kind: 'MoveEvent', playerNumber: 1, location });
const game = {
  viewer: { kind: 'PlayerViewer', playerNumber: 1 },
  players: [{ number: 1, character: 'WILLIAM_ADAMA', location: 'COMMAND' }],
  input: { kind: 'Decide', player: 1, action: 'MoveEvent', constraints: [], topic: null, answers: { events: [move('ARMORY'), move('COMMUNICATIONS')], shapes: [] } },
} as unknown as GameProjection;

// as on the table, where a hovered answer changes the board's offer and renders the panel again
function Panel({ shown = true }: { shown?: boolean }) {
  useSelection((state) => state.hovered);
  useHoverRelease();
  return (
    <>
      <Table.Provider value={tableContext(game, false, 1)}>{shown && <AnswerPanel onMove={vi.fn()} />}</Table.Provider>
      <p>the board</p>
    </>
  );
}

const hovered = () => useSelection.getState().hovered?.event;

beforeEach(() => useSelection.getState().clear());

describe('a hovered answer', () => {
  it('is let go of when the pointer leaves its row straight out of the panel', () => {
    render(<Panel />);
    const rows = screen.getAllByRole('button').filter((row) => row.hasAttribute('data-hovers'));
    expect(rows).toHaveLength(2);

    fireEvent.pointerEnter(rows[0]);
    expect(hovered()).toEqual(move('ARMORY'));
    fireEvent.pointerLeave(rows[0]);
    expect(hovered()).toBeUndefined();

    fireEvent.focus(rows[1]);
    expect(hovered()).toEqual(move('COMMUNICATIONS'));
    fireEvent.blur(rows[1]);
    expect(hovered()).toBeUndefined();
  });

  it('whose row went away under the pointer is let go of by what the pointer comes over next', () => {
    const view = render(<Panel />);
    const row = screen.getAllByRole('button').find((button) => button.hasAttribute('data-hovers'))!;
    fireEvent.pointerEnter(row);
    fireEvent.pointerOver(row.firstElementChild!);
    expect(hovered()).toEqual(move('ARMORY'));

    view.rerender(<Panel shown={false} />);
    fireEvent.pointerOver(screen.getByText('the board'));
    expect(hovered()).toBeUndefined();
  });
});
