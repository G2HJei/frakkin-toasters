// The options a host starts a game with, in words: the lobby's and the sandbox's form, and the list everyone reads.
import {characterType, mostBansPerPlayer, practiceOptions, startingResources} from '../wire/schema';
import {constantLabel} from './describe';
import {
    type Character,
    Character_VALUES,
    type GameOptions as WireOptions,
    type ObjectiveCard,
    type Resource,
    Resource_VALUES,
    type ResourceModifiers,
} from '../wire/types';

// whole, as the room has them and as the table's projection is restored
export type GameOptions = Omit<WireOptions, 'bannedCharacters' | 'resources'> & {
    bannedCharacters: Character[];
    resources: ResourceModifiers
};

type Switch =
    'personalGoals'
    | 'finalFive'
    | 'balancedMotives'
    | 'cylonHandicap'
    | 'trulyBlindJump'
    | 'waitForInterrupts';
export type GameOption = Switch | 'bansPerPlayer';

// the words of the option's text that list the cards on hover (GameOptionsPicker)
export const INTERRUPT_CARDS_NAMED = 'interrupt cards';

export const GAME_OPTIONS: { option: GameOption; name: string; text: string | ((options: GameOptions) => string) }[] = [
    {
        option: 'personalGoals',
        name: 'Personal Goals',
        text: 'Add the 8 Personal Goals to the "You Are Not a Cylon" cards.'
    },
    {
        option: 'finalFive',
        name: 'The Final Five',
        text: 'Add the 5 Final Five cards to the "You Are Not a Cylon" cards.'
    },
    {
        option: 'balancedMotives',
        name: 'Balanced Motives',
        text: 'A Cylon leader always starts with 1 human and 1 Cylon Motive card.'
    },
    {
        option: 'cylonHandicap',
        name: 'Solo Cylon handicap',
        text:
            'If the humans would win while any resource is at 1, 5 Galactica damage is present, or any centurion is one space away from ' +
            '"Humans Lose", but any card left in the Loyalty deck is a "You Are a Cylon" card, the Cylon team wins instead.',
    },
    {
        option: 'trulyBlindJump',
        name: 'Truly blind jump',
        text: "Helena Cain's Blind Jump puts the top 2 Destination Cards at the bottom of the deck before the draw.",
    },
    {
        option: 'bansPerPlayer',
        name: 'Player bans',
        text: ({bansPerPlayer}) =>
            'Before anyone picks a character, the players take turns banning one at a time, until each has banned ' +
            `${bansPerPlayer === 0 ? `as many as you set, up to ${mostBansPerPlayer()}` : bansPerPlayer === 1 ? 'one' : bansPerPlayer}.`,
    },
    {
        option: 'waitForInterrupts',
        name: 'Wait for interrupt cards',
        text: `Everyone gets a chance to play ${INTERRUPT_CARDS_NAMED} before any takes effect. If off, the first card or ability played counts at once, which is faster. Either way, what is still possible is offered again.`,
    },
];

export function optionText(option: GameOption, options: GameOptions): string {
    const text = GAME_OPTIONS.find((each) => each.option === option)?.text ?? '';
    return typeof text === 'string' ? text : text(options);
}

export function isOn(options: GameOptions, option: GameOption): boolean {
    return Boolean(options[option]);
}

export function toggled(options: GameOptions, option: GameOption): GameOptions {
    return {...options, [option]: option === 'bansPerPlayer' ? (isOn(options, option) ? 0 : 1) : !options[option]};
}

/** The bans per player one click on: 1 again after the most there may be. */
export function nextBans(bans: number): number {
    return (bans % mostBansPerPlayer()) + 1;
}

export const NO_OPTIONS_TEXT = 'The standard rules, without the Personal Goals and the Final Five.';

export const DEFAULT_OPTIONS: GameOptions = {
    bannedCharacters: [],
    bansPerPlayer: 0,
    resources: {fuel: 0, food: 0, morale: 0, population: 0},
    trulyBlindJump: false,
    cylonHandicap: false,
    balancedMotives: false,
    personalGoals: false,
    finalFive: false,
    waitForInterrupts: false,
};

export function wholeOptions(options: WireOptions | null | undefined): GameOptions {
    return {
        ...DEFAULT_OPTIONS,
        ...options,
        bannedCharacters: options?.bannedCharacters ?? [],
        resources: options?.resources ?? DEFAULT_OPTIONS.resources,
    };
}

/** What the server recommends for a practice game of the objective, whose lobby starts with Kobol's. */
export function recommendedPracticeOptions(objective: ObjectiveCard): GameOptions {
    const {resources, ...options} = practiceOptions(objective);
    return {...DEFAULT_OPTIONS, ...options, resources: {...DEFAULT_OPTIONS.resources, ...resources}};
}

export function sameOptions(one: GameOptions, other: GameOptions): boolean {
    return (
        GAME_OPTIONS.every(({option}) => one[option] === other[option]) &&
        Resource_VALUES.every((resource) => modifierOf(one, resource) === modifierOf(other, resource)) &&
        Character_VALUES.every((character) => one.bannedCharacters.includes(character) === other.bannedCharacters.includes(character))
    );
}

const MODIFIERS: Record<Resource, keyof ResourceModifiers> = {
    FUEL: 'fuel',
    FOOD: 'food',
    MORALE: 'morale',
    POPULATION: 'population'
};

export function modifierOf(options: GameOptions, resource: Resource): number {
    return options.resources[MODIFIERS[resource]];
}

function withModifier(options: GameOptions, resource: Resource, modifier: number): GameOptions {
    return {...options, resources: {...options.resources, [MODIFIERS[resource]]: modifier}};
}

/** The options with a resource one click on: up to the most it may start above its level, then from the least back to nothing. */
export function withNextModifier(options: GameOptions, resource: Resource): GameOptions {
    const {lowest, highest} = startingResources(resource);
    const modifier = modifierOf(options, resource);
    return withModifier(options, resource, modifier >= highest ? lowest : modifier + 1);
}

/** The options with the characters banned, or free to choose again. */
export function withBans(options: GameOptions, characters: Character[], banned: boolean): GameOptions {
    return {
        ...options,
        bannedCharacters: Character_VALUES.filter((character) => (characters.includes(character) ? banned : options.bannedCharacters.includes(character))),
    };
}

export const CHARACTER_TYPES = ['MILITARY_LEADER', 'POLITICAL_LEADER', 'PILOT', 'SUPPORT', 'CYLON_LEADER'] as const;

/** Which of his two versions a character is, by its type: Baltar the political leader or the support character. */
export function versionLabel(character: Character): string | null {
    const name = constantLabel('Character', character);
    const twice = Character_VALUES.some((other) => other !== character && constantLabel('Character', other) === name);
    return twice ? constantLabel('CharacterType', characterType(character)) : null;
}

// named only while their names fit on the button that opens the bans
const NAMED_BANS = 3;

export function bansSummary(banned: Character[]): string {
    if (banned.length === 0) {
        return 'Nobody is banned';
    }
    if (banned.length > NAMED_BANS) {
        return `${banned.length} banned`;
    }
    return banned
        .map((character) => {
            const version = versionLabel(character);
            return `${constantLabel('Character', character)}${version ? ` (${version})` : ''}`;
        })
        .join(', ');
}

export function charactersOf(type: string): Character[] {
    return Character_VALUES.filter((character) => characterType(character) === type);
}
