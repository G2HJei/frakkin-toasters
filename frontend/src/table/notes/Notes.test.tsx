import { act, fireEvent, render, screen } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { Table, tableContext } from '../tableContext';
import { PlayersPanel } from '../players/PlayersPanel';
import type { ClientMessage, GameProjection } from '../../wire/types';
import { useNotes } from './Notes';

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
const notesButton = () => screen.getByRole('button', { name: /^Notes/ });
const open = () => [...document.querySelectorAll('.players .mat.open')].map((mat) => Number(mat.getAttribute('data-player')));

const sent = (send: (message: ClientMessage) => boolean) => act(() => useNotes.getState().setSender(send));
const panel = () =>
  render(
    <Table.Provider value={tableContext(game, false, null)}>
      <PlayersPanel />
    </Table.Provider>,
  );

beforeEach(() => act(() => useNotes.getState().reset()));

describe('the notes', () => {
  it("open from the viewer's own mat only, once the server sent them", () => {
    panel();
    expect(screen.queryByRole('button', { name: 'Notes' })).toBeNull();

    receive('');

    expect(notesButton().closest('[data-player]')).toHaveAttribute('data-player', '2');
    fireEvent.click(notesButton());
    expect(box().closest('[data-player]')).toHaveAttribute('data-player', '2');
  });

  it('take the place of what the mat holds, until they are closed or another mat is opened', () => {
    panel();
    receive('');
    fireEvent.click(notesButton());
    expect(document.querySelector('[data-player="2"] .mat-open-in')).toBeNull();
    fireEvent.click(screen.getByRole('button', { name: 'Close the notes' }));
    expect(screen.queryByLabelText('your notes')).toBeNull();
    expect(open()).toEqual([2]);
    expect(document.querySelector('[data-player="2"] .mat-open-in')).not.toBeNull();

    fireEvent.click(notesButton());
    write('Baltar lies');
    // not by a mouse that crosses it while he writes
    vi.useFakeTimers();
    fireEvent.pointerMove(document.querySelector('[data-player="1"]')!, { pointerType: 'mouse' });
    act(() => void vi.advanceTimersByTime(1000));
    vi.useRealTimers();
    expect(open()).toEqual([2]);
    fireEvent.click(screen.getByRole('button', { name: 'Open the mat of William Adama' }));
    expect(open()).toEqual([1]);
    expect(screen.queryByLabelText('your notes')).toBeNull();
    fireEvent.click(screen.getByRole('button', { name: 'Open the mat of Laura Roslin' }));
    expect(notesButton()).toHaveAccessibleName('Notes, unsaved');
  });

  it("show the saved ones, save what the box holds over the game's socket, and close once it is saved", () => {
    const send = vi.fn(() => true);
    sent(send);
    panel();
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

    expect(send).toHaveBeenCalledWith({ type: 'saveNotes', text: 'Roslin is human\nStarbuck isn\'t' });
    expect(saveButton()).toBeDisabled();
    expect(screen.getByRole('status')).toHaveTextContent('Saving…');
    receive('Roslin is human\nStarbuck isn\'t');
    expect(screen.queryByLabelText('your notes')).toBeNull();

    act(() => useNotes.getState().show());
    expect(box()).toHaveValue('Roslin is human\nStarbuck isn\'t');
    expect(screen.getByRole('status')).toHaveTextContent('Saved');
  });

  it("stay open as another tab saves while this one's save is out", () => {
    sent(() => true);
    panel();
    receive('');
    act(() => useNotes.getState().show());
    write('Baltar lies');
    fireEvent.click(saveButton());

    receive('From the other tab');

    expect(box()).toHaveValue('Baltar lies');
  });

  it('keep what is written and not saved: over a close, and as another tab saves others', () => {
    sent(() => true);
    panel();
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
    const send = vi.fn(() => false);
    sent(send);
    panel();
    receive('');
    act(() => useNotes.getState().show());
    write('Baltar lies');
    fireEvent.click(saveButton());
    expect(screen.getByText('Not connected to the game')).toBeVisible();
    expect(saveButton()).toBeEnabled();

    send.mockReturnValue(true);
    fireEvent.click(saveButton());
    act(() => useNotes.getState().receive({ type: 'notesRefused', message: 'Notes have at most 5000 characters' }));

    expect(screen.getByText('Notes have at most 5000 characters')).toBeVisible();
    expect(box()).toHaveValue('Baltar lies');
    expect(saveButton()).toBeEnabled();
  });
});
