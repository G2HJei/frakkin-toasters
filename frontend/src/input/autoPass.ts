// The viewer's toggles that pass for him: an interrupt card, a card played before a skill check, an optional character
// ability, a Quorum Card held in play, and narrower ones for some die rolls only (a kind of roll, a roll that ±1 can't
// change, an attack that missed).
// A toggle other than "Ask" sends the pass of an input that offers only what is skipped; "Pass once" asks again after
// one. The server never hears of it: it gets the pass as if the viewer had clicked it. Kept per game and user in this
// browser.
import { useMemo } from 'react';
import { create } from 'zustand';
import { constantLabel, inSentence } from '../labels/describe';
import { abilityCharacter, abilityKind, isMiracle, recordNamed, schema } from '../wire/schema';
import {
  type DieRollProjection,
  type GameProjection,
  type InputProjection,
  type PlayerProjection,
  RollKind_VALUES,
  type SkillCard,
  type Topic,
} from '../wire/types';
import { type Answer, covers, decisionAction, fillPick, type Move, moves, pickElements } from './answers';

export type PassMode = 'ASK' | 'PASS_ONCE' | 'PASS';

export const PASS_MODES: PassMode[] = ['ASK', 'PASS_ONCE', 'PASS'];

// by toggle (cardToggle, abilityToggle, quorumToggle, contextToggle); a missing one asks
export type PassModes = Partial<Record<string, PassMode>>;

// the cards of the interrupt windows (InterruptWindow.cards() in core, see agents/interrupts.md)
export const INTERRUPT_CARDS = ['STRATEGIC_PLANNING', 'CALCULATIONS', 'EVASIVE_MANOEUVRES', 'RUN_INTERFERENCE', 'BEST_OF_THE_BEST', 'MAJOR_VICTORY', 'POLITICAL_PROWESS', 'DECLARE_EMERGENCY', 'CHANGE_OF_PLANS'];

// the cards played before a skill check (SkillCardType.BEFORE_SKILL_CHECK_CARDS in core)
export const BEFORE_CHECK_CARDS = ['INVESTIGATIVE_COMMITTEE', 'SCIENTIFIC_RESEARCH', 'SUPPORT_THE_PEOPLE', 'AT_ANY_COST', 'GUTS_AND_INITIATIVE', 'JURY_RIGGED', 'RESTORE_ORDER', 'A_SECOND_CHANCE'];

export const cardToggle = (type: string) => `SkillCardType:${type}`;
export const abilityToggle = (ability: string) => `CharacterAbility:${ability}`;
export const quorumToggle = (card: string) => `QuorumCard:${card}`;
// a toggle for some of its offers only: those on a kind of roll, or where the roll stands so
export const contextToggle = (toggle: string, context: string) => `${toggle}|${context}`;

// the die roll's result is one that +1 or -1 doesn't change (DieRollProjection.changedByOne)
export const UNCHANGED = 'UNCHANGED';
// the attack's roll did nothing (its outcome is the first)
export const MISSED = 'MISSED';
const ROLL_KINDS = RollKind_VALUES.map((kind) => `RollKind:${kind}`);

/**
 * The narrower toggles of a card or an ability, by what they say of the die roll it is offered on, the most specific
 * first. Only "Calculations" and "Evasive Manoeuvres" read the result: they are played after the roll.
 */
const CONTEXTS: Partial<Record<string, string[]>> = {
  [cardToggle('STRATEGIC_PLANNING')]: ROLL_KINDS,
  [cardToggle('CALCULATIONS')]: [UNCHANGED, ...ROLL_KINDS],
  [cardToggle('EVASIVE_MANOEUVRES')]: [MISSED],
  // Helo's reroll after a roll on his turn, Kat's card instead of one in her Action step (RollAbilities in core)
  [abilityToggle('ECO_OFFICER')]: ROLL_KINDS,
  [abilityToggle('HOTSHOT')]: ROLL_KINDS,
};

// the narrower toggles of a toggle, each as its own key
export const contextsOf = (toggle: string): string[] => (CONTEXTS[toggle] ?? []).map((context) => contextToggle(toggle, context));

// when a narrower toggle passes, after its card's name: "on a raider's attack"
export function contextLabel(context: string): string {
  if (context === UNCHANGED) {
    return 'when ±1 can’t change the outcome';
  }
  if (context === MISSED) {
    return 'when the attack missed';
  }
  const [enumName, constant] = context.split(':');
  return `on ${inSentence(constantLabel(enumName, constant))}`;
}

// the card or ability a toggle is for, and when for a narrower one: "Strategic Planning on a raider's attack"
export function toggleLabel(toggle: string): string {
  const [base, context] = toggle.split('|');
  const [enumName, constant] = base.split(':');
  const label = constantLabel(enumName, constant);
  return context ? `${label} ${contextLabel(context)}` : label;
}

export function modeOf(modes: PassModes, toggle: string): PassMode {
  return modes[toggle] ?? 'ASK';
}

// a card or ability the input offers: its toggle, and the narrower ones that apply now, the most specific first
export interface Offer {
  toggle: string;
  contexts: string[];
}

// the toggles that can skip an offer, the most specific first
export const togglesOf = (offer: Offer) => [...offer.contexts, offer.toggle];

export interface PassOffer {
  move: Move;
  // the answer it submits; an option of a choice is chosen as it is
  event: Answer | null;
  // what it passes on
  offers: Offer[];
}

export interface Pass extends PassOffer {
  // the toggle that skips each offer: its most specific one that doesn't ask, which a "Pass once" it is uses up
  toggles: string[];
}

/** The pass the toggles send for the input, or null while it offers anything they ask about. */
export function skippedPass(
  input: InputProjection | null | undefined,
  modes: PassModes,
  asked: PlayerProjection | null | undefined,
  roll: DieRollProjection | null | undefined,
): Pass | null {
  const pass = passOf(input, asked, roll);
  const toggles = (pass?.offers ?? []).map((offer) => togglesOf(offer).find((toggle) => modeOf(modes, toggle) !== 'ASK'));
  return pass && toggles.every((toggle) => toggle !== undefined) ? { ...pass, toggles: toggles as string[] } : null;
}

/**
 * The toggles that would skip what the pass still asks about: of each offer none of whose toggles passes, the most
 * specific one (the hint under an answer's Pass points at them).
 */
export function togglesToPass(pass: PassOffer, modes: PassModes): string[] {
  return pass.offers.filter((offer) => togglesOf(offer).every((toggle) => modeOf(modes, toggle) === 'ASK')).map((offer) => togglesOf(offer)[0]);
}

/** The pass of an input that offers only what a toggle can skip, whatever the toggles say. */
export function passOf(
  input: InputProjection | null | undefined,
  asked: PlayerProjection | null | undefined,
  roll: DieRollProjection | null | undefined,
): PassOffer | null {
  if (input?.kind === 'Decide' && input.action === 'PlayInterruptCardEvent') {
    return interruptPass(moves(input), roll);
  }
  if (input?.kind === 'Decide' && input.action === 'PlayCardsBeforeSkillCheckEvent') {
    return beforeCheckPass(input, moves(input));
  }
  if (input?.kind === 'Decide' || input?.kind === 'Choose') {
    return abilityPass(moves(input), asked, input.topic, roll);
  }
  return null;
}

// each card the player may play, and the answer without one
function interruptPass(all: Move[], roll: DieRollProjection | null | undefined): PassOffer | null {
  const card = (move: Move) => (move.event?.card as SkillCard | null | undefined)?.type ?? null;
  const pass = all.find((move) => !move.pick && card(move) === null);
  const played = all.filter((move) => move !== pass);
  if (!pass || played.length === 0 || played.some((move) => card(move) === null)) {
    return null;
  }
  const offers = unique(played.map((move) => card(move)!)).map((type) => offerOf(cardToggle(type), roll));
  return { move: pass, event: pass.event, offers };
}

// a toggle's offer with the narrower toggles that apply to the roll
function offerOf(toggle: string, roll: DieRollProjection | null | undefined): Offer {
  return { toggle, contexts: contextsOf(toggle).filter((key) => appliesTo(key.split('|')[1], roll)) };
}

// what has a roll context is offered in a roll's windows, on the turn's roll (TurnView.dieRoll)
function appliesTo(context: string, roll: DieRollProjection | null | undefined): boolean {
  if (!roll) {
    return false;
  }
  if (context === UNCHANGED) {
    return roll.changedByOne === false;
  }
  if (context === MISSED) {
    return roll.outcome === 0;
  }
  return context === `RollKind:${roll.kind ?? 'OTHER'}`;
}


// the cards he may play as a shape (or listed), and the answer with none of them
function beforeCheckPass(input: InputProjection & { kind: 'Decide' }, all: Move[]): PassOffer | null {
  const cards = all.flatMap((move) => (move.pick ? pickElements(move.pick) : ((move.event?.skillCards as SkillCard[] | null) ?? []))) as SkillCard[];
  const types = unique(cards.map((card) => card.type).filter((type): type is NonNullable<typeof type> => !!type));
  const listed = all.find((move) => !move.pick && ((move.event?.skillCards as unknown[] | null) ?? []).length === 0);
  const shape = all.find((move) => move.pick && move.pick.min === 0);
  const move = listed ?? shape;
  const event = listed ? listed.event : shape ? fillPick(shape, []) : null;
  if (!move || !event || types.length === 0 || !covers(input.answers, event)) {
    return null;
  }
  return { move, event, offers: types.map((type) => ({ toggle: cardToggle(type), contexts: [] })) };
}

/**
 * The offer of an optional ability or of a Quorum Card held in play: answers that use the one source, and a single other
 * to go on without it (a `NoOpEvent`, or the event that follows, e.g. the Crisis Card "Secret Destiny" would replace).
 * What comes after a use is no offer, though it looks alike: an input the use itself queued (the cards "Fast Learner"
 * took, into the check or not), and a miracle ability's once its player has no token left.
 */
function abilityPass(all: Move[], asked: PlayerProjection | null | undefined, topic: Topic | null | undefined, roll: DieRollProjection | null | undefined): PassOffer | null {
  const sources = all.map(sourceOf);
  const others = all.filter((_, at) => sources[at] === null);
  const used = unique(sources.filter((source): source is string => source !== null));
  const pass = others[0];
  // the pass is sent as it is: neither a part still to pick nor an option with its decision's answer
  if (others.length !== 1 || used.length !== 1 || pass.pick || (pass.option !== null && pass.submits)) {
    return null;
  }
  const [toggle] = used;
  const [enumName, constant] = toggle.split(':');
  if ((enumName === 'CharacterAbility' && isMiracle(constant) && (asked?.miracleTokens ?? 0) === 0) || queuedByItsUse(toggle, topic)) {
    return null;
  }
  return { move: pass, event: pass.event, offers: [offerOf(toggle, roll)] };
}

/**
 * The ability or Quorum Card a move uses, as its toggle: its event's @Source, or an ability it names
 * (UseRollAbilityEvent's). An ability of another kind, taken as an action or always in effect, is none.
 */
function sourceOf(move: Move): string | null {
  const kind = move.event?.kind ?? decisionAction(move);
  const record = kind ? recordNamed(kind) : undefined;
  const source = record?.source;
  if (source?.enum === 'QuorumCard') {
    return quorumToggle(source.constant);
  }
  if (source?.enum === 'CharacterAbility' && isSkippable(source.constant)) {
    return abilityToggle(source.constant);
  }
  const named = (record?.components ?? [])
    .filter((component) => component.type.t === 'enum' && component.type.name === 'CharacterAbility')
    .map((component) => move.event?.[component.name])
    .find((value): value is string => typeof value === 'string' && isSkippable(value));
  return named ? abilityToggle(named) : null;
}

/**
 * Whether the event that queued the input is a use of the source: an input that follows a use, not one that offers it.
 * An ability's offer is queued by what lets it be used (a launch, a check), or by its own `OfferXxxEvent`, which names
 * the ability too.
 */
function queuedByItsUse(toggle: string, topic: Topic | null | undefined): boolean {
  const kind = topic?.event;
  const source = kind && !kind.startsWith('Offer') ? recordNamed(kind)?.source : null;
  return !!source && `${source.enum}:${source.constant}` === toggle;
}

// offered when something happens (AbilityKind TRIGGER), not taken among the other actions
function isSkippable(ability: string): boolean {
  return abilityKind(ability) === 'TRIGGER' && !TAKEN_AS_ACTIONS.has(ability);
}

/**
 * The abilities of a character that a toggle can skip: those offered when something happens, a miracle one or not, not
 * the "Action:" and "Movement:" ones, which are taken among the other actions, nor those always in effect.
 */
export function skippableAbilities(character: string | null | undefined): string[] {
  const abilities = schema.types.CharacterAbility;
  if (!character || abilities?.kind !== 'enum') {
    return [];
  }
  return abilities.values.filter((ability) => abilityCharacter(ability) === character && isSkippable(ability));
}

/**
 * The Quorum Cards in play that ask one of the players: "Assign Arbitrator" and "Assign Chief of Staff" their holder at
 * each check they can change, "Probation" the President whenever its holder puts cards into a check.
 */
export function skippableQuorumCards(game: GameProjection | null | undefined, players: number[]): string[] {
  const inPlay = game?.quorumCardsInPlay ?? [];
  const holds = (card: string) => inPlay.some((held) => held.card === card && held.holderPlayerNumber !== null && players.includes(held.holderPlayerNumber));
  const president = (game?.players ?? []).some((player) => players.includes(player.number) && player.character !== null && player.character === game?.titles?.president);
  return [
    ...['ASSIGN_ARBITRATOR', 'ASSIGN_CHIEF_OF_STAFF'].filter(holds),
    ...(president && inPlay.some((held) => held.card === 'PROBATION') ? ['PROBATION'] : []),
  ];
}

const TAKEN_AS_ACTIONS = new Set(
  ['CharacterActionEvent', 'CharacterMovementEvent'].flatMap((union) => {
    const type = schema.types[union];
    return type?.kind === 'union' ? type.members.map((member) => recordNamed(member)?.source).filter((source) => source?.enum === 'CharacterAbility').map((source) => source!.constant) : [];
  }),
);

function unique<T>(values: T[]): T[] {
  return [...new Set(values)];
}

interface AutoPassState {
  // the game and user the modes are kept for
  key: string | null;
  modes: PassModes;
  // the pass sent for the game of this version (gameStore's): it stays the answer until the next game, though a "Pass
  // once" it took asks again
  sent: { version: number; pass: Pass } | null;
  load(gameId: string, userId: string | undefined): void;
  set(toggle: string, mode: PassMode): void;
  // a section's toggles at once
  setAll(toggles: string[], mode: PassMode): void;
  // the pass went for the game of this version: a "Pass once" it took asks again
  passed(version: number, pass: Pass): void;
  // the toggles the popover opens on and marks, until it closes
  highlight: string[] | null;
  reveal(toggles: string[] | null): void;
}

const PREFIX = 'frakkin:autoPass:';

export const useAutoPass = create<AutoPassState>((set, get) => {
  const change = (modes: PassModes, sent = get().sent) => {
    const key = get().key;
    set({ modes, sent });
    if (key) {
      write(key, modes);
    }
  };
  return {
    key: null,
    modes: {},
    sent: null,
    highlight: null,
    load: (gameId, userId) => {
      const key = `${gameId}:${userId ?? ''}`;
      set({ key, modes: read(key), sent: null, highlight: null });
    },
    set: (toggle, mode) => get().setAll([toggle], mode),
    setAll: (toggles, mode) => {
      const rest = Object.fromEntries(Object.entries(get().modes).filter(([toggle]) => !toggles.includes(toggle)));
      change(mode === 'ASK' ? rest : { ...rest, ...Object.fromEntries(toggles.map((toggle) => [toggle, mode])) });
    },
    passed: (version, pass) => {
      const once = pass.toggles.filter((toggle) => get().modes[toggle] === 'PASS_ONCE');
      change(Object.fromEntries(Object.entries(get().modes).filter(([toggle]) => !once.includes(toggle))), { version, pass });
    },
    reveal: (toggles) => set({ highlight: toggles }),
  };
});

/**
 * The pass for the asked viewer's input: the one sent for this game, or the one his toggles skip. The table sends it
 * (TablePage) and shows it instead of the answers.
 */
export function useSkippedPass(
  input: InputProjection | null | undefined,
  asked: PlayerProjection | null | undefined,
  roll: DieRollProjection | null | undefined,
  version: number,
): Pass | null {
  const modes = useAutoPass((state) => state.modes);
  const sent = useAutoPass((state) => state.sent);
  return useMemo(() => (sent?.version === version ? sent.pass : skippedPass(input, modes, asked, roll)), [input, modes, asked, roll, sent, version]);
}

// Storage can be off or full (a private window, blocked site data): the toggles then last as long as the tab.
function read(key: string): PassModes {
  try {
    const value = JSON.parse(window.localStorage.getItem(PREFIX + key) ?? '{}') as unknown;
    if (!value || typeof value !== 'object') {
      return {};
    }
    return Object.fromEntries(Object.entries(value).filter(([, mode]) => mode === 'PASS' || mode === 'PASS_ONCE')) as PassModes;
  } catch {
    return {};
  }
}

function write(key: string, modes: PassModes): void {
  try {
    if (Object.keys(modes).length === 0) {
      window.localStorage.removeItem(PREFIX + key);
    } else {
      window.localStorage.setItem(PREFIX + key, JSON.stringify(modes));
    }
  } catch {
    // forgotten with the tab, see above
  }
}
