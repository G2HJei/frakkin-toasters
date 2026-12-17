// The words of a finished game's results: its ending, its turning points and its statistics. Names only, never a card's
// printed text.

import { Resource_VALUES, ShipType_VALUES } from '../wire/types';
import type { Cause, DiceStatistics, GameReport, GameStatistics, Moment, PlayerReport, PlayerStatistics, Team, TitleChange } from '../wire/types';
import { commonNoun, constantLabel, joinWords, type LabelContext } from './describe';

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
      return `${jumpLabel(moment, who)}: distance ${moment.distance ?? 0}`;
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
      return `${who} is executed${from(moment)}`;
    case 'ELIMINATED':
      return `${who} is eliminated by the Trial`;
    case 'PERSONAL_GOAL_REVEALED':
      return `${who} reveals the Personal Goal ${constantLabel('LoyaltyCard', moment.personalGoal).replace('Personal Goal: ', '')}`;
    case 'MOTIVE_CARD_REVEALED':
      return `${who} reveals the Motive Card ${constantLabel('MotiveCard', moment.motiveCard)}`;
    case 'MIRACLE_USED': {
      const card = named(moment);
      return `${who} uses ${constantLabel('CharacterAbility', moment.ability)}${card && ` on ${card}`}`;
    }
    case 'NUKE_LAUNCHED':
      return `${who} launches a nuke, which ${nukeResult(moment)}`;
    case 'BASESTAR_DESTROYED':
      return `${moment.character ? `${who} destroys a basestar` : 'A basestar is destroyed'}${from(moment)}`;
    case 'GALACTICA_BOARDED':
      return `Centurions board Galactica${from(moment)} ${boardingResult(moment)}`;
    case 'PEGASUS_DESTROYED':
      return `Pegasus is destroyed${from(moment)}`;
    case 'WORST_TURN':
      return `The fleet’s worst turn${from(moment)}: ${resourcesLost(moment)} lost`;
    case 'GAME_ENDED': {
      const reason = endingReason(moment);
      return `${endingHeading(moment.winner, false)}${reason && `: ${reason}${from(moment)}`}`;
    }
    default:
      return '';
  }
}

const CAUSE_ENUMS: Record<keyof Cause, string> = {
  crisis: 'CrisisCard',
  superCrisis: 'SuperCrisisCard',
  mission: 'MissionCard',
  destination: 'DestinationCard',
  quorumCard: 'QuorumCard',
  finalFive: 'LoyaltyCard',
  ability: 'CharacterAbility',
  location: 'Location',
  trauma: 'TraumaToken',
};

// The printings of one Crisis Card differ in their icons, which the story doesn't tell.
const CAUSE_NAMES: Partial<Record<string, string>> = {
  DISASTER: 'trauma disaster',
  RESCUE_MISSION_BASESTAR: 'Rescue Mission',
  RESCUE_MISSION_RAIDER: 'Rescue Mission',
  RIOTS_JUMP: 'Riots',
  RIOTS_NO_JUMP: 'Riots',
  WATER_SHORTAGE_BASESTAR_AND_JUMP: 'Water Shortage',
  WATER_SHORTAGE_BASESTAR_NO_JUMP: 'Water Shortage',
  WATER_SHORTAGE_RAIDERS: 'Water Shortage',
};

function causeLabel(cause: Cause): string {
  const field = (Object.keys(CAUSE_ENUMS) as (keyof Cause)[]).find((name) => cause[name]);
  const value = field && cause[field];
  return value ? (CAUSE_NAMES[value] ?? constantLabel(CAUSE_ENUMS[field], value)) : '';
}

// the cards, abilities and locations it came from: "Water Sabotaged and Riots"
function named(moment: Moment): string {
  return joinWords([...new Set((moment.causes ?? []).map(causeLabel))]);
}

function from(moment: Moment): string {
  const names = named(moment);
  return names && ` (${names})`;
}

// Of the early jumps only a "Blind Jump" names who made it, and it destroys civilian ships where "FTL Control" leaves
// people behind.
function jumpLabel(moment: Moment, who: string): string {
  const destination = constantLabel('DestinationCard', moment.destination);
  if (!moment.early) {
    return `The fleet jumps to ${destination}`;
  }
  const lost = resourcesLost(moment);
  if (moment.character) {
    return `${who} takes the fleet to ${destination} with ${constantLabel('CharacterAbility', moment.ability)}${lost && `, losing ${lost}`}`;
  }
  return `The fleet jumps early to ${destination}${lost && `, leaving ${lost} behind`}`;
}

// "2 population and 1 morale", empty without a loss
function resourcesLost(moment: Moment): string {
  const losses = moment.losses ?? {};
  return joinWords(Resource_VALUES.filter((resource) => losses[resource]).map((resource) => `${losses[resource]} ${commonNoun('Resource', resource)}`));
}

function nukeResult(moment: Moment): string {
  const ships = moment.destroyed ?? {};
  const destroyed = ShipType_VALUES.filter((type) => ships[type]).map((type) => {
    const { value, label } = counted(ships[type] ?? 0, commonNoun('ShipType', type));
    return value === '1' ? `${/^[aeiou]/.test(label) ? 'an' : 'a'} ${label}` : `${value} ${label}`;
  });
  if (destroyed.length > 0) {
    return `destroys ${joinWords(destroyed)}`;
  }
  return moment.basestarDamaged ? 'damages a basestar' : 'hits nothing';
}

const BOARDING_STEPS = ['START', 'POSITION_1', 'POSITION_2', 'POSITION_3', 'HUMANS_LOSE'];

function boardingResult(moment: Moment): string {
  const steps = BOARDING_STEPS.indexOf(moment.furthest ?? 'START');
  const all = BOARDING_STEPS.length - 1;
  if (steps === all) {
    return 'and take it in the end';
  }
  return steps === 0 ? 'and get no further' : `and get ${steps} of the ${all} steps to taking it`;
}

// empty for a game the sandbox ended
function endingReason(moment: Moment): string {
  switch (moment.ending) {
    case 'OBJECTIVE_REACHED':
      return `the fleet reached ${moment.objective === 'IONIAN_NEBULA' ? 'the ' : ''}${constantLabel('ObjectiveCard', moment.objective)}`;
    case 'RESOURCES_DEPLETED':
      return `${joinWords((moment.depleted ?? []).map((resource) => commonNoun('Resource', resource)))} ran out`;
    case 'GALACTICA_DESTROYED':
      return 'Galactica was destroyed';
    case 'GALACTICA_BOARDED':
      return 'centurions took Galactica';
    case 'NO_HUMAN_LEFT':
      return 'the Trial left no human';
    case 'NO_CHARACTER_LEFT':
      return 'no character was left to replace the executed one';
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
}

/** The players' statistics, a row each, the ones that tell of the same thing together. */
export const STATISTIC_GROUPS: { label: string; rows: StatisticRow[] }[] = [
  {
    label: 'Skill Cards',
    rows: [
      { label: 'Gained', title: 'Skill Cards that came into the hand', value: (of) => of.skillCardsGained },
      { label: 'Into checks', title: 'Skill Cards played into skill checks', value: (of) => of.cardsIntoChecks },
      { label: 'Helped checks by', title: 'Strength the cards of the player added to skill checks', value: (of) => of.strengthForChecks },
      { label: 'Hurt checks by', title: 'Strength the cards of the player took from skill checks', value: (of) => of.strengthAgainstChecks },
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
    label: 'Ships shot down',
    rows: [
      { label: 'Raiders', title: 'Raiders the player destroyed, with a viper, a weapon, a nuke or a card', value: (of) => of.raidersDestroyed },
      { label: 'Heavy raiders', title: 'Heavy raiders the player destroyed', value: (of) => of.heavyRaidersDestroyed },
      { label: 'Basestars', title: 'Basestars the player destroyed', value: (of) => of.basestarsDestroyed },
    ],
  },
  {
    label: 'Brig and Sickbay',
    rows: [
      { label: 'Turns begun in the “Brig”', title: 'Own turns that started in the “Brig”', value: (of) => of.turnsStartedInBrig },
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
  // the server's map has no order: the most first
  const ships = Object.entries(statistics.shipsLost ?? {})
    .map(([type, count]) => ({ noun: commonNoun('ShipType', type), count: count ?? 0 }))
    .sort((a, b) => b.count - a.count || a.noun.localeCompare(b.noun))
    .map(({ noun, count }) => counted(count, noun));
  return [
    { label: 'Crisis Cards', figures: [{ value: `${statistics.crisisCards}`, label: 'drawn' }, { value: percent(statistics.crisisCardsWithoutJumpIcon, statistics.crisisCards), label: 'without a jump icon' }] },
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
    { label: 'Dice', figures: diceFigures(statistics.dice) },
  ];
}

// The average of a fair die is 4.5. An attack nobody made has no luck to tell.
function diceFigures(dice: DiceStatistics | null): GameFigure[] {
  if (!dice || dice.rolls === 0) {
    return [{ value: '0', label: 'rolled' }];
  }
  return [
    { value: (dice.faces / dice.rolls).toFixed(1), label: 'average roll' },
    ...(dice.raiderAttacks > 0 ? [{ value: percent(dice.raiderHits, dice.raiderAttacks), label: 'of raider attacks hit' }] : []),
    ...(dice.viperAttacks > 0 ? [{ value: percent(dice.viperHits, dice.viperAttacks), label: 'of viper attacks hit' }] : []),
  ];
}

function percent(count: number, all: number): string {
  return `${all === 0 ? 0 : Math.round((100 * count) / all)}%`;
}

function counted(count: number, noun: string): GameFigure {
  return { value: `${count}`, label: count === 1 ? noun : `${noun}s` };
}

export const RESOURCE_NAMES = { fuel: 'Fuel', food: 'Food', morale: 'Morale', population: 'Population' } as const;

// Only a Cylon Leader is a Cylon without a Cylon Loyalty Card, so nothing says since when.
export function teamLabel({ cylon, cylonSinceTurn, revealedOnTurn }: Pick<PlayerReport, 'cylon' | 'cylonSinceTurn' | 'revealedOnTurn'>): string {
  if (!cylon) {
    return 'Human';
  }
  if (cylonSinceTurn === null) {
    return 'Cylon Leader';
  }
  const since = cylonSinceTurn === 0 ? 'Cylon from the start' : `Cylon since turn ${cylonSinceTurn}`;
  return `${since}, ${revealedOnTurn === null ? 'never revealed' : `revealed on turn ${revealedOnTurn}`}`;
}
