import { act, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';
import { ReferenceDrawer, search, useReference } from './ReferenceDrawer';
import type { ArtRef } from '../../art/images';

afterEach(() => act(() => useReference.getState().close()));

describe('the reference', () => {
  it('finds a card by the words of its name', () => {
    const cards = [{ label: 'Water Sabotaged' }, { label: 'Food Shortage' }, { label: 'Water Shortage' }] as ArtRef[];

    expect(search(cards, 'water').map((card) => card.label)).toEqual(['Water Sabotaged', 'Water Shortage']);
    expect(search(cards, 'shortage food').map((card) => card.label)).toEqual(['Food Shortage']);
    expect(search(cards, '  ')).toBe(cards);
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
