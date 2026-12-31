// Typed access to the wire schema the backend exports, which the event builder makes its forms from.
import schemaJson from './schema.json';
import type { Character, GameOptions, PassMode, ResourceModifiers } from './types';

export interface TypeRef {
  t: 'int' | 'long' | 'boolean' | 'string' | 'enum' | 'class' | 'list' | 'set' | 'map' | 'ref' | 'var' | 'cards' | 'card';
  nullable: boolean;
  name?: string;
  role?: 'player' | 'ship' | 'scope' | 'count' | null;
  of?: TypeRef | string | null;
  key?: TypeRef;
  value?: TypeRef;
  args?: TypeRef[];
}

export interface Component {
  name: string;
  type: TypeRef;
}

/** A card or an ability, as an enum of the schema and its constant: what an event exists for (`Source` in core). */
export interface SourceRef {
  enum: string;
  constant: string;
}

export interface RecordType {
  kind: 'record';
  tagged?: boolean;
  type?: string;
  interfaces: string[];
  typeParams?: string[];
  location?: string | null;
  // the card a Quorum Card's or a Mutiny Card's event plays
  quorumCard?: string | null;
  mutinyCard?: string | null;
  // the card or ability the event exists for, where its fields don't name it
  source?: SourceRef | null;
  components: Component[];
}

export interface UnionType {
  kind: 'union';
  discriminator: 'kind' | 'type';
  members: string[];
}

export interface EnumType {
  kind: 'enum';
  values: string[];
  // SkillCardType only: the color of each card type
  colors?: Record<string, string>;
  // CharacterAbility only: the character whose sheet prints each ability, the miracle tokens a miracle one spends, and
  // when each is used (AbilityKind)
  characters?: Record<string, string>;
  miracles?: Record<string, number>;
  kinds?: Record<string, string>;
  // Character only: the type of each character, and the skill set his sheet prints, in its order
  types?: Record<string, string>;
  skillSets?: Record<string, SkillSetOption[]>;
  // what a constant stands for, e.g. the card a GrantedBy names
  sources?: Record<string, SourceRef>;
  // CrisisCard only: the cards that print the "prepare for jump" icon
  jumpIcons?: string[];
  // Achievement only: the count each tier needs, a single 1 for what one game earns
  tiers?: Record<string, number[]>;
  // MissionCard only: the distance of the ones that count as distance once passed
  distances?: Record<string, number>;
}

/** A line of a skill set: draw `count` Skill Cards, each of any of the colors. */
export interface SkillSetOption {
  count: number;
  colors: string[];
}

export type PracticeOptions = Partial<Omit<GameOptions, 'bannedCharacters' | 'resources'>> & {
  bannedCharacters?: Character[];
  resources?: Partial<ResourceModifiers>;
};

export type SchemaType = RecordType | UnionType | EnumType;

export interface Schema {
  formatVersion: number;
  types: Record<string, SchemaType>;
  // anytimeEvents: what a player may do at any pause, without being asked (`AnytimeEvent`)
  lists: { events: string[]; sandboxEvents: string[]; anytimeEvents: string[]; facts: string[] };
  // each title's line of succession as the game follows it, highest first
  linesOfSuccession?: Record<string, string[]>;
  // what each resource starts with, how far a game's options may move it, and the highest level its dial shows in red
  startingResources?: Record<string, { level: number; redZone: number; lowest: number; highest: number }>;
  // how many characters each player may ban at most, with the option that has them ban
  mostBansPerPlayer?: number;
  // the options recommended for a practice game (PracticeOptions), by its objective, without the ones at their empty value
  practiceOptions?: Record<string, PracticeOptions>;
  // the auto-pass toggles the engine knows (PassToggles in core): the cards and abilities they skip, the narrower
  // toggles of a card or an ability by its toggle, the most specific first, and the recommended modes (PassModes)
  autoPass?: {
    interruptCards: string[];
    beforeCheckCards: string[];
    quorumCards: string[];
    abilities: string[];
    cardsIntoCheck: string;
    tiebreakPolicy: string;
    // of the toggles that don't take "Ask" and "Pass"
    modes: Record<string, PassMode[]>;
    contexts: Record<string, string[]>;
    recommended: Record<string, PassMode>;
  };
  // the lines the bots say and understand in the chat (LineText in core): each template with its placeholder, the names it
  // takes by constant, the least strength of each kind of card a promise counts, and a sample of each line with its text
  talk?: {
    templates: Record<string, string>;
    brackets: Record<string, number>;
    cards: Record<string, string>;
    // the cards that help a skill check somebody passes alone
    soloCards: string[];
    locations: Record<string, string>;
    characters: Record<string, string>;
    samples: Record<string, unknown>[];
  };
  messages: Record<string, string>;
}

export const schema = schemaJson as unknown as Schema;

export function typeNamed(name: string): SchemaType | undefined {
  return schema.types[name];
}

export function recordNamed(name: string): RecordType | undefined {
  const type = schema.types[name];
  return type?.kind === 'record' ? type : undefined;
}

export function enumValues(name: string): string[] {
  const type = schema.types[name];
  return type?.kind === 'enum' ? type.values : [];
}

/**
 * @returns the concrete events an action asks for: the event itself, or the members of an interface such as ActionEvent
 */
export function concreteEvents(action: string): string[] {
  const type = schema.types[action];
  if (!type) {
    return [];
  }
  if (type.kind === 'record') {
    return [action];
  }
  if (type.kind === 'union') {
    return type.members.filter((member) => recordNamed(member) && schema.lists.events.includes(member));
  }
  return [];
}

/** Whether a decision on it is asked in secret: the others see that the game waits, not for whom. */
export function isSecretEvent(action: string | null | undefined): boolean {
  return !!action && (recordNamed(action)?.interfaces.includes('SecretEvent') ?? false);
}

export function abilityCharacter(ability: string | null | undefined): string | null {
  const characterAbility = schema.types.CharacterAbility;
  return ability && characterAbility?.kind === 'enum' ? (characterAbility.characters?.[ability] ?? null) : null;
}

/** Whether an ability is a miracle ability ("Once per game"), which spends miracle tokens, e.g. SECRET_DESTINY. */
export function isMiracle(ability: string | null | undefined): boolean {
  const characterAbility = schema.types.CharacterAbility;
  return !!ability && characterAbility?.kind === 'enum' && (characterAbility.miracles?.[ability] ?? 0) > 0;
}

/** The NEGATIVE ability a character's sheet prints, e.g. LOUIS_HOSHI's RELUCTANT: every sheet prints one. */
export function negativeAbility(character: string | null | undefined): string | null {
  const characterAbility = schema.types.CharacterAbility;
  if (!character || characterAbility?.kind !== 'enum') {
    return null;
  }
  const printed = Object.entries(characterAbility.characters ?? {}).find(([ability, of]) => of === character && characterAbility.kinds?.[ability] === 'NEGATIVE');
  return printed?.[0] ?? null;
}

/** When an ability is used (AbilityKind in core): ACTION, MOVEMENT, TRIGGER (when something happens), PASSIVE, NEGATIVE. */
export function abilityKind(ability: string | null | undefined): string | null {
  const characterAbility = schema.types.CharacterAbility;
  return ability && characterAbility?.kind === 'enum' ? (characterAbility.kinds?.[ability] ?? null) : null;
}

export function characterType(character: string | null | undefined): string | null {
  const characters = schema.types.Character;
  return character && characters?.kind === 'enum' ? (characters.types?.[character] ?? null) : null;
}

export function isCylonCard(card: string): boolean {
  return card.startsWith('CYLON_');
}

export function startingResources(resource: string): { level: number; redZone: number; lowest: number; highest: number } {
  return schema.startingResources?.[resource] ?? { level: 0, redZone: 0, lowest: 0, highest: 0 };
}

export function achievementTiers(achievement: string): number[] {
  const achievements = schema.types.Achievement;
  return achievements?.kind === 'enum' ? (achievements.tiers?.[achievement] ?? []) : [];
}

export function mostBansPerPlayer(): number {
  return schema.mostBansPerPlayer ?? 1;
}

export function practiceOptions(objective: string): PracticeOptions {
  return schema.practiceOptions?.[objective] ?? {};
}

export function characterSkillSet(character: string | null | undefined): SkillSetOption[] {
  const characters = schema.types.Character;
  return character && characters?.kind === 'enum' ? (characters.skillSets?.[character] ?? []) : [];
}

export function lineOfSuccession(title: string): string[] {
  return schema.linesOfSuccession?.[title] ?? [];
}

export function printsJumpIcon(card: string | null | undefined): boolean {
  const crisisCard = schema.types.CrisisCard;
  return !!card && crisisCard?.kind === 'enum' && (crisisCard.jumpIcons ?? []).includes(card);
}

export function missionDistance(card: string | null | undefined): number {
  const missionCard = schema.types.MissionCard;
  return card && missionCard?.kind === 'enum' ? (missionCard.distances?.[card] ?? 0) : 0;
}

export function skillCardColor(type: string | null | undefined): string | null {
  const skillCardType = schema.types.SkillCardType;
  return type && skillCardType?.kind === 'enum' ? (skillCardType.colors?.[type] ?? null) : null;
}
