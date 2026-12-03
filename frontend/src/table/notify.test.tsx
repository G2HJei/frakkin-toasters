import { act, fireEvent, render, renderHook, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { NotifySwitch, useNotify, useYourMoveNotice } from './notify';

const shown: { title: string; body?: string }[] = [];

class FakeNotification {
  static permission: NotificationPermission = 'granted';
  static answer: NotificationPermission = 'granted';
  static asked = 0;
  static async requestPermission() {
    FakeNotification.asked++;
    FakeNotification.permission = FakeNotification.answer;
    return FakeNotification.answer;
  }
  onclick: (() => void) | null = null;
  constructor(title: string, options?: NotificationOptions) {
    shown.push({ title, body: options?.body });
  }
  close() {}
}

let visibility: DocumentVisibilityState = 'hidden';

beforeEach(() => {
  shown.length = 0;
  visibility = 'hidden';
  FakeNotification.permission = 'granted';
  FakeNotification.answer = 'granted';
  FakeNotification.asked = 0;
  window.localStorage.clear();
  useNotify.setState({ on: true });
  vi.stubGlobal('Notification', FakeNotification);
  Object.defineProperty(document, 'visibilityState', { configurable: true, get: () => visibility });
});

afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

describe('useYourMoveNotice', () => {
  beforeEach(() => {
    vi.useFakeTimers();
  });

  it('notifies once when the move comes while the tab is hidden', () => {
    const { rerender } = renderHook(({ move }) => useYourMoveNotice(move, 'Galactica', 'Draw Skill Cards', 'g1', false), { initialProps: { move: false } });

    rerender({ move: true });
    rerender({ move: true });

    expect(shown).toHaveLength(1);
  });

  it('stays quiet while the tab is in front, and in a sandbox', () => {
    visibility = 'visible';
    const { rerender } = renderHook(({ move }) => useYourMoveNotice(move, 'Galactica', null, 'g1', false), { initialProps: { move: false } });
    rerender({ move: true });
    visibility = 'hidden';
    const sandbox = renderHook(({ move }) => useYourMoveNotice(move, 'Sandbox', null, 'g2', true), { initialProps: { move: false } });
    sandbox.rerender({ move: true });

    expect(shown).toEqual([]);
  });

  it('stays quiet when turned off, though the browser allows them', () => {
    useNotify.setState({ on: false });
    const { rerender } = renderHook(({ move }) => useYourMoveNotice(move, 'Galactica', null, 'g1', false), { initialProps: { move: false } });

    rerender({ move: true });

    expect(shown).toEqual([]);
  });
});

describe('NotifySwitch', () => {
  it('asks the browser on a click, and is on once it allows them', async () => {
    FakeNotification.permission = 'default';
    render(<NotifySwitch />);
    expect(screen.getByLabelText('Off')).toBeChecked();

    await act(async () => {
      fireEvent.click(screen.getByLabelText('On'));
    });

    expect(FakeNotification.asked).toBe(1);
    expect(screen.getByLabelText('On')).toBeChecked();
  });

  it('stays off when the browser isn\'t allowed to', async () => {
    FakeNotification.permission = 'default';
    FakeNotification.answer = 'denied';
    render(<NotifySwitch />);

    await act(async () => {
      fireEvent.click(screen.getByLabelText('On'));
    });

    expect(screen.getByText('Blocked by the browser')).toBeInTheDocument();
    expect(screen.queryByRole('radiogroup')).toBeNull();
  });

  it('keeps off in this browser without asking it again', () => {
    render(<NotifySwitch />);

    fireEvent.click(screen.getByLabelText('Off'));
    fireEvent.click(screen.getByLabelText('On'));
    fireEvent.click(screen.getByLabelText('Off'));

    expect(useNotify.getState().on).toBe(false);
    expect(window.localStorage.getItem('frakkin:notify')).toBe('OFF');
    expect(FakeNotification.asked).toBe(0);
  });

  it('shows nothing in a browser without notifications', () => {
    vi.unstubAllGlobals();
    const { container } = render(<NotifySwitch />);

    expect(container).toBeEmptyDOMElement();
  });
});
