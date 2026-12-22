// The options a host starts a game with, in words: the lobby's and the sandbox's form, and the list everyone reads.
import { characterType, startingResources } from '../wire/schema';
import { constantLabel } from './describe';
import { Character_VALUES, Resource_VALUES, type Character, type GameOptions as WireOptions, type Resource, type ResourceModifiers } from '../wire/types';

// whole, as the room has them and as the table's projection is restored
export type GameOptions = Omit<WireOptions, 'bannedCharacters' | 'resources'> & { bannedCharacters: Character[]; resources: ResourceModifiers };

export type OptionSwitch = 'personalGoals' | 'finalFive' | 'balancedMotives' | 'cylonHandicap' | 'trulyBlindJump' | 'playersBanCharacters';

export const OPTION_SWITCHES: { option: OptionSwitch; name: string; text: string }[] = [
  { option: 'personalGoals', name: 'Personal Goals', text: 'The 8 Personal Goals are among the "You Are Not a Cylon" cards.' },
  { option: 'finalFive', name: 'The Final Five', text: 'The 5 Final Five cards are among the "You Are Not a Cylon" cards.' },
  { option: 'balancedMotives', name: 'Balanced Motives', text: 'A Cylon Leader starts with one human and one Cylon Motive Card.' },
  {
    option: 'cylonHandicap',
    name: 'Solo Cylon handicap',
    text:
      'If a "You Are a Cylon" card is still in the Loyalty deck at the end, the Cylons win where the humans only just would: ' +
      'with a resource at 1, 5 damaged Galactica locations or a centurion one space from the end of its track.',
  },
  {
    option: 'trulyBlindJump',
    name: 'Truly blind jump',
    text: "Helena Cain's Blind Jump puts the top 2 Destination Cards at the bottom of the deck before the draw.",
  },
  {
    option: 'playersBanCharacters',
    name: 'Start with bans',
    text:
      'Before anyone chooses a character, the players take turns to ban one each, until there are as many left as players. ' +
      'After an execution these are free to choose again.',
  },
];

export const NO_OPTIONS_TEXT = 'The standard rules, without the Personal Goals and the Final Five.';
export const BANS_TEXT = 'Nobody can choose these, after an execution neither. The Cylon Leaders count as one character, and so do two versions of the same one.';

export const DEFAULT_OPTIONS: GameOptions = {
  bannedCharacters: [],
  playersBanCharacters: false,
  resources: { fuel: 0, food: 0, morale: 0, population: 0 },
  trulyBlindJump: false,
  cylonHandicap: false,
  balancedMotives: false,
  personalGoals: false,
  finalFive: false,
};

export function wholeOptions(options: WireOptions | null | undefined): GameOptions {
  return {
    ...DEFAULT_OPTIONS,
    ...options,
    bannedCharacters: options?.bannedCharacters ?? [],
    resources: options?.resources ?? DEFAULT_OPTIONS.resources,
  };
}

export function sameOptions(one: GameOptions, other: GameOptions): boolean {
  return (
    OPTION_SWITCHES.every(({ option }) => one[option] === other[option]) &&
    Resource_VALUES.every((resource) => modifierOf(one, resource) === modifierOf(other, resource)) &&
    Character_VALUES.every((character) => one.bannedCharacters.includes(character) === other.bannedCharacters.includes(character))
  );
}

const MODIFIERS: Record<Resource, keyof ResourceModifiers> = { FUEL: 'fuel', FOOD: 'food', MORALE: 'morale', POPULATION: 'population' };

export function modifierOf(options: GameOptions, resource: Resource): number {
  return options.resources[MODIFIERS[resource]];
}

export function withModifier(options: GameOptions, resource: Resource, modifier: number): GameOptions {
  return { ...options, resources: { ...options.resources, [MODIFIERS[resource]]: modifier } };
}

export function startingLevel(options: GameOptions, resource: Resource): number {
  return startingResources(resource).level + modifierOf(options, resource);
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

export function charactersOf(type: string): Character[] {
  return Character_VALUES.filter((character) => characterType(character) === type);
}
