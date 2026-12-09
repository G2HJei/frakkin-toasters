import {type ToggleEvent, useEffect, useId, useRef} from 'react';
import {partIcon, Words} from '../art/Words';
import {constantLabel, type Part} from '../labels/describe';
import {placeAtButton} from '../table/placePopover';
import {sortSkillCards} from '../table/skillCards';
import {sandboxUser, useTable} from '../table/tableContext';
import {abilityCharacter, characterType, isMiracle, skillCardColor} from '../wire/schema';
import {
    abilityToggle,
    BEFORE_CHECK_CARDS,
    cardToggle,
    contextLabel,
    contextsOf,
    INTERRUPT_CARDS,
    modeOf,
    PASS_MODES,
    type PassMode,
    quorumToggle,
    skippableAbilities,
    skippableQuorumCards,
    toggleLabel,
    useAutoPass
} from './autoPass';

const MODE_LABELS: Record<PassMode, string> = {ASK: 'Ask', PASS_ONCE: 'Pass once', PASS: 'Pass'};

const WIDTH = 380;

// the cards of a section as a hand lies (table/skillCards.ts): by color, then by name
const byColor = (types: string[]) => sortSkillCards(types.map((type) => ({
    type,
    value: 0
}))).map((card) => card.type as string);

interface Toggle {
    toggle: string;
    parts: Part[];
    label: string;
    // its narrower toggles, for some of its offers only (contextsOf)
    contexts: string[];
}

/**
 * The auto-pass toggles (autoPass.ts) behind a button at the right of the input's heading. A native popover, in the top
 * layer: the panel's chamfer (a clip-path) would cut off anything inside it. It covers the hover layer, so a name shows
 * no card.
 */
export function AutoPassButton() {
    const table = useTable();
    const id = useId();
    const button = useRef<HTMLButtonElement>(null);
    const pop = useRef<HTMLDivElement>(null);
    const modes = useAutoPass((state) => state.modes);
    // the hint under an answer's Pass opens the popover on the toggles that would pass it
    const highlight = useAutoPass((state) => state.highlight);
    useEffect(() => {
        const element = pop.current;
        if (!highlight || !element) {
            return;
        }
        try {
            element.showPopover();
        } catch {
            // already open, or a browser without popovers (the page then shows it in place)
        }
        element.querySelector('.auto-pass-card.highlight')?.scrollIntoView?.({block: 'nearest'});
    }, [highlight]);
    const viewer = table.game?.viewer;
    // the players the viewer answers for: his own, every one in a sandbox
    const own = (table.game?.players ?? []).filter((player) => sandboxUser(table) || (viewer?.kind === 'PlayerViewer' && viewer.playerNumber === player.number));
    // revealed Cylons can't use the abilities of Skill Cards (rule 6.1.2.3), so they are never asked to play one; a
    // Cylon Leader is human only while Infiltrating (rules 6.2.1, 6.2.3.2)
    const playsCards = own.some((player) => player.human === true);
    // a revealed Cylon's character abilities are ignored (rule 6.1.2.2), a Cylon Leader's always apply (rule 6.2.1.2),
    // as PlayerView.hasAbility in core
    const abilities = [...new Set(own
        .filter((player) => !player.revealedCylon || characterType(player.character) === 'CYLON_LEADER')
        .flatMap((player) => skippableAbilities(player.character)))];
    const quorumCards = skippableQuorumCards(table.game, own.map((player) => player.number));
    const card = (type: string): Toggle => {
        const label = constantLabel('SkillCardType', type);
        return {toggle: cardToggle(type), parts: [{text: label, skillColor: skillCardColor(type)}], label, contexts: contextsOf(cardToggle(type))};
    };
    const sections: { title: string; toggles: Toggle[] }[] = [
        {title: 'Interrupt cards', toggles: playsCards ? byColor(INTERRUPT_CARDS).map(card) : []},
        {title: 'Before a skill check', toggles: playsCards ? byColor(BEFORE_CHECK_CARDS).map(card) : []},
        {
            title: abilities.length > 1 ? 'Character abilities' : 'Character ability',
            toggles: abilities.map((ability) => {
                const label = constantLabel('CharacterAbility', ability);
                // a sandbox's players each have theirs: named with the character
                const character = own.length > 1 ? constantLabel('Character', abilityCharacter(ability)) : null;
                // a miracle ability spends a token, as the answers that use it show
                const miracle = isMiracle(ability) ? [{text: '', icon: partIcon('Token', 'MIRACLE')}] : [];
                return {
                    toggle: abilityToggle(ability),
                    parts: [...miracle, {text: label}, ...(character ? [{text: ` · ${character}`}] : [])],
                    label,
                    contexts: contextsOf(abilityToggle(ability)),
                };
            }),
        },
        {
            title: quorumCards.length > 1 ? 'Quorum Cards in play' : 'Quorum Card in play',
            toggles: quorumCards.map((quorumCard) => {
                const label = constantLabel('QuorumCard', quorumCard);
                return {toggle: quorumToggle(quorumCard), parts: [{text: label}], label, contexts: []};
            }),
        },
    ].filter((section) => section.toggles.length > 0);
    const skipping = sections.some((section) => section.toggles.some(({toggle, contexts}) => [toggle, ...contexts].some((key) => modeOf(modes, key) !== 'ASK')));
    if (sections.length === 0) {
        return null;
    }

    const place = (event: ToggleEvent<HTMLDivElement>) => placeAtButton(event, button.current, WIDTH);
    // the marks go with the popover, whichever way it closes: opened again, it shows none
    const closed = (event: ToggleEvent<HTMLDivElement>) => {
        if (event.newState === 'closed' && useAutoPass.getState().highlight) {
            useAutoPass.getState().reveal(null);
        }
    };
    return (
        <>
            <button
                ref={button}
                type="button"
                className={`auto-pass-open cf ${skipping ? 'on' : ''}`.trim()}
                popoverTarget={id}
                title={skipping ? 'Some passes are sent for you' : 'Pass for me on cards and abilities I don’t want to be asked about'}
            >
                Auto-pass
            </button>
            <div ref={pop} id={id} popover="auto" role="dialog" aria-label="Auto-pass" className="auto-pass-pop"
                 onBeforeToggle={place} onToggle={closed}>
                <p className="auto-pass-hint"> Automatically pass on playing some cards and abilities. </p>
                {sections.map((section) => {
                    const toggles = section.toggles.map(({toggle}) => toggle);
                    const contexts = section.toggles.flatMap((toggle) => toggle.contexts);
                    // the mode every option of the section has, none while they differ; "Ask" only while no narrower
                    // toggle passes either, as "Ask" for all clears them too
                    const modesOf = new Set(toggles.map((toggle) => modeOf(modes, toggle)));
                    const [only] = modesOf;
                    const shared = modesOf.size === 1 && !(only === 'ASK' && contexts.some((context) => modeOf(modes, context) !== 'ASK')) ? only : null;
                    return (
                        <section key={section.title} className="auto-pass-section" aria-label={section.title}>
                            <div className="auto-pass-row auto-pass-section-head">
                                <h3>{section.title}</h3>
                                <ModeSwitch label={`${section.title}: all`}
                                            mode={shared}
                                            onChange={(mode) => useAutoPass.getState().setAll(mode === 'ASK' ? [...toggles, ...contexts] : toggles, mode)}/>
                            </div>
                            {section.toggles.map((toggle) => (
                                <ModeRow key={toggle.toggle} {...toggle} />
                            ))}
                        </section>
                    );
                })}
            </div>
        </>
    );
}

// a card or an ability with its narrower toggles under it, all marked while the hint points at any of them
function ModeRow({toggle, parts, label, contexts}: Toggle) {
    const mode = useAutoPass((state) => modeOf(state.modes, toggle));
    const highlighted = useAutoPass((state) => [toggle, ...contexts].some((key) => state.highlight?.includes(key)));
    return (
        <div className={`auto-pass-card${highlighted ? ' highlight' : ''}`}>
            <div className="auto-pass-row">
                <span className="auto-pass-name">
                    <Words parts={parts}/>
                </span>
                <ModeSwitch label={label} mode={mode} onChange={(option) => useAutoPass.getState().set(toggle, option)}/>
            </div>
            {contexts.length > 0 && (
                <div className="auto-pass-contexts" role="group" aria-label={`${label}: pass only…`}>
                    <p className="auto-pass-more">Pass only…</p>
                    {contexts.map((context) => (
                        <ContextRow key={context} toggle={context} label={label} covered={mode !== 'ASK'}/>
                    ))}
                </div>
            )}
        </div>
    );
}

// a narrower toggle under its card's, which covers it while it doesn't ask
function ContextRow({toggle, label, covered}: { toggle: string; label: string; covered: boolean }) {
    const mode = useAutoPass((state) => modeOf(state.modes, toggle));
    return (
        <div className={`auto-pass-row auto-pass-context${covered ? ' covered' : ''}`}
             title={covered ? `${label} is passed whenever it is offered` : undefined}>
            <span className="auto-pass-name">{contextLabel(toggle.split('|')[1])}</span>
            <ModeSwitch label={toggleLabel(toggle)} mode={mode} onChange={(option) => useAutoPass.getState().set(toggle, option)}/>
        </div>
    );
}

// Ask, Pass once, Pass as one control; none of them chosen for a section whose options differ
function ModeSwitch({label, mode, onChange}: { label: string; mode: PassMode | null; onChange(mode: PassMode): void }) {
    const name = useId();
    return (
        <div className="pass-modes" role="radiogroup" aria-label={label}>
            {PASS_MODES.map((option) => (
                <label key={option} className={option === mode ? 'on' : undefined}>
                    <input type="radio" name={name} value={option} checked={option === mode}
                           onChange={() => onChange(option)}/>
                    {MODE_LABELS[option]}
                </label>
            ))}
        </div>
    );
}
