import { fireEvent, render, screen, within } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { InputPanel } from './InputPanel';
import { cardToggle, useAutoPass } from './autoPass';
import { Table, tableContext } from '../table/tableContext';
import type { GameProjection } from '../wire/types';

const section = (side: string) => ({
  kind: 'Single',
  event: { kind: 'ChooseCrisisSectionEvent', playerNumber: 1, card: 'RIOTS_NO_JUMP', section: side },
});

// The current player chooses a section of a Crisis Card.
const game = {
  viewer: { kind: 'PlayerViewer', playerNumber: 1 },
  players: [{ number: 1, character: 'WILLIAM_ADAMA' }],
  input: { kind: 'Choose', player: 1, options: [section('TOP'), section('BOTTOM')] },
} as unknown as GameProjection;

describe('the input', () => {
  it('shows the Crisis Card on each option, not above them: the turn panel shows it', () => {
    const onMove = vi.fn();
    const { container } = render(
      <Table.Provider value={tableContext(game, false, 1)}>
        <InputPanel onMove={onMove} />
      </Table.Provider>,
    );

    expect(container.querySelector('.choice-subject')).toBeNull();
    expect(container.querySelectorAll('.options > button.answer-row [data-art="CrisisCard/RIOTS_NO_JUMP"]')).toHaveLength(2);
    fireEvent.click(screen.getAllByRole('button', { name: 'Choose the bottom option of Riots No Jump' })[0]);
    expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ option: 1, submits: false }), section('BOTTOM').event);
  });
});

describe('the auto-pass toggles', () => {
  const interrupt = (card: { type: string; value: number } | null) => ({ kind: 'PlayInterruptCardEvent', playerNumber: 1, card, calculationsModifier: null });
  const asked = (viewer: unknown) =>
    ({
      viewer,
      players: [{ number: 1, character: 'KARA_STARBUCK_THRACE', miracleTokens: 1 }],
      input: {
        kind: 'Decide',
        player: 1,
        action: 'PlayInterruptCardEvent',
        constraints: [],
        answers: { events: [interrupt(null), interrupt({ type: 'STRATEGIC_PLANNING', value: 3 })], shapes: [] },
      },
    }) as unknown as GameProjection;
  const renderInput = (projection: GameProjection, askedPlayer: number | null = 1) =>
    render(
      <Table.Provider value={tableContext(projection, false, askedPlayer)}>
        <InputPanel onMove={vi.fn()} />
      </Table.Provider>,
    );

  beforeEach(() => {
    window.localStorage.clear();
    useAutoPass.getState().load('game-1', 'user-1');
  });

  it("list every interrupt card and every card before a skill check by color, and the player's miracle ability", () => {
    renderInput(asked({ kind: 'PlayerViewer', playerNumber: 1 }));

    const pop = screen.getByRole('dialog', { name: 'Auto-pass' });
    const names = (section: string) =>
      within(within(pop).getByRole('region', { name: section }))
        .getAllByRole('radiogroup')
        .map((group) => group.getAttribute('aria-label'))
        .filter((name) => name !== `${section}: all`);
    // Leadership, Tactics, Piloting, Engineering
    expect(names('Interrupt cards')).toEqual(['Major Victory', 'Strategic Planning', 'Best of the Best', 'Evasive Manoeuvres', 'Run Interference', 'Calculations']);
    // Politics, Leadership, Tactics, Engineering
    expect(names('Before a skill check')).toEqual([
      'Investigative Committee',
      'Support the People',
      'At Any Cost',
      'Restore Order',
      'A Second Chance',
      'Guts and Initiative',
      'Jury Rigged',
      'Scientific Research',
    ]);
    expect(within(within(pop).getByRole('region', { name: 'Miracle ability' })).getByRole('radiogroup', { name: 'Secret Destiny' })).toBeTruthy();
  });

  it('pass for the viewer once a toggle skips every card offered, the button lit while one skips', () => {
    const { container } = renderInput(asked({ kind: 'PlayerViewer', playerNumber: 1 }));
    expect(screen.getByRole('button', { name: 'Pass' })).toBeTruthy();

    fireEvent.click(within(screen.getByRole('radiogroup', { name: 'Strategic Planning' })).getByRole('radio', { name: 'Pass once' }));

    expect(useAutoPass.getState().modes).toEqual({ [cardToggle('STRATEGIC_PLANNING')]: 'PASS_ONCE' });
    expect(screen.getByRole('status').textContent).toBe('Passing for you: Strategic Planning');
    expect(screen.queryByRole('button', { name: 'Pass' })).toBeNull();
    expect(container.querySelector('.auto-pass-open.on')).not.toBeNull();
  });

  it("set every option of a section at once, which shows a mode only while all its options have it", () => {
    renderInput(asked({ kind: 'PlayerViewer', playerNumber: 1 }));
    const all = screen.getByRole('radiogroup', { name: 'Interrupt cards: all' });
    const checked = (group: HTMLElement) => within(group).queryByRole('radio', { checked: true })?.closest('label')?.textContent ?? null;
    expect(checked(all)).toBe('Ask');

    fireEvent.click(within(all).getByRole('radio', { name: 'Pass' }));

    expect(checked(screen.getByRole('radiogroup', { name: 'Calculations' }))).toBe('Pass');
    expect(checked(screen.getByRole('radiogroup', { name: 'Investigative Committee' }))).toBe('Ask');
    expect(checked(all)).toBe('Pass');

    fireEvent.click(within(screen.getByRole('radiogroup', { name: 'Calculations' })).getByRole('radio', { name: 'Ask' }));
    expect(checked(all)).toBeNull();
  });

  it('are not there for an observer, who is never asked', () => {
    renderInput({ ...asked({ kind: 'Observer' }), input: { kind: 'Waiting', topic: null } } as unknown as GameProjection, null);

    expect(screen.queryByRole('button', { name: 'Auto-pass' })).toBeNull();
  });
});
