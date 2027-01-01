import { act, renderHook } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { closesOnClick } from '../art/closeOnClick';
import type { Move } from '../input/answers';
import { useSelection } from '../input/selection';
import { useMobilePanel } from './MobilePanels';

afterEach(() => {
  useSelection.getState().clear();
});

function picker(kind: 'SkillCardPick' | 'ShipPick'): Move {
  return { option: 0, followup: null, event: { kind: 'MoveEvent' }, submits: true, pick: { kind } } as unknown as Move;
}

describe('useMobilePanel', () => {
  it("brings the turn's panel as a picker opens, and lets the player look at the board meanwhile", () => {
    const { result } = renderHook(() => useMobilePanel(true, true));
    expect(result.current.panel).toBe('board');

    act(() => useSelection.getState().startPick(picker('SkillCardPick')));
    expect(result.current.panel).toBe('turn');
    expect(result.current.previous).toBe('board');

    act(() => result.current.pick('board'));
    expect(result.current.panel).toBe('board');

    // the next destination's picker
    act(() => useSelection.getState().startPick(picker('SkillCardPick')));
    expect(result.current.panel).toBe('turn');
  });

  it("closes the board's popovers as the turn's panel comes, but none of the turn's own", () => {
    const close = vi.fn();
    const stop = closesOnClick({ shown: () => null, close });
    renderHook(() => useMobilePanel(true, true));

    act(() => useSelection.getState().startPick(picker('SkillCardPick')));
    expect(close).toHaveBeenCalledTimes(1);

    act(() => useSelection.getState().startPick(picker('SkillCardPick')));
    expect(close).toHaveBeenCalledTimes(1);
    stop();
  });

  it('stays on the board for a picker of ships, which the board takes', () => {
    const { result } = renderHook(() => useMobilePanel(true, true));

    act(() => useSelection.getState().startPick(picker('ShipPick')));
    expect(result.current.panel).toBe('board');
  });

  it('stays on the board for a picker that opens beside a click on it', () => {
    const { result } = renderHook(() => useMobilePanel(true, true));

    act(() => {
      useSelection.getState().pick({ type: 'location', location: 'COMMAND' }, { x: 1, y: 1 });
      useSelection.getState().startPick(picker('SkillCardPick'));
    });
    expect(result.current.panel).toBe('board');
  });

  it('keeps its panel for a picker in another layout, where the turn shows beside the board', () => {
    const { result } = renderHook(() => useMobilePanel(true, false));

    act(() => useSelection.getState().startPick(picker('SkillCardPick')));
    expect(result.current.panel).toBe('board');
  });
});

