import { act, fireEvent, render, screen } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ArtPreview } from '../art/Art';
import { BoardSvg } from '../table/board/BoardSvg';
import { Table, tableContext } from '../table/tableContext';
import type { GameProjection } from '../wire/types';
import { moves } from './answers';
import { AnswerPopover } from './AnswerPopover';
import { AnsweringContext, offerOf } from './boardAnswers';
import { clickTarget, useBoardClicks } from './boardClicks';
import { ConfirmMove } from './ConfirmMove';
import { clearPlace } from './Destination';
import { useSelection } from './selection';

const move = (destination: string, discardCard: unknown = null) => ({ kind: 'MoveEvent', playerNumber: 1, destination, discardCard });
const place = (location: string) => ({ location, characters: [], damaged: false });
const card = { type: 'EXECUTIVE_ORDER', value: 1 };
const activation = { launchShipType: null, launchLocation: null, humanFighterId: 3, moveLocation: 'GALACTICA_SPACE_1', attackCylonShipId: null, escortCivilianShipId: null };
const game = {
  viewer: { kind: 'PlayerViewer', playerNumber: 1 },
  objective: 'IONIAN_NEBULA',
  players: [{ number: 1, character: 'WILLIAM_ADAMA', location: 'COMMAND' }, { number: 2, character: 'LAURA_ROSLIN', location: 'PRESIDENTS_OFFICE' }],
  galactica: {
    locations: ['COMMAND', 'RESEARCH_LAB', 'SICKBAY', 'PRESS_ROOM', 'GALACTICA_SPACE_1'].map(place),
    ships: [{ id: 3, type: 'VIPER', location: 'GALACTICA_SPACE_1', pilot: null, damage: [], cargo: null }],
    reserves: [],
    damagedVipers: [],
    boardingParty: [],
  },
  ionianNebula: {
    traumaPool: 30,
    locationTrauma: [{ location: 'SICKBAY', token: null }],
    allies: [
      { card: 'SAUL_TIGH', location: 'RESEARCH_LAB', hasToken: true, token: 'BENEVOLENT', placedBy: 2 },
      { card: 'ELLEN_TIGH', location: 'PRESS_ROOM', hasToken: true, token: null, placedBy: null },
    ],
    crossroads: null,
  },
  input: {
    kind: 'Decide',
    player: 1,
    action: 'MoveEvent',
    constraints: [],
    topic: null,
    answers: {
      events: [move('RESEARCH_LAB'), move('SICKBAY'), { kind: 'ActivateViperEvent', playerNumber: 1, activation }],
      shapes: [{ example: move('PRESS_ROOM', card), pick: { kind: 'SkillCardPick', component: 'discardCard', cards: [card], min: 1, max: 1, ordered: false, minStrength: 0 } }],
    },
  },
} as unknown as GameProjection;
const all = moves(game.input);
const table = tableContext(game, false, 1);

const onMove = vi.fn();
const click = (location: string) => act(() => clickTarget(all, { type: 'location', location }, { x: 100, y: 100 }, table, vi.fn()));
const shown = () => screen.queryByRole('group');
const tokens = () => [...document.querySelectorAll('.destination .preview-token')].map((line) => line.textContent);

beforeEach(() => {
  useSelection.getState().clear();
  useBoardClicks.getState().set('CONFIRM');
  onMove.mockClear();
  render(
    <Table.Provider value={table}>
      <AnsweringContext.Provider value={{ offer: offerOf(all, []), onTarget: vi.fn() }}>
        <BoardSvg />
        <ArtPreview />
        <AnswerPopover onMove={onMove} />
        <ConfirmMove onMove={onMove} />
      </AnsweringContext.Provider>
    </Table.Provider>,
  );
});

describe('the location a click sends a character to', () => {
  it('shows with its ally and trauma token while the move waits for its confirmation, and goes with the question', () => {
    click('RESEARCH_LAB');
    expect(shown()).toHaveAccessibleName('Research Lab');
    expect(shown()!.querySelector('[data-ally="SAUL_TIGH"]')).not.toBeNull();
    expect(tokens()).toEqual(['Ally token: benevolent, placed by Laura Roslin']);

    click('SICKBAY');
    expect(shown()).toHaveAccessibleName('Sickbay');
    expect(tokens()).toEqual(['Location token: unknown, placed by fate']);

    fireEvent.click(screen.getByRole('button', { name: 'Cancel' }));
    expect(shown()).toBeNull();
  });

  it('is part of the question: a click on it answers nothing and takes nothing back', () => {
    click('RESEARCH_LAB');
    fireEvent.click(shown()!);
    expect(shown()).not.toBeNull();
    fireEvent.click(screen.getByRole('button', { name: 'Move' }));
    expect(onMove).toHaveBeenCalledOnce();
    expect(shown()).toBeNull();
  });

  it('shows beside the card the move costs too', () => {
    click('PRESS_ROOM');
    expect(screen.getByRole('dialog', { name: 'what it takes' })).toBeInTheDocument();
    expect(shown()).toHaveAccessibleName('Press Room');
    expect(tokens()).toEqual(['Ally token: unknown, placed by fate']);
  });

  it('is nothing for a ship that moves', () => {
    click('GALACTICA_SPACE_1');
    expect(useSelection.getState().asking).not.toBeNull();
    expect(shown()).toBeNull();
  });

  it('comes up once: hovering the same location meanwhile shows it no second time, another one shows', () => {
    const hover = (location: string) => fireEvent.pointerEnter(document.querySelector(`[data-location="${location}"] .location-hotspot`)!);
    const hovered = () => document.querySelector('.hover-pop .art-preview');
    hover('RESEARCH_LAB');
    expect(hovered()).not.toBeNull();
    click('RESEARCH_LAB');
    expect(hovered()).toBeNull();
    hover('RESEARCH_LAB');
    expect(hovered()).toBeNull();
    hover('SICKBAY');
    expect(hovered()).not.toBeNull();

    fireEvent.click(screen.getByRole('button', { name: 'Cancel' }));
    hover('RESEARCH_LAB');
    expect(hovered()).not.toBeNull();
  });
});

describe('its place', () => {
  const window = { width: 1000, height: 800 };
  const location = { x: 450, y: 400, width: 80, height: 100 };
  const asks = { x: 440, y: 510, width: 100, height: 40 };
  const overlaps = (size: { width: number; height: number }, { x, y, scale }: ReturnType<typeof clearPlace>, box: typeof location) =>
    x < box.x + box.width && box.x < x + size.width * scale && y < box.y + box.height && box.y < y + size.height * scale;

  it('covers neither the location nor what asks, whole where it has the room and smaller where not', () => {
    const size = { width: 300, height: 300 };
    const whole = clearPlace(size, window, location, asks);
    expect(whole.scale).toBe(1);
    const large = { width: 600, height: 600 };
    const smaller = clearPlace(large, window, location, asks);
    expect(smaller.scale).toBeLessThan(1);
    for (const box of [location, asks]) {
      expect(overlaps(size, whole, box)).toBe(false);
      expect(overlaps(large, smaller, box)).toBe(false);
    }
  });

  it('covers the location where it would be too small beside it, never what asks', () => {
    const size = { width: 600, height: 400 };
    const narrow = { width: 400, height: 400 };
    const middle = { x: 160, y: 170, width: 80, height: 100 };
    const below = { x: 150, y: 350, width: 100, height: 40 };
    const place = clearPlace(size, narrow, middle, below);
    expect(overlaps(size, place, middle)).toBe(true);
    expect(overlaps(size, place, below)).toBe(false);
  });
});
