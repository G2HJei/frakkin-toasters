import {useId} from 'react';
import {partIcon, Words} from '../art/Words';
import {constantLabel, type Part} from '../labels/describe';
import {sortSkillCards} from '../table/skillCards';
import {abilityCharacter, isMiracle, skillCardColor} from '../wire/schema';
import {
    abilityToggle,
    cardToggle,
    contextLabel,
    contextsOf,
    modeOf,
    PASS_MODES,
    type PassMode,
    type PassModes,
    quorumToggle,
    toggleLabel
} from './autoPass';

const MODE_LABELS: Record<PassMode, string> = {ASK: 'Ask', PASS_ONCE: 'Pass once', PASS: 'Pass'};

export interface Toggle {
    toggle: string;
    parts: Part[];
    label: string;
    // its narrower toggles, for some of its offers only (contextsOf)
    contexts: string[];
}

export interface Section {
    title: string;
    toggles: Toggle[];
}

// the cards of a section as a hand lies (table/skillCards.ts): by color, then by name
export const cardToggles = (types: string[]): Toggle[] => sortSkillCards(types.map((type) => ({type, value: 0})))
    .map((card) => card.type as string)
    .map((type) => {
        const label = constantLabel('SkillCardType', type);
        return {toggle: cardToggle(type), parts: [{text: label, skillColor: skillCardColor(type)}], label, contexts: contextsOf(cardToggle(type))};
    });

/**
 * @param named with its character, where the toggles are several characters' (a sandbox's)
 */
export function abilityToggleOf(ability: string, named: boolean): Toggle {
    const label = constantLabel('CharacterAbility', ability);
    const character = named ? constantLabel('Character', abilityCharacter(ability)) : null;
    // a miracle ability spends a token, as the answers that use it show
    const miracle = isMiracle(ability) ? [{text: '', icon: partIcon('Token', 'MIRACLE')}] : [];
    return {
        toggle: abilityToggle(ability),
        parts: [...miracle, {text: label}, ...(character ? [{text: ` · ${character}`}] : [])],
        label,
        contexts: contextsOf(abilityToggle(ability)),
    };
}

export function quorumToggleOf(card: string): Toggle {
    const label = constantLabel('QuorumCard', card);
    return {toggle: quorumToggle(card), parts: [{text: label}], label, contexts: []};
}

/**
 * The auto-pass toggles by section, each with a switch for all of its options: the table's popover (AutoPassButton)
 * and the profile's defaults (ProfilePage).
 *
 * @param highlight the toggles the hint under an answer's Pass points at, marked with their card
 * @param onChange the toggles to set to the mode, at once
 */
export function AutoPassToggles({sections, modes, highlight = null, onChange}: {
    sections: Section[];
    modes: PassModes;
    highlight?: string[] | null;
    onChange(toggles: string[], mode: PassMode): void;
}) {
    return (
        <>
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
                                        onChange={(mode) => onChange(mode === 'ASK' ? [...toggles, ...contexts] : toggles, mode)}/>
                        </div>
                        {section.toggles.map((toggle) => (
                            <ModeRow key={toggle.toggle} {...toggle} modes={modes} highlight={highlight} onChange={onChange}/>
                        ))}
                    </section>
                );
            })}
        </>
    );
}

// a card or an ability with its narrower toggles under it, all marked while the hint points at any of them
function ModeRow({toggle, parts, label, contexts, modes, highlight, onChange}: Toggle & {
    modes: PassModes;
    highlight: string[] | null;
    onChange(toggles: string[], mode: PassMode): void;
}) {
    const mode = modeOf(modes, toggle);
    const highlighted = [toggle, ...contexts].some((key) => highlight?.includes(key));
    return (
        <div className={`auto-pass-card${highlighted ? ' highlight' : ''}`}>
            <div className="auto-pass-row">
                <span className="auto-pass-name">
                    <Words parts={parts}/>
                </span>
                <ModeSwitch label={label} mode={mode} onChange={(option) => onChange([toggle], option)}/>
            </div>
            {contexts.length > 0 && (
                <div className="auto-pass-contexts" role="group" aria-label={`${label}: pass only…`}>
                    <p className="auto-pass-more">Pass only…</p>
                    {contexts.map((context) => (
                        <div key={context} className={`auto-pass-row auto-pass-context${mode !== 'ASK' ? ' covered' : ''}`}
                             title={mode !== 'ASK' ? `${label} is passed whenever it is offered` : undefined}>
                            {/* a narrower toggle under its card's, which covers it while it doesn't ask */}
                            <span className="auto-pass-name">{contextLabel(context.split('|')[1])}</span>
                            <ModeSwitch label={toggleLabel(context)} mode={modeOf(modes, context)}
                                        onChange={(option) => onChange([context], option)}/>
                        </div>
                    ))}
                </div>
            )}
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
