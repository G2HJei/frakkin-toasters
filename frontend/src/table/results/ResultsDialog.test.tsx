import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { act, fireEvent, render, screen, within } from '@testing-library/react';
import { MemoryRouter } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import type { Room } from '../../api/queries';
import { useGameStore } from '../../live/gameStore';
import type { GameProjection, GameReport, PlayerStatistics } from '../../wire/types';
import { RevealLayer } from '../reveal';
import { Table, tableContext } from '../tableContext';
import { ResultsDialog, useResults } from './ResultsDialog';

const stats: PlayerStatistics = {
  skillCardsDrawn: { LEADERSHIP: 6, TACTICS: 3 },
  skillCardsPlayed: { EXECUTIVE_ORDER: 1 },
  skillCardsDiscarded: 6,
  executiveOrders: 5,
  cardsBeforeChecks: {},
  cardsIntoChecks: { LEADERSHIP: 4 },
  strengthForChecks: 11,
  strengthAgainstChecks: 3,
  crisisCards: 3,
  dieRolls: { 3: 1, 8: 1 },
  rollsChanged: 7,
  startingTypes: {},
  characters: {},
  abilitiesUsed: { CYLON_DETECTOR: 2 },
  locationsActivated: {},
  locationChecksPassed: {},
  populationLostToJumps: 0,
  raptorsLostScouting: 0,
  shotDown: 0,
  cylonShipsDestroyed: { RAIDER: 2, BASESTAR: 1 },
  centurionsDestroyed: 0,
  civilianShipsEscorted: 0,
  titlesGained: { ADMIRAL: 1 },
  titlesLost: {},
  turnsWithTitle: {},
  turnsWithTitleHidden: {},
  quorumCardsDrawn: 0,
  quorumCardsPlayed: 0,
  mutinyCardsDrawn: 0,
  mutinyCardsPlayed: 0,
  mutineer: 0,
  brigByVote: 1,
  brigOtherwise: 1,
  turnsStartedInBrig: 0,
  sentToSickbay: 8,
  turnsStartedInSickbay: 1,
  executions: {},
  eliminated: 0,
  becameCylon: {},
  revealed: {},
  revealTurns: 0,
  turnsHidden: 0,
  personalGoalsRevealed: 0,
  motiveCardsRevealed: 0,
  alliesMet: 0,
  allyTokens: {},
  traumaDrawn: {},
};
const noMoment = {
  playerNumber: null, character: null, destination: null, distance: null, early: false, losses: {}, superCrisis: null, mission: null, allegiance: null,
  loyaltyCard: null, motiveCard: null, destroyed: {}, basestarDamaged: false, furthest: null, winner: null, ending: null, depleted: [], objective: null,
};

const report: GameReport = {
  winner: 'CYLONS',
  winners: [2],
  turns: 9,
  distance: 3,
  players: [
    { number: 1, character: 'WILLIAM_ADAMA', formerCharacters: [], loyaltyCards: ['NOT_CYLON'], motiveCards: [], cylon: false, cylonSinceTurn: null, revealedOnTurn: null, eliminated: false, statistics: stats },
    { number: 2, character: 'GAIUS_BALTAR', formerCharacters: [], loyaltyCards: ['NOT_CYLON'], motiveCards: [], cylon: true, cylonSinceTurn: 0, revealedOnTurn: 6, eliminated: false, statistics: { ...stats, rollsChanged: 12 } },
  ],
  statistics: {
    crisisCards: 8,
    crisisCardsWithoutJumpIcon: 3,
    engineRoomActivations: 2,
    jumpIconsGiven: 1,
    skillChecks: { PASS: 3, FAIL: 2 },
    jumps: 1,
    jumpPreparationLost: 2,
    shipsLost: { VIPER: 2, CIVILIAN: 4, RAPTOR: 2 },
    vipersDamaged: 1,
    locationsDamaged: 4,
    nukesUsed: 0,
    dice: { rolls: 8, faces: 35, raiderAttacks: 4, raiderHits: 1, viperAttacks: 0, viperHits: 0 },
  },
  resources: [
    { turn: 1, end: false, fuel: 8, food: 8, morale: 10, population: 12, distance: 0 },
    { turn: 4, end: false, fuel: 7, food: 8, morale: 9, population: 12, distance: 0 },
    { turn: 9, end: true, fuel: 2, food: 5, morale: 0, population: 6, distance: 3 },
  ],
  titles: [
    { turn: 0, title: 'ADMIRAL', playerNumber: 1, character: 'WILLIAM_ADAMA' },
    { turn: 0, title: 'PRESIDENT', playerNumber: 1, character: 'WILLIAM_ADAMA' },
    { turn: 4, title: 'PRESIDENT', playerNumber: 2, character: 'GAIUS_BALTAR' },
  ],
  story: [
    { ...noMoment, turn: 2, kind: 'MISSION_COMPLETED', mission: 'RESCUE_HERA' },
    { ...noMoment, turn: 3, kind: 'CYLON_CIVIL_WAR', allegiance: 'HUMAN' },
    { ...noMoment, turn: 4, kind: 'JUMPED', destination: 'RAGNAR_ANCHORAGE', distance: 3 },
    { ...noMoment, turn: 4, kind: 'LEGENDARY_DISCOVERY', distance: 4 },
    { ...noMoment, turn: 4, kind: 'SLEEPER_AGENT_PHASE', distance: 4 },
    { ...noMoment, turn: 5, kind: 'BRIGGED', playerNumber: 2, character: 'GAIUS_BALTAR' },
    { ...noMoment, turn: 6, kind: 'CYLON_REVEALED', playerNumber: 2, character: 'GAIUS_BALTAR', loyaltyCard: 'CYLON_DAMAGE_GALACTICA' },
    { ...noMoment, turn: 7, kind: 'SUPER_CRISIS', playerNumber: 2, character: 'GAIUS_BALTAR', superCrisis: 'BOMB_ON_COLONIAL_1' },
    { ...noMoment, turn: 8, kind: 'EXECUTED', playerNumber: 1, character: 'SAUL_TIGH' },
    { ...noMoment, turn: 9, kind: 'GAME_ENDED', winner: 'CYLONS', ending: 'RESOURCES_DEPLETED', depleted: ['MORALE'] },
  ],
} as unknown as GameReport;

const room = {
  id: 'g1',
  name: 'Galactica',
  status: 'FINISHED',
  mode: 'STANDARD',
  hostUserId: 'adama',
  objective: 'KOBOL',
  closedSeats: 0,
  pace: 'PBEM',
  minutesPerPlayer: 60,
  practice: false,
  players: [],
  observers: [],
  endReason: 'WON',
  playerCount: 2,
  vacantSeats: [],
  outOfTime: [],
  votes: [],
  seatHistory: [
    { playerNumber: 1, userId: 'adama', name: 'Bill', since: '', until: null, reason: null },
    { playerNumber: 2, userId: 'baltar', name: 'Gaius', since: '', until: '', reason: 'LEFT' },
    { playerNumber: 2, userId: 'dee', name: 'Dee', since: '', until: null, reason: null },
  ],
  rematchId: null,
  online: [],
} as unknown as Room;

const game = { players: [{ number: 1, character: 'WILLIAM_ADAMA' }, { number: 2, character: 'GAIUS_BALTAR' }] } as unknown as GameProjection;

function renderResults(myId: string, theRoom: Room = room) {
  return render(
    <QueryClientProvider client={new QueryClient()}>
      <MemoryRouter>
        <Table.Provider value={tableContext(game, false, null)}>
          <ResultsDialog gameId="g1" room={theRoom} myId={myId} />
          <RevealLayer />
        </Table.Provider>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

const showStats = () => fireEvent.click(screen.getByRole('tab', { name: 'Stats' }));

const chapter = (name: string) => screen.getByRole('region', { name });

const playerRows = () => within(screen.getByRole('region', { name: 'players' })).getAllByRole('listitem');

afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
  useGameStore.getState().reset();
  useResults.getState().hide();
});

describe('ResultsDialog', () => {
  it('opens once the report comes, with every user who held a seat, the winners marked, and the rematch', () => {
    useGameStore.setState({ report });
    renderResults('adama');

    const dialog = screen.getByRole('dialog', { name: 'results' });
    expect(within(dialog).getByRole('heading', { name: 'The Cylons win' })).toBeVisible();
    const rows = playerRows();
    expect(rows[1]).toHaveTextContent('Gaius Baltar');
    expect(rows[1]).toHaveTextContent('Gaius, then Dee');
    expect(rows.map((row) => within(row).queryByRole('img', { name: 'Winner' }) !== null)).toEqual([false, true]);
    expect(within(rows[1]).getByText('Cylon from the start, revealed on turn 6')).toBeVisible();
    expect(within(dialog).getByRole('button', { name: 'Rematch with the same seats' })).toBeVisible();
    expect(within(dialog).getByRole('link', { name: 'Return to games' })).toHaveAttribute('href', '/play');
  });

  it('marks a player the Trial eliminated, among the losers', () => {
    const [adama, baltar] = report.players ?? [];
    useGameStore.setState({ report: { ...report, players: [{ ...adama, eliminated: true }, { ...baltar, eliminated: false }] } });
    renderResults('adama');

    const rows = playerRows();
    expect(rows.map((row) => within(row).queryByText('eliminated') !== null)).toEqual([true, false]);
    expect(within(rows[0]).queryByRole('img', { name: 'Winner' })).toBeNull();
  });

  it('names a player without a character at the end by the last one he had', () => {
    const [adama, baltar] = report.players ?? [];
    useGameStore.setState({ report: { ...report, players: [{ ...adama, character: null, formerCharacters: ['SAUL_TIGH', 'WILLIAM_ADAMA'], eliminated: true }, baltar] } });
    renderResults('adama');
    showStats();

    expect(playerRows()[0]).toHaveTextContent('William Adamabefore: Saul Tigh');
    expect(screen.getAllByRole('columnheader', { name: 'William Adama' })[0]).toBeVisible();
  });

  it('opens on the story, jump by jump, with the titles that change and the Loyalty Card revealed', () => {
    useGameStore.setState({ report });
    renderResults('adama');

    expect(screen.getByRole('tab', { name: 'Story' })).toHaveAttribute('aria-selected', 'true');
    const moments = (name: string) => within(chapter(name)).getAllByRole('listitem').map((moment) => moment.textContent);
    expect(chapter('Ragnar Anchorage')).toHaveTextContent('Turns 1 to 4Distance 3');
    expect(moments('Ragnar Anchorage')).toEqual([
      '1William Adama starts as the Admiral',
      '1William Adama starts as the President',
      '2The mission Rescue Hera is completed',
      '3Cylon Civil War: the Rebel Basestar sides with the humans',
      '4The fleet makes a Legendary Discovery: distance 4',
      '4The Sleeper Agent phase begins: distance 4',
      '4Gaius Baltar becomes the President',
    ]);
    expect(chapter('The end')).toHaveTextContent('Turns 5 to 9Distance 3');
    expect(moments('The end')).toEqual([
      "5Gaius Baltar is sent to the “Brig” from the Admiral's Quarters",
      '6Gaius Baltar reveals You Are a Cylon: Damage Galactica',
      '7Gaius Baltar plays the Super Crisis Card Bomb on Colonial 1',
      '8Saul Tigh is executed',
      '9The Cylons win: morale ran out',
    ]);
  });

  it('names the last chapter by what the humans reached, and ends it with their win', () => {
    const story = [...(report.story ?? []).slice(0, -1), { ...noMoment, turn: 9, kind: 'GAME_ENDED', winner: 'HUMANS', ending: 'OBJECTIVE_REACHED', objective: 'KOBOL' }];
    useGameStore.setState({ report: { ...report, winner: 'HUMANS', story } as GameReport });
    renderResults('adama');

    expect(chapter('Kobol')).toHaveTextContent('Turns 5 to 9Distance 3');
    expect(within(chapter('Kobol')).getAllByRole('listitem').at(-1)).toHaveTextContent('The humans win: the fleet reached Kobol');
  });

  it('says how long the game took once the room knows', () => {
    useGameStore.setState({ report });
    const { unmount } = renderResults('adama');
    expect(screen.getByText('1 jump')).toBeVisible();
    expect(screen.queryByText('3 hours 42 minutes')).toBeNull();
    unmount();

    renderResults('adama', { ...room, startedAt: '2026-12-20T18:05:00Z', endedAt: '2026-12-20T21:47:00Z' });
    expect(screen.getByText('1 jump').parentElement).toHaveTextContent('9 turns · distance 3 · 1 jump · 3 hours 42 minutes');
  });

  it('shows no Loyalty Cards with the players, but the Motive Cards of a Cylon Leader', () => {
    const [adama, baltar] = report.players ?? [];
    useGameStore.setState({ report: { ...report, players: [adama, { ...baltar, motiveCards: ['END_THE_CHASE'] }] } });
    renderResults('adama');

    const cards = playerRows().map((row) => [...row.querySelectorAll('[data-reveal]')].map((reveal) => reveal.getAttribute('data-reveal')));
    expect(cards).toEqual([[], ['results-motives-2']]);
  });

  it('counts what each player did, without the rows nobody has a count in', () => {
    useGameStore.setState({ report });
    renderResults('adama');
    showStats();

    const table = within(screen.getByRole('region', { name: 'player statistics' }));
    const row = (name: string) => within(table.getByRole('rowheader', { name }).closest('tr')!).getAllByRole('cell');
    expect(row('Drawn').map((cell) => cell.textContent)).toEqual(['9', '9']);
    expect(row('Drawn')[0]).toHaveAttribute('title', '6 Leadership, 3 Tactics');
    expect(row('Sent to the “Brig”')[0]).toHaveAttribute('title', "1 from the Admiral's Quarters");
    expect(row('Die roll saves').map((cell) => cell.textContent)).toEqual(['7', '12']);
    expect(table.queryByRole('rowheader', { name: 'Allies met' })).toBeNull();
    expect(table.queryByRole('columnheader', { name: 'Allies and trauma' })).toBeNull();
  });

  it('shows what the game unlocked for each player, four and how many more, and tells of all of them on hover', () => {
    useGameStore.setState({ report });
    const unlocked = (playerNumber: number, achievement: string, tier: number) => ({ playerNumber, achievement, tier });
    const achievements = [
      unlocked(1, 'CHAIN_OF_COMMAND', 1),
      unlocked(2, 'CHAIN_OF_COMMAND', 1),
      unlocked(2, 'GAIUS_BALTAR', 2),
      unlocked(2, 'FRAKKIN_TOASTER', 1),
      unlocked(2, 'FALLING_STARS', 1),
      unlocked(2, 'TOASTER_IN_CHIEF', 1),
    ];
    renderResults('adama', { ...room, achievements, endedAt: '2026-12-20T18:00:00Z' } as Room);

    const [adama, baltar] = playerRows();
    expect(adama).not.toHaveTextContent('more');
    expect(baltar).toHaveTextContent('+1 more');

    fireEvent.pointerEnter(baltar.querySelector('[data-reveal]')!, { pointerType: 'mouse' });
    const date = new Date('2026-12-20T18:00:00Z').toLocaleDateString();
    const popover = screen.getByRole('tooltip');
    expect(popover).toHaveTextContent('Gaius Baltar: achievements');
    expect(within(popover).getAllByRole('listitem').map((one) => [...one.children].slice(1).map((line) => line.textContent))).toEqual([
      ['Toaster in Chief', 'Win as a hidden Cylon who is President.', date],
      ['Not Talking to Anyone', 'Finish games with Gaius Baltar.', `Silver: 5 games · ${date}`],
      ['Chain of Command', 'Finish games to climb the military ladder.', `Ensign: 1 game · ${date}`],
      ["Frakkin' Toaster", 'Win as a Cylon.', `Copper: 1 win · ${date}`],
      ['Falling Stars', 'Destroy basestars.', `Copper: 1 basestar · ${date}`],
    ]);
  });

  it('copies the link to the game, and says so for a while', async () => {
    vi.useFakeTimers();
    const writeText = vi.fn(() => Promise.resolve());
    vi.stubGlobal('navigator', { ...navigator, clipboard: { writeText } });
    useGameStore.setState({ report });
    renderResults('adama');

    fireEvent.click(screen.getByRole('button', { name: 'Copy the link to this game' }));
    await act(() => vi.advanceTimersByTimeAsync(0));
    expect(writeText).toHaveBeenCalledWith(window.location.href);
    expect(screen.getByRole('button', { name: 'Link copied' })).toBeVisible();
    await act(() => vi.advanceTimersByTimeAsync(2000));
    expect(screen.getByRole('button', { name: 'Copy the link to this game' })).toBeVisible();
  });

  it('leads to the rematch once the host opened it', () => {
    useGameStore.setState({ report });
    renderResults('dee', { ...room, rematchId: 'g2' });

    expect(within(screen.getByRole('dialog', { name: 'results' })).getByRole('link', { name: 'Go to the rematch' })).toHaveAttribute('href', '/games/g2');
  });

  it('stays closed for an abandoned game, which has no results', () => {
    renderResults('dee', { ...room, endReason: 'ABANDONED' });

    expect(screen.queryByRole('dialog')).toBeNull();
  });

  it('stays closed while the game goes on', () => {
    renderResults('adama', { ...room, status: 'RUNNING', endReason: null });

    expect(screen.queryByRole('dialog')).toBeNull();
  });
});
