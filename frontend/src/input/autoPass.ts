// The viewer's toggles that pass for him: an interrupt card, a card played before a skill check, a miracle ability. A
// toggle other than "Ask" sends the pass of an input that offers only what is skipped; "Pass once" asks again after
// one. The server never hears of it: it gets the pass as if the viewer had clicked it. Kept per game and user in this
// browser.
import { useMemo } from 'react';
import { create } from 'zustand';
import { constantLabel } from '../labels/describe';
import { abilityCharacter, isMiracle, recordNamed, schema } from '../wire/schema';
import type { InputProjection, PlayerProjection, SkillCard } from '../wire/types';
import { type Answer, covers, decisionAction, fillPick, type Move, moves, pickElements } from './answers';

export type PassMode = 'ASK' | 'PASS_ONCE' | 'PASS';

export const PASS_MODES: PassMode[] = ['ASK', 'PASS_ONCE', 'PASS'];

// by toggle (cardToggle, abilityToggle); a missing one asks
export type PassModes = Partial<Record<string, PassMode>>;

// the cards of the interrupt windows (InterruptWindow.cards() in core, see agents/interrupts.md)
export const INTERRUPT_CARDS = ['STRATEGIC_PLANNING', 'CALCULATIONS', 'EVASIVE_MANOEUVRES', 'RUN_INTERFERENCE', 'BEST_OF_THE_BEST', 'MAJOR_VICTORY', 'POLITICAL_PROWESS', 'DECLARE_EMERGENCY', 'CHANGE_OF_PLANS'];

// the cards played before a skill check (SkillCardType.BEFORE_SKILL_CHECK_CARDS in core)
export const BEFORE_CHECK_CARDS = ['INVESTIGATIVE_COMMITTEE', 'SCIENTIFIC_RESEARCH', 'SUPPORT_THE_PEOPLE', 'AT_ANY_COST', 'GUTS_AND_INITIATIVE', 'JURY_RIGGED', 'RESTORE_ORDER', 'A_SECOND_CHANCE'];

export const cardToggle = (type: string) => `SkillCardType:${type}`;
export const abilityToggle = (ability: string) => `CharacterAbility:${ability}`;

// the card or ability a toggle is for: "Strategic Planning"
export function toggleLabel(toggle: string): string {
  const [enumName, constant] = toggle.split(':');
  return constantLabel(enumName, constant);
}

export function modeOf(modes: PassModes, toggle: string): PassMode {
  return modes[toggle] ?? 'ASK';
}

export interface Pass {
  move: Move;
  // the answer it submits; an option of a choice is chosen as it is
  event: Answer | null;
  // what it passes on: every toggle it takes
  toggles: string[];
}

/** The pass the toggles send for the input, or null while it offers anything they ask about. */
export function skippedPass(input: InputProjection | null | undefined, modes: PassModes, asked: PlayerProjection | null | undefined): Pass | null {
  const pass = passOf(input, asked);
  return pass && pass.toggles.every((toggle) => modeOf(modes, toggle) !== 'ASK') ? pass : null;
}

/** The pass of an input that offers only what a toggle can skip, whatever the toggles say. */
export function passOf(input: InputProjection | null | undefined, asked: PlayerProjection | null | undefined): Pass | null {
  if (input?.kind === 'Decide' && input.action === 'PlayInterruptCardEvent') {
    return interruptPass(moves(input));
  }
  if (input?.kind === 'Decide' && input.action === 'PlayCardsBeforeSkillCheckEvent') {
    return beforeCheckPass(input, moves(input));
  }
  if (input?.kind === 'Decide' || input?.kind === 'Choose') {
    return miraclePass(moves(input), asked);
  }
  return null;
}

// each card the player may play, and the answer without one
function interruptPass(all: Move[]): Pass | null {
  const card = (move: Move) => (move.event?.card as SkillCard | null | undefined)?.type ?? null;
  const pass = all.find((move) => !move.pick && card(move) === null);
  const played = all.filter((move) => move !== pass);
  if (!pass || played.length === 0 || played.some((move) => card(move) === null)) {
    return null;
  }
  return { move: pass, event: pass.event, toggles: unique(played.map((move) => cardToggle(card(move)!))) };
}

// the cards he may play as a shape (or listed), and the answer with none of them
function beforeCheckPass(input: InputProjection & { kind: 'Decide' }, all: Move[]): Pass | null {
  const cards = all.flatMap((move) => (move.pick ? pickElements(move.pick) : ((move.event?.skillCards as SkillCard[] | null) ?? []))) as SkillCard[];
  const types = unique(cards.map((card) => card.type).filter((type): type is NonNullable<typeof type> => !!type));
  const listed = all.find((move) => !move.pick && ((move.event?.skillCards as unknown[] | null) ?? []).length === 0);
  const shape = all.find((move) => move.pick && move.pick.min === 0);
  const move = listed ?? shape;
  const event = listed ? listed.event : shape ? fillPick(shape, []) : null;
  if (!move || !event || types.length === 0 || !covers(input.answers, event)) {
    return null;
  }
  return { move, event, toggles: types.map(cardToggle) };
}

/**
 * The offer of a miracle ability: answers that use the one ability, and a single other to go on without it (a
 * `NoOpEvent`, or the event that follows, e.g. the Crisis Card "Secret Destiny" would replace). A player without a
 * miracle token has no such offer: what comes after a use is no pass (the cards "Fast Learner" took into the check).
 */
function miraclePass(all: Move[], asked: PlayerProjection | null | undefined): Pass | null {
  if ((asked?.miracleTokens ?? 0) === 0) {
    return null;
  }
  const abilities = all.map(miracleOf);
  const others = all.filter((_, at) => abilities[at] === null);
  const used = unique(abilities.filter((ability): ability is string => ability !== null));
  const pass = others[0];
  // the pass is sent as it is: neither a part still to pick nor an option with its decision's answer
  if (others.length !== 1 || used.length !== 1 || pass.pick || (pass.option !== null && pass.submits)) {
    return null;
  }
  return { move: pass, event: pass.event, toggles: [abilityToggle(used[0])] };
}

// the miracle ability a move uses: its event's @Source, or an ability it names (UseRollAbilityEvent's "Longshot")
function miracleOf(move: Move): string | null {
  const kind = move.event?.kind ?? decisionAction(move);
  const record = kind ? recordNamed(kind) : undefined;
  const source = record?.source?.enum === 'CharacterAbility' ? record.source.constant : null;
  if (source && isMiracle(source)) {
    return source;
  }
  const named = (record?.components ?? [])
    .filter((component) => component.type.t === 'enum' && component.type.name === 'CharacterAbility')
    .map((component) => move.event?.[component.name])
    .find((value): value is string => typeof value === 'string' && isMiracle(value));
  return named ?? null;
}

/**
 * The miracle abilities of a character that a toggle can skip: those offered when they can be used, not the "Action:"
 * and "Movement:" ones, which are taken among the other actions.
 */
export function skippableMiracles(character: string | null | undefined): string[] {
  const abilities = schema.types.CharacterAbility;
  if (!character || abilities?.kind !== 'enum') {
    return [];
  }
  return abilities.values.filter((ability) => abilityCharacter(ability) === character && isMiracle(ability) && !TAKEN_AS_ACTIONS.has(ability));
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
    load: (gameId, userId) => {
      const key = `${gameId}:${userId ?? ''}`;
      set({ key, modes: read(key), sent: null });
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
  };
});

/**
 * The pass for the asked viewer's input: the one sent for this game, or the one his toggles skip. The table sends it
 * (TablePage) and shows it instead of the answers.
 */
export function useSkippedPass(input: InputProjection | null | undefined, asked: PlayerProjection | null | undefined, version: number): Pass | null {
  const modes = useAutoPass((state) => state.modes);
  const sent = useAutoPass((state) => state.sent);
  return useMemo(() => (sent?.version === version ? sent.pass : skippedPass(input, modes, asked)), [input, modes, asked, sent, version]);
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
