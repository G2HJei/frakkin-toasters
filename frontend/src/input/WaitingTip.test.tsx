import { act, render } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { TIPS } from '../labels/tips';
import { Table, tableContext } from '../table/tableContext';
import type { GameProjection } from '../wire/types';
import { InputPanel } from './InputPanel';
import { nextTip, TIP_SHOWN_FOR } from './WaitingTip';

describe('the tips while the game waits', () => {
  const players = [
    { number: 1, character: 'KARA_STARBUCK_THRACE', miracleTokens: 1, human: true, revealedCylon: false, infiltrating: false },
    { number: 2, character: 'LAURA_ROSLIN', miracleTokens: 1, human: true, revealedCylon: false, infiltrating: false },
  ];
  const game = (input: unknown, viewer: unknown = { kind: 'PlayerViewer', playerNumber: 1 }) => ({ viewer, players, input }) as unknown as GameProjection;
  const waitingFor2 = { kind: 'WaitingFor', players: [2], action: 'DrawSkillCardsEvent', topic: null };
  const renderPanel = (projection: GameProjection, sandbox = false) =>
    render(
      <Table.Provider value={tableContext(projection, sandbox, null)}>
        <InputPanel onMove={vi.fn()} />
      </Table.Provider>,
    );
  const tip = () => document.querySelector('.waiting-tip');

  afterEach(() => vi.useRealTimers());

  it('goes through every tip before one comes again', () => {
    const tips = TIPS.map(() => nextTip());

    expect(new Set(tips).size).toBe(TIPS.length);
  });

  it('shows one while the game waits for another seat, and the next after a while', () => {
    vi.useFakeTimers();
    renderPanel(game(waitingFor2));

    const first = tip()!.textContent.replace(/^Tip/, '');
    expect(TIPS).toContain(first);
    act(() => void vi.advanceTimersByTime(TIP_SHOWN_FOR));
    expect(tip()!.textContent).not.toBe(`Tip${first}`);
  });

  it('shows one while a secret input may be anyone’s', () => {
    renderPanel(game({ kind: 'Waiting', topic: null }));

    expect(tip()).not.toBeNull();
  });

  it('is not there while the viewer is asked, once the game is over, or in a sandbox', () => {
    const asked = renderPanel(game({ kind: 'Decide', player: 1, action: 'DrawSkillCardsEvent', constraints: [], answers: null, topic: null, passToggles: [], pass: null }));
    expect(tip()).toBeNull();
    asked.unmount();

    const over = renderPanel({ ...game({ kind: 'Over' }), outcome: { winner: 'HUMANS', winners: [1, 2] } } as unknown as GameProjection);
    expect(tip()).toBeNull();
    over.unmount();

    renderPanel(game(waitingFor2, { kind: 'SandboxObserver' }), true);
    expect(tip()).toBeNull();
  });
});
