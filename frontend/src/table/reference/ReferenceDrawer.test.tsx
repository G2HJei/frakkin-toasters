import { act, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';
import { ReferenceDrawer, search, useReference } from './ReferenceDrawer';
import type { ArtRef } from '../../art/images';

afterEach(() => act(() => useReference.getState().close()));

function deckLabels(name: RegExp): string[] {
  const deck = screen.getByRole('heading', { name }).closest('section')!;
  return [...deck.querySelectorAll('img')].map((image) => image.alt);
}

describe('the reference', () => {
  it('finds a card by the words of its name', () => {
    const cards = [{ label: 'Water Sabotaged' }, { label: 'Food Shortage' }, { label: 'Water Shortage' }] as ArtRef[];

    expect(search(cards, 'water').map((card) => card.label)).toEqual(['Water Sabotaged', 'Water Shortage']);
    expect(search(cards, 'shortage food').map((card) => card.label)).toEqual(['Food Shortage']);
    expect(search(cards, '  ')).toBe(cards);
  });

  it('lists the Skill Cards by color, the highest value of each first', () => {
    render(<ReferenceDrawer />);
    act(() => useReference.getState().show('cards'));

    const labels = deckLabels(/^Skill Cards/);

    // Politics comes first, from its 6 to its 0s, then Leadership
    expect(labels.slice(0, 2)).toEqual(['Political Prowess 6', 'Investigative Committee 5']);
    expect(labels.indexOf('Red Tape 0')).toBeLessThan(labels.indexOf('State of Emergency 6'));
    expect(labels.at(-1)).toBe('Dradis Contact 0');
  });

  it('lists the other decks by name, whatever its quotes', () => {
    render(<ReferenceDrawer />);
    act(() => useReference.getState().show('cards'));

    expect(deckLabels(/^Super Crisis Cards/).slice(0, 4)).toEqual(['Bomb on Colonial 1', 'Cylon Intruders', '"Demand Peace" Manifesto', 'Fighting Blind']);
    expect(deckLabels(/^Objectives/)).toEqual(['Earth', 'Ionian Nebula', 'Kobol', 'New Caprica']);
    expect(deckLabels(/^Locations/)[0]).toBe('Administration');
    expect(deckLabels(/^Damage/)[0]).toBe("Admiral's Quarters");
  });

  it('opens and closes on R', () => {
    render(<ReferenceDrawer />);

    fireEvent.keyDown(window, { key: 'r', code: 'KeyR' });
    expect(screen.getByRole('dialog', { name: 'reference' })).toBeInTheDocument();
    fireEvent.keyDown(window, { key: 'Escape', code: 'Escape' });
    expect(screen.getByRole('dialog', { name: 'reference' })).toBeInTheDocument();
    fireEvent.keyDown(window, { key: 'R', code: 'KeyR', shiftKey: true });
    expect(screen.queryByRole('dialog')).toBeNull();

    // not with Ctrl, the browser's reload, but the R key of a Cyrillic layout
    fireEvent.keyDown(window, { key: 'r', code: 'KeyR', ctrlKey: true });
    expect(screen.queryByRole('dialog')).toBeNull();
    fireEvent.keyDown(window, { key: 'р', code: 'KeyR' });
    expect(screen.getByRole('dialog', { name: 'reference' })).toBeInTheDocument();
  });

  it('takes an R typed into a field as text', () => {
    render(<ReferenceDrawer />);
    act(() => useReference.getState().show('cards'));

    // the search doesn't close it
    fireEvent.keyDown(screen.getByLabelText('search'), { key: 'r', code: 'KeyR' });
    expect(screen.getByRole('dialog', { name: 'reference' })).toBeInTheDocument();

    // a field elsewhere on the table doesn't open it
    act(() => useReference.getState().close());
    const field = document.body.appendChild(document.createElement('input'));
    fireEvent.keyDown(field, { key: 'r', code: 'KeyR' });
    expect(screen.queryByRole('dialog')).toBeNull();
    field.remove();
  });
});
