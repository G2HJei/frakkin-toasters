import { fireEvent, render, screen, within } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { InputPanel } from './InputPanel';
import { cardToggle, useAutoPass } from './autoPass';
import { Table, tableContext } from '../table/tableContext';
import type { GameProjection } from '../wire/types';

describe('the auto-pass toggles', () => {
  const interrupt = (card: { type: string; value: number } | null) => ({ kind: 'PlayInterruptCardEvent', playerNumber: 1, card, calculationsModifier: null });
  const asked = (viewer: unknown, player: Record<string, unknown> = {}) =>
    ({
      viewer,
      players: [{ number: 1, character: 'KARA_STARBUCK_THRACE', miracleTokens: 1, human: true, revealedCylon: false, infiltrating: false, ...player }],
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

  it("list every interrupt card and every card before a skill check, and the player's miracle ability", () => {
    renderInput(asked({ kind: 'PlayerViewer', playerNumber: 1 }));

    const pop = screen.getByRole('dialog', { name: 'Auto-pass' });
    const names = (section: string) =>
      within(within(pop).getByRole('region', { name: section }))
        .getAllByRole('radiogroup')
        .map((group) => group.getAttribute('aria-label'))
        .filter((name) => name !== `${section}: all`);
    expect(names('Interrupt cards').sort()).toEqual(['Best of the Best', 'Calculations', 'Change of Plans', 'Declare Emergency', 'Evasive Manoeuvres', 'Major Victory', 'Political Prowess', 'Run Interference', 'Strategic Planning']);
    expect(names('Before a skill check').sort()).toEqual([
      'A Second Chance',
      'At Any Cost',
      'Guts and Initiative',
      'Investigative Committee',
      'Jury Rigged',
      'Restore Order',
      'Scientific Research',
      'Support the People',
    ]);
    expect(within(within(pop).getByRole('region', { name: 'Miracle ability' })).getByRole('radiogroup', { name: 'Secret Destiny' })).toBeTruthy();
  });

  // Revealed Cylons can't use the abilities of Skill Cards (rule 6.1.2.3), and their character's are ignored (rule
  // 6.1.2.2): nothing is left to pass on.
  it('show no auto-pass to a revealed Cylon', () => {
    renderInput(asked({ kind: 'PlayerViewer', playerNumber: 1 }, { human: false, revealedCylon: true, miracleTokens: 0 }));

    expect(screen.queryByRole('button', { name: 'Auto-pass' })).toBeNull();
    expect(screen.queryByRole('dialog', { name: 'Auto-pass' })).toBeNull();
  });

  // A Cylon Leader's character abilities always apply (rule 6.2.1.2), the abilities of Skill Cards only while he is
  // Infiltrating (rules 6.2.1, 6.2.3.2).
  it("list a Cylon Leader's miracle ability, and the cards only while he is Infiltrating", () => {
    const leader = { character: 'CAPRICA_SIX', human: false };
    const sections = () => within(screen.getByRole('dialog', { name: 'Auto-pass' })).getAllByRole('region').map((region) => region.getAttribute('aria-label'));

    const outside = renderInput(asked({ kind: 'PlayerViewer', playerNumber: 1 }, leader));
    expect(sections()).toEqual(['Miracle ability']);
    expect(screen.getByRole('radiogroup', { name: 'Human Delusion' })).toBeTruthy();
    outside.unmount();

    renderInput(asked({ kind: 'PlayerViewer', playerNumber: 1 }, { ...leader, human: true, infiltrating: true }));
    expect(sections()).toEqual(['Interrupt cards', 'Before a skill check', 'Miracle ability']);
  });

  it('pass for the viewer once a toggle skips every card offered', () => {
    renderInput(asked({ kind: 'PlayerViewer', playerNumber: 1 }));
    expect(screen.getByRole('button', { name: 'Pass' })).toBeTruthy();

    fireEvent.click(within(screen.getByRole('radiogroup', { name: 'Strategic Planning' })).getByRole('radio', { name: 'Pass once' }));

    expect(useAutoPass.getState().modes).toEqual({ [cardToggle('STRATEGIC_PLANNING')]: 'PASS_ONCE' });
    expect(screen.queryByRole('button', { name: 'Pass' })).toBeNull();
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
