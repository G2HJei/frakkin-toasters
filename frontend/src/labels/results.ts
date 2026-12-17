// The words of a finished game's results: its ending, its turning points and its statistics. Names only, never a card's
// printed text.

import type { GameReport, GameStatistics, Moment, PlayerStatistics, Team, TitleChange } from '../wire/types';
import { commonNoun, constantLabel, type LabelContext } from './describe';

export function endingHeading(winner: Team | null | undefined, abandoned: boolean): string {
  if (abandoned) {
    return 'The game was abandoned';
  }
  return winner === 'HUMANS' ? 'The humans win' : winner === 'CYLONS' ? 'The Cylons win' : 'The game is over';
}

// a finished game in a player's history
export function endingLine(winner: Team | null | undefined, abandoned: boolean): string {
  if (abandoned) {
    return 'Abandoned';
  }
  return winner === 'HUMANS' ? 'The humans won' : winner === 'CYLONS' ? 'The Cylons won' : 'Finished';
}

export type SeatOutcome = 'won' | 'lost' | 'left';

// The seat's result counts for whoever held it at the end. An abandoned game, or one of an older version, has none.
export function seatOutcome(heldToTheEnd: boolean, won: boolean | null | undefined): SeatOutcome | null {
  if (!heldToTheEnd) {
    return 'left';
  }
  return won === true ? 'won' : won === false ? 'lost' : null;
}

export const SEAT_OUTCOME_LABELS: Record<SeatOutcome, string> = { won: 'won', lost: 'lost', left: 'left before the end' };

export const WINNER_LABEL = 'Winner';

export function gameSummary(report: GameReport): string {
  const jumps = report.statistics?.jumps ?? 0;
  return [
    `${report.turns} ${report.turns === 1 ? 'turn' : 'turns'}`,
    `distance ${report.distance}`,
    `${jumps} ${jumps === 1 ? 'jump' : 'jumps'}`,
  ].join(' · ');
}

export function momentLabel(moment: Moment, context: LabelContext): string {
  const who = moment.character ? constantLabel('Character', moment.character) : moment.playerNumber !== null ? context.playerName(moment.playerNumber) : 'Someone';
  switch (moment.kind) {
    case 'JUMPED':
      return `The fleet jumps to ${constantLabel('DestinationCard', moment.destination)}: distance ${moment.distance ?? 0}`;
    case 'LEGENDARY_DISCOVERY':
      return `The fleet makes a Legendary Discovery: distance ${moment.distance ?? 0}`;
    case 'MISSION_COMPLETED':
      return `The mission ${constantLabel('MissionCard', moment.mission)} is completed${moment.distance === null ? '' : `: distance ${moment.distance}`}`;
    case 'CYLON_CIVIL_WAR':
      return `Cylon Civil War: the Rebel Basestar sides with the ${moment.allegiance === 'HUMAN' ? 'humans' : 'Cylons'}`;
    case 'CYLON_REVEALED':
      return `${who} reveals a Cylon Loyalty Card`;
    case 'SUPER_CRISIS':
      return `${who} plays the Super Crisis Card ${constantLabel('SuperCrisisCard', moment.superCrisis)}`;
    case 'BRIGGED':
      return `${who} is sent to the “Brig” from the Admiral's Quarters`;
    case 'EXECUTED':
      return `${who} is executed`;
    case 'ELIMINATED':
      return `${who} is eliminated by the Trial`;
    case 'PEGASUS_DESTROYED':
      return 'Pegasus is destroyed';
    case 'GAME_ENDED':
      return endingHeading(moment.winner, false);
    default:
      return '';
  }
}

export function titleChangeLabel(change: TitleChange): string {
  const title = constantLabel('Title', change.title);
  return change.character ? `${constantLabel('Character', change.character)} becomes the ${title}` : `Nobody is the ${title}`;
}

export interface StatisticRow {
  label: string;
  title: string;
  value: (statistics: PlayerStatistics) => number;
  // a second number that belongs to the first, in parentheses after it
  of?: (statistics: PlayerStatistics) => number;
}

/** The players' statistics, a row each, the ones that tell of the same thing together. */
export const STATISTIC_GROUPS: { label: string; rows: StatisticRow[] }[] = [
  {
    label: 'Skill Cards',
    rows: [
      { label: 'Gained', title: 'Skill Cards that came into the hand', value: (of) => of.skillCardsGained },
      { label: 'Into checks (strength)', title: 'Skill Cards played into skill checks, and their printed strength', value: (of) => of.cardsIntoChecks, of: (of) => of.strengthIntoChecks },
      { label: 'Played for their text', title: 'Skill Cards played for their text', value: (of) => of.skillCardsPlayed },
      { label: 'Discarded', title: 'Skill Cards discarded from the hand, by choice or not', value: (of) => of.skillCardsDiscarded },
    ],
  },
  {
    label: 'Actions and crises',
    rows: [
      { label: 'Crisis Cards', title: 'Crisis Cards drawn on the turns of the player', value: (of) => of.crisisCards },
      { label: 'Abilities used', title: 'Uses of the character’s abilities', value: (of) => of.abilitiesUsed },
      { label: 'Die roll saves', title: 'Times a card or an ability of the player changed the outcome of a die roll', value: (of) => of.rollsChanged },
      { label: 'Targeted by XO', title: 'Times an Executive Order was played on the player', value: (of) => of.executiveOrders },
    ],
  },
  {
    label: 'Brig and Sickbay',
    rows: [
      { label: 'Sent to the “Brig”', title: 'Times sent to the “Brig”', value: (of) => of.sentToBrig },
      { label: 'Sent to “Sickbay”', title: 'Times sent to “Sickbay”', value: (of) => of.sentToSickbay },
      { label: 'Turns begun in “Sickbay”', title: 'Own turns that started in “Sickbay”', value: (of) => of.turnsStartedInSickbay },
    ],
  },
];

export interface GameFigure {
  value: string;
  label: string;
}

/** The game's statistics, a line for each thing they tell of: "Crisis Cards: 8 drawn, 38% without a jump icon". */
export function gameFigures(statistics: GameStatistics): { label: string; figures: GameFigure[] }[] {
  const checks = statistics.skillChecks ?? {};
  const withoutIcon = statistics.crisisCards === 0 ? 0 : Math.round((100 * statistics.crisisCardsWithoutJumpIcon) / statistics.crisisCards);
  // the server's map has no order: the most first
  const ships = Object.entries(statistics.shipsLost ?? {})
    .map(([type, count]) => ({ noun: commonNoun('ShipType', type), count: count ?? 0 }))
    .sort((a, b) => b.count - a.count || a.noun.localeCompare(b.noun))
    .map(({ noun, count }) => counted(count, noun));
  return [
    { label: 'Crisis Cards', figures: [{ value: `${statistics.crisisCards}`, label: 'drawn' }, { value: `${withoutIcon}%`, label: 'without a jump icon' }] },
    {
      label: 'Skill checks',
      figures: [
        { value: `${checks.PASS ?? 0}`, label: 'passed' },
        { value: `${checks.PARTIAL_PASS ?? 0}`, label: 'partly' },
        { value: `${checks.FAIL ?? 0}`, label: 'failed' },
      ],
    },
    { label: 'Jumps', figures: [{ value: `${statistics.jumps}`, label: 'made' }, { value: `${statistics.jumpPreparationLost}`, label: 'jump preparation lost' }] },
    { label: 'Ships lost', figures: ships.length > 0 ? ships : [{ value: '0', label: '' }] },
    { label: 'Damaged', figures: [counted(statistics.vipersDamaged, 'viper'), counted(statistics.locationsDamaged, 'location')] },
    { label: 'Nukes', figures: [{ value: `${statistics.nukesUsed}`, label: 'used' }] },
  ];
}

function counted(count: number, noun: string): GameFigure {
  return { value: `${count}`, label: count === 1 ? noun : `${noun}s` };
}

export const RESOURCE_NAMES = { fuel: 'Fuel', food: 'Food', morale: 'Morale', population: 'Population' } as const;

export function teamLabel(cylon: boolean, revealedOnTurn: number | null | undefined): string {
  if (!cylon) {
    return 'Human';
  }
  return revealedOnTurn ? `Cylon, revealed on turn ${revealedOnTurn}` : 'Cylon';
}
