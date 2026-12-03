import { fireEvent, render, renderHook, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { SoundSwitch, useSound, useYourMoveSound, type SoundMode } from './sound';

let played = 0;

class FakeAudio {
  volume = 1;
  play() {
    played++;
    return Promise.resolve();
  }
}

beforeEach(() => {
  played = 0;
  window.localStorage.clear();
  useSound.setState({ mode: 'TURN' });
  vi.stubGlobal('Audio', FakeAudio);
});

afterEach(() => {
  vi.unstubAllGlobals();
});

type Table = { move: boolean | null; turn: boolean | null };

function play(mode: SoundMode, tables: Table[]) {
  useSound.setState({ mode });
  const { rerender } = renderHook(({ move, turn }) => useYourMoveSound(move, turn), { initialProps: { move: null, turn: null } as Table });
  for (const table of tables) {
    rerender(table);
  }
  return played;
}

// the turn comes, the viewer decides twice in it, the turn goes, then a skill check asks him during another's turn
const GAME: Table[] = [
  { move: false, turn: false },
  { move: false, turn: true },
  { move: true, turn: true },
  { move: false, turn: true },
  { move: true, turn: true },
  { move: false, turn: false },
  { move: true, turn: false },
];

describe('useYourMoveSound', () => {
  it('plays when the turn passes to the viewer', () => {
    expect(play('TURN', GAME)).toBe(1);
  });

  it('plays for every decision the game comes to the viewer with', () => {
    expect(play('MOVE', GAME)).toBe(3);
  });

  it('stays quiet when off', () => {
    expect(play('OFF', GAME)).toBe(0);
  });

  it('stays quiet when the first game comes while the viewer is asked', () => {
    expect(play('MOVE', [{ move: true, turn: true }])).toBe(0);
  });
});

describe('SoundSwitch', () => {
  it('keeps the picked mode in this browser and plays it', () => {
    render(<SoundSwitch />);

    fireEvent.click(screen.getByLabelText('Every decision'));

    expect(useSound.getState().mode).toBe('MOVE');
    expect(window.localStorage.getItem('frakkin:sound')).toBe('MOVE');
    expect(played).toBe(1);
  });

  it('plays nothing when turned off', () => {
    render(<SoundSwitch />);

    fireEvent.click(screen.getByLabelText('Off'));

    expect(useSound.getState().mode).toBe('OFF');
    expect(played).toBe(0);
  });
});
