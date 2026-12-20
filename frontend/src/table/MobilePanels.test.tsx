import { act, fireEvent, render, renderHook, screen, within } from '@testing-library/react';
import { MemoryRouter } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import type { Room } from '../api/queries';
import { closesOnClick } from '../art/closeOnClick';
import type { Move } from '../input/answers';
import { useSelection } from '../input/selection';
import { mobilePanels, PanelSwitch, useMobilePanel } from './MobilePanels';
import { useSettings } from './settings/SettingsDialog';

function renderSwitch({ room = null as Room | null, onPick = vi.fn() } = {}) {
  render(
    <MemoryRouter>
      <PanelSwitch panel="board" previous="log" panels={mobilePanels(true)} onPick={onPick} yourMove={false} unread={0} chatIn="chat" room={room} />
    </MemoryRouter>,
  );
  return { onPick, menu: screen.getByRole('dialog', { name: 'panels', hidden: true }) };
}

afterEach(() => {
  useSettings.getState().hide();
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

  it('keeps its panel for a picker in another layout, where the turn shows beside the board', () => {
    const { result } = renderHook(() => useMobilePanel(true, false));

    act(() => useSelection.getState().startPick(picker('SkillCardPick')));
    expect(result.current.panel).toBe('board');
  });
});

describe('PanelSwitch', () => {
  it('lists the way back and the settings, a line, the panels, then the double tap', () => {
    const { menu } = renderSwitch();

    expect([...menu.children].map((row) => (row.tagName === 'HR' ? '---' : row.textContent))).toEqual([
      'Back to games',
      'Settings',
      '---',
      'Players',
      'Chat',
      'Log',
      'Board',
      'Turn',
      'Double tap for previous',
    ]);
    expect(within(menu).getByRole('link', { name: 'Back to games', hidden: true })).toHaveAttribute('href', '/play');
  });

  it('opens the settings without picking a panel, and counts what needs the players there', () => {
    const room = { mode: 'STANDARD', status: 'RUNNING', vacantSeats: [3], votes: [] } as unknown as Room;
    const { menu, onPick } = renderSwitch({ room });

    const settings = within(menu).getByRole('button', { name: 'Settings: 1 vacant seat', hidden: true });
    expect(settings).toHaveTextContent('1');
    fireEvent.click(settings);
    expect(useSettings.getState().open).toBe(true);
    expect(onPick).not.toHaveBeenCalled();
  });

  it('goes back to the panel before on a double tap, but not on a tap soon after a pick', () => {
    const { menu, onPick } = renderSwitch();
    const face = screen.getByRole('button', { name: 'Panels: Board' });

    fireEvent.click(face);
    fireEvent.click(within(menu).getByRole('button', { name: 'Turn', hidden: true }));
    fireEvent.click(face);
    expect(onPick.mock.calls).toEqual([['turn']]);
    fireEvent.click(face);
    expect(onPick.mock.calls).toEqual([['turn'], ['log']]);
  });
});
