// The wording of the game: a name for every enum constant and type, and the sentences of events, facts and options
// (`templates.ts`). A template names fields in braces; a value is worded by its type in the schema.
import type { LeftOnNewCaprica } from './newCaprica';
import { withPlaces } from './places';
import { humanizeConstant, humanizeType } from './humanize';
import { CHECK_STAGE_WORDS, CONSTANT_LABELS, TYPE_LABELS } from './overrides';
import { ABILITY_EFFECTS, CARD_CHOICE_TITLES, CHOSEN_TEMPLATES, EVENT_TEMPLATES, FACT_TEMPLATES, HIDDEN_TEMPLATES, OPTION_TEMPLATES, SHARED_TEMPLATES } from './templates';
import { recordNamed, skillCardColor, typeNamed, type SourceRef, type TypeRef } from '../wire/schema';
import type { Cargo, FactProjection, Followup, ShownCards } from '../wire/types';

export interface LabelContext {
  playerName(playerNumber: number): string;
  // the game's objective, where the words depend on it: a New Caprica game ends without a final jump
  objective?: string | null;
  // what the Admiral's order to leave New Caprica would leave behind now, during its phase
  leftOnNewCaprica?(): LeftOnNewCaprica | null;
  shipName?(id: number): string;
  shipType?(id: number): string | null;
  // a ship of the table, a destroyed one too, whose cargo everyone sees
  ship?(id: number): { cargo: Cargo | null } | null;
  // the image a value names, for a name to hover (`Words`); the labels don't load images themselves
  artOf?(value: unknown, type: TypeRef): PartArt | null;
  iconOf?(enumName: string, constant: unknown): PartIcon | null;
  // the character a player plays (the log)
  characterOf?(playerNumber: number): string | null;
  // whether a player was a revealed Cylon when the words happened (the log)
  revealedCylon?(playerNumber: number): boolean;
  playerOf?(character: string): number | null;
  // the location a player stands on: now, which the Movement step's pause shows, or in the log before the words happened
  locationOf?(playerNumber: number): string | null;
  // where the "Resurrection Ship" sends a Cylon: now, or in the log when the words happened
  resurrectionLocation?(): string;
  // the space area a ship was in when the words happened, where the log knows it; in the answers a civilian ship's
  // area now, which its name says otherwise
  shipArea?(id: number): string | null;
  // a ship's name without the place that tells it apart, for words that say where it is: "Civilian ship #1 moves from
  // Space 2" (the answers', whose names carry the place)
  shipNameWithoutPlace?(id: number): string;
  // the die roll under way when the words happened: the table's, or the log's at its line
  rollFor?(): RollLabel | null;
}

// What a die roll is for and what it comes to, as a RollFor or a DieRollProjection carries it.
export interface RollLabel {
  kind?: string | null;
  source?: string | null;
  // the lowest result of each outcome after the first, null where any result may count
  steps?: number[] | null;
  // the face, null until the die is rolled
  value?: number | null;
  // the face with the cards played on the roll, which the roll's effect reads
  result?: number | null;
  // how many of the steps the result reaches: 0 is the lowest outcome
  outcome?: number | null;
}

export interface PartArt {
  key: string;
  url: string;
  label: string;
  shape: string;
}

export interface PartIcon {
  key: string;
  url: string;
  shape: string;
  tint?: boolean;
  label?: string;
  count?: number;
}

export type Tone = 'good' | 'bad';

export interface Part {
  text: string;
  art?: PartArt | null;
  icon?: PartIcon | null;
  tone?: Tone;
  // the player a name stands for, so a line of the log can leave out its own player
  player?: number | null;
  // that player was a revealed Cylon when the words happened
  cylon?: boolean;
  keepsPortrait?: boolean;
  skillColor?: string | null;
  skillCard?: string | null;
  // the type of the ship it names, which counts ships of one name: "2 raiders"
  shipType?: string | null;
  stage?: 'before' | 'into';
}

// The Skill Card colors, which are their decks' names too.
export const SKILL_COLORS = new Set(['POLITICS', 'LEADERSHIP', 'TACTICS', 'PILOTING', 'ENGINEERING', 'TREACHERY']);

export function skillColorPart(color: string): Part {
  return { text: constantLabel('SkillCardColor', color), skillColor: color };
}

export function deckNamePart(deck: string): Part {
  return SKILL_COLORS.has(deck) ? skillColorPart(deck) : { text: constantLabel('DeckId', deck) };
}

export function deckParts(deck: string | null | undefined): Part[] {
  return deck ? merged([{ text: 'the ' }, deckNamePart(deck), { text: ' deck' }]) : [{ text: 'the deck' }];
}

export function capitalizedParts(parts: Part[]): Part[] {
  return parts.map((part, index) => (index === 0 ? { ...part, text: capitalized(part.text) } : part));
}

function withIcon(part: Part, icon: PartIcon | null | undefined): Part {
  return icon ? { ...part, icon } : part;
}

function toned(part: Part, tone: Tone | undefined): Part {
  return tone && !part.tone ? { ...part, tone } : part;
}

// "<+passes>" is good news, "<-fails>" bad news: the markers of a template's words
const TONE_MARK = /<([+-])|>/g;

function marked(text: string, tone: Tone | undefined): { parts: Part[]; tone: Tone | undefined } {
  const parts: Part[] = [];
  let current = tone;
  let at = 0;
  for (const match of text.matchAll(TONE_MARK)) {
    if (match.index > at) {
      parts.push(toned({ text: text.substring(at, match.index) }, current));
    }
    current = match[1] === '+' ? 'good' : match[1] === '-' ? 'bad' : undefined;
    at = match.index + match[0].length;
  }
  if (at < text.length) {
    parts.push(toned({ text: text.substring(at) }, current));
  }
  return { parts, tone: current };
}

export function markedParts(text: string): Part[] {
  return marked(text, undefined).parts;
}

export function partsText(parts: Part[]): string {
  return parts.map((part) => part.text).join('');
}

export const NO_CONTEXT: LabelContext = { playerName: (playerNumber) => `Player ${playerNumber}` };

// Whose name the traces of the host's tools go under in the log ("Host used undo …").
export const HOST_NAME = 'Host';
export const UNDO_WORDS = 'used undo to rollback the game';

// The trace of a reveal, under the host's name: whom a secret pause waits for.
export function waitRevealedParts(waitedFor: number[], context: LabelContext): Part[] {
  return [{ text: 'revealed that the game waits for ' }, ...joinParts(waitedFor.map((player) => [{ ...playerPart(player, context), keepsPortrait: true }]))];
}

// The trace of time added to a live game's clock: under the host's name, or told of the players who voted for it.
export function timeAddedWords(voted: boolean, minutes: number): string {
  return `${voted ? 'The players voted to add' : 'added'} ${minutes} minutes to everyone's time`;
}

// The setup's line of the random player who gets the current player token (rule A3.7.1), under his name.
export const STARTING_PLAYER_WORDS = 'is the starting player';

export const SKILL_CHECK_DISCARDED = 'The skill check cards are discarded';

// Why the fleet lost a resource, where no card or ability says it.
export const LOSS_CAUSES = {
  execution: 'Execution',
  elimination: 'Elimination',
  personalGoal: 'Personal Goal',
  civilianShip: 'Civilian ship',
  damage: 'Galactica damage',
} as const;

export const SKILL_CHECK_ROWS = {
  target: 'Target',
  before: 'Played before',
  faceDown: 'Face down',
  matching: 'Matching',
  notMatching: 'Not matching',
  interrupts: 'Interrupts',
  strength: 'Strength',
  result: 'Result',
};

export const SKILL_CHECK_POPOVERS = {
  before: 'Played before the check',
  faceUp: 'Put in face up',
  faceDown: "The skill check's face-down cards",
  matching: 'Matching cards',
  notMatching: 'Cards not matching',
  interrupts: 'Interrupt cards played',
  // the headings of the cards nobody is known to have put in: the Destiny cards among the face-down backs, and in the
  // piles the cards put in face down
  destiny: 'Destiny',
  putInFaceDown: 'Put in face down',
};

export function skillCheckTitleParts(type: string | null, context: LabelContext): Part[] {
  return fillTemplate('Skill check: {type}', { type }, 'SkillCheckFact.SkillCheckStarted', context);
}

// A Better Machine's line: the Treachery cards it shuffles into the Destiny deck, counted by its facts (fewer when the
// Treachery deck runs out, rule 8.2.2.5), in the words of a Crisis Card's shuffle
export function treacheryShuffledParts(count: number, context: LabelContext): Part[] {
  return fillTemplate(EVENT_TEMPLATES.ShuffleTreacheryIntoDestinyDeckEvent, { count }, 'ShuffleTreacheryIntoDestinyDeckEvent', context);
}

export function ragnarAnchorageParts(shipIds: number[], context: LabelContext): Part[] {
  return merged([...countedShips(shipIds, context), ...markedParts(` ${shipIds.length === 1 ? 'is' : 'are'} <+repaired> at Ragnar Anchorage`)]);
}

/** A trauma token as the viewer knows it: its kind, or null for one that lies face down to him. */
export type SeenToken = string | null;

const TRAUMA_KINDS = ['BENEVOLENT', 'ANTAGONISTIC', 'DISASTER'];

/** Trauma tokens: each one the viewer sees face up, and how many lie face down to him. */
export function traumaTokenParts(tokens: SeenToken[], context: LabelContext): Part[] {
  const picture = (icon: PartIcon | null | undefined, label: string, count = 1): Part[] => (icon ? [{ text: '', icon: { ...icon, label, ...(count > 1 ? { count } : {}) } }] : []);
  const faces = tokens.filter((token) => token !== null).sort((a, b) => TRAUMA_KINDS.indexOf(a) - TRAUMA_KINDS.indexOf(b));
  const faceUp = faces.flatMap((token) => picture(context.iconOf?.('TraumaToken', token), `${constantLabel('TraumaToken', token)} trauma token`));
  const seen = faceUp.length === faces.length ? faceUp : joinParts(faces.map((token) => [{ text: inSentence(constantLabel('TraumaToken', token)) }]));
  const count = tokens.length - faces.length;
  if (count === 0) {
    return seen;
  }
  const back = picture(context.iconOf?.('Token', 'TRAUMA'), count === 1 ? 'Face-down trauma token' : 'Face-down trauma tokens', count);
  const faceDown = back.length > 0 ? back : [{ text: `${count} face down` }];
  return seen.length > 0 ? [...seen, { text: ', ' }, ...faceDown] : faceDown;
}

/**
 * A draw of trauma tokens by the ones it took, "draws 3 trauma tokens": a disaster stops it (told on its own,
 * `disasterDrawnParts`), "draws 1 of 3 trauma tokens", and has a Cylon draw on, the tokens his draw had left and 2 more
 * (rule 4.5.3): "draws 4 more trauma tokens, the 2 left and 2 for the disaster".
 *
 * @param left what the draw a disaster stopped had left, null for a draw that continues none
 */
export function traumaDrawParts(playerNumber: number, tokens: SeenToken[], count: number, left: number | null, context: LabelContext): Part[] {
  const more = left === null ? '' : ' more';
  const why = left === null ? '' : left === 0 ? ' for the disaster' : ', the {left} left and {added} for the disaster';
  const template =
    tokens.length === 0
      ? '{playerNumber} draws no trauma tokens, the pool is empty'
      : tokens.length < count
        ? `{playerNumber} draws {tokens|number} of {count}${more} trauma {count#token}: {tokens|pictured}`
        : `{playerNumber} draws {count}${more} trauma {count#token}${why}: {tokens|pictured}`;
  return fillTemplate(template, { playerNumber, tokens, count, left, added: count - (left ?? 0) }, 'DrawTraumaEvent', context);
}

/** The tokens a player starts with (rule A3.10), or those he draws on after a disaster among them. */
export function startingTraumaParts(playerNumber: number, tokens: SeenToken[], drawnBefore: boolean, context: LabelContext): Part[] {
  const template = `{playerNumber} draws {tokens|number}${drawnBefore ? ' more' : ''} starting trauma {tokens#token}: {tokens|pictured}`;
  return fillTemplate(template, { playerNumber, tokens }, 'DrawStartingTraumaEvent', context);
}

/** A disaster drawn, which everyone sees (rule 4.5.3); one among the starting tokens only goes back. */
export function disasterDrawnParts(playerNumber: number, starting: boolean, context: LabelContext): Part[] {
  const template = `${EVENT_TEMPLATES.TraumaDisasterEvent}${starting ? ', which goes back to the pool' : ''}`;
  return fillTemplate(template, { playerNumber }, 'TraumaDisasterEvent', context);
}

/** The token on "Sickbay" or the "Brig" a player takes as his turn starts (rule 8.2.1), which may be a disaster. */
export function locationTraumaParts(event: Record<string, unknown>, tokens: SeenToken[], disaster: boolean, context: LabelContext): Part[] {
  const template = `${EVENT_TEMPLATES.TakeLocationTraumaEvent}${disaster ? ', {!TraumaToken:DISASTER}a <-disaster>' : ': {tokens|pictured}'}`;
  return fillTemplate(template, { ...event, tokens }, 'TakeLocationTraumaEvent', context);
}

export function randomTraumaDiscardParts(playerNumber: number, tokens: SeenToken[], context: LabelContext): Part[] {
  return fillTemplate('{playerNumber} discards {tokens|number} trauma {tokens#token} at random: {tokens|pictured}', { playerNumber, tokens }, 'DiscardRandomTraumaEvent', context);
}

/** A player's tokens in the Trial (rule 15.4.1): all he shows, and those he discards of them. */
export function trialTokensParts(playerNumber: number, tokens: string[], discarded: string[], context: LabelContext): Part[] {
  const discards = discarded.length === 0 ? '' : discarded.length === tokens.length ? ', and discards them all' : ', and discards {discarded|number}: {discarded|pictured}';
  const template = `${FACT_TEMPLATES['CrossroadsFact.TrialTokensShown']}${discards}`;
  return fillTemplate(template, { playerNumber, tokens, discarded }, 'CrossroadsFact.TrialTokensShown', context);
}

/** What a skill check came to, and what changed its result: "fails, the fail is prevented by Iron Will". */
export function skillCheckOutcomeParts(result: string, failPrevented: boolean, passReplaced: boolean, context: LabelContext): Part[] {
  return [
    ...fillTemplate('{result=PASS:<+passes>|PARTIAL_PASS:<+partially passes>|FAIL:<-fails>}', { result }, 'SkillCheckFact.ResultDetermined', context),
    ...(passReplaced ? markedParts(', the pass is replaced') : []),
    ...(failPrevented ? fillTemplate(', the fail is <+prevented> by {SkillCardType:IRON_WILL}', {}, 'SkillCheckFact.FailResultPrevented', context) : []),
  ];
}

export function constantLabel(enumName: string, value: string | null | undefined): string {
  if (value === null || value === undefined) {
    return '—';
  }
  return CONSTANT_LABELS[enumName]?.[value] ?? humanizeConstant(value);
}

export function shortName(label: string): string {
  const nickname = /"([^"]+)"/.exec(label);
  if (nickname) {
    return nickname[1];
  }
  const words = label.trim().split(' ');
  return words[words.length - 1];
}

export function typeLabel(name: string): string {
  return TYPE_LABELS[name] ?? abilityNamed(name) ?? humanizeType(name);
}

// an event named after the ability it uses goes by the ability's name: "Don't Trust Anyone", "Logic-Bound", not the
// humanized "Dont trust anyone"
function abilityNamed(name: string): string | null {
  const source = recordNamed(name)?.source;
  if (source?.enum !== 'CharacterAbility') {
    return null;
  }
  const ability = constantLabel('CharacterAbility', source.constant);
  const letters = (text: string) => text.toLowerCase().replace(/[^a-z]/g, '');
  return letters(humanizeType(name)) === letters(ability) ? ability : null;
}

export interface SkillCardLike {
  value: number;
  type: string | null;
}

export function skillCardLabel(card: SkillCardLike | null | undefined): string {
  return card ? `${constantLabel('SkillCardType', card.type)} ${card.value}` : '—';
}

// An interrupt window, as the words after "Interrupt cards may be played".
const WINDOWS: Record<string, string> = {
  BeforeDieRoll: 'before the die roll',
  BeforeReroll: 'before the die is rolled again',
  AfterDieRoll: 'after the die roll',
  AfterFtlControlRoll: 'after the FTL Control roll',
  AfterViperAttacked: 'after a viper is attacked',
  BeforePilotedViperAttack: "before a piloted viper's attack",
  BeforeRaidersActivate: 'before the raiders activate',
  AfterBasestarOrCenturionDestroyed: 'after a basestar or a centurion is destroyed',
  BeforeSkillCheckMade: 'before the skill check is made',
  AfterStrengthTotaled: "once the skill check's strength is totaled",
  AfterSkillCheckPassed: 'after the skill check passes',
  AfterOccupationForcesAttacked: 'after the attack on the occupation forces',
};

export function windowLabel(kind: string | null | undefined): string {
  return kind ? (WINDOWS[kind] ?? humanizeType(kind).toLowerCase()) : '—';
}

// the windows whose words name no roll of their own ("after the FTL Control roll" does), which then say what it is for
const ROLL_WINDOWS = new Set(['BeforeDieRoll', 'BeforeReroll', 'AfterDieRoll']);

// an interrupt window as the projection sends it: the one before a roll carries the roll
export interface WindowWords {
  kind?: string;
  rollFor?: RollLabel | null;
}

/**
 * A window as the words after "Interrupt cards may be played", with what its roll is for: "before the die roll for
 * Food Rationing". The window before a roll carries it, the one after it reads the roll under way.
 */
export function windowParts(window: WindowWords | null | undefined, context: LabelContext): Part[] {
  const words: Part[] = [{ text: windowLabel(window?.kind) }];
  const roll = ROLL_WINDOWS.has(window?.kind ?? '') ? rollParts(window?.rollFor ?? context.rollFor?.(), context) : null;
  return roll ? [...words, { text: ' for ' }, ...roll] : words;
}

/**
 * What a die roll is for, inside a sentence: what rolls it, its card on hover ("Food Rationing", "the Armory"), or the
 * attack it is ("a raider's attack"). Null for a roll that says neither, as one from a journal before the sources.
 */
export function rollParts(roll: RollLabel | null | undefined, context: LabelContext): Part[] | null {
  if (roll?.source) {
    const sources = typeNamed('RollSource');
    const source = sources?.kind === 'enum' ? sources.sources?.[roll.source] : undefined;
    const type: TypeRef | null = source ? { t: 'enum', nullable: false, name: source.enum } : null;
    const named = CONSTANT_LABELS.RollSource?.[roll.source] ?? (source ? constantLabel(source.enum, source.constant) : humanizeConstant(roll.source));
    const article = source?.enum === 'Location' && WITH_ARTICLE.has(source.constant) ? 'the ' : '';
    return [{ text: article }, { text: named, art: type ? (context.artOf?.(source!.constant, type) ?? null) : null }].filter((part) => part.text);
  }
  if (roll?.kind && roll.kind !== 'OTHER') {
    return [{ text: inSentence(constantLabel('RollKind', roll.kind)) }];
  }
  return null;
}

// What a roll's result does, by the outcome it reaches, the lowest first, as good or bad news for the fleet. A card's or
// a location's roll of two outcomes fails below its step (SUCCESS_OR_FAIL): every one does but the Cylons' "Basestar
// Bridge", the President's on New Caprica and the detention of a human there. An attack is named by its kind; where the
// board decides how many outcomes a roll has (the attack's target, a basestar in the nuke's area), by how many it has.
const SUCCESS_OR_FAIL = ['<-fail>', '<+success>'];
const CYLON_ATTACK = ['<+miss>', '<-hit>'];
const ATTACK = ['<-miss>', '<+hit>'];
const NUKE = {
  // no basestar in the area
  3: ['no effect', '<+3 raiders destroyed>', 'every ship destroyed'],
  4: ['<+basestar damaged>', '<+basestar destroyed>', '<+basestar and 3 raiders destroyed>', 'every ship destroyed'],
};
const ROLL_OUTCOMES: Record<string, Record<number, string[]>> = {
  // a viper is damaged or destroyed; Galactica, an assault raptor or a viper "Forced to Eject" is hit
  RAIDER_ATTACK: { 2: CYLON_ATTACK, 3: ['<+miss>', '<-damaged>', '<-destroyed>'] },
  BASESTAR_ATTACK: { 2: CYLON_ATTACK },
  ATTACK_ON_RAIDER: { 2: ATTACK },
  ATTACK_ON_HEAVY_RAIDER: { 2: ATTACK },
  ATTACK_ON_BASESTAR: { 2: ATTACK },
  NUKE,
  UNAUTHORIZED_USAGE: NUKE,
  MAIN_BATTERIES: { 4: ['<-civilian ship destroyed>', '<-viper damaged>', '<+2 raiders destroyed>', '<+4 raiders destroyed>'] },
  PEGASUS_CIC: { 3: ['<-Pegasus damaged>', '<+basestar damaged>', '<+basestar damaged twice>'] },
  BASESTAR_BRIDGE_JUMP_OR_PURSUIT: { 2: ['<-the jump preparation track moves back>', '<-the Cylon pursuit advances>'] },
  BASESTAR_BRIDGE_GALACTICA_DAMAGE: { 2: ['<-hit>', '<+miss>'] },
  PRESIDENT_DETENTION: { 2: ['<-sent to Detention>', 'no effect'] },
  DETAIN_HUMAN: { 3: ['<-sent to Detention>', '<-sent to the Medical Center>', 'no effect'] },
};
const FLEET_AREAS = ['CYLON_FLEET_SPACE_1', 'CYLON_FLEET_SPACE_2', 'CYLON_FLEET_SPACE_3', 'CYLON_FLEET_SPACE_4', 'CYLON_FLEET_SPACE_5_6', 'CYLON_FLEET_SPACE_7_8'];

/**
 * What a roll's result does: "success", "fail", "hit", "basestar destroyed", the Cylon Fleet board's area. Null before
 * the die shows, and for a roll that doesn't say: one whose steps are unknown ("Best of the Best" makes the result a
 * count of raiders), or with one outcome only.
 */
export function rollOutcomeParts(roll: RollLabel | null | undefined, context?: LabelContext): Part[] | null {
  if (roll?.outcome === null || roll?.outcome === undefined || !roll.steps?.length) {
    return null;
  }
  const outcomes = roll.steps.length + 1;
  if (roll.kind === 'CYLON_FLEET_PLACEMENT' && outcomes === FLEET_AREAS.length) {
    const area = FLEET_AREAS[roll.outcome];
    return [withIcon({ text: constantLabel('Location', area) }, context?.iconOf?.('Location', area))];
  }
  const words = ROLL_OUTCOMES[roll.source ?? roll.kind ?? '']?.[outcomes] ?? (roll.source && outcomes === 2 ? SUCCESS_OR_FAIL : null);
  return words ? markedParts(words[roll.outcome]) : null;
}

/** The roll a card changed after the die showed: "The roll is modified to 6: success". */
export function rollModifiedParts(roll: RollLabel, context?: LabelContext): Part[] {
  const outcome = rollOutcomeParts(roll, context);
  return [{ text: `The roll is modified to ${roll.result}` }, ...(outcome ? [{ text: ': ' }, ...outcome] : [])];
}

export function joinWords(words: string[]): string {
  return partsText(joinParts(words.map((text) => [{ text }])));
}

export function joinParts(items: Part[][]): Part[] {
  const parts: Part[] = [];
  items.forEach((item, index) => {
    if (index > 0) {
      parts.push({ text: index === items.length - 1 ? ' and ' : ', ' });
    }
    parts.push(...item);
  });
  return parts;
}

export function valueLabel(value: unknown, type: TypeRef | undefined, context: LabelContext): string {
  return partsText(valueParts(value, type, context, {}));
}

export function signed(value: number): string {
  return value > 0 ? `+${value}` : value < 0 ? `−${-value}` : '0';
}

// What an answer's change applies to, by its component: "Calculations" a die roll, "Assign Arbitrator" and "Friends in
// Low Places" a skill check's difficulty.
const CHANGES: Record<string, string> = { calculationsModifier: 'the roll', adjustment: 'the difficulty' };

/** A component's value: a change with its sign and what it changes ("+1 to the roll"), anything else as its type says. */
export function componentValueLabel(name: string, value: unknown, type: TypeRef | undefined, context: LabelContext): string {
  const changed = CHANGES[name];
  return changed && typeof value === 'number' ? `${signed(value)} to ${changed}` : valueLabel(value, type, context);
}

// The cards a deck or a pile holds, by the enum that names them; Skill Cards are records.
const DECK_CARDS: Record<string, string> = {
  CRISIS: 'CrisisCard',
  SUPER_CRISIS: 'SuperCrisisCard',
  QUORUM: 'QuorumCard',
  LOYALTY: 'LoyaltyCard',
  LOYALTY_NOT_CYLON: 'LoyaltyCard',
  MUTINY: 'MutinyCard',
  MOTIVE: 'MotiveCard',
  DESTINATION: 'DestinationCard',
  GALACTICA_DAMAGE: 'GalacticaDamage',
  PEGASUS_DAMAGE: 'PegasusDamage',
  BASESTAR_DAMAGE: 'BasestarDamage',
};

export function cardType(deck: string | null | undefined, pile?: string | null): TypeRef {
  const name = DECK_CARDS[deck ?? ''] ?? (pile && pile !== 'SKILL' ? DECK_CARDS[pile] : undefined);
  if (name) {
    return { t: 'enum', nullable: false, name };
  }
  return deck === 'CIVILIAN_SHIPS' ? { t: 'ref', nullable: false, name: 'CivilianShip' } : { t: 'ref', nullable: false, name: 'SkillCard' };
}

export function valueParts(value: unknown, type: TypeRef | undefined, context: LabelContext, siblings: Record<string, unknown>): Part[] {
  if (value === null || value === undefined) {
    return [{ text: '—' }];
  }
  if (!type) {
    return [{ text: typeof value === 'object' ? JSON.stringify(value) : String(value) }];
  }
  switch (type.t) {
    case 'int':
    case 'long':
      if (type.role === 'player') {
        return [playerPart(value as number, context)];
      }
      if (type.role === 'ship') {
        return [shipPart(value as number, context)];
      }
      return [{ text: String(value) }];
    case 'boolean':
      return [{ text: value ? 'yes' : 'no' }];
    case 'string':
      return [{ text: String(value) }];
    case 'class':
      return [{ text: typeLabel(String(value)) }];
    case 'enum': {
      const part = withIcon({ text: constantLabel(type.name ?? '', value as string), art: context.artOf?.(value, type) ?? null }, context.iconOf?.(type.name ?? '', value));
      if (type.name === 'Character') {
        const player = context.playerOf?.(value as string) ?? null;
        return [{ ...part, player, ...cylonThen(player, context) }];
      }
      if ((type.name === 'SkillCardColor' || type.name === 'DeckId') && SKILL_COLORS.has(value as string)) {
        return [{ ...part, skillColor: value as string }];
      }
      if (type.name === 'SkillCardType') {
        return [{ ...part, skillCard: skillCardColor(value as string) }];
      }
      return type.name === 'Title' ? [part] : titlesNamed(part, context);
    }
    case 'list':
    case 'set': {
      const elements = value as unknown[];
      return elements.length > 0 ? joinParts(elements.map((element) => valueParts(element, type.of as TypeRef, context, siblings))) : [{ text: 'nothing' }];
    }
    case 'map':
      return mapParts(value as Record<string, unknown>, type, context);
    case 'cards': {
      const cards = value as unknown[];
      const of = cardType(siblings.deck as string | undefined, siblings.pile as string | undefined);
      return cards.length > 0 ? joinParts(cards.map((card) => cardParts(card, of, context))) : [{ text: 'nothing' }];
    }
    case 'ref':
      return refParts(value as Record<string, unknown>, type.name ?? '', context);
    default:
      return [{ text: JSON.stringify(value) }];
  }
}

// a player is his character, and his seat while he has none: before he chooses one, and after an execution until he
// chooses the next
export function playerLabel(playerNumber: number, character: string | null | undefined): string {
  return character ? constantLabel('Character', character) : `Player ${playerNumber}`;
}

/** A player by his character's name, where the context knows his character (the log). */
export function playerPart(playerNumber: number, context: LabelContext): Part {
  const part: Part = { text: context.playerName(playerNumber), player: playerNumber, ...cylonThen(playerNumber, context) };
  const character = context.characterOf?.(playerNumber);
  if (!character) {
    return part;
  }
  const type: TypeRef = { t: 'enum', nullable: false, name: 'Character' };
  return withIcon({ ...part, art: context.artOf?.(character, type) ?? null }, context.iconOf?.('Character', character));
}

function cylonThen(playerNumber: number | null, context: LabelContext): Pick<Part, 'cylon'> {
  return playerNumber !== null && context.revealedCylon?.(playerNumber) ? { cylon: true } : {};
}

const TITLE: TypeRef = { t: 'enum', nullable: false, name: 'Title' };

export function titlePart(title: string, context: LabelContext): Part {
  return withIcon({ text: constantLabel('Title', title), art: context.artOf?.(title, TITLE) ?? null }, context.iconOf?.('Title', title));
}

const NAMED_TITLES: Record<string, string> = { President: 'PRESIDENT', Admiral: 'ADMIRAL', CAG: 'CAG' };

function titlesNamed(part: Part, context: LabelContext): Part[] {
  if (!context.iconOf || part.art || part.icon) {
    return [part];
  }
  const pieces = part.text.split(/\b(?<=the )(President|Admiral|CAG)\b(?!')/);
  if (pieces.length === 1) {
    return [part];
  }
  return merged(pieces.map((piece, index) => (index % 2 === 1 ? titlePart(NAMED_TITLES[piece], context) : { ...part, text: piece })));
}

// a ship of no type the words know
const UNKNOWN_SHIP = 'a ship';

function shipLabel(id: number, context: LabelContext): string {
  return context.shipName?.(id) ?? UNKNOWN_SHIP;
}

/**
 * A ship by its type, never its id (it means nothing on the table): "Raider". A civilian ship the table doesn't show is
 * "Civilian ship", any other ship of no known type "a ship".
 */
export function shipPart(id: number, context: LabelContext, civilian = false): Part {
  const known = context.shipType?.(id) ?? null;
  const type = known ?? (civilian ? 'CIVILIAN' : null);
  const text = !known && civilian ? constantLabel('ShipType', 'CIVILIAN') : shipLabel(id, context);
  return withIcon({ text, shipType: type }, type ? context.iconOf?.('ShipType', type) : null);
}

function mapParts(value: Record<string, unknown>, type: TypeRef, context: LabelContext): Part[] {
  const entries = Object.entries(value).filter(([, count]) => count !== 0);
  if (type.key?.t === 'enum' && type.key.name === 'SkillCardColor') {
    const total = entries.reduce((sum, [, count]) => sum + Number(count), 0);
    if (total === 0) {
      return [{ text: 'no cards' }];
    }
    const counts = entries.map(([color, count]) => [{ text: `${count} ` }, skillColorPart(color)]);
    return [...joinParts(counts), { text: total === 1 ? ' card' : ' cards' }];
  }
  return entries.length > 0
    ? joinParts(entries.map(([key, element]) => [...valueParts(key, type.key, context, {}), { text: ` ×${valueLabel(element, type.value, context)}` }]))
    : [{ text: 'none' }];
}

// kind: the enum a constant card belongs to (deckCards), whose overrides name it
export function cardLabel(card: unknown, kind?: string | null): string {
  if (typeof card === 'string') {
    return kind ? constantLabel(kind, card) : humanizeConstant(card);
  }
  if (card && typeof card === 'object' && 'type' in card && 'value' in card) {
    return skillCardLabel(card as SkillCardLike);
  }
  if (card && typeof card === 'object' && 'id' in card) {
    return constantLabel('ShipType', 'CIVILIAN');
  }
  return JSON.stringify(card);
}

export function cardParts(card: unknown, type: TypeRef, context: LabelContext): Part[] {
  if (typeof card === 'string' && type.t === 'enum') {
    return [withIcon({ text: constantLabel(type.name ?? '', card), art: context.artOf?.(card, type) ?? null }, context.iconOf?.(type.name ?? '', card))];
  }
  if (card && typeof card === 'object' && 'type' in card && 'value' in card) {
    const own = card as SkillCardLike;
    return [{ text: skillCardLabel(own), art: context.artOf?.(card, { t: 'ref', nullable: false, name: 'SkillCard' }) ?? null, skillCard: skillCardColor(own.type) }];
  }
  return [{ text: cardLabel(card) }];
}

const CARGO = [['fuelCost', 'fuel'], ['moraleCost', 'morale'], ['populationCost', 'population']] as const;

function refParts(value: Record<string, unknown>, name: string, context: LabelContext): Part[] {
  switch (name) {
    case 'SkillCard':
      return cardParts(value, { t: 'ref', nullable: false, name }, context);
    case 'ViperActivation':
      return activationParts(value, context, 'third');
    // a face-down ship someone looked at, by what its destruction costs
    case 'CivilianShip': {
      const cargo = CARGO.filter(([cost]) => Number(value[cost]) > 0).map(([cost, resource]) => [{ text: `${value[cost]} ${resource}` }]);
      return [{ text: 'a civilian ship carrying ' }, ...(cargo.length > 0 ? joinParts(cargo) : [{ text: 'nothing' }])];
    }
    case 'PlayedCard':
    case 'PlayedInterruptCard':
    case 'UsedRollAbility': {
      const own = name === 'UsedRollAbility' ? valueParts(value.ability, { t: 'enum', nullable: false, name: 'CharacterAbility' }, context, {}) : cardParts(value.skillCard ?? value.card, { t: 'ref', nullable: false, name: 'SkillCard' }, context);
      // two "Calculations" in a tiebreak may change the roll each its own way
      const change = typeof value.calculationsModifier === 'number' ? [{ text: ` (${componentValueLabel('calculationsModifier', value.calculationsModifier, undefined, context)})` }] : [];
      return [playerPart(value.playerNumber as number, context), { text: "'s " }, ...own, ...change];
    }
    default:
      return [{ text: recordLabel(value, name, context) }];
  }
}

function recordLabel(value: Record<string, unknown>, name: string, context: LabelContext): string {
  const kind = typeof value.kind === 'string' ? value.kind : name;
  const record = recordNamed(kind);
  if (!record) {
    return JSON.stringify(value);
  }
  const parts = record.components
    .filter((component) => value[component.name] !== null && value[component.name] !== undefined)
    .map((component) => `${humanizeType(component.name).toLowerCase()} ${valueLabel(value[component.name], component.type, context)}`);
  return parts.length > 0 ? `${typeLabel(kind)} (${parts.join(', ')})` : typeLabel(kind);
}

/**
 * One activation of a viper (rule 11.1.1): a launch, a move, an attack or an escort. On a button it is an order
 * ("Launch a Viper to …"), in a sentence about its player what he does ("launches a Viper to …").
 */
export function activationLabel(activation: Record<string, unknown>, context: LabelContext, form: 'order' | 'third' = 'order'): string {
  return partsText(activationParts(activation, context, form));
}

export function activationParts(activation: Record<string, unknown>, context: LabelContext, form: 'order' | 'third' = 'order'): Part[] {
  const verb = (order: string, third: string) => (form === 'order' ? order : third);
  // a ship whose area the words say goes without its place
  const ship = (id: unknown, civilian = false, area: string | null = null) => shipPart(id as number, area ? withoutPlaces(context) : context, civilian);
  const place = (words: string, area: unknown): Part[] => (area ? [{ text: words }, ...valueParts(area, LOCATION, context, {})] : []);
  if (activation.launchShipType) {
    const type = activation.launchShipType as string;
    const label = constantLabel('ShipType', type);
    // a launch takes the ship from the Reserves (rule 11.1.1), which the log says as where any ship moves from
    return merged([
      { text: `${verb('Launch', 'launches')} ${indefiniteArticle(label)} ` },
      withIcon({ text: label }, context.iconOf?.('ShipType', type)),
      { text: form === 'third' ? ' from the Reserves' : '' },
      ...place(' to ', activation.launchLocation),
    ]);
  }
  const fighter = ship(activation.humanFighterId);
  if (activation.moveLocation) {
    // the log names the area it leaves
    const area = context.shipArea?.(activation.humanFighterId as number) ?? null;
    const left = area && area !== activation.moveLocation ? area : null;
    return merged([{ text: `${verb('Move', 'moves')} ` }, ship(activation.humanFighterId, false, left), ...place(' from ', left), ...place(' to ', activation.moveLocation)]);
  }
  if (activation.attackCylonShipId !== null && activation.attackCylonShipId !== undefined) {
    const area = context.shipArea?.(activation.attackCylonShipId as number) ?? null;
    return merged([{ text: `${verb('Attack', 'attacks')} ` }, ship(activation.attackCylonShipId, false, area), ...place(' in ', area), { text: ' with ' }, fighter]);
  }
  if (activation.escortCivilianShipId !== null && activation.escortCivilianShipId !== undefined) {
    // the log names the area it leaves: its move into the deck doesn't
    const area = context.shipArea?.(activation.escortCivilianShipId as number) ?? null;
    return merged([{ text: `${verb('Escort', 'escorts')} ` }, ship(activation.escortCivilianShipId, true, area), ...place(' from ', area), { text: ' with ' }, fighter]);
  }
  return merged([{ text: `${verb('Activate', 'activates')} ` }, fighter]);
}

const WITH_ARTICLE = new Set([
  'ADMIRALS_QUARTERS',
  'ARMORY',
  'BRIG',
  'HANGAR_DECK',
  'RESEARCH_LAB',
  'QUORUM_CHAMBER',
  'PRESS_ROOM',
  'PRESIDENTS_OFFICE',
  'ADMINISTRATION',
  'AIRLOCK',
  'MAIN_BATTERIES',
  'ENGINE_ROOM',
  'CYLON_FLEET',
  'HUMAN_FLEET',
  'RESURRECTION_SHIP',
  'BASESTAR_BRIDGE',
  'MEDICAL_CENTER',
  'SHIPYARD',
]);

const PLACEHOLDER = /\{(\$?\w+|!?[A-Z]\w*:\w+|!\$?\w+)(?:\|(lower|die|damage|count|number|pictured|self|portrait|a|area|signed)|#([^}]+)|\?([^:}]*):([^}]*)|=([^}]+))?\}/g;

const FEMALE_CHARACTERS = new Set([
  'ANASTASIA_DEE_DUALLA',
  'CALLANDRA_CALLY_TYROL',
  'CAPRICA_SIX',
  'DANNA_BIERS',
  'ELLEN_TIGH',
  'HELENA_CAIN',
  'KARA_STARBUCK_THRACE',
  'LAURA_ROSLIN',
  'LOUANNE_KAT_KATRAINE',
  'SHARON_ATHENA_AGATHON',
  'SHARON_BOOMER_VALERII',
  'TORY_FOSTER',
]);

export function reflexivePronoun(character: string): string {
  return FEMALE_CHARACTERS.has(character) ? 'herself' : 'himself';
}

function indefiniteArticle(label: string): string {
  return /^[aeiou]/i.test(label) ? 'an' : 'a';
}

// a constant a template names itself, worded like a field of its enum: {Resource:FUEL}
const CONSTANT = /^([A-Z]\w*):(\w+)$/;

interface Fill {
  value: Record<string, unknown>;
  recordName: string;
  context: LabelContext;
}

function componentOf(fill: Fill, name: string): { value: unknown; type: TypeRef | undefined } {
  const record = recordNamed(fill.recordName);
  const constant = CONSTANT.exec(name);
  if (constant) {
    return { value: constant[2], type: { t: 'enum', nullable: false, name: constant[1] } };
  }
  if (name === '$card') {
    const enumName = record?.quorumCard ? 'QuorumCard' : 'MutinyCard';
    return { value: record?.quorumCard ?? record?.mutinyCard ?? null, type: { t: 'enum', nullable: false, name: enumName } };
  }
  if (name === '$result') {
    const roll = fill.context.rollFor?.();
    const changed = roll?.value !== null && roll?.value !== undefined && roll.result !== null && roll.result !== undefined && roll.result !== roll.value;
    return { value: changed ? roll.result : null, type: undefined };
  }
  if (name === '$outcome') {
    return { value: rollOutcomeParts(fill.context.rollFor?.(), fill.context), type: undefined };
  }
  if (name === '$location') {
    return { value: fill.value.$location ?? null, type: LOCATION };
  }
  return { value: fill.value[name], type: record?.components.find((candidate) => candidate.name === name)?.type };
}

// {ship|area}: the space area the ship was in when the words happened, where the log knows it
function shipAreaOf(fill: Fill, name: string): string | null {
  const id = fill.value[name];
  return typeof id === 'number' ? (fill.context.shipArea?.(id) ?? null) : null;
}

const LOCATION: TypeRef = { t: 'enum', nullable: false, name: 'Location' };

function present(value: unknown): boolean {
  return value !== null && value !== undefined && value !== false && !(Array.isArray(value) && value.length === 0);
}

function countOf(value: unknown): number {
  return Array.isArray(value) ? value.length : Number(value);
}

function placeholderParts(match: RegExpMatchArray, fill: Fill, before: Part[]): Part[] {
  const [, name, modifier, forms, yes, no, cases] = match;
  if (name === '$outcome') {
    return rollOutcomeParts(fill.context.rollFor?.(), fill.context) ?? [];
  }
  if (modifier === 'area') {
    const area = shipAreaOf(fill, name);
    return area ? valueParts(area, LOCATION, fill.context, fill.value) : [];
  }
  if (name.startsWith('!')) {
    const { value, type } = componentOf(fill, name.substring(1));
    return valueParts(value, type, fill.context, fill.value).flatMap((part) => (part.icon ? [{ text: '', icon: part.icon }] : []));
  }
  const { value, type } = componentOf(fill, name);
  if (forms !== undefined) {
    const [one, many] = forms.includes('/') ? forms.split('/') : [forms, `${forms}s`];
    return [{ text: countOf(value) === 1 ? one : many }];
  }
  if (yes !== undefined) {
    return markedParts(value ? yes : no);
  }
  if (cases !== undefined) {
    const words = Object.fromEntries(cases.split('|').map((entry) => entry.split(':') as [string, string]));
    return markedParts(words[String(value)] ?? words['*'] ?? constantLabel(type?.name ?? '', value as string));
  }
  if (modifier === 'die') {
    return [withIcon({ text: String(value) }, fill.context.iconOf?.('Die', value))];
  }
  if (modifier === 'signed' && typeof value === 'number') {
    return [{ text: signed(value) }];
  }
  if (modifier === 'damage') {
    return galacticaDamageParts(Array.isArray(value) ? value : [value], fill.context);
  }
  if (modifier === 'count') {
    return countedParts(Array.isArray(value) ? value : [value], type, fill.context);
  }
  if (modifier === 'number') {
    return [{ text: String(countOf(value)) }];
  }
  if (modifier === 'pictured') {
    return traumaTokenParts(value as SeenToken[], fill.context);
  }
  if (modifier === 'self') {
    return [{ text: reflexivePronoun(value as string) }];
  }
  if (modifier === 'portrait' && typeof value === 'number') {
    return [{ ...playerPart(value, fill.context), keepsPortrait: true }];
  }
  const parts = civilianNamed(valueParts(value, type, fill.context, fill.value), /civilian/i.test(name), fill.context);
  if (modifier === 'lower') {
    return parts.map((part) => ({ ...part, text: inSentence(part.text) }));
  }
  if (modifier === 'a') {
    return [{ text: `${indefiniteArticle(partsText(parts))} ` }, ...parts];
  }
  if (type?.t === 'enum' && (type.name === 'Location' || type.name === 'SkillCheckType') && WITH_ARTICLE.has(value as string)) {
    const text = partsText(before);
    if (!/\bthe $/i.test(text)) {
      return [{ text: text.trim() === '' ? 'The ' : 'the ' }, ...parts];
    }
  }
  if (parts[0]?.text.startsWith(UNKNOWN_SHIP) && partsText(before).trim() === '') {
    return capitalizedParts(parts);
  }
  return parts;
}

export function inSentence(label: string): string {
  return /^[A-Z]{2,}\b/.test(label) ? label : label.charAt(0).toLowerCase() + label.substring(1);
}

export function commonNoun(enumName: string, constant: string): string {
  return constantLabel(enumName, constant).replace(/\b[A-Z][a-z]{2,}\b/g, (word) => word.toLowerCase());
}

function countedParts(values: unknown[], type: TypeRef | undefined, context: LabelContext): Part[] {
  const of = typeof type?.of === 'object' && type.of ? type.of : type;
  if (of?.role === 'ship') {
    return countedShips(values as number[], context);
  }
  const enumName = of?.name ?? '';
  const counts = new Map<unknown, number>();
  for (const value of values) {
    counts.set(value, (counts.get(value) ?? 0) + 1);
  }
  const kinds = [...counts].map(([value, count]) => {
    const noun = commonNoun(enumName, value as string);
    const amount = count === 1 ? (/^[aeiou]/i.test(noun) ? 'an ' : 'a ') : `${count} `;
    return [{ text: amount }, withIcon({ text: count === 1 ? noun : `${noun}s` }, context.iconOf?.(enumName, value))];
  });
  return merged(joinParts(kinds));
}

export function countedShips(ids: number[], context: LabelContext, civilian = false): Part[] {
  return countedShipParts(ids.map((id) => shipPart(id, context, civilian)));
}

/**
 * Ships by their names (`shipPart`), where two or more read the same as the plural of their type, with what the name
 * says after the type: "2 vipers", "2 raiders · Space 4". A ship alone keeps its name: "2 vipers and Viper Mk
 * VII".
 */
export function countedShipParts(ships: Part[]): Part[] {
  const byName = new Map<string, { part: Part; count: number }>();
  for (const part of ships) {
    const seen = byName.get(part.text);
    byName.set(part.text, { part: seen?.part ?? part, count: (seen?.count ?? 0) + 1 });
  }
  const items = [...byName.values()].map(({ part, count }) => {
    if (count === 1) {
      return [part];
    }
    const type = part.shipType ?? null;
    const label = type ? constantLabel('ShipType', type) : null;
    const rest = label && part.text.startsWith(label) ? part.text.substring(label.length) : '';
    return [{ text: `${count} ` }, { ...part, text: `${type ? commonNoun('ShipType', type) : 'ship'}s${rest}` }];
  });
  return merged(joinParts(items));
}

// What Galactica's damage tokens do, after "to": the locations they damage, by their names to hover, and what the fuel
// and the food token cost (1 of their resource): "damage the Armory and Command", "damage the Armory and lose 1 fuel".
function galacticaDamageParts(tokens: unknown[], context: LabelContext): Part[] {
  const resource: TypeRef = { t: 'enum', nullable: false, name: 'Resource' };
  const costs: unknown[] = tokens.filter((token) => token === 'FUEL' || token === 'FOOD');
  const places = tokens.filter((token) => !costs.includes(token));
  const named = (place: unknown) => [...(WITH_ARTICLE.has(place as string) ? [{ text: 'the ' }] : []), ...valueParts(place, LOCATION, context, {})];
  const lost = (cost: unknown) => [{ text: '1 ' }, ...valueParts(cost, resource, context, {}).map((part) => ({ ...part, text: part.text.toLowerCase() }))].map((part) => toned(part, 'bad'));
  const damage = places.length > 0 ? [{ text: 'damage', tone: 'bad' as Tone }, { text: ' ' }, ...joinParts(places.map(named))] : [];
  const lose = costs.length > 0 ? [{ text: 'lose ' }, ...joinParts(costs.map(lost))] : [];
  return merged(joinParts([damage, lose].filter((words) => words.length > 0)));
}

// "[a|b]": a when every field it names has a value, otherwise b, or nothing; "[a|b|c]" the first of a and b that has
// them, otherwise c. A field it names only for its icon is a condition too: "[{!discardAcceptProphecy}discards …|gives
// up …]".
function chooseAlternative(segment: string, fill: Fill): string {
  const alternatives: string[] = [];
  let depth = 0;
  let start = 0;
  for (let at = 0; at < segment.length; at++) {
    const char = segment[at];
    if (char === '{') depth++;
    else if (char === '}') depth--;
    else if (char === '|' && depth === 0) {
      alternatives.push(segment.substring(start, at));
      start = at + 1;
    }
  }
  alternatives.push(segment.substring(start));
  // only a field whose value it prints has to be there, not one that picks a plural or a word
  const prints = (match: RegExpMatchArray) => match[3] === undefined && match[4] === undefined && match[6] === undefined;
  const valueOf = (match: RegExpMatchArray) => (match[2] === 'area' ? shipAreaOf(fill, match[1]) : componentOf(fill, match[1].replace(/^!/, '')).value);
  const fits = (alternative: string) => [...alternative.matchAll(PLACEHOLDER)].filter(prints).every((match) => present(valueOf(match)));
  const fitting = alternatives.slice(0, -1).find(fits);
  if (fitting !== undefined) {
    return fitting;
  }
  if (alternatives.length === 1) {
    return fits(alternatives[0]) ? alternatives[0] : '';
  }
  return alternatives[alternatives.length - 1];
}

export function fillTemplate(template: string, value: Record<string, unknown>, recordName: string, context: LabelContext): Part[] {
  const fill: Fill = { value, recordName, context };
  // the optional segments first, so their placeholders fill like the others
  const chosen = withPlaces(template, recordName, value, context).replace(/\[([^\]]*)]/g, (_, segment: string) => chooseAlternative(segment, fill));
  const placed = new Set([...chosen.matchAll(PLACEHOLDER)].filter((match) => match[2] === 'area' && shipAreaOf(fill, match[1]) !== null).map((match) => match[1]));
  const placeless: Fill = { ...fill, context: withoutPlaces(context) };
  const parts: Part[] = [];
  let tone: Tone | undefined;
  const words = (text: string) => {
    const next = marked(text, tone);
    parts.push(...next.parts);
    tone = next.tone;
  };
  let at = 0;
  for (const match of chosen.matchAll(PLACEHOLDER)) {
    if (match.index > at) {
      words(chosen.substring(at, match.index));
    }
    const own = match[2] === undefined && placed.has(match[1]) ? placeless : fill;
    parts.push(...placeholderParts(match, own, parts).map((part) => toned(part, tone)));
    at = match.index + match[0].length;
  }
  if (at < chosen.length) {
    words(chosen.substring(at));
  }
  return merged(parts);
}

// The context whose ships go by their names without their places, for words that say where a ship is.
function withoutPlaces(context: LabelContext): LabelContext {
  return context.shipNameWithoutPlace ? { ...context, shipName: context.shipNameWithoutPlace } : context;
}

function merged(parts: Part[]): Part[] {
  const out: Part[] = [];
  const plain = (part: Part) => !part.art && !part.icon && (part.player ?? null) === null && !part.skillColor && !part.skillCard && !part.stage;
  for (const part of parts) {
    const last = out[out.length - 1];
    if (last && plain(last) && plain(part) && last.tone === part.tone) {
      last.text += part.text;
    } else if (part.text !== '' || part.art || part.icon) {
      out.push({ ...part });
    }
  }
  return out;
}

/** Whether an event is about one player, who the log names above it. */
export function isPlayerEvent(kind: string | null | undefined): boolean {
  return !!recordNamed(kind ?? '')?.components.some((component) => component.name === 'playerNumber');
}

/**
 * The words without their subject, for a line under the name of the player it is about: "moves to the Armory" under
 * "William Adama". Null when they don't start with him.
 */
export function withoutSubject(parts: Part[], subject: string): Part[] | null {
  const first = parts[0];
  if (!first || !first.text.startsWith(subject)) {
    return null;
  }
  const rest = first.text.substring(subject.length);
  if (rest !== '' && !rest.startsWith(' ') && !rest.startsWith("'")) {
    return null;
  }
  const head = rest.replace(/^ /, '');
  const after = parts.slice(1).map((part, index) => (index === 0 && head === '' ? { ...part, text: part.text.replace(/^ /, '') } : part));
  return merged([...(head !== '' ? [{ ...first, text: head, art: null }] : []), ...after]);
}

export function eventLabel(event: Record<string, unknown> | null | undefined, context: LabelContext): string {
  return partsText(eventParts(event, context));
}

// Under New Caprica the game ends as Galactica leaves (rule 14.6), not at a final jump: the lines before tell the leaving
const NEW_CAPRICA_END = 'The game ends';

export function eventParts(event: Record<string, unknown> | null | undefined, context: LabelContext): Part[] {
  if (!event) {
    return [{ text: '—' }];
  }
  const kind = String(event.kind);
  const placed = placement(kind, event);
  if (placed) {
    return fillTemplate(placementTemplate(placed, false), placed, 'PlaceShipsEvent', context);
  }
  const template = (kind === 'EndGameEvent' && context.objective === 'NEW_CAPRICA' ? NEW_CAPRICA_END : EVENT_TEMPLATES[kind]) ?? fallbackTemplate(kind);
  return template ? fillTemplate(template, event, kind, context) : [{ text: recordLabel(event, kind, context) }];
}

// "Derelict Basestar" places what a PlaceShipsEvent of 1 basestar and 2 civilian ships would
const DERELICT_BASESTAR_PLACEMENT = { kind: 'PlaceShipsEvent', basestars: 1, raiders: 0, civilianShips: 2, cylonArea: null };

// The ships an event places, as the counts of a PlaceShipsEvent; null for an event that places none this way.
function placement(kind: string, event: Record<string, unknown>): Record<string, unknown> | null {
  switch (kind) {
    case 'PlaceShipsEvent':
      return event;
    case 'DerelictBasestarEvent':
      return DERELICT_BASESTAR_PLACEMENT;
    default:
      return null;
  }
}

// A placement names each kind of ship it places, and leaves out those it places none of, so no template of fixed words
// can say it: "1 basestar and 3 raiders appear in front of Galactica, and 3 civilian ships behind Galactica", "1
// civilian ship appears behind Galactica". Chosen, it is the deed of the player who chose it: "places 1 civilian ship
// behind Galactica".
function placementTemplate(placed: Record<string, unknown>, chosen: boolean): string {
  const basestars = Number(placed.basestars);
  const raiders = Number(placed.raiders);
  const civilians = '{civilianShips} {!ShipType:CIVILIAN}civilian {civilianShips#ship}';
  if (basestars + raiders === 0) {
    return chosen ? `places ${civilians} behind Galactica` : `${civilians} {civilianShips#appears/appear} behind Galactica`;
  }
  const cylons = [
    ...(basestars > 0 ? ['{basestars} {!ShipType:BASESTAR}{basestars#basestar}'] : []),
    ...(raiders > 0 ? ['{raiders} {!ShipType:RAIDER}{raiders#raider}'] : []),
  ].join(' and ');
  const where = placed.cylonArea ? 'at {cylonArea}' : 'in front of Galactica';
  const behind = Number(placed.civilianShips) > 0 ? `, and ${civilians} behind Galactica` : '';
  const verb = basestars + raiders === 1 ? 'appears' : 'appear';
  return chosen ? `places ${cylons} ${where}${behind}` : `${cylons} ${verb} ${where}${behind}`;
}

// A Quorum or a Mutiny Card's event is the card: "Laura Roslin plays Arrest Order".
function fallbackTemplate(kind: string): string | null {
  const record = recordNamed(kind);
  return record?.quorumCard || record?.mutinyCard ? '{playerNumber} plays {$card}' : null;
}

/**
 * An event as an answer on a button, an order to the player it names: "Pass", "Move or take an action", "Choose the
 * top option of Riots". An event about someone else keeps its sentence.
 */
export function optionEventParts(event: Record<string, unknown> | null | undefined, context: LabelContext): Part[] {
  const template = event ? OPTION_TEMPLATES[String(event.kind)] : undefined;
  // an empty one says nothing: the next offer asks it
  if (template !== undefined) {
    return fillTemplate(template, event!, String(event!.kind), context);
  }
  const parts = eventParts(event, context);
  const player = event?.playerNumber;
  const rest = typeof player === 'number' ? withoutSubject(parts, context.playerName(player)) : null;
  if (!rest || rest.length === 0 || rest[0].art) {
    return parts;
  }
  const [verb, ...words] = rest[0].text.replace(/^may /, '').split(' ');
  return [{ ...rest[0], text: [capitalized(baseForm(verb)), ...words].join(' ') }, ...rest.slice(1)];
}

export function stagedPart(label: string, kind: string | null | undefined): Part {
  const stage = CHECK_STAGE_WORDS[kind ?? ''];
  return stage && label.includes(` ${stage} `) ? { text: label, stage } : { text: label };
}

function baseForm(verb: string): string {
  const irregular: Record<string, string> = { has: 'have', is: 'be', does: 'do', goes: 'go', "doesn't": "don't" };
  if (irregular[verb]) {
    return irregular[verb];
  }
  if (/[^aeiou]ies$/.test(verb)) {
    return verb.replace(/ies$/, 'y');
  }
  if (/(ch|sh|ss|x|z)es$/.test(verb)) {
    return verb.replace(/es$/, '');
  }
  return verb.endsWith('s') && !verb.endsWith('ss') ? verb.substring(0, verb.length - 1) : verb;
}

/** The words of an event that names no player, under the name of the player who picked it; null without any. */
export function chosenParts(event: Record<string, unknown>, context: LabelContext): Part[] | null {
  const placed = placement(String(event.kind), event);
  if (placed) {
    return fillTemplate(placementTemplate(placed, true), placed, 'PlaceShipsEvent', context);
  }
  const template = CHOSEN_TEMPLATES[String(event.kind)];
  return template ? fillTemplate(template, event, String(event.kind), context) : null;
}

/** How many cards the event's facts moved, for a template's `{$count}`, and put back on a deck: `{$onTop}`, `{$toBottom}`. */
export interface HiddenCounts {
  count: number;
  onTop: number;
  toBottom: number;
}

/** Whether the words of a line say that a card goes on top of a deck or to its bottom. */
export function saysDeckPlace(words: Part[]): boolean {
  return / (on top|(at|to) the bottom)\b/.test(partsText(words));
}

export function hiddenEventParts(kind: string, actor: number | null, context: LabelContext, counts: Partial<HiddenCounts> = {}): Part[] {
  const template = HIDDEN_TEMPLATES[kind];
  if (template && actor !== null) {
    // none moved or put back on a place is no value, so the words of that place fall away: "puts no cards"
    const fill = { kind, playerNumber: actor, $count: counts.count || null, $onTop: counts.onTop || null, $toBottom: counts.toBottom || null };
    return fillTemplate(template, fill, kind, context);
  }
  return [{ text: typeLabel(kind) }];
}

/**
 * The card or ability an event exists for, where its fields don't name it: its record's `source`, or the source of a
 * constant it holds, e.g. the card a GrantEvent's `grantedBy` names. The type alone gives the first, so an event whose
 * fields are hidden still has it. Null for most events.
 */
export function eventSource(kind: string, event: Record<string, unknown> | null | undefined): SourceRef | null {
  const record = recordNamed(kind);
  if (!record) {
    return null;
  }
  if (record.source) {
    return record.source;
  }
  for (const component of event ? record.components : []) {
    const value = event?.[component.name];
    const type = component.type.t === 'enum' ? typeNamed(component.type.name ?? '') : undefined;
    const source = type?.kind === 'enum' && typeof value === 'string' ? type.sources?.[value] : undefined;
    if (source) {
      return source;
    }
  }
  return null;
}

export function sourcePart(source: SourceRef, context: LabelContext): Part {
  const type: TypeRef = { t: 'enum', nullable: false, name: source.enum };
  return { text: constantLabel(source.enum, source.constant), art: context.artOf?.(source.constant, type) ?? null };
}

/**
 * The source of an event, to show beside its words: null when it has none, or when its words name it already, e.g.
 * "Cavil uses Primacy".
 */
export function unnamedSource(kind: string, event: Record<string, unknown> | null | undefined, words: Part[], context: LabelContext): Part | null {
  const source = eventSource(kind, event);
  if (!source) {
    return null;
  }
  const part = sourcePart(source, context);
  return partsText(words).toLowerCase().includes(part.text.toLowerCase()) ? null : part;
}

/**
 * An option of a choice, as a button says it: "Pass" for a NoOpEvent, the action a decision asks for, the parts of
 * an AllOf one after the other ("Move, then take an action"), otherwise the event's sentence.
 */
export function optionParts(option: Followup | null | undefined, context: LabelContext): Part[] {
  if (!option) {
    return [{ text: '—' }];
  }
  switch (option.kind) {
    case 'None':
      return [{ text: 'Nothing' }];
    case 'Single': {
      const event = option.event as unknown as Record<string, unknown> | null;
      if (event?.kind === 'PlayerDecisionEvent') {
        return [{ text: typeLabel(String(event.action)) }];
      }
      return optionEventParts(event, context);
    }
    case 'AllOf':
      return chained(option.followups ?? [], ', then ', context);
    case 'OneOf':
      return chained(option.options ?? [], ' or ', context);
    default:
      return [{ text: JSON.stringify(option) }];
  }
}

export function optionLabel(option: Followup | null | undefined, context: LabelContext): string {
  return partsText(optionParts(option, context));
}

function chained(options: (Followup | null)[], word: string, context: LabelContext): Part[] {
  return options
    .map((option) => optionParts(option, context))
    // one that says nothing, e.g. the rest of Dee's moves, has no "then"
    .filter((parts) => partsText(parts) !== '')
    .flatMap((parts, index) => (index === 0 ? parts : [{ text: word }, ...lowerFirst(parts)]));
}

const LOWER_AFTER_THEN = new Set(['Take', 'Move', 'Pass', 'Choose', 'Play', 'Draw', 'Discard', 'Let', 'Put', 'Keep', 'Resolve', 'Activate', 'Launch', 'Attack', 'Roll', 'Have', 'Place', 'Escort', 'The', 'A', 'An', 'Nothing']);

function lowerFirst(parts: Part[]): Part[] {
  if (!LOWER_AFTER_THEN.has(partsText(parts).split(' ')[0])) {
    return parts;
  }
  return parts.map((part, index) => (index === 0 ? { ...part, text: part.text.charAt(0).toLowerCase() + part.text.substring(1) } : part));
}

export function factLabel(fact: FactProjection | null | undefined, context: LabelContext): string {
  return partsText(factParts(fact, context));
}

const IN_SPACE = new Set(['GALACTICA_SPACE', 'CYLON_FLEET_SPACE', 'BOARDING_PARTY']);

// a ship of no known type in a field about civilian ships, which the table doesn't show, is a civilian ship
function civilianNamed(parts: Part[], civilian: boolean, context: LabelContext): Part[] {
  if (!civilian) {
    return parts;
  }
  return parts.map((part) =>
    part.text === UNKNOWN_SHIP ? withIcon({ ...part, text: constantLabel('ShipType', 'CIVILIAN'), shipType: 'CIVILIAN' }, part.icon ?? context.iconOf?.('ShipType', 'CIVILIAN')) : part,
  );
}

/**
 * A ship's move in words: the ship, the verb for one ship and for several, and where. The verb has tone markers: a
 * human ship lost is bad news, a Cylon ship destroyed good news.
 */
export interface ShipMove {
  ship: Part;
  one: string;
  many: string;
  tail: Part[];
}

const CYLON_SHIPS = new Set(['RAIDER', 'HEAVY_RAIDER', 'BASESTAR', 'CENTURION']);
const CYLON_ZONES = new Set(['CYLON_SUPPLY', 'CENTURION_SUPPLY', 'CYLON_FLEET_SPACE', 'BOARDING_PARTY']);

/** Whether a ship that goes from one zone to the other is destroyed. */
export function isDestroyed(from: string | null, to: string | null): boolean {
  const gone = to === 'REMOVED' || to === 'CYLON_SUPPLY' || to === 'CENTURION_SUPPLY';
  // rule 13.6: a civilian ship lost while none is on the board is drawn and destroyed
  return (gone && (IN_SPACE.has(from ?? '') || from === 'RESERVES')) || (from === 'CIVILIAN_DECK' && to === 'REMOVED');
}

// What happened to a ship, by where it went: destroyed, damaged, launched, landed, repaired or moved in space.
export function shipMove(fact: Record<string, unknown>, context: LabelContext): ShipMove {
  const from = fact.from as string | null;
  const to = fact.to as string | null;
  const civilian = from === 'CIVILIAN_DECK' || to === 'CIVILIAN_DECK' || STACKS.has(from ?? '') || STACKS.has(to ?? '');
  const ship = shipPart(fact.shipId as number, context, civilian);
  const type = context.shipType?.(fact.shipId as number) ?? null;
  const cylon = type ? CYLON_SHIPS.has(type) : CYLON_ZONES.has(from ?? '') || CYLON_ZONES.has(to ?? '');
  // what a loss is for the fleet: bad for its own ships, good for the Cylons'
  const lost = cylon ? '+' : '-';
  const where = (location: unknown) => fillTemplate(' {location}', { location }, 'ShipFact.ShipMoved', context);
  const move = (one: string, many: string, tail: Part[] = []): ShipMove => ({ ship, one, many, tail });
  // the space area it leaves, where the log knows it: "Viper moves from Space 4 to Space 3"
  const left = from === 'GALACTICA_SPACE' ? (context.shipArea?.(fact.shipId as number) ?? null) : null;
  if (isDestroyed(from, to)) {
    return from === 'CIVILIAN_DECK'
      ? move(`is drawn and <${lost}destroyed>`, `are drawn and <${lost}destroyed>`)
      : move(`is <${lost}destroyed>`, `are <${lost}destroyed>`, destroyedAt(from, left, where));
  }
  switch (to) {
    case 'DAMAGED':
      return move(`is <${lost}damaged>`, `are <${lost}damaged>`);
    case 'RESERVES':
      if (IN_SPACE.has(from ?? '')) {
        return left ? move('returns from', 'return from', [...where(left), { text: ' to the Reserves' }]) : move('returns to the Reserves', 'return to the Reserves');
      }
      return from === 'HUMAN_SUPPLY' ? move('joins the Reserves', 'join the Reserves') : move('is <+repaired>', 'are <+repaired>');
    case 'GALACTICA_SPACE':
      if (from === 'GALACTICA_SPACE') {
        return left && left !== fact.location
          ? move('moves from', 'move from', [...where(left), { text: ' to' }, ...where(fact.location)])
          : move('moves to', 'move to', where(fact.location));
      }
      if (from === 'CIVILIAN_DECK' || STACKS.has(from ?? '')) {
        return move('appears at', 'appear at', where(fact.location));
      }
      if (from === 'CYLON_FLEET_SPACE') {
        return move('comes from the Cylon Fleet board to', 'come from the Cylon Fleet board to', where(fact.location));
      }
      if (from === 'RESERVES') {
        return move('launches from the Reserves to', 'launch from the Reserves to', where(fact.location));
      }
      if (SUPPLIES.has(from ?? '')) {
        return move('launches from the supply to', 'launch from the supply to', where(fact.location));
      }
      return move('launches to', 'launch to', where(fact.location));
    case 'CYLON_FLEET_SPACE':
      return move(left ? 'goes from' : 'goes to', left ? 'go from' : 'go to', [...(left ? [...where(left), { text: ' to' }] : []), ...where(fact.location)]);
    case 'BOARDING_PARTY':
      return move('<-boards Galactica>', '<-board Galactica>');
    case 'CIVILIAN_DECK':
      return left ? move('goes from', 'go from', [...where(left), { text: ' back into the deck' }]) : move('goes back into the deck', 'go back into the deck');
    case 'HUMAN_SUPPLY':
    case 'CYLON_SUPPLY':
    case 'CENTURION_SUPPLY':
      return move('goes back to the supply', 'go back to the supply');
    case 'REMOVED':
      return move('leaves the game', 'leave the game');
    case 'LOCKED_CIVILIAN_SHIPS':
      return move('goes on top of the Locked Civilian Ships', 'go on top of the Locked Civilian Ships');
    case 'PREPARED_CIVILIAN_SHIPS':
      return move('goes on top of the Prepared Civilian Ships', 'go on top of the Prepared Civilian Ships');
    default:
      return move('moves', 'move');
  }
}

const SUPPLIES = new Set(['HUMAN_SUPPLY', 'CYLON_SUPPLY', 'CENTURION_SUPPLY']);
// the New Caprica board's two boxes of civilian ships
const STACKS = new Set(['LOCKED_CIVILIAN_SHIPS', 'PREPARED_CIVILIAN_SHIPS']);

// Where a ship was destroyed: "in Space 4" where the log knows its area, "in the Reserves", "aboard Galactica" for a
// centurion of the boarding party; nothing in space where the log doesn't know the area.
function destroyedAt(from: string | null, area: string | null, where: (location: unknown) => Part[]): Part[] {
  if (area) {
    return [{ text: ' in' }, ...where(area)];
  }
  switch (from) {
    case 'RESERVES':
      return [{ text: ' in the Reserves' }];
    case 'CYLON_FLEET_SPACE':
      return [{ text: ' on the Cylon Fleet board' }];
    case 'BOARDING_PARTY':
      return [{ text: ' aboard Galactica' }];
    default:
      return [];
  }
}

export function shipMovesParts(ships: Part[], move: ShipMove): Part[] {
  return capitalizedParts(merged([...countedShipParts(ships), ...markedParts(` ${ships.length === 1 ? move.one : move.many}`), ...move.tail]));
}

/** What one player of several gets or loses in a deed they share, with what of it the viewer sees. */
export interface Share {
  player: number;
  name: Part;
  count: number;
  seen: Part[];
}

/**
 * What several players get or lose alike, those of one count together: "Laura Roslin and Tom Zarek (You Are Not a Cylon)
 * are dealt 1 Loyalty Card each, and William Adama 2".
 */
export function sharedParts(deed: string, shares: Share[], context: LabelContext): Part[] {
  const groups = [...new Set(shares.map((share) => share.count))].map((count) => shares.filter((share) => share.count === count));
  const said = groups.map((players, at) => {
    const [{ count }] = players;
    const names = joinParts(players.map(({ name, seen }) => (seen.length > 0 ? [name, { text: ' (' }, ...seen, { text: ')' }] : [name])));
    const deedOf = at === 0 ? fillTemplate(SHARED_TEMPLATES[deed], { players, count }, deed, context) : [{ text: String(count) }];
    return [...names, { text: ' ' }, ...deedOf, { text: players.length > 1 ? ' each' : '' }];
  });
  return merged(said.flatMap((parts, at) => (at === 0 ? parts : [{ text: at === said.length - 1 ? ', and ' : ', ' }, ...parts])));
}

/** What the fleet gains or loses of a resource, as its fact says it. */
export interface FleetChange {
  gained: boolean;
  resource: string;
  amount: number;
}

/** What the fleet gains and loses together, a resource once with its sum: "The fleet loses 1 food and gains 2 morale". */
export function fleetChangesParts(changes: FleetChange[], context: LabelContext, subject = 'The fleet'): Part[] {
  const sums: FleetChange[] = [];
  for (const change of changes) {
    const same = sums.find((sum) => sum.gained === change.gained && sum.resource === change.resource);
    if (same) {
      same.amount += change.amount;
    } else {
      sums.push({ ...change });
    }
  }
  if (sums.length === 0) {
    return [{ text: `${subject} loses nothing` }];
  }
  const amounts = (gained: boolean) =>
    sums
      .filter((sum) => sum.gained === gained)
      .map((sum) => fillTemplate(gained ? '<+{amount} {resource|lower}>' : '<-{amount} {resource|lower}>', { ...sum }, gained ? 'BoardFact.ResourceIncreased' : 'BoardFact.ResourceDecreased', context));
  const kinds = [...new Set(sums.map((sum) => sum.gained))].map((gained) => [{ text: gained ? 'gains ' : 'loses ' }, ...joinParts(amounts(gained))]);
  return merged([{ text: `${subject} ` }, ...joinParts(kinds)]);
}

/** Two lines as one sentence: "The vipers return to the Reserves, and the Cylon ships move to the Cylon Fleet board". */
export function andParts(first: Part[], second: Part[]): Part[] {
  return merged([...first, { text: ', and ' }, ...second.map((part, index) => (index === 0 ? { ...part, text: inSentence(part.text) } : part))]);
}

/** The Admiral's pick and the fleet's arrival there: to who doesn't see the pick, only where the fleet went. */
export function destinationTakenParts(pick: Record<string, unknown> | null, reached: Record<string, unknown>, context: LabelContext): Part[] {
  return pick
    ? fillTemplate('takes the fleet to {chosen}[ and puts {others} at the bottom]', pick, 'ChooseDestinationEvent', context)
    : fillTemplate('takes the fleet to {card}', reached, 'GameFact.DestinationReached', context);
}

/** The ships of the Cylon Fleet board as they come to Galactica, by where: "Basestar at Space 1 and 3 raiders at Space 4". */
export function cylonFleetArrivesParts(moves: Record<string, unknown>[], context: LabelContext): Part[] {
  const areas = [...new Set(moves.map((move) => move.location))];
  const arrivals = areas.map((location) => [
    ...countedShips(moves.filter((move) => move.location === location).map((move) => move.shipId as number), context),
    ...fillTemplate(' at {location}', { location }, 'ShipFact.ShipMoved', context),
  ]);
  return merged([...markedParts('The Cylon fleet <-arrives>: '), ...joinParts(arrivals)]);
}

/** The place a hit lands on, after the words of who has the ship take it: "has Pegasus take the damage: the Armory is hit". */
export function placeHitParts(hit: Record<string, unknown>, context: LabelContext): Part[] {
  return fillTemplate(`: ${FACT_TEMPLATES['BoardFact.LocationDamaged']}`, hit, 'BoardFact.LocationDamaged', context);
}

/** Cards by their names, one that is there three times or more counted: "Repair 1, Repair 1 and Evasive Maneuvers 2 ×3". */
export function countedNames<T>(cards: T[], same: (one: T, other: T) => boolean, parts: (card: T) => Part[]): Part[] {
  const kinds: { card: T; times: number }[] = [];
  for (const card of cards) {
    const seen = kinds.find((kind) => same(kind.card, card));
    if (seen) {
      seen.times++;
    } else {
      kinds.push({ card, times: 1 });
    }
  }
  return joinParts(kinds.flatMap(({ card, times }) => (times >= 3 ? [[...parts(card), { text: ` ×${times}` }]] : Array.from({ length: times }, () => parts(card)))));
}

// The cards of a hidden fact by their kind: "2 Skill Cards (1 Politics, 1 Tactics)", "a Loyalty Card".
export function hiddenCardsLabel(count: number, deck: string | null | undefined, pile: string | null | undefined, colors: Record<string, number | undefined> | null | undefined): string {
  return partsText(hiddenCardsParts(count, deck, pile, colors));
}

export function hiddenCardsParts(count: number, deck: string | null | undefined, pile: string | null | undefined, colors: Record<string, number | undefined> | null | undefined): Part[] {
  const shown = Object.entries(colors ?? {}).filter(([, n]) => (n ?? 0) > 0);
  const cards = count === 1 ? ' card' : ' cards';
  if (shown.length === 1) {
    return [{ text: `${count} ` }, skillColorPart(shown[0][0]), { text: cards }];
  }
  const noun = cardNoun(deck, pile);
  const amount = count === 1 && noun !== 'card' ? `${/^[AEIOU]/i.test(noun) ? 'an' : 'a'} ` : `${count} `;
  const kind: Part[] = deck && SKILL_COLORS.has(deck) ? [skillColorPart(deck), { text: cards }] : [{ text: count === 1 ? noun : `${noun}s` }];
  const split = shown.length > 1 ? [{ text: ' (' }, ...joinWith(shown.map(([color, n]) => [{ text: `${n} ` }, skillColorPart(color)]), ', '), { text: ')' }] : [];
  return merged([{ text: amount }, ...kind, ...split]);
}

function joinWith(items: Part[][], separator: string): Part[] {
  return items.flatMap((item, index) => (index > 0 ? [{ text: separator }, ...item] : item));
}

function cardNoun(deck: string | null | undefined, pile: string | null | undefined): string {
  switch (deck ?? pile) {
    case 'SKILL':
      return 'Skill Card';
    case 'LOYALTY':
    case 'LOYALTY_NOT_CYLON':
      return 'Loyalty Card';
    case 'MUTINY':
      return 'Mutiny Card';
    case 'QUORUM':
      return 'Quorum Card';
    case 'SUPER_CRISIS':
      return 'Super Crisis Card';
    case 'MOTIVE':
      return 'Motive Card';
    case 'CRISIS':
      return 'Crisis Card';
    case 'DESTINATION':
      return 'Destination Card';
    case 'DESTINY':
      return 'Destiny card';
    case 'CIVILIAN_SHIPS':
      return 'civilian ship';
    case 'GALACTICA_DAMAGE':
    case 'PEGASUS_DAMAGE':
    case 'BASESTAR_DAMAGE':
      return 'damage token';
    case 'POLITICS':
    case 'LEADERSHIP':
    case 'TACTICS':
    case 'PILOTING':
    case 'ENGINEERING':
    case 'TREACHERY':
      return `${constantLabel('DeckId', deck)} card`;
    default:
      return 'card';
  }
}

function hiddenFactParts(fact: Extract<FactProjection, { kind: 'Hidden' }>, context: LabelContext): Part[] {
  const who: Part = fact.playerNumber !== null ? playerPart(fact.playerNumber, context) : { text: 'Someone' };
  const other: Part = fact.otherPlayerNumber !== null ? playerPart(fact.otherPlayerNumber, context) : { text: 'another player' };
  const cards = hiddenCardsParts(fact.count, fact.deck, fact.pile, null);
  const deck = deckParts(fact.deck);
  const many = fact.count !== 1;
  const at = fact.location ? valueParts(fact.location, LOCATION, context, {}) : [];
  const trauma = (start: string, words: string): Part[] => fillTemplate(`${start}{!Token:TRAUMA}${words}`, {}, fact.fact ?? '', context);
  const first = (...words: Part[]) => merged([...capitalizedParts(cards), ...words]);
  switch (fact.fact) {
    case 'PlayerFact.CardsGained':
      return [who, { text: ' gets ' }, ...cards];
    case 'PlayerFact.CardsLost':
      return [who, { text: ' loses ' }, ...cards];
    case 'PlayerFact.CardsSeen':
      return [who, { text: ' looks at ' }, ...cards];
    case 'PlayerFact.LoyaltyCardSeen':
      return [who, { text: ' looks at a Loyalty Card of ' }, other];
    case 'DeckFact.CardsDrawn':
      return first({ text: ` ${many ? 'are' : 'is'} drawn` });
    case 'DeckFact.CardsDiscarded':
      return first({ text: ` ${many ? 'are' : 'is'} discarded face down` });
    case 'DeckFact.CardsAddedOnTop':
      return first({ text: ` ${many ? 'go' : 'goes'} on top of ` }, ...deck);
    case 'DeckFact.CardsAddedToBottom':
      return first({ text: ` ${many ? 'go' : 'goes'} to the bottom of ` }, ...deck);
    case 'DeckFact.CardsPulled':
    case 'DeckFact.DiscardsPulled':
      return first({ text: ` ${many ? 'are' : 'is'} taken out of ` }, ...deck);
    case 'DeckFact.DeckShuffled':
      return merged([...capitalizedParts(deck), { text: ' is shuffled' }]);
    case 'SkillCheckFact.CardsPlaced':
      return first({ text: ` ${many ? 'go' : 'goes'} into the skill check face down` });
    case 'SkillCheckFact.CardsDrawn':
      return [{ text: "The skill check's cards are shuffled" }];
    case 'SkillCheckFact.CardsPlayedBefore':
      return [who, { text: ' plays ' }, ...cards, { text: ' before the skill check' }];
    case 'SkillCheckFact.CardsLookedAt':
      return [who, { text: ' looks at the cards ' }, other, { text: ' put in' }];
    case 'TitleFact.PresidentQuorumCardGained':
      return [{ text: 'The ' }, titlePart('PRESIDENT', context), { text: ` gets ${hiddenCardsLabel(fact.count, 'QUORUM', null, null)}` }];
    case 'TitleFact.PresidentQuorumCardsLost':
      return [{ text: 'The ' }, titlePart('PRESIDENT', context), { text: ` loses ${hiddenCardsLabel(fact.count, 'QUORUM', null, null)}` }];
    case 'InterruptFact.InterruptCardPlayed':
      return [who, { text: ' plays an interrupt card' }];
    case 'InterruptFact.RollAbilityUsed':
      return [who, { text: ' uses an ability on the roll' }];
    // the Ionian Nebula's trauma tokens lie face down: their kind shows only to their player (rule 4.5.3)
    case 'TraumaFact.TokenDrawn':
      return fact.location ? [who, ...trauma(' takes ', 'the trauma token on '), ...at] : [who, ...trauma(' draws ', 'a trauma token')];
    case 'TraumaFact.TokensDiscarded':
      return [
        who,
        { text: ` discards ${fact.count} trauma ${many ? 'tokens' : 'token'}: ` },
        ...traumaTokenParts(
          Array.from({ length: fact.count }, () => null),
          context,
        ),
      ];
    case 'TraumaFact.TokenPlacedOnAlly':
      return fact.playerNumber !== null
        ? [who, ...trauma(' puts ', 'a trauma token on the ally at '), ...at]
        : [...trauma('', 'A trauma token from the pool goes on the ally at '), ...at];
    case 'TraumaFact.TokenPlacedOnLocation':
      return [...trauma('', 'A trauma token goes face down on '), ...at];
    case 'TraumaFact.LocationTokenDiscarded':
      return [...trauma('', 'The trauma token on '), ...at, { text: ' is discarded' }];
    case 'CrossroadsFact.CardDealt':
      return [who, { text: ' is dealt a Crossroads Card' }];
    case 'CrossroadsFact.TokenPlayed':
      return [who, ...trauma(' plays ', 'a trauma token face down')];
    // the new Crisis deck lies face down, and the old one leaves the game unseen
    case 'NewCapricaFact.CrisisDeckReplaced':
      return [{ text: `The Crisis deck leaves the game, and the ${fact.count} New Caprica Crisis Cards become the Crisis deck` }];
    // the New Caprica board's stacks lie face down: nobody knows which ship lies where
    case 'NewCapricaFact.ShipsLocked':
      return [{ text: `${fact.count} civilian ${many ? 'ships go' : 'ship goes'} face down onto the Locked Civilian Ships` }];
    // a Cylon at the "Shipyard" alone knows the ship he saw and where he put it
    case 'NewCapricaFact.LockedShipSeen':
      return [who, { text: ' looks at the top Locked Civilian Ship' }];
    case 'NewCapricaFact.LockedShipPutBack':
      return [who, { text: ' puts it back onto the Locked Civilian Ships' }];
    default:
      return [who, { text: `: ${typeLabel(fact.fact ?? '')}, ` }, ...cards];
  }
}

function capitalized(text: string): string {
  return text.charAt(0).toUpperCase() + text.substring(1);
}

export function factParts(fact: FactProjection | null | undefined, context: LabelContext): Part[] {
  if (!fact) {
    return [{ text: '—' }];
  }
  if (fact.kind === 'Hidden') {
    return hiddenFactParts(fact, context);
  }
  const shown = fact.fact as unknown as Record<string, unknown> | null;
  if (!shown) {
    return [{ text: '—' }];
  }
  const kind = String(shown.kind);
  if (kind === 'ShipFact.ShipMoved') {
    const move = shipMove(shown, context);
    return shipMovesParts([move.ship], move);
  }
  const card = interruptCardParts(kind, shown, context);
  if (card) {
    return card;
  }
  const template = (kind === 'PlayerFact.AbilityUsed' && ABILITY_EFFECTS[String(shown.ability)]) || FACT_TEMPLATES[kind];
  const parts = template ? fillTemplate(template, shown, kind, context) : [{ text: recordLabel(shown, kind, context) }];
  return [...parts, ...revealedParts(fact.revealed, context)];
}

// The cards a reveal names, by who played them: "…: Laura Roslin's Investigative Committee and Saul Tigh's Declare
// Emergency".
function revealedParts(revealed: ShownCards[] | null | undefined, context: LabelContext): Part[] {
  const played = (revealed ?? []).filter((one) => (one.cards ?? []).length > 0);
  if (played.length === 0) {
    return [];
  }
  const skillCard: TypeRef = { t: 'ref', nullable: false, name: 'SkillCard' };
  return [
    { text: ': ' },
    ...joinParts(played.map((one) => [playerPart(one.player, context), { text: "'s " }, ...joinParts((one.cards ?? []).map((card) => cardParts(card, skillCard, context)))])),
  ];
}

function interruptCardParts(kind: string, fact: Record<string, unknown>, context: LabelContext): Part[] | null {
  const played = (fact.card ?? fact.ability) as Record<string, unknown> | undefined;
  if (!played) {
    return null;
  }
  const who = playerPart(played.playerNumber as number, context);
  const card = () => cardParts(played.card, { t: 'ref', nullable: false, name: 'SkillCard' }, context);
  const ability = () => valueParts(played.ability, { t: 'enum', nullable: false, name: 'CharacterAbility' }, context, {});
  switch (kind) {
    case 'InterruptFact.InterruptCardPlayed':
      return [who, { text: ' plays ' }, ...card()];
    // what the players chose while the window was secret, told as their plays once it closes
    case 'InterruptFact.InterruptCardReturned':
      return [who, { text: ' plays ' }, ...card(), { text: ', which goes back to the hand' }];
    case 'InterruptFact.InterruptCardResolved':
      return [who, { text: ' plays ' }, ...card()];
    case 'InterruptFact.RollAbilityUsed':
      return [who, { text: ' uses ' }, ...ability(), { text: ' on the roll' }];
    case 'InterruptFact.RollAbilityWithdrawn':
      // a reroll waits for the next roll; "Hotshot" keeps its card when another's "Best of the Best" takes the roll
      return [who, { text: ' uses ' }, ...ability(), ...(played.card ? [{ text: ' with ' }, ...card(), { text: ', which goes back to the hand' }] : [])];
    case 'InterruptFact.RollAbilityResolved':
      return [who, { text: ' uses ' }, ...ability()];
    default:
      return null;
  }
}

export const TEMPLATED_EVENTS = Object.keys(EVENT_TEMPLATES);
export const TEMPLATED_FACTS = Object.keys(FACT_TEMPLATES);
export { CARD_CHOICE_TITLES, CHOSEN_TEMPLATES, EVENT_TEMPLATES, FACT_TEMPLATES, HIDDEN_TEMPLATES, OPTION_TEMPLATES };
