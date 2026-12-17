import { act, fireEvent, render, screen } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { Table, tableContext } from '../tableContext';
import { PlayerMatOf, PlayersPanel } from '../players/PlayersPanel';
import type { GameProjection } from '../../wire/types';
import { NotesDrawer, useNotes } from './NotesDrawer';

const game = {
  viewer: { kind: 'PlayerViewer', playerNumber: 2 },
  players: [
    { number: 1, character: 'WILLIAM_ADAMA' },
    { number: 2, character: 'LAURA_ROSLIN' },
  ],
} as unknown as GameProjection;

const receive = (text: string) => act(() => useNotes.getState().receive({ type: 'notes', text }));
const box = () => screen.getByLabelText('your notes');
const write = (text: string) => fireEvent.change(box(), { target: { value: text } });
const saveButton = () => screen.getByRole('button', { name: 'Save' });

beforeEach(() => act(() => useNotes.getState().reset()));

describe('the notes', () => {
  it("open from the end of the viewer's own mat only, once the server sent them", () => {
    const { container } = render(
      <Table.Provider value={tableContext(game, false, null)}>
        <PlayersPanel />
        <div className="preview">
          <PlayerMatOf playerNumber={2} />
        </div>
      </Table.Provider>,
    );
    expect(screen.queryByRole('button', { name: 'Notes' })).toBeNull();

    receive('');

    const button = screen.getByRole('button', { name: 'Notes' });
    expect(container.querySelector('.players [data-player="2"] .mat-body')?.lastElementChild).toBe(button);
    fireEvent.click(button);
    expect(useNotes.getState().open).toBe(true);
  });

  it("show the saved ones, and save what the box holds over the game's socket", () => {
    const save = vi.fn(() => true);
    render(<NotesDrawer save={save} />);
    receive('Roslin is human');
    expect(screen.queryByLabelText('your notes')).toBeNull();
    act(() => useNotes.getState().show());

    expect(box()).toHaveValue('Roslin is human');
    expect(box()).toHaveAttribute('maxLength', '5000');
    expect(box()).toHaveFocus();
    expect(saveButton()).toBeDisabled();
    write('Roslin is human\nStarbuck isn\'t');
    expect(screen.getByRole('status')).toHaveTextContent('Unsaved changes');
    fireEvent.click(saveButton());

    expect(save).toHaveBeenCalledWith('Roslin is human\nStarbuck isn\'t');
    expect(saveButton()).toBeDisabled();
    receive('Roslin is human\nStarbuck isn\'t');
    expect(screen.getByRole('status')).toHaveTextContent('Saved');
  });

  it('keep what is written and not saved: over a close, and as another tab saves others', () => {
    render(<NotesDrawer save={() => true} />);
    receive('');
    act(() => useNotes.getState().show());
    write('Baltar lies');
    fireEvent.keyDown(box(), { key: 'Escape' });
    expect(screen.queryByLabelText('your notes')).toBeNull();

    receive('From the other tab');
    act(() => useNotes.getState().show());

    expect(box()).toHaveValue('Baltar lies');
    expect(saveButton()).toBeEnabled();
  });

  it("say why they weren't saved, and may be sent again", () => {
    const save = vi.fn(() => false);
    render(<NotesDrawer save={save} />);
    receive('');
    act(() => useNotes.getState().show());
    write('Baltar lies');
    fireEvent.click(saveButton());
    expect(screen.getByText('Not connected to the game')).toBeVisible();
    expect(saveButton()).toBeEnabled();

    save.mockReturnValue(true);
    fireEvent.click(saveButton());
    act(() => useNotes.getState().receive({ type: 'notesRefused', message: 'Notes have at most 5000 characters' }));

    expect(screen.getByText('Notes have at most 5000 characters')).toBeVisible();
    expect(box()).toHaveValue('Baltar lies');
    expect(saveButton()).toBeEnabled();
  });
});
