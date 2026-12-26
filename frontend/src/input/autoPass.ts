// The viewer's toggles that pass for him: an interrupt card, a card played before a skill check, the cards put into
// one, an optional character ability, a Quorum Card held in play, and narrower ones for some die rolls only (a kind of roll, an attack that
// missed). One more settles the ties of interrupt cards for him (TIEBREAK_POLICY). The server keeps them per game and participant, copied from his settings' defaults when he joined, and its
// engine passes for them, without a click and whether the tab is open or not. This holds what the server last sent,
// and sends it every change; nothing here judges what passes.
import {create} from 'zustand';
import {constantLabel, inSentence} from '../labels/describe';
import {abilityCharacter, schema} from '../wire/schema';
import {
    type ClientMessage,
    type GameProjection,
    type InputProjection,
    type PassMode,
    PassMode_VALUES
} from '../wire/types';

export type {PassMode};

export const MODE_LABELS: Record<PassMode, string> = {
    ASK: 'Ask',
    PASS_ONCE: 'Pass once',
    PASS: 'Pass',
    KEEP_FIRST: 'Keep first'
};

// what a toggle takes unless the catalog says otherwise (modesFor)
const PASS_MODES: PassMode[] = ['ASK', 'PASS_ONCE', 'PASS'];

// the settings' defaults: a "Pass once" is for one game's toggles, and the server refuses it there
export const DEFAULT_MODES: PassMode[] = PassMode_VALUES.filter((mode) => mode !== 'PASS_ONCE');

// by toggle (cardToggle, abilityToggle, quorumToggle, contextToggle); a missing one asks
export type PassModes = Partial<Record<string, PassMode>>;

// the toggles the engine knows (PassToggles in core, the wire schema's autoPass)
const CATALOG = schema.autoPass ?? {
    interruptCards: [],
    beforeCheckCards: [],
    quorumCards: [],
    abilities: [],
    cardsIntoCheck: '',
    tiebreakPolicy: '',
    modes: {},
    contexts: {},
    recommended: {}
};

// the cards of the interrupt windows (see agents/interrupts.md), and those played before a skill check
export const INTERRUPT_CARDS: string[] = CATALOG.interruptCards;
export const BEFORE_CHECK_CARDS: string[] = CATALOG.beforeCheckCards;
// every Quorum Card that asks a player while it is in play
export const QUORUM_CARDS: string[] = CATALOG.quorumCards;

// putting no card into a skill check when asked: for a check at a time, its "Pass once" ends with the check it was set in
export const CARDS_INTO_CHECK: string = CATALOG.cardsIntoCheck;

// which of the tied interrupt cards stays in the player's turn: he is asked, or the engine keeps one for him
export const TIEBREAK_POLICY: string = CATALOG.tiebreakPolicy;
// what its row says on hover
export const TIEBREAK_TIP =
    'Always keep the closest player\'s card in play in case of a tie. Use this setting to speed up play.';
// what it says in a game without the option "Wait for interrupt cards"
export const NO_TIES_TIP = 'In this game the first interrupt card played counts, so there are no ties to break.';

// what the settings' and the table's "Recommended" set, every other toggle asking
export const RECOMMENDED: PassModes = CATALOG.recommended;

// the modes a toggle takes: the cards into a skill check pass only once, never for good, and a tie passes nothing
export const modesFor = (toggle: string): PassMode[] => CATALOG.modes[toggle] ?? PASS_MODES;

export const cardToggle = (type: string) => `SkillCardType:${type}`;
export const abilityToggle = (ability: string) => `CharacterAbility:${ability}`;
export const quorumToggle = (card: string) => `QuorumCard:${card}`;
// a toggle for some of its offers only: those on a kind of roll, or where the roll stands so
export const contextToggle = (toggle: string, context: string) => `${toggle}|${context}`;

// the attack's roll did nothing (its outcome is the first)
export const MISSED = 'MISSED';
// a roll that is none of the attacks, the Cylon Fleet placement, nor those with toggles of their own (Launch Scout,
// Main Batteries, ...): a Crisis Card's, FTL Control's, a nuke's, ...
export const OTHER_ROLL = 'RollKind:OTHER';
// what OTHER_ROLL's row says on hover
export const OTHER_ROLL_TIP = 'The rolls of Crisis, Quorum, Mutiny, Destination and Skill Cards (not Launch Scout), allies, nukes, the Armory and FTL Control.';

// the narrower toggles of a toggle, each as its own key, the most specific first
export const contextsOf = (toggle: string): string[] => CATALOG.contexts[toggle] ?? [];

// when a narrower toggle passes, after its card's name: "on a raider's attack", or what rolls: "on Main Batteries"
export function contextLabel(context: string): string {
    if (context === MISSED) {
        return 'when the attack missed';
    }
    const [enumName, constant] = context.split(':');
    const label = constantLabel(enumName, constant);
    return `on ${enumName === 'RollKind' ? inSentence(label) : label}`;
}

// the card or ability a toggle is for, and when for a narrower one: "Strategic Planning on a raider's attack"
export function toggleLabel(toggle: string): string {
    if (toggle === CARDS_INTO_CHECK) {
        return 'Cards into a skill check';
    }
    if (toggle === TIEBREAK_POLICY) {
        return 'Tiebreak policy';
    }
    const [base, context] = toggle.split('|');
    const [enumName, constant] = base.split(':');
    const label = constantLabel(enumName, constant);
    return context ? `${label} ${contextLabel(context)}` : label;
}

// the title of the buttons that set the recommended toggles: the tiebreak policy, and what they pass, a line each
export const RECOMMENDED_TITLE = [
    `${toggleLabel(TIEBREAK_POLICY)}: ${MODE_LABELS[RECOMMENDED[TIEBREAK_POLICY] ?? 'ASK']}`,
    'Pass, and ask about everything else:',
    ...Object.keys(RECOMMENDED)
        .filter((toggle) => toggle !== TIEBREAK_POLICY)
        .map(toggleLabel)
        .sort(),
].join('\n');

export function modeOf(modes: PassModes, toggle: string): PassMode {
    return modes[toggle] ?? 'ASK';
}

/**
 * The toggles that would pass the input for its player from now on: of each card or ability it offers (the projection's
 * passToggles, the most specific first) that none of his toggles passes yet, the most specific one. None where one of
 * them passes only once (the cards into a skill check, which "Don't play cards into this skill check" sets), or is for
 * any other roll, which one roll's Pass doesn't set for all of them. The answer's Pass sets them with "Auto-pass in
 * the future".
 */
export function togglesToPass(input: InputProjection | null | undefined, modes: PassModes): string[] {
    const offers = input?.kind === 'Decide' || input?.kind === 'Choose' ? (input.passToggles ?? []) : [];
    const toggles = offers.filter((toggles) => toggles.length > 0 && toggles.every((toggle) => modeOf(modes, toggle) === 'ASK')).map((toggles) => toggles[0]);
    const offered = (toggle: string) => modesFor(toggle).includes('PASS') && toggle.split('|')[1] !== OTHER_ROLL;
    return toggles.every(offered) ? toggles : [];
}

// the tip of "Auto-pass in the future": what it passes, and where to change it
export function futurePassTitle(toggles: string[]): string {
    const names = toggles.map(toggleLabel);
    const named = names.length > 1 ? `${names.slice(0, -1).join(', ')} and ${names.at(-1)}` : (names[0] ?? '');
    return `Checked, your click on Pass also sets ${named} to pass from now on, without asking. You can change it in the auto-pass settings (the Auto-pass button above).`;
}

/**
 * The abilities of a character that a toggle can skip: those offered when something happens, a miracle one or not, not
 * the "Action:" and "Movement:" ones, which are taken among the other actions, nor those always in effect.
 */
export function skippableAbilities(character: string | null | undefined): string[] {
    return character ? CATALOG.abilities.filter((ability) => abilityCharacter(ability) === character) : [];
}

/**
 * The Quorum Cards in play that ask one of the players: "Assign Arbitrator" and "Assign Chief of Staff" their holder at
 * each check they can change, "Probation" the President whenever its holder puts cards into a check.
 */
export function skippableQuorumCards(game: GameProjection | null | undefined, players: number[]): string[] {
    const inPlay = game?.quorumCardsInPlay ?? [];
    const holds = (card: string) => inPlay.some((held) => held.card === card && held.holderPlayerNumber !== null && players.includes(held.holderPlayerNumber));
    const president = (game?.players ?? []).some((player) => players.includes(player.number) && player.character !== null && player.character === game?.titles?.president);
    return QUORUM_CARDS.filter((card) => (card === 'PROBATION' ? president && inPlay.some((held) => held.card === card) : holds(card)));
}

// the toggles with these set to the mode: "Ask" takes them out
export function withModes(modes: PassModes, toggles: string[], mode: PassMode): PassModes {
    const rest = Object.fromEntries(Object.entries(modes).filter(([toggle]) => !toggles.includes(toggle)));
    return mode === 'ASK' ? rest : {...rest, ...Object.fromEntries(toggles.map((toggle) => [toggle, mode]))};
}

interface AutoPassState {
    // the server's for the viewer in this game: none until it sent them
    modes: PassModes;
    // the table's socket, which a change goes out on
    sender: ((message: ClientMessage) => boolean) | null;

    setSender(sender: ((message: ClientMessage) => boolean) | null): void;

    // what the server sent: at the table's connection, and after each change, a "Pass once" a pass used up too
    received(modes: PassModes): void;

    // shows at once, and goes to the server, which sends back what it keeps
    set(toggle: string, mode: PassMode): void;

    // a section's toggles at once
    setAll(toggles: string[], mode: PassMode): void;

    // every toggle at once: the settings' defaults, the recommended ones
    replace(modes: PassModes): void;

    // whether the toggles lie over the table (AutoPassDialog)
    open: boolean;

    show(): void;

    hide(): void;

    reset(): void;
}

export const useAutoPass = create<AutoPassState>((set, get) => ({
    modes: {},
    sender: null,
    open: false,
    setSender: (sender) => set({sender}),
    received: (modes) => set({modes}),
    set: (toggle, mode) => get().setAll([toggle], mode),
    setAll: (toggles, mode) => get().replace(withModes(get().modes, toggles, mode)),
    replace: (modes) => {
        set({modes});
        get().sender?.({type: 'autoPass', modes});
    },
    show: () => set({open: true}),
    hide: () => set({open: false}),
    reset: () => set({modes: {}, open: false}),
}));
