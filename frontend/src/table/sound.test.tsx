import { renderHook } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { useYourMoveSound, type Waits } from './sound';

let played = 0;

class FakeAudio {
  volume = 1;
  play() {
    played++;
    return Promise.resolve();
  }
}

// where the page is: in front, its tab in the background, or its window behind another program's
function page(where: 'FRONT' | 'HIDDEN' | 'UNFOCUSED') {
  vi.spyOn(document, 'hidden', 'get').mockReturnValue(where === 'HIDDEN');
  vi.spyOn(document, 'hasFocus').mockReturnValue(where === 'FRONT');
}

beforeEach(() => {
  played = 0;
  vi.stubGlobal('Audio', FakeAudio);
  page('HIDDEN');
});

afterEach(() => {
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

function play(waits: Waits[], on = true) {
  const { rerender } = renderHook(({ now }) => useYourMoveSound(now, on), { initialProps: { now: null as Waits | null } });
  for (const now of waits) {
    rerender({ now });
  }
  return played;
}

describe('useYourMoveSound', () => {
  it('plays each time the game begins to wait for the viewer', () => {
    expect(play(['NONE', 'MOVE', 'MOVE', 'NONE', 'MOVE'])).toBe(2);
  });

  it('plays as he may choose his cards ahead, and again as his turn comes, not when they were played for him', () => {
    expect(play(['NONE', 'CARDS_AHEAD', 'CARDS_AHEAD'])).toBe(1);
    expect(play(['CARDS_AHEAD', 'MOVE'])).toBe(2);
    expect(play(['CARDS_AHEAD', 'NONE'])).toBe(2);
  });

  it('plays while another window lies over the page, not while it is in front', () => {
    page('UNFOCUSED');
    expect(play(['NONE', 'MOVE'])).toBe(1);

    page('FRONT');
    expect(play(['NONE', 'MOVE'])).toBe(1);
  });

  it('stays quiet when off, and when the page opens while the game waits', () => {
    expect(play(['NONE', 'MOVE'], false)).toBe(0);
    expect(play(['MOVE', 'MOVE'])).toBe(0);
  });

  it('stays quiet about a wait that began in front, or before it was turned on', () => {
    page('FRONT');
    const { rerender } = renderHook(({ on }) => useYourMoveSound('MOVE', on), { initialProps: { on: false } });
    page('HIDDEN');
    rerender({ on: true });

    expect(played).toBe(0);
  });
});
