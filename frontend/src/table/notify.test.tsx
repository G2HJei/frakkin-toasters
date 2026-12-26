import { act, renderHook } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { useYourMoveIcon, useYourMoveNotice } from './notify';

let visibility: DocumentVisibilityState = 'hidden';

beforeEach(() => {
  visibility = 'hidden';
  document.title = 'Galactica';
  vi.useFakeTimers();
  vi.spyOn(document, 'visibilityState', 'get').mockImplementation(() => visibility);
});

afterEach(() => {
  vi.useRealTimers();
  vi.restoreAllMocks();
});

const second = () => act(() => void vi.advanceTimersByTime(1000));

describe('useYourMoveNotice', () => {
  it('flashes the title while the tab is hidden and the move waits, until the tab shows', () => {
    const { rerender } = renderHook(({ move }) => useYourMoveNotice(move, 'Galactica', false), { initialProps: { move: false } });
    second();
    expect(document.title).toBe('Galactica');

    rerender({ move: true });
    second();
    expect(document.title).toBe('▶ Your move');
    second();
    expect(document.title).toBe('Galactica');

    second();
    visibility = 'visible';
    act(() => void document.dispatchEvent(new Event('visibilitychange')));
    expect(document.title).toBe('Galactica');
    second();
    expect(document.title).toBe('Galactica');
  });

  it('leaves the title alone in a sandbox', () => {
    renderHook(() => useYourMoveNotice(true, 'Galactica', true));
    second();

    expect(document.title).toBe('Galactica');
  });
});

describe('useYourMoveIcon', () => {
  const icon = document.createElement('link');

  beforeEach(() => {
    icon.rel = 'icon';
    icon.setAttribute('href', '/logo.svg');
    document.head.append(icon);
  });

  afterEach(() => icon.remove());

  it('marks the tab while the move waits', () => {
    const { rerender } = renderHook(({ move }) => useYourMoveIcon(move), { initialProps: { move: false } });
    expect(icon.getAttribute('href')).toBe('/logo.svg');

    rerender({ move: true });
    expect(icon.getAttribute('href')).toBe('/favicon-move.svg');

    rerender({ move: false });
    expect(icon.getAttribute('href')).toBe('/logo.svg');
  });

  it('takes the mark off as the user leaves the table with his move waiting', () => {
    const { unmount } = renderHook(() => useYourMoveIcon(true));
    expect(icon.getAttribute('href')).toBe('/favicon-move.svg');

    unmount();
    expect(icon.getAttribute('href')).toBe('/logo.svg');
  });
});
