import { fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router';
import { afterEach, describe, expect, it } from 'vitest';
import { useReference } from '../reference/ReferenceDrawer';
import { useSettings } from '../settings/SettingsDialog';
import { Table, tableContext } from '../tableContext';
import type { GameProjection, SkillCard, SkillCheckProjection } from '../../wire/types';
import { TurnPanel } from './TurnPanel';

const SCOUT = { type: 'LAUNCH_SCOUT', value: 2 } as unknown as SkillCard;
const ORDER = { type: 'EXECUTIVE_ORDER', value: 1 } as unknown as SkillCard;

// An "Investigative Committee" check: Laura Roslin put in a Launch Scout face up, the Destiny deck an Executive Order.
const CHECK = {
  type: null,
  colors: ['TACTICS'],
  targetPlayer: null,
  difficulty: 5,
  partialPass: null,
  failPreventedFrom: null,
  moraleLostAtOrBelow: null,
  miracleFrom: null,
  playedBefore: null,
  playedBeforeRevealed: false,
  investigated: true,
  shownCards: [{ player: 2, cards: [SCOUT] }],
  cards: { count: 1, cards: null },
  matchingPile: null,
  nonMatchingPile: null,
  resolvedAbilities: null,
  emergencyDeclared: false,
  politicsCountPositive: false,
  zeroStrengthColor: null,
  effects: null,
  strength: null,
  standing: null,
  totalStrength: null,
  result: null,
  passResultReplaced: false,
  failResultPrevented: false,
} as unknown as SkillCheckProjection;

function renderTurn(check: SkillCheckProjection) {
  const game = {
    viewer: { kind: 'PlayerViewer', playerNumber: 1 },
    turn: { currentPlayer: 1, actingPlayer: 1 },
    players: [
      { number: 1, character: 'WILLIAM_ADAMA' },
      { number: 2, character: 'LAURA_ROSLIN' },
    ],
    skillCheck: check,
    input: null,
  } as unknown as GameProjection;
  return render(
    <MemoryRouter>
      <Table.Provider value={tableContext(game, false, 1)}>
        <TurnPanel name="Game" connection="open" room={null} />
      </Table.Provider>
    </MemoryRouter>,
  );
}

// the groups of a frame's cards: whose portrait leads them, if any, and how many cards follow
function groups(frame: string) {
  const legend = screen.getByText(frame, { selector: 'legend' });
  return [...legend.parentElement!.querySelectorAll('.player-cards')].map((group) => [
    group.querySelector('.pile-player')?.getAttribute('title') ?? null,
    group.querySelectorAll('.reveal-tile, .card-tile, img').length > 0,
  ]);
}

// the rows of a button's tip: its name, a note, its hotkey
function tipRows(button: HTMLElement): string[] {
  const tip = document.getElementById(button.getAttribute('aria-describedby')!)!;
  return [...tip.children].map((row) => row.textContent ?? '');
}

describe("the turn panel's tab", () => {
  afterEach(() => {
    useReference.getState().close();
    useSettings.getState().hide();
  });

  it("holds the reference's book and the settings' gear, each naming itself and its hotkey in its tip, one open at a time", () => {
    renderTurn(CHECK);
    const book = screen.getByRole('button', { name: 'Reference' });
    const gear = screen.getByRole('button', { name: 'Settings' });

    expect(tipRows(book)).toEqual(['Reference', 'hotkey: R']);
    expect(tipRows(gear)).toEqual(['Settings', 'hotkey: S']);
    expect(book.closest('.tab-links')).toBe(gear.closest('.tab-links'));
    fireEvent.click(book);
    expect(useReference.getState().open).toBe(true);
    expect(book).toHaveAttribute('aria-expanded', 'true');
    fireEvent.click(gear);
    expect(useSettings.getState().open).toBe(true);
    expect(useReference.getState().open).toBe(false);
  });
});

describe('the turn panel during a skill check', () => {
  it('shows the cards put in face up in their own frame until the shuffle', () => {
    renderTurn(CHECK);

    expect(screen.getByText('Face up', { selector: 'legend' })).toBeTruthy();
    expect(screen.queryByText('Matching', { selector: 'legend' })).toBeNull();
  });

  it('once divided, names in the piles who put a card in face up, after the Destiny cards, and drops the face-up frame', () => {
    renderTurn({ ...CHECK, cards: { count: 0, cards: [] }, matchingPile: [SCOUT, ORDER], nonMatchingPile: [], strength: 3 } as unknown as SkillCheckProjection);

    expect(screen.queryByText('Face up', { selector: 'legend' })).toBeNull();
    expect(groups('Matching')).toEqual([
      [null, true],
      [expect.stringContaining('Played by'), true],
    ]);
  });
});
describe("the turn panel's encounter", () => {
  function renderEncounter(token: string | null, extra: Record<string, unknown> = {}, step = 'MOVEMENT', crisisCards: string[] = []) {
    const game = {
      viewer: { kind: 'PlayerViewer', playerNumber: 2 },
      turn: { currentPlayer: 1, actingPlayer: 1, step, crisisCards, allyEncounter: { card: 'SAUL_TIGH', token } },
      players: [{ number: 1, character: 'WILLIAM_ADAMA' }],
      skillCheck: null,
      input: null,
      ...extra,
    } as unknown as GameProjection;
    return render(
      <MemoryRouter>
        <Table.Provider value={tableContext(game, false, 2)}>
          <TurnPanel name="Game" connection="open" room={null} />
        </Table.Provider>
      </MemoryRouter>,
    ).container;
  }
  const shown = (panel: HTMLElement) => [...panel.querySelectorAll('.turn-cards .stack-card')].map((card) => card.querySelector('.art')?.getAttribute('data-art'));

  it('lays the Ally Card in the Movement step, with its token and the result it picked', () => {
    const panel = renderEncounter('ANTAGONISTIC');
    expect(shown(panel)).toEqual(['AllyCard/SAUL_TIGH']);
    const card = panel.querySelector('.turn-cards .stack-card')!;
    expect(card.querySelector('.ally-result')?.getAttribute('data-result')).toBe('lower');
    expect(card.querySelector('.encounter-token')?.getAttribute('alt')).toBe('Antagonistic trauma token');
    // on the lower result's icon
    expect(card.querySelector('.encounter-token')?.classList).toContain('lower');
  });

  it('lights no result for a disaster', () => {
    const panel = renderEncounter('DISASTER');
    expect(panel.querySelector('.ally-result')).toBeNull();
    expect(panel.querySelector('.encounter-token')?.getAttribute('alt')).toBe('Disaster trauma token');
    expect(panel.querySelector('.encounter-token')?.classList).toContain('between');
  });

  it('leaves the Ally Card out once the Movement step is over', () => {
    expect(shown(renderEncounter('ANTAGONISTIC', {}, 'ACTION'))).toEqual([]);
    expect(shown(renderEncounter('ANTAGONISTIC', {}, 'CRISIS', ['WATER_SABOTAGED']))).toEqual(['CrisisCard/WATER_SABOTAGED']);
  });

  it('shows the ally drawn in place of the one met while a player puts his token on it, on top in any step', () => {
    const ionianNebula = {
      allies: [
        { card: 'AARON_DORAL', location: 'ADMINISTRATION', hasToken: true, token: null, placedBy: null },
        { card: 'TOM_ZAREK', location: 'ADMINISTRATION', hasToken: false, token: null, placedBy: null },
      ],
    };
    const input = { kind: 'WaitingFor', player: 1, action: 'PlaceTraumaOnAllyEvent', topic: null };
    const panel = renderEncounter('BENEVOLENT', { ionianNebula, input });
    expect(shown(panel)).toEqual(['AllyCard/TOM_ZAREK']);
    expect(panel.querySelector('.encounter-token')).toBeNull();
    expect(panel.querySelector('.ally-result')).toBeNull();

    // a replacement in the Crisis step lies on top of the Crisis Card
    const crisis = renderEncounter(null, { ionianNebula, input }, 'CRISIS', ['WATER_SABOTAGED']);
    expect(shown(crisis)).toEqual(['AllyCard/TOM_ZAREK', 'CrisisCard/WATER_SABOTAGED']);
    expect(crisis.querySelector('.turn-cards .stack-card')!.classList).toContain('active');
  });
});

describe('the turn panel of a game over', () => {
  it('shows the turn it ended in and nothing under it: the input panel shows the results', () => {
    const game = {
      viewer: { kind: 'PlayerViewer', playerNumber: 1 },
      turn: { number: 23, currentPlayer: 1, actingPlayer: 1, step: 'CRISIS', crisisCards: ['WATER_SABOTAGED'], endedEarly: true },
      players: [{ number: 1, character: 'WILLIAM_ADAMA' }],
      skillCheck: CHECK,
      outcome: { winner: 'CYLONS', winners: [] },
      input: { kind: 'Over' },
    } as unknown as GameProjection;
    const panel = render(
      <MemoryRouter>
        <Table.Provider value={tableContext(game, false, 1)}>
          <TurnPanel name="Game" connection="open" room={null} />
        </Table.Provider>
      </MemoryRouter>,
    ).container;

    expect(screen.getByRole('heading', { name: 'Turn 23: William Adama' })).toBeTruthy();
    expect(panel.querySelector('.turn-body')).toBeNull();
    expect(panel.querySelector('.note')).toBeNull();
  });
});
