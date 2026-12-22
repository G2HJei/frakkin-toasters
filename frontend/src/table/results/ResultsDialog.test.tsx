import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { fireEvent, render, screen, within } from '@testing-library/react';
import { MemoryRouter } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import type { Room } from '../../api/queries';
import { usePreview } from '../../art/Art';
import { useGameStore } from '../../live/gameStore';
import type { GameProjection, GameReport } from '../../wire/types';
import { Table, tableContext } from '../tableContext';
import { ResultsDialog, useResults } from './ResultsDialog';

const stats = {
  skillCardsGained: 9,
  cardsIntoChecks: 4,
  strengthForChecks: 11,
  strengthAgainstChecks: 3,
  skillCardsPlayed: 1,
  skillCardsDiscarded: 6,
  crisisCards: 3,
  abilitiesUsed: 2,
  executiveOrders: 5,
  rollsChanged: 7,
  raidersDestroyed: 2,
  heavyRaidersDestroyed: 0,
  basestarsDestroyed: 1,
  turnsStartedInBrig: 0,
  sentToSickbay: 8,
  turnsStartedInSickbay: 1,
};
const noMoment = {
  playerNumber: null, character: null, destination: null, distance: null, early: false, losses: {}, superCrisis: null, mission: null, allegiance: null,
  personalGoal: null, motiveCard: null, destroyed: {}, basestarDamaged: false, furthest: null, winner: null, ending: null, depleted: [], objective: null,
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
    { ...noMoment, turn: 6, kind: 'CYLON_REVEALED', playerNumber: 2, character: 'GAIUS_BALTAR' },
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
        </Table.Provider>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

const playerRows = () => within(screen.getByRole('region', { name: 'players' })).getAllByRole('listitem');

afterEach(() => {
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

    expect(playerRows()[0]).toHaveTextContent('William Adama before: Saul Tigh');
    expect(screen.getByRole('columnheader', { name: 'William Adama' })).toBeVisible();
  });

  it('rings the portrait of a Cylon wherever it is, and nobody else', () => {
    useGameStore.setState({ report });
    renderResults('adama');

    const dialog = screen.getByRole('dialog', { name: 'results' });
    const portraits = [...dialog.querySelectorAll('.results-portrait')];
    const ringed = portraits.filter((portrait) => portrait.classList.contains('cylon'));
    const names = (found: Element[]) => new Set(found.map((portrait) => portrait.querySelector('img')?.getAttribute('alt')));
    // his row, his column, and the story's "Brig", reveal and Super Crisis Card
    expect(ringed).toHaveLength(5);
    expect(names(ringed)).toEqual(new Set(['Gaius Baltar']));
    expect(names(portraits.filter((portrait) => !ringed.includes(portrait)))).toEqual(new Set(['William Adama', 'Saul Tigh']));
    expect(dialog.querySelectorAll('.title-lane .cylon-ring')).toHaveLength(1);
  });

  it('tells the story without the changes of the titles', () => {
    useGameStore.setState({ report });
    renderResults('adama');

    const moments = within(screen.getByRole('region', { name: 'story' })).getAllByRole('listitem');
    expect(moments.map((moment) => moment.textContent)).toEqual([
      '2The mission Rescue Hera is completed',
      '3Cylon Civil War: the Rebel Basestar sides with the humans',
      '4The fleet jumps to Ragnar Anchorage: distance 3',
      '4The fleet makes a Legendary Discovery: distance 4',
      '4The Sleeper Agent phase begins: distance 4',
      "5Gaius Baltar is sent to the “Brig” from the Admiral's Quarters",
      '6Gaius Baltar reveals a Cylon Loyalty Card',
      '7Gaius Baltar plays the Super Crisis Card Bomb on Colonial 1',
      '8Saul Tigh is executed',
      '9The Cylons win: morale ran out',
    ]);
  });

  it('shows a card, a location or a character the results name on hover, as the log does', () => {
    useGameStore.setState({ report });
    renderResults('adama');

    const shownFor = (scope: HTMLElement, name: string) => {
      fireEvent.pointerEnter(within(scope).getByText(name, { selector: '.named' }));
      return usePreview.getState().art?.key;
    };
    const story = screen.getByRole('region', { name: 'story' });
    expect(shownFor(story, 'Bomb on Colonial 1')).toBe('SuperCrisisCard/BOMB_ON_COLONIAL_1');
    expect(shownFor(story, 'Ragnar Anchorage')).toBe('DestinationCard/RAGNAR_ANCHORAGE');
    expect(shownFor(story, '“Brig”')).toBe('Location/BRIG');
    // a character's token, whose preview is the sheet
    expect(shownFor(playerRows()[1], 'Gaius Baltar')).toBe('Character/player-token/GAIUS_BALTAR');
  });

  it('groups the statistics, a column per player and a row per number', () => {
    useGameStore.setState({ report });
    renderResults('adama');

    const statistics = screen.getByRole('region', { name: 'player statistics' });
    expect(within(statistics).getAllByRole('rowheader').map((header) => header.textContent)).toEqual([
      'Skill Cards', 'Gained', 'Into checks', 'Helped checks by', 'Hurt checks by', 'Played for their text', 'Discarded',
      'Actions and crises', 'Crisis Cards', 'Abilities used', 'Die roll saves', 'Targeted by XO',
      'Ships shot down', 'Raiders', 'Heavy raiders', 'Basestars',
      'Brig and Sickbay', 'Turns begun in the “Brig”', 'Sent to “Sickbay”', 'Turns begun in “Sickbay”',
    ]);
    const cells = (name: string) => within(within(statistics).getByRole('row', { name: new RegExp(`^${name}`) })).getAllByRole('cell').map((cell) => cell.textContent);
    expect(cells('Into checks')).toEqual(['4', '4']);
    expect(cells('Helped checks by')).toEqual(['11', '11']);
    expect(cells('Hurt checks by')).toEqual(['3', '3']);
    expect(cells('Die roll saves')).toEqual(['7', '12']);
    expect(cells('Turns begun in the “Brig”')).toEqual(['0', '0']);
    const game = screen.getByRole('region', { name: 'game statistics' });
    expect(game).toHaveTextContent('8 drawn38% without a jump icon');
    expect(game).toHaveTextContent('“Engine Room”2 activated1 jump icon given');
    expect(game).toHaveTextContent('Ships lost4 civilian ships2 raptors2 vipers');
    expect(game).toHaveTextContent('1 made2 jump preparation lost');
    // no viper attacked
    expect(game).toHaveTextContent('Dice4.4 average roll25% of raider attacks hit');
    expect(game).not.toHaveTextContent('of viper attacks hit');
  });

  it('tells how long the game lasted, in days or, within one, in hours, once the room says when it ended', () => {
    useGameStore.setState({ report });
    const startedAt = '2026-11-26T12:00:00Z';
    const game = () => screen.getByRole('region', { name: 'game statistics' });
    const played = renderResults('adama', { ...room, startedAt, endedAt: '2026-12-08T16:04:05Z' });
    expect(game()).toHaveTextContent('Length12 days4 hours');
    played.unmount();

    const live = renderResults('adama', { ...room, startedAt, endedAt: '2026-11-26T14:30:00Z' });
    expect(game()).toHaveTextContent('Length2 hours30 minutes');
    live.unmount();

    renderResults('adama', { ...room, startedAt, endedAt: null });
    expect(game()).not.toHaveTextContent('Length');
  });

  it('shows the jumps and who took the titles in the chart, and both in the tooltip of their turn', () => {
    useGameStore.setState({ report });
    renderResults('adama');

    const chart = screen.getByRole('img', { name: 'The resources over the turns, the jumps and who held the titles' });
    expect([...chart.querySelectorAll('.jump text')].map((distance) => distance.textContent)).toEqual(['3']);
    const holders = [...chart.querySelectorAll('.title-lane')].map((lane) => [...lane.querySelectorAll('.holder title')].map((holder) => holder.textContent));
    expect(holders).toEqual([['William Adama', 'Gaius Baltar'], ['William Adama'], []]);
    expect(screen.queryByText('As a table')).toBeNull();

    vi.spyOn(chart, 'getBoundingClientRect').mockReturnValue({ left: 0, width: 1000 } as DOMRect);
    // jsdom's pointer events have no place
    fireEvent(chart, new MouseEvent('pointermove', { bubbles: true, clientX: 474 }));
    const tooltip = screen.getByRole('status');
    expect(tooltip).toHaveTextContent('Turn 4');
    expect(tooltip).toHaveTextContent('The fleet jumps to Ragnar Anchorage: distance 3');
    expect(tooltip).toHaveTextContent('Gaius Baltar becomes the President');
  });

  it('names only the seats of an abandoned game, and the rematch once the host opened it', () => {
    renderResults('dee', { ...room, endReason: 'ABANDONED', rematchId: 'g2' });

    const dialog = screen.getByRole('dialog', { name: 'results' });
    expect(within(dialog).getByRole('heading', { name: 'The game was abandoned' })).toBeVisible();
    expect(within(dialog).getByText('Gaius, then Dee')).toBeVisible();
    expect(within(dialog).getByRole('link', { name: 'Go to the rematch' })).toHaveAttribute('href', '/games/g2');
  });

  it('stays closed while the game goes on', () => {
    renderResults('adama', { ...room, status: 'RUNNING', endReason: null });

    expect(screen.queryByRole('dialog')).toBeNull();
  });
});
