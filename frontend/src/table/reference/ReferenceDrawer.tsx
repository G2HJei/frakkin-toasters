import {type ReactNode, useEffect, useMemo, useRef} from 'react';
import {create} from 'zustand';
import {ArtImg} from '../../art/Art';
import {assetNames} from '../../art/assets';
import {
    type ArtRef,
    CARD_ENUMS,
    cardArt,
    characterArt,
    characterSheetArt,
    damageArt,
    locationArt,
    shipArt,
    skillCardArt,
    titleIconArt,
    traumaArt,
    type TitleName
} from '../../art/images';
import {constantLabel} from '../../labels/describe';
import {rule, type Rule, ruleHref, RULES, ruleText} from '../../labels/rules';
import {enumValues, lineOfSuccession, schema} from '../../wire/schema';
import {CargoIcons} from '../board/resources';
import {useTable} from '../tableContext';
import {useHotkey} from '../hotkey';
import {sortSkillCards} from '../skillCards';
import {StepIcon, type TurnStep} from '../turn/StepIcon';

type Tab = 'cards' | 'characters' | 'titles' | 'rules' | 'sheets' | 'out';

interface ReferenceState {
    open: boolean;
    tab: Tab;
    query: string;
    // a character whose sheet to show first
    focus: string | null;

    show(tab?: Tab, focus?: string | null): void;

    setTab(tab: Tab): void;

    setQuery(query: string): void;

    close(): void;
}

export const useReference = create<ReferenceState>((set) => ({
    open: false,
    tab: 'sheets',
    query: '',
    focus: null,
    show: (tab = 'sheets', focus = null) => set({open: true, tab, focus, query: ''}),
    setTab: (tab) => set({tab, focus: null}),
    setQuery: (query) => set({query}),
    close: () => set({open: false, focus: null}),
}));

export function RuleLink({article, found = rule(article)}: { article: string; found?: Rule | null }) {
    if (!found) {
        return null;
    }
    return (
        <a className="rule-link" href={ruleHref(found)} target="_blank" rel="noreferrer" title={found.name}>
            {ruleText(found)}
        </a>
    );
}

interface Deck {
    name: string;
    cards: ArtRef[];
}

// Every card of the game by deck, from the images: the Skill Cards by color and value, as a hand lies, the others by
// name.
function decks(): Deck[] {
    const of = (refs: (ArtRef | null)[]) => refs.filter((ref): ref is ArtRef => ref !== null);
    // '"Demand Peace" Manifesto' lies under D
    const name = (ref: ArtRef) => ref.label.replaceAll('"', '');
    const byName = (refs: (ArtRef | null)[]) => of(refs).sort((a, b) => name(a).localeCompare(name(b), 'en'));
    const cardDecks = CARD_ENUMS.map((enumName) => ({
        name: constantLabelOfEnum(enumName),
        cards: byName(enumValues(enumName).map((card) => cardArt(enumName, card)))
    }));
    const skills = of(
        sortSkillCards(
            assetNames()
                .map((path) => /^SkillCardType\/([A-Z_]+)_(\d+)$/.exec(path))
                .filter((match) => match !== null)
                .map(([, type, value]) => ({type, value: Number(value)})),
        ).map((card) => skillCardArt(card)),
    );
    const damage = byName((['GalacticaDamage', 'PegasusDamage', 'BasestarDamage'] as const).flatMap((enumName) => enumValues(enumName).map((token) => damageArt(enumName, token))));
    return [
        ...cardDecks,
        {name: 'Skill Cards', cards: skills},
        {name: 'Locations', cards: byName(enumValues('Location').map(locationArt))},
        {name: 'Damage', cards: damage},
        {name: 'Trauma tokens', cards: byName(enumValues('TraumaToken').map(traumaArt))},
    ].filter((deck) => deck.cards.length > 0);
}

function constantLabelOfEnum(enumName: string): string {
    return {
        CrisisCard: 'Crisis Cards',
        SuperCrisisCard: 'Super Crisis Cards',
        DestinationCard: 'Destinations',
        LoyaltyCard: 'Loyalty Cards',
        MotiveCard: 'Motive Cards',
        MutinyCard: 'Mutiny Cards',
        QuorumCard: 'Quorum Cards',
        ObjectiveCard: 'Objectives',
        MissionCard: 'Mission Cards',
        AllyCard: 'Ally Cards',
        CrossroadsCard: 'Crossroads Cards'
    }[enumName] ?? enumName;
}

export function search(cards: ArtRef[], query: string): ArtRef[] {
    const words = query.toLowerCase().split(/\s+/).filter((word) => word.length > 0);
    return words.length === 0 ? cards : cards.filter((card) => words.every((word) => card.label.toLowerCase().includes(word)));
}

/**
 * It names things and points to the article: it doesn't repeat the rulebook.
 */
export function ReferenceDrawer() {
    const {open, tab, query, focus} = useReference();
    const game = useTable().game;
    useHotkey('r', toggleReference);
    const all = useMemo(() => (open ? decks() : []), [open]);
    if (!open) {
        return null;
    }
    const out = (game?.removedCharacters ?? []).length + (game?.destroyedShips ?? []).length + (game?.removedDamage ?? []).length;
    return (
        <aside className="reference" role="dialog" aria-label="reference">
            <header className="reference-head">
                <button type="button" className="modal-close" aria-label="Close the reference" title="Close"
                        onClick={() => useReference.getState().close()}>
                    ✕
                </button>
                <nav className="reference-tabs" role="tablist">
                    {(
                        [
                            ['cards', 'Cards'],
                            ['characters', 'Characters'],
                            ['titles', 'Titles'],
                            ['rules', 'Rules'],
                            ['sheets', 'Cheat sheets'],
                            ['out', 'Out of the game'],
                        ] as [Tab, string][]
                    ).map(([id, label]) => (
                        <button key={id} type="button" role="tab" aria-selected={tab === id}
                                className={tab === id ? 'on' : ''} onClick={() => useReference.getState().setTab(id)}>
                            {label}
                            {/* how many left the game, without opening the tab */}
                            {id === 'out' && out > 0 && <small className="tab-count">{out}</small>}
                        </button>
                    ))}
                </nav>
            </header>
            <div className="reference-body">
                {tab === 'cards' && <Cards decks={all} query={query}/>}
                {tab === 'characters' && <Characters focus={focus} query={query}/>}
                {tab === 'titles' && <Titles/>}
                {tab === 'rules' && <Rules/>}
                {tab === 'sheets' && <CheatSheets/>}
                {tab === 'out' && <OutOfTheGame/>}
            </div>
        </aside>
    );
}

// R opens the reference at the cheat sheets and closes it again
export function toggleReference() {
    const reference = useReference.getState();
    if (reference.open) {
        reference.close();
    } else {
        reference.show();
    }
}

function SearchBox({placeholder}: { placeholder: string }) {
    const query = useReference((state) => state.query);
    return <input type="search" className="reference-search" aria-label="search" placeholder={placeholder} value={query}
                  onChange={(event) => useReference.getState().setQuery(event.target.value)}/>;
}

function Cards({decks: all, query}: { decks: Deck[]; query: string }) {
    return (
        <>
            <SearchBox placeholder="Find a card by its name"/>
            {all.map((deck) => {
                const found = search(deck.cards, query);
                return found.length === 0 ? null : (
                    <section key={deck.name} className="reference-deck">
                        <h3>
                            {deck.name} <small>{found.length}</small>
                        </h3>
                        <ol className="reference-grid">
                            {found.map((card) => (
                                <li key={card.key}>
                                    <ArtImg art={card}/>
                                </li>
                            ))}
                        </ol>
                    </section>
                );
            })}
        </>
    );
}

function Characters({focus, query}: { focus: string | null; query: string }) {
    const sheets = enumValues('Character')
        .map((character) => ({character, art: characterSheetArt(character)}))
        .filter((entry): entry is { character: string; art: ArtRef } => entry.art !== null);
    const shown = sheets.filter((entry) => search([entry.art], query).length > 0 || constantLabel('Character', entry.character).toLowerCase().includes(query.toLowerCase()));
    const focused = useRef<HTMLLIElement>(null);
    useEffect(() => focused.current?.scrollIntoView?.({block: 'start'}), [focus]);
    return (
        <>
            <SearchBox placeholder="Find a character"/>
            <p className="muted">
                The sheets in detail: <RuleLink article="A2.1"/>. Abilities and miracle tokens: <RuleLink
                article="4.2"/>, <RuleLink article="4.3"/>.
            </p>
            <ol className="reference-grid sheets">
                {shown.map(({character, art}) => (
                    <li key={character} ref={character === focus ? focused : undefined}
                        className={character === focus ? 'focus' : undefined}>
                        <ArtImg art={art}/>
                    </li>
                ))}
            </ol>
        </>
    );
}

const TITLES: TitleName[] = ['PRESIDENT', 'ADMIRAL', 'CAG'];

function Titles() {
    return (
        <>
            <p className="muted">
                A title passes to the highest character in its line who is in the game. <RuleLink article="4.4"/>
            </p>
            <div className="succession">
                {TITLES.map((title) => {
                    const insignia = titleIconArt(title);
                    const name = constantLabel('Title', title);
                    return (
                        <section key={title} className="succession-line" aria-label={`${name} line of succession`}>
                            <h3>
                                {insignia && <ArtImg art={insignia} className="succession-insignia"/>}
                                {name}
                            </h3>
                            <ol>
                                {lineOfSuccession(title).map((character) => {
                                    const portrait = characterArt(character);
                                    return (
                                        <li key={character}>
                                            {portrait ? <ArtImg art={portrait} className="succession-portrait"/> :
                                                <span className="succession-portrait empty"/>}
                                            <span>{constantLabel('Character', character)}</span>
                                        </li>
                                    );
                                })}
                            </ol>
                        </section>
                    );
                })}
            </div>
        </>
    );
}

// The executed characters' sheets, the destroyed ships with what each cost when its player knows it, and the lost
// resource tokens of Galactica's damage, which leave the game once drawn (rule 11.7.2.1).
function OutOfTheGame() {
    const game = useTable().game;
    const characters = game?.removedCharacters ?? [];
    const ships = game?.destroyedShips ?? [];
    const damage = game?.removedDamage ?? [];
    if (characters.length === 0 && ships.length === 0 && damage.length === 0) {
        return <p className="muted">Nothing has left the game yet.</p>;
    }
    return (
        <>
            {characters.length > 0 && (
                <section className="reference-deck">
                    <h3>Characters <small>{characters.length}</small></h3>
                    <ol className="reference-grid sheets">
                        {characters.map((character) => {
                            const art = characterSheetArt(character);
                            return <li key={character}>{art ? <ArtImg art={art}/> : constantLabel('Character', character)}</li>;
                        })}
                    </ol>
                </section>
            )}
            {ships.length > 0 && (
                <section className="reference-deck">
                    <h3>Ships <small>{ships.length}</small></h3>
                    <ul className="reference-ships">
                        {ships.map((ship) => {
                            const art = shipArt(ship.type);
                            return (
                                <li key={ship.id}>
                                    {art && <ArtImg art={art}/>}
                                    <span>{constantLabel('ShipType', ship.type)}</span>
                                    {ship.cargo && <CargoIcons cargo={ship.cargo}/>}
                                </li>
                            );
                        })}
                    </ul>
                </section>
            )}
            {damage.length > 0 && (
                <section className="reference-deck">
                    <h3>Damage tokens <small>{damage.length}</small></h3>
                    <ul className="reference-ships">
                        {damage.map((token) => {
                            const art = damageArt('GalacticaDamage', token);
                            return (
                                <li key={token}>
                                    {art && <ArtImg art={art}/>}
                                    <span>{constantLabel('GalacticaDamage', token)}</span>
                                </li>
                            );
                        })}
                    </ul>
                </section>
            )}
        </>
    );
}

const RULE_GROUPS: [string, string[]][] = [
    ['Winning and secrecy', ['1.3', '2.1', '2.2', '2.3', '3.1', '3.2', '16.1', '16.2', '16.3']],
    ['Loyalty and the Cylons', ['5.1', '5.2', '5.3', '5.4', '5.5', '6.1', '6.2', '7.1', 'A3.8']],
    ['Characters and titles', ['4.1', '4.2', '4.3', '4.4', 'A2.1', 'A3.7']],
    ['The turn', ['8.1', '8.2', '8.3', '8.4', '8.5', '8.6', '8.7', '8.8']],
    ['Locations', ['9.1', '9.2', '9.3', '9.4', '9.5', '9.6', '9.7']],
    ['Skill checks', ['10.1', '10.2', '10.3', '10.4']],
    ['Ships and combat', ['11.1', '11.2', '11.3', '11.4', '11.5', '11.6', '11.7', '13.5', '13.6']],
    ['The jump', ['12.1', '12.2', '12.3', '12.4', 'A5.3']],
    ['Timing and limits', ['13.1', '13.2', '13.3', '13.4']],
    ['Components and setup', ['A2.2', 'A2.3', 'A2.5', 'A2.7', 'A3.1', 'A3.9']],
];

function Rules() {
    return (
        <>
            {RULE_GROUPS.map(([title, articles]) => (
                <section key={title} className="reference-rules">
                    <h3>{title}</h3>
                    <ul>
                        {articles
                            .map((article) => RULES.find((found) => found.article === article))
                            .filter((found): found is Rule => found !== undefined)
                            .map((found) => (
                                <li key={found.article}>
                                    <span>{found.name}</span> <RuleLink article={found.article} found={found}/>
                                </li>
                            ))}
                    </ul>
                </section>
            ))}
        </>
    );
}

function Sheet({title, article, children}: { title: string; article: string; children: ReactNode }) {
    return (
        <section className="cheat-sheet">
            <h3>
                {title} <RuleLink article={article}/>
            </h3>
            {children}
        </section>
    );
}

// the steps of a turn, each in a line of our own and its article
const TURN: [TurnStep, string, string][] = [
    ['RECEIVE_SKILLS', 'Draw the Skill Cards your character sheet lists.', '8.2'],
    ['MOVEMENT', 'Move to another location, or use a "Movement:" card or ability. Moving to another ship costs a Skill Card.', '8.3'],
    ['ACTION', 'Take one action: your location, an "Action:" card, a title, a Quorum or Mutiny Card, or your sheet.', '8.4'],
    ['CRISIS', 'Draw a Crisis Card and resolve it: its skill check or its choice.', '8.5'],
    ['ACTIVATE_CYLON_SHIPS', "Activate the Cylon ships the card's icon shows.", '8.6'],
    ['PREPARE_FOR_JUMP', 'Advance the jump track if the card has the jump icon.', '8.7'],
    ['DISCARD', 'Everyone over the hand limit discards down to it.', '8.8'],
];

// what a Crisis Card's icon activates, in our words
const ICONS: [string, string][] = [
    ['ACTIVATE_RAIDERS', 'The raiders activate: each attacks or moves.'],
    ['LAUNCH_RAIDERS', 'The basestars launch raiders.'],
    ['ACTIVATE_HEAVY_RAIDERS', 'The heavy raiders and the centurions activate.'],
    ['ACTIVATE_BASESTARS', 'The basestars attack Galactica.'],
];

function shipName(name: string): string {
    return {GALACTICA: 'Galactica', ARMORY: 'Armory', CENTURION: 'Centurion'}[name] ?? constantLabel('ShipType', name);
}

function CheatSheets() {
    const attacks = (schema as unknown as {
        attackTable?: { attacker: string; target: string; from: number; to: number; effect: string }[]
    }).attackTable ?? [];
    const bonus = (schema as unknown as { structuralDamageBonus?: number }).structuralDamageBonus ?? 0;
    return (
        <>
            <Sheet title="Turn" article="8.1">
                <ol className="turn-sheet">
                    {TURN.map(([step, text, article]) => (
                        <li key={step}>
                            <StepIcon step={step}/>
                            <b>{constantLabel('GameStep', step)}</b> {text} <RuleLink article={article}/>
                        </li>
                    ))}
                </ol>
            </Sheet>
            <Sheet title="Skill check" article="10.3">
                <ol>
                    <li>The cards played before the check act (e.g. "Investigative Committee").</li>
                    <li>Two cards of the Destiny deck go in face down.</li>
                    <li>From the left of the current player, each player puts in any number of cards face down.</li>
                    <li>The cards are shuffled and sorted: the colors the check names add, the others subtract.</li>
                    <li>
                        The cards' abilities resolve, in the current player's order where it matters. <RuleLink article="10.4"/>
                    </li>
                    <li>The total against the difficulty decides: pass, partial pass where the card has one, or fail.
                    </li>
                </ol>
            </Sheet>
            <Sheet title="Attacks" article="11.6">
                <table className="attack-table">
                    <thead>
                    <tr>
                        <th>Attacker</th>
                        <th>Target</th>
                        <th>Roll</th>
                        <th>Result</th>
                    </tr>
                    </thead>
                    <tbody>
                    {attacks.map((row, index) => (
                        <tr key={index}>
                            <td>{shipName(row.attacker)}</td>
                            <td>{shipName(row.target)}</td>
                            <td>{row.from === row.to ? row.from : `${row.from}–${row.to}`}</td>
                            <td>{constantLabel('Effect', row.effect)}</td>
                        </tr>
                    ))}
                    </tbody>
                </table>
                <p className="muted">A basestar's "Structural Damage" adds {bonus} to every attack roll on it. Cards and
                    abilities change rolls first. <RuleLink article="13.1"/></p>
            </Sheet>
            <Sheet title="Crisis Card Icons" article="8.6">
                <ul>
                    {ICONS.map(([icon, text]) => (
                        <li key={icon}>
                            <b>{constantLabel('CylonActivation', icon)}</b>: {text} <RuleLink article="11.5"/>
                        </li>
                    ))}
                    <li>
                        <b>Prepare for jump</b>: the jump track advances one space. <RuleLink article="8.7"/>
                    </li>
                </ul>
            </Sheet>
            <Sheet title="Ionian Nebula" article="12.4.4">
                <ul>
                    <li>
                        Trauma tokens are benevolent, antagonistic or a disaster. A player keeps his face down; a disaster
                        shows at once. <RuleLink article="4.5"/>
                    </li>
                    <li>
                        Nobody says what an unrevealed token shows. The table leaves that to the players.{' '}
                        <RuleLink article="3.2.7"/>
                    </li>
                    <li>
                        Allies wait on locations, each with a token on it. Ending the Movement step with one means meeting
                        it, and its token picks the result. <RuleLink article="8.3.6"/> <RuleLink article="7.5"/>
                    </li>
                    <li>
                        At 8 distance comes the Crossroads phase: each player gets a Crossroads Card, and the token he plays
                        beside it picks its result. <RuleLink article="15.1"/> <RuleLink article="15.3"/>
                    </li>
                    <li>
                        The Trial counts the tokens left, and those with the most may be eliminated. An eliminated player
                        has lost. <RuleLink article="15.4"/> <RuleLink article="16.4"/>
                    </li>
                </ul>
            </Sheet>
            <Sheet title="New Caprica" article="14.1">
                <ul>
                    <li>
                        At 7 distance the fleet settles on New Caprica: Galactica and Pegasus leave with their locations,
                        Colonial One is lost, and the New Caprica Crisis deck becomes the Crisis deck.{' '}
                        <RuleLink article="14.1"/> <RuleLink article="14.2"/>
                    </li>
                    <li>
                        Its board takes Colonial One's place. A character on New Caprica goes to "Detention" in place of the
                        "Brig", and to the "Medical Center" in place of "Sickbay". <RuleLink article="9.8"/>
                    </li>
                    <li>
                        The civilian ships wait face down in the Locked stack. The "Shipyard" moves them to the Prepared
                        stack, and after Galactica's return it evacuates the top Prepared ship into space.{' '}
                        <RuleLink article="14.3"/>
                    </li>
                    <li>
                        The occupation forces stand under the bottom row of locations. A human may attack them as an
                        action, and a Cylon player may try to detain a human. <RuleLink article="9.8"/>
                    </li>
                    <li>
                        Galactica stays away until the jump track reaches its end, which brings it back into orbit.{' '}
                        <RuleLink article="14.4"/> <RuleLink article="14.5"/>
                    </li>
                    <li>
                        Then the Admiral may order Galactica to leave, which ends the game: the ships still in the stacks
                        are destroyed with what they carry, and the humans still on New Caprica are executed.{' '}
                        <RuleLink article="14.6"/>
                    </li>
                </ul>
            </Sheet>
            <Sheet title="Loyalty" article="5.1">
                <ul>
                    <li>
                        A "You Are a Cylon" card can be revealed as an action. <RuleLink article="6.1"/>
                    </li>
                    <li>
                        Personal Goals, the Final Five, the Mutineer: <RuleLink article="5.3"/> <RuleLink
                        article="5.4"/> <RuleLink article="5.2"/>
                    </li>
                    <li>
                        Cylon Leaders and their Motive Cards: <RuleLink article="6.2"/> <RuleLink article="16.3"/>
                    </li>
                </ul>
            </Sheet>
        </>
    );
}
