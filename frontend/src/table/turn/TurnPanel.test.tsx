import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router';
import { afterEach, describe, expect, it } from 'vitest';
import { Table, tableContext } from '../tableContext';
import type { GameProjection, LogEntry, PicksAtOnce, SkillCard, SkillCheckProjection } from '../../wire/types';
import { TurnPanel } from './TurnPanel';
import { idlePlayback, usePlayback } from '../playback';
import type { CheckStory, LogLine } from '../log/story';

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
        <TurnPanel />
      </Table.Provider>
    </MemoryRouter>,
  );
}

describe('the die roll', () => {
  const renderRoll = (roll: Record<string, unknown>) => {
    const dieRoll = { value: 5, cards: ['CALCULATIONS'], modifier: 1, result: 6, abilities: [], fixed: false, kind: 'OTHER', source: null, steps: null, outcome: null, ...roll };
    const game = {
      viewer: { kind: 'PlayerViewer', playerNumber: 1 },
      turn: { currentPlayer: 1, actingPlayer: 1, dieRoll },
      players: [{ number: 1, character: 'SAMUEL_T_ANDERS' }],
      input: null,
    } as unknown as GameProjection;
    return render(
      <MemoryRouter>
        <Table.Provider value={tableContext(game, false, 1)}>
          <TurnPanel />
        </Table.Provider>
      </MemoryRouter>,
    ).container;
  };

  it('shows what the cards on it change, but none beside a result an ability set', () => {
    expect(renderRoll({}).querySelector('.die-roll .modifier')).toHaveTextContent('+1');
    const set = renderRoll({ value: 8, result: 8, fixed: true, abilities: ['LONGSHOT'] });
    expect(set.querySelector('.die-roll .result')).toHaveTextContent('8');
    expect(set.querySelector('.die-roll .modifier')).toBeNull();
  });
});

describe('what several players pick at once', () => {
  const renderPicks = (picks: PicksAtOnce) => {
    const game = {
      viewer: { kind: 'PlayerViewer', playerNumber: 1 },
      turn: { currentPlayer: 1, actingPlayer: 1 },
      players: [
        { number: 1, character: 'WILLIAM_ADAMA' },
        { number: 2, character: 'LAURA_ROSLIN' },
        { number: 3, character: 'SAUL_TIGH' },
      ],
      input: { kind: 'WaitingFor', players: [3], action: picks.action, topic: null },
      picks,
    } as unknown as GameProjection;
    render(
      <MemoryRouter>
        <Table.Provider value={tableContext(game, false, 1)}>
          <TurnPanel />
        </Table.Provider>
      </MemoryRouter>,
    );
    return screen.getAllByRole('listitem').filter((item) => item.classList.contains('pile-row'));
  };
  const cardsOf = (row: HTMLElement) => [...row.querySelectorAll('.tile')].map((tile) => tile.getAttribute('title') ?? tile.querySelector('img')?.getAttribute('alt'));

  it('names the colors each draws, who draws nothing, and who still decides', () => {
    const rows = renderPicks({
      action: 'PickDrawEvent',
      players: [
        { player: 1, picked: true, draws: ['LEADERSHIP', 'TACTICS', 'TACTICS'], discards: null },
        { player: 2, picked: true, draws: [], discards: null },
        { player: 3, picked: false, draws: null, discards: null },
      ],
    });

    expect(screen.getByRole('group', { name: 'Skill Cards to draw · 2 of 3 decided' })).toBeInTheDocument();
    expect(rows[0]).toHaveTextContent('William Adama');
    expect(cardsOf(rows[0])).toEqual(['1 leadership', '2 tactics']);
    expect(rows[1]).toHaveTextContent('Laura Roslindraws nothing');
    expect(rows[2]).toHaveTextContent('Saul Tighdeciding…');
    expect(rows.map((row) => row.classList.contains('waited-for'))).toEqual([false, false, true]);
  });

  it('shows the cards each discards', () => {
    const rows = renderPicks({
      action: 'PickDiscardEvent',
      players: [
        { player: 1, picked: true, draws: null, discards: [SCOUT, ORDER] },
        { player: 3, picked: false, draws: null, discards: null },
      ],
    });

    expect(screen.getByRole('group', { name: 'Skill Cards to discard · 1 of 2 decided' })).toBeInTheDocument();
    expect(cardsOf(rows[0])).toEqual(['Launch Scout 2', 'Executive Order 1']);
    expect(rows[0]).toHaveTextContent('William AdamaLaunch Scout 2, Executive Order 1');
    expect(rows[1]).toHaveTextContent('Saul Tighdeciding…');
  });
});

function frame(name: string): HTMLElement {
  return screen.getByText(name, { selector: 'legend' }).parentElement!;
}

// the groups of a frame's cards: whose they are, if known, and whether cards follow
function groups(name: string) {
  return [...frame(name).querySelectorAll('.player-cards')].map((group) => [
    group.querySelector('.pile-player img')?.getAttribute('alt') ?? null,
    group.querySelectorAll('.reveal-tile, .card-tile, img').length > 0,
  ]);
}

describe('the turn panel during a skill check', () => {
  it('shows the cards put in face up in their own frame until the shuffle', () => {
    renderTurn(CHECK);

    expect(screen.getByText('Face up', { selector: 'legend' })).toBeTruthy();
    expect(screen.queryByText('Matching', { selector: 'legend' })).toBeNull();
  });

  it('once divided, names in the piles who put a card in face up, and drops the face-up frame', () => {
    renderTurn({ ...CHECK, cards: { count: 0, cards: [] }, matchingPile: [SCOUT, ORDER], nonMatchingPile: [], strength: 3 });

    expect(screen.queryByText('Face up', { selector: 'legend' })).toBeNull();
    expect(groups('Matching')).toEqual([
      [null, true],
      ['Laura Roslin', true],
    ]);
  });

  describe('its face-down cards', () => {
    // the log of the check: the Destiny cards, then Laura Roslin's 2 cards, then William Adama's 1
    const check = { faceDown: [{ player: null, character: null, count: 2 }, { player: 2, character: null, count: 2 }, { player: 1, character: null, count: 1 }] } as unknown as CheckStory;
    const line = (key: string): LogLine => ({ key, entry: { kind: 'ScopeLog' } as unknown as LogEntry, actor: null, character: null, words: [], source: null, told: [], art: [], automatic: false, check });
    const FACE_DOWN = { ...CHECK, investigated: false, shownCards: null } as unknown as SkillCheckProjection;
    // whose each group is, if known, and how many cards it counts
    const rows = () =>
      [...frame('Face down').querySelectorAll('.player-cards')].map((row) => [
        row.querySelector('.pile-player img')?.getAttribute('alt') ?? null,
        row.querySelector('.back-count')?.getAttribute('aria-label'),
      ]);

    afterEach(() => usePlayback.setState(idlePlayback));

    it('shows who put how many in, as the log tells it', () => {
      usePlayback.setState({ story: [{ turn: 1, player: 1, character: null, steps: [{ step: null, at: null, lines: [line('destiny'), line('roslin'), line('adama')] }] }] });
      renderTurn({ ...FACE_DOWN, cards: { count: 5, cards: null } });

      expect(rows()).toEqual([
        [null, '2 Skill Cards'],
        ['Laura Roslin', '2 Skill Cards'],
        ['William Adama', '1 Skill Card'],
      ]);
    });

    it('counts only what the table has played up to', () => {
      usePlayback.setState({
        story: [{ turn: 1, player: 1, character: null, steps: [{ step: null, at: null, lines: [line('destiny'), line('roslin'), line('adama')] }] }],
        hidden: new Set(['adama']),
      });
      renderTurn({ ...FACE_DOWN, cards: { count: 4, cards: null } });

      expect(rows()).toEqual([
        [null, '2 Skill Cards'],
        ['Laura Roslin', '2 Skill Cards'],
      ]);
    });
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
          <TurnPanel />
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
  });

  it('picks no result for a disaster', () => {
    const panel = renderEncounter('DISASTER');
    expect(panel.querySelector('.ally-result')).toBeNull();
    expect(panel.querySelector('.encounter-token')?.getAttribute('alt')).toBe('Disaster trauma token');
  });

  it('leaves the Ally Card out once the Movement step is over', () => {
    expect(shown(renderEncounter('ANTAGONISTIC', {}, 'ACTION'))).toEqual([]);
    expect(shown(renderEncounter('ANTAGONISTIC', {}, 'CRISIS', ['WATER_SABOTAGED']))).toEqual(['CrisisCard/WATER_SABOTAGED']);
  });

  it('shows the ally drawn in place of the one met while a player puts his token on it, in any step', () => {
    const ionianNebula = {
      allies: [
        { card: 'AARON_DORAL', location: 'ADMINISTRATION', hasToken: true, token: null, placedBy: null },
        { card: 'TOM_ZAREK', location: 'ADMINISTRATION', hasToken: false, token: null, placedBy: null },
      ],
    };
    const input = { kind: 'WaitingFor', players: [1], action: 'PlaceTraumaOnAllyEvent', topic: null };
    const panel = renderEncounter('BENEVOLENT', { ionianNebula, input });
    expect(shown(panel)).toEqual(['AllyCard/TOM_ZAREK']);
    expect(panel.querySelector('.encounter-token')).toBeNull();
    expect(panel.querySelector('.ally-result')).toBeNull();

    // a replacement in the Crisis step, over the Crisis Card
    const crisis = renderEncounter(null, { ionianNebula, input }, 'CRISIS', ['WATER_SABOTAGED']);
    expect(shown(crisis)).toEqual(['AllyCard/TOM_ZAREK', 'CrisisCard/WATER_SABOTAGED']);
  });
});

describe('the turn panel and the cards that count as distance', () => {
  const renderPanel = (extra: Record<string, unknown>) => {
    const game = {
      viewer: { kind: 'PlayerViewer', playerNumber: 1 },
      turn: { currentPlayer: 1, actingPlayer: 1, step: 'ACTION', crisisCards: [] },
      players: [
        { number: 1, character: 'WILLIAM_ADAMA' },
        { number: 2, character: 'LAURA_ROSLIN' },
      ],
      skillCheck: null,
      input: null,
      ...extra,
    } as unknown as GameProjection;
    return render(
      <MemoryRouter>
        <Table.Provider value={tableContext(game, false, 1)}>
          <TurnPanel />
        </Table.Provider>
      </MemoryRouter>,
    ).container;
  };
  const stack = (panel: HTMLElement) => [...panel.querySelectorAll('.turn-cards .stack-card')].map((card) => card.querySelector('.art')?.getAttribute('data-art'));

  it('shows none of the Crisis Cards kept in play, which lie on the board', () => {
    const panel = renderPanel({ crisisCardsInPlay: ['DETECTOR_SABOTAGE', 'LEGENDARY_DISCOVERY'] });
    expect(panel.querySelector('.turn-side')).toBeNull();
    expect(panel.querySelector('[data-art="CrisisCard/DETECTOR_SABOTAGE"], [data-art="CrisisCard/LEGENDARY_DISCOVERY"]')).toBeNull();
  });

  it('takes a Crisis Card out of the turn once it is kept in play, "Legendary Discovery" too', () => {
    for (const card of ['LEGENDARY_DISCOVERY', 'DETECTOR_SABOTAGE']) {
      const turn = { currentPlayer: 1, actingPlayer: 1, step: 'CRISIS', crisisCards: ['WATER_SABOTAGED', card] };
      expect(stack(renderPanel({ turn }))).toEqual(['CrisisCard/WATER_SABOTAGED', `CrisisCard/${card}`]);
      // while its check ends, the check's card doesn't take its place
      const kept = renderPanel({ turn, crisisCardsInPlay: [card], skillCheck: { ...CHECK, type: card } });
      expect(stack(kept)).toEqual(['CrisisCard/WATER_SABOTAGED']);
    }
  });

  it('takes a passed distance mission out of the turn at its result, while its check ends, and keeps any other', () => {
    const missions = (active: string, outcome: string | null) => ({ active, activeFaceDown: false, outcome, reached: [], discards: [] });
    const check = (mission: string) => ({ ...CHECK, type: `MISSION_${mission}` });
    expect(stack(renderPanel({ missions: missions('THE_SEARCH_FOR_HOME', null), skillCheck: check('THE_SEARCH_FOR_HOME') }))).toEqual([
      'MissionCard/THE_SEARCH_FOR_HOME',
    ]);
    expect(stack(renderPanel({ missions: missions('THE_SEARCH_FOR_HOME', 'PASSED'), skillCheck: check('THE_SEARCH_FOR_HOME') }))).toEqual([]);
    expect(stack(renderPanel({ missions: missions('RESCUE_HERA', 'PASSED'), skillCheck: check('RESCUE_HERA') }))).toEqual(['MissionCard/RESCUE_HERA']);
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
          <TurnPanel />
        </Table.Provider>
      </MemoryRouter>,
    ).container;

    expect(screen.getByRole('heading', { name: 'Turn 23: William Adama' })).toBeTruthy();
    expect(panel.querySelector('.turn-body')).toBeNull();
    expect(panel.querySelector('.note')).toBeNull();
  });
});
