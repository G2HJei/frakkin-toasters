// The words of a finished game's results: its ending, its turning points and its statistics. Names only, never a card's
// printed text.

import type {
    Cause,
    DiceStatistics,
    GameReport,
    GameStatistics,
    Moment,
    PlayerReport,
    PlayerStatistics,
    ShipType,
    Team,
    TitleChange
} from '../wire/types';
import {Resource_VALUES, ShipType_VALUES} from '../wire/types';
import type {TypeRef} from '../wire/schema';
import {largestUnits} from './clock';
import {
    commonNoun,
    constantLabel,
    joinParts,
    joinWords,
    type LabelContext,
    NO_CONTEXT,
    type Part,
    partsText,
    playerPart
} from './describe';
import {averageRoll, breakdown, type Counts, total} from './statistics';

export function endingHeading(winner: Team | null | undefined): string {
    return winner === 'HUMANS' ? 'The humans win' : winner === 'CYLONS' ? 'The Cylons win' : 'The game is over';
}

// a finished game in a player's history
export function endingLine(winner: Team | null | undefined): string {
    return winner === 'HUMANS' ? 'The humans won' : winner === 'CYLONS' ? 'The Cylons won' : 'Finished';
}

export type SeatOutcome = 'won' | 'lost' | 'left';

// The seat's result counts for whoever held it at the end. A game of an older version has none.
export function seatOutcome(heldToTheEnd: boolean, won: boolean | null | undefined): SeatOutcome | null {
    if (!heldToTheEnd) {
        return 'left';
    }
    return won === true ? 'won' : won === false ? 'lost' : null;
}

export const SEAT_OUTCOME_LABELS: Record<SeatOutcome, string> = {won: 'won', lost: 'lost', left: 'left before the end'};

export const WINNER_LABEL = 'Winner';

/**
 * @param length how long the game lasted in milliseconds, null while that isn't known
 */
export function gameSummary(report: GameReport, length: number | null): string[] {
    return [
        figureText(counted(report.turns, 'turn')),
        `distance ${report.distance}`,
        figureText(counted(report.statistics?.jumps ?? 0, 'jump')),
        ...(length === null ? [] : [lengthFigures(length).map(figureText).join(' ')]),
    ];
}

function figureText({value, label}: GameFigure): string {
    return `${value} ${label}`;
}

export function turnsLabel(from: number, to: number): string {
    return from === to ? `Turn ${to}` : `Turns ${from} to ${to}`;
}

export function changeLabel(change: number): string {
    return `${change > 0 ? '+' : '−'}${Math.abs(change)}`;
}

const ENUM = (name: string): TypeRef => ({t: 'enum', nullable: false, name});

export function namedPart(enumName: string, constant: string | null | undefined, context: LabelContext, text = constantLabel(enumName, constant)): Part {
    return {text, art: constant ? (context.artOf?.(constant, ENUM(enumName)) ?? null) : null};
}

function sentence(...words: (string | Part | Part[])[]): Part[] {
    return words.flatMap((word) => (typeof word === 'string' ? (word ? [{text: word}] : []) : Array.isArray(word) ? word : [word]));
}

export function momentLabel(moment: Moment, context: LabelContext): string {
    return partsText(momentParts(moment, context));
}

export function momentParts(moment: Moment, context: LabelContext): Part[] {
    const who = moment.character
        ? namedPart('Character', moment.character, context)
        : moment.playerNumber !== null
            ? playerPart(moment.playerNumber, context)
            : {text: 'Someone'};
    switch (moment.kind) {
        case 'JUMPED':
            return sentence(jumpParts(moment, who, context), `: distance ${moment.distance ?? 0}`);
        case 'LEGENDARY_DISCOVERY':
            // the Crisis Card kept in play
            return sentence('The fleet makes a ', namedPart('CrisisCard', 'LEGENDARY_DISCOVERY', context), `: distance ${moment.distance ?? 0}`);
        case 'MISSION_COMPLETED':
            return sentence('The mission ', namedPart('MissionCard', moment.mission, context), ' is completed', moment.distance === null ? '' : `: distance ${moment.distance}`);
        case 'SLEEPER_AGENT_PHASE':
            return sentence(`The Sleeper Agent phase begins: distance ${moment.distance ?? 0}`);
        case 'CYLON_CIVIL_WAR':
            return sentence(namedPart('MissionCard', 'CYLON_CIVIL_WAR', context), `: the Rebel Basestar sides with the ${moment.allegiance === 'HUMAN' ? 'humans' : 'Cylons'}`);
        case 'CYLON_REVEALED':
            return sentence(who, ' reveals ', namedPart('LoyaltyCard', moment.loyaltyCard, context));
        case 'SUPER_CRISIS':
            return sentence(who, ' plays the Super Crisis Card ', namedPart('SuperCrisisCard', moment.superCrisis, context));
        case 'BRIGGED':
            return sentence(who, ' is sent to the ', namedPart('Location', 'BRIG', context, '“Brig”'), ' from the ', namedPart('Location', 'ADMIRALS_QUARTERS', context));
        case 'DETAINED':
            return sentence(who, ' is sent to ', namedPart('Location', 'DETENTION', context), ' from the ', namedPart('Location', 'ADMIRALS_QUARTERS', context));
        case 'EXECUTED':
            return sentence(who, ' is executed', fromParts(moment, context));
        case 'ELIMINATED':
            return sentence(who, ' is eliminated by the Trial');
        case 'PERSONAL_GOAL_REVEALED': {
            const goal = constantLabel('LoyaltyCard', moment.loyaltyCard).replace('Personal Goal: ', '');
            return sentence(who, ' reveals the Personal Goal ', namedPart('LoyaltyCard', moment.loyaltyCard, context, goal));
        }
        case 'MOTIVE_CARD_REVEALED':
            return sentence(who, ' reveals the Motive Card ', namedPart('MotiveCard', moment.motiveCard, context));
        case 'MIRACLE_USED': {
            const cards = causeParts(moment, context);
            return sentence(who, ' uses ', namedPart('CharacterAbility', moment.ability, context), cards.length > 0 ? sentence(' on ', cards) : '');
        }
        case 'NUKE_LAUNCHED':
            return sentence(who, ` launches a nuke, which ${nukeResult(moment)}`);
        case 'BASESTAR_DESTROYED':
            return sentence(moment.character ? sentence(who, ' destroys a basestar') : 'A basestar is destroyed', fromParts(moment, context));
        case 'GALACTICA_BOARDED':
            return sentence('Centurions board Galactica', fromParts(moment, context), ` ${boardingResult(moment)}`);
        case 'PEGASUS_DESTROYED':
            return sentence('Pegasus is destroyed', fromParts(moment, context));
        case 'LEFT_NEW_CAPRICA':
            return sentence(moment.character || moment.playerNumber !== null ? sentence(who, ' orders Galactica to leave New Caprica') : 'Galactica leaves New Caprica', `, ${leftBehind(moment)}`);
        case 'WORST_TURN':
            return sentence('The fleet’s worst turn', fromParts(moment, context), `: ${resourcesLost(moment)} lost`);
        case 'GAME_ENDED': {
            const reason = endingReason(moment, context);
            return sentence(endingHeading(moment.winner), reason.length > 0 ? sentence(': ', reason, fromParts(moment, context)) : '');
        }
        default:
            return [];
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

function causePart(cause: Cause, context: LabelContext): Part | null {
    const field = (Object.keys(CAUSE_ENUMS) as (keyof Cause)[]).find((name) => cause[name]);
    const value = field && cause[field];
    return value ? namedPart(CAUSE_ENUMS[field], value, context, CAUSE_NAMES[value] ?? constantLabel(CAUSE_ENUMS[field], value)) : null;
}

// the cards, abilities and locations it came from, each name once: "Water Sabotaged and Riots"
function causeParts(moment: Moment, context: LabelContext): Part[] {
    const byName = new Map<string, Part>();
    for (const cause of moment.causes ?? []) {
        const part = causePart(cause, context);
        if (part && !byName.has(part.text)) {
            byName.set(part.text, part);
        }
    }
    return joinParts([...byName.values()].map((part) => [part]));
}

function fromParts(moment: Moment, context: LabelContext): Part[] {
    const names = causeParts(moment, context);
    return names.length > 0 ? sentence(' (', names, ')') : [];
}

// Of the early jumps only a "Blind Jump" names who made it, and it destroys civilian ships where "FTL Control" leaves
// people behind.
function jumpParts(moment: Moment, who: Part, context: LabelContext): Part[] {
    const destination = namedPart('DestinationCard', moment.destination, context);
    if (!moment.early) {
        return sentence('The fleet jumps to ', destination);
    }
    const lost = resourcesLost(moment);
    if (moment.character) {
        return sentence(who, ' takes the fleet to ', destination, ' with ', namedPart('CharacterAbility', moment.ability, context), lost && `, losing ${lost}`);
    }
    return sentence('The fleet jumps early to ', destination, lost && `, leaving ${lost} behind`);
}

function resourcesLost(moment: Moment): string {
    const losses = moment.losses ?? {};
    return joinWords(Resource_VALUES.filter((resource) => losses[resource]).map((resource) => `${losses[resource]} ${commonNoun('Resource', resource)}`));
}

// the civilian ships of New Caprica's stacks are destroyed with what they carry; the humans left there have lines of
// their own
function leftBehind(moment: Moment): string {
    const ships = moment.destroyed?.CIVILIAN ?? 0;
    if (ships === 0) {
        return 'leaving no civilian ship behind';
    }
    const lost = resourcesLost(moment);
    return `leaving ${ships} ${ships === 1 ? 'civilian ship' : 'civilian ships'} behind${lost ? `, which cost ${lost}` : ''}`;
}

function nukeResult(moment: Moment): string {
    const ships = moment.destroyed ?? {};
    const destroyed = ShipType_VALUES.filter((type) => ships[type]).map((type) => {
        const {value, label} = counted(ships[type] ?? 0, commonNoun('ShipType', type));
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
    return steps === 0 ? 'and get no further' : `and get ${steps} of the ${all} steps to taking her`;
}

// empty for a game the sandbox ended
function endingReason(moment: Moment, context: LabelContext): Part[] {
    switch (moment.ending) {
        case 'OBJECTIVE_REACHED':
            // New Caprica is left, not reached: its phase ends the game as Galactica leaves (rule 14.6)
            if (moment.objective === 'NEW_CAPRICA') {
                return sentence('Galactica led the fleet away from ', namedPart('ObjectiveCard', moment.objective, context));
            }
            return sentence('the fleet reached ', moment.objective === 'IONIAN_NEBULA' ? 'the ' : '', namedPart('ObjectiveCard', moment.objective, context));
        case 'RESOURCES_DEPLETED':
            return sentence(`${joinWords((moment.depleted ?? []).map((resource) => commonNoun('Resource', resource)))} ran out`);
        case 'GALACTICA_DESTROYED':
            return sentence('Galactica was destroyed');
        case 'GALACTICA_BOARDED':
            return sentence('centurions took Galactica');
        case 'NO_HUMAN_LEFT':
            return sentence('the Trial left no human');
        case 'NO_CHARACTER_LEFT':
            return sentence('no character was left to replace the executed one');
        case 'CYLON_HANDICAP':
            return sentence('the humans only just made it, and a "You Are a Cylon" card was never dealt');
        default:
            return [];
    }
}

export function titleChangeLabel(change: TitleChange): string {
    return partsText(titleChangeParts(change, NO_CONTEXT));
}

/** A change on turn 0 is the setup's. */
export function titleChangeParts({turn, title, character}: TitleChange, context: LabelContext): Part[] {
    const named = namedPart('Title', title, context);
    return character ? sentence(namedPart('Character', character, context), turn === 0 ? ' starts as the ' : ' becomes the ', named) : sentence('Nobody is the ', named);
}

export interface StatisticRow {
    label: string;
    title: string;
    value: (statistics: PlayerStatistics) => number;
    // what the number is made of
    parts?: (statistics: PlayerStatistics) => string;
}

function rowOf(label: string, title: string, enumName: string, counts: (statistics: PlayerStatistics) => Counts): StatisticRow {
    return {label, title, value: (of) => total(counts(of)), parts: (of) => breakdown(enumName, counts(of))};
}

const ship = (type: ShipType) => (of: PlayerStatistics) => of.cylonShipsDestroyed?.[type] ?? 0;

/** A row nobody has a count in is left out of the table. */
export const STATISTIC_GROUPS: { label: string; rows: StatisticRow[] }[] = [
    {
        label: 'Skill Cards',
        rows: [
            rowOf('Drawn', 'Skill Cards drawn', 'SkillCardColor', (of) => of.skillCardsDrawn),
            rowOf('Played for their text', 'Skill Cards played for their text', 'SkillCardType', (of) => of.skillCardsPlayed),
            rowOf('Before checks', 'Skill Cards played before skill checks', 'SkillCardColor', (of) => of.cardsBeforeChecks),
            rowOf('Into checks', 'Skill Cards played into skill checks', 'SkillCardColor', (of) => of.cardsIntoChecks),
            {
                label: 'Helped checks by',
                title: 'Strength the cards of the player added to skill checks',
                value: (of) => of.strengthForChecks
            },
            {
                label: 'Hurt checks by',
                title: 'Strength the cards of the player took from skill checks',
                value: (of) => of.strengthAgainstChecks
            },
            {
                label: 'Discarded',
                title: 'Skill Cards discarded from the hand, by choice or not',
                value: (of) => of.skillCardsDiscarded
            },
        ],
    },
    {
        label: 'Actions and crises',
        rows: [
            rowOf('Locations activated', 'Locations the player activated', 'Location', (of) => of.locationsActivated),
            rowOf('Location checks passed', 'Skill checks of locations the player activated that passed', 'Location', (of) => of.locationChecksPassed),
            rowOf('Abilities used', 'Uses of the character’s abilities, the negative ones as they took effect', 'CharacterAbility', (of) => of.abilitiesUsed),
            {
                label: 'Crisis Cards',
                title: 'Crisis Cards drawn on the turns of the player',
                value: (of) => of.crisisCards
            },
            {
                label: 'Die rolls',
                title: 'Times the player rolled the die',
                value: (of) => total(of.dieRolls),
                parts: (of) => (total(of.dieRolls) > 0 ? `${averageRoll(of.dieRolls)} on average` : '')
            },
            {
                label: 'Die roll saves',
                title: 'Times a card or an ability of the player changed the outcome of a die roll',
                value: (of) => of.rollsChanged
            },
            {
                label: 'Targeted by XO',
                title: 'Times an Executive Order was played on the player',
                value: (of) => of.executiveOrders
            },
            {
                label: 'Personal Goals revealed',
                title: 'Personal Goals the player revealed',
                value: (of) => of.personalGoalsRevealed
            },
            {
                label: 'Motive Cards revealed',
                title: 'Motive Cards the player revealed before the end of the game',
                value: (of) => of.motiveCardsRevealed
            },
        ],
    },
    {
        label: 'Titles and their cards',
        rows: [
            rowOf('Titles gained', 'Times the player became President, Admiral or CAG, from the start too', 'Title', (of) => of.titlesGained),
            rowOf('Titles lost', 'Times the player lost a title', 'Title', (of) => of.titlesLost),
            rowOf('Turns with a title', 'Turns that began with the player as President, Admiral or CAG, a turn for each title', 'Title', (of) => of.turnsWithTitle),
            rowOf('As a hidden Cylon', 'Turns with a title that began with the player as a Cylon who wasn’t revealed', 'Title', (of) => of.turnsWithTitleHidden),
            {label: 'Quorum Cards drawn', title: 'Quorum Cards the player drew', value: (of) => of.quorumCardsDrawn},
            {
                label: 'Quorum Cards played',
                title: 'Quorum Cards the player played',
                value: (of) => of.quorumCardsPlayed
            },
            {label: 'Mutiny Cards drawn', title: 'Mutiny Cards the player drew', value: (of) => of.mutinyCardsDrawn},
            {
                label: 'Mutiny Cards played',
                title: 'Mutiny Cards the player played',
                value: (of) => of.mutinyCardsPlayed
            },
        ],
    },
    {
        label: 'Ships',
        rows: [
            {
                label: 'Raiders shot down',
                title: 'Raiders the player destroyed, with a viper, a weapon, a nuke or a card',
                value: ship('RAIDER')
            },
            {
                label: 'Heavy raiders shot down',
                title: 'Heavy raiders the player destroyed',
                value: ship('HEAVY_RAIDER')
            },
            {
                label: 'Centurions destroyed',
                title: 'Centurions the player destroyed on Galactica',
                value: (of) => of.centurionsDestroyed
            },
            {label: 'Basestars destroyed', title: 'Basestars the player destroyed', value: ship('BASESTAR')},
            {
                label: 'Civilian ships escorted',
                title: 'Civilian ships the player escorted to safety',
                value: (of) => of.civilianShipsEscorted
            },
            {
                label: 'Shot down',
                title: 'Times the ship the player piloted was damaged or destroyed',
                value: (of) => of.shotDown
            },
            {
                label: 'Raptors lost scouting',
                title: 'Raptors the player lost with Launch Scout',
                value: (of) => of.raptorsLostScouting
            },
            {
                label: 'Population left behind',
                title: 'Population lost to the early jumps the player made',
                value: (of) => of.populationLostToJumps
            },
        ],
    },
    {
        label: 'Allies and trauma',
        rows: [
            {
                label: 'Allies met',
                title: 'Allies the player encountered',
                value: (of) => of.alliesMet,
                parts: (of) => breakdown('TraumaToken', of.allyTokens)
            },
            rowOf('Trauma tokens drawn', 'Trauma tokens the player drew', 'TraumaToken', (of) => of.traumaDrawn),
        ],
    },
    {
        label: 'Brig and Sickbay',
        rows: [
            {
                label: 'Sent to the “Brig”',
                title: 'Times sent to the “Brig”',
                value: (of) => of.brigByVote + of.brigOtherwise,
                parts: (of) => (of.brigByVote > 0 ? `${of.brigByVote} from the ${constantLabel('Location', 'ADMIRALS_QUARTERS')}` : ''),
            },
            {
                label: 'Turns begun in the “Brig”',
                title: 'Own turns that started in the “Brig”',
                value: (of) => of.turnsStartedInBrig
            },
            {label: 'Sent to “Sickbay”', title: 'Times sent to “Sickbay”', value: (of) => of.sentToSickbay},
            {
                label: 'Turns begun in “Sickbay”',
                title: 'Own turns that started in “Sickbay”',
                value: (of) => of.turnsStartedInSickbay
            },
            rowOf('Executed', 'Times executed', 'ExecutionMeans', (of) => of.executions),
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
        .map(([type, count]) => ({noun: commonNoun('ShipType', type), count: count ?? 0}))
        .sort((a, b) => b.count - a.count || a.noun.localeCompare(b.noun))
        .map(({noun, count}) => counted(count, noun));
    return [
        {
            label: 'Crisis Cards',
            figures: [{
                value: `${statistics.crisisCards}`,
                label: 'drawn'
            }, {
                value: percent(statistics.crisisCardsWithoutJumpIcon, statistics.crisisCards),
                label: 'without a jump icon'
            }]
        },
        {
            label: '“Engine Room”',
            figures: [
                {value: `${statistics.engineRoomActivations}`, label: 'activated'},
                {
                    value: `${statistics.jumpIconsGiven}`,
                    label: statistics.jumpIconsGiven === 1 ? 'jump icon given' : 'jump icons given'
                },
            ],
        },
        {
            label: 'Skill checks',
            figures: [
                {value: `${checks.PASS ?? 0}`, label: 'passed'},
                {value: `${checks.PARTIAL_PASS ?? 0}`, label: 'partly'},
                {value: `${checks.FAIL ?? 0}`, label: 'failed'},
            ],
        },
        {
            label: 'Jumps',
            figures: [{value: `${statistics.jumps}`, label: 'made'}, {
                value: `${statistics.jumpPreparationLost}`,
                label: 'jump preparation lost'
            }]
        },
        {label: 'Ships lost', figures: ships.length > 0 ? ships : [{value: '0', label: ''}]},
        {
            label: 'Damaged',
            figures: [counted(statistics.vipersDamaged, 'viper'), counted(statistics.locationsDamaged, 'location')]
        },
        {label: 'Nukes', figures: [{value: `${statistics.nukesUsed}`, label: 'used'}]},
        {label: 'Dice', figures: diceFigures(statistics.dice)},
    ];
}

function lengthFigures(length: number): GameFigure[] {
    const units = largestUnits(length);
    return units.length > 0 ? units.map(([count, unit]) => counted(count, unit)) : [counted(0, 'minute')];
}

// The average of a fair die is 4.5. An attack nobody made has no luck to tell.
function diceFigures(dice: DiceStatistics | null): GameFigure[] {
    if (!dice || dice.rolls === 0) {
        return [{value: '0', label: 'rolled'}];
    }
    return [
        {value: (dice.faces / dice.rolls).toFixed(1), label: 'average roll'},
        ...(dice.raiderAttacks > 0 ? [{
            value: percent(dice.raiderHits, dice.raiderAttacks),
            label: 'of raider attacks hit'
        }] : []),
        ...(dice.viperAttacks > 0 ? [{
            value: percent(dice.viperHits, dice.viperAttacks),
            label: 'of viper attacks hit'
        }] : []),
    ];
}

function percent(count: number, all: number): string {
    return `${all === 0 ? 0 : Math.round((100 * count) / all)}%`;
}

function counted(count: number, noun: string): GameFigure {
    return {value: `${count}`, label: count === 1 ? noun : `${noun}s`};
}

export const RESOURCE_NAMES = {fuel: 'Fuel', food: 'Food', morale: 'Morale', population: 'Population'} as const;

// Only a Cylon Leader is a Cylon without a Cylon Loyalty Card, so nothing says since when.
export function teamLabel({
                              cylon,
                              cylonSinceTurn,
                              revealedOnTurn
                          }: Pick<PlayerReport, 'cylon' | 'cylonSinceTurn' | 'revealedOnTurn'>): string {
    if (!cylon) {
        return 'Human';
    }
    if (cylonSinceTurn === null) {
        return 'Cylon Leader';
    }
    const since = cylonSinceTurn === 0 ? 'Cylon from the start' : `Cylon since turn ${cylonSinceTurn}`;
    return `${since}, ${revealedOnTurn === null ? 'never revealed' : `revealed on turn ${revealedOnTurn}`}`;
}
