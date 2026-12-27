import {type ReactNode, useId, useState} from 'react';
import {type ArtRef, enumArt} from '../art/images';
import {partIcon, Words} from '../art/Words';
import {constantLabel, type Part} from '../labels/describe';
import {useInfoTip} from '../pages/InfoTip';
import {sortSkillCards} from '../table/skillCards';
import {abilityCharacter, isMiracle, skillCardColor} from '../wire/schema';
import {
    abilityToggle,
    cardToggle,
    contextLabel,
    contextsOf,
    MODE_LABELS,
    modeOf,
    NO_TIES_TIP,
    OTHER_ROLL,
    OTHER_ROLL_TIP,
    type PassMode,
    passModeOf,
    type PassModes,
    quorumToggle,
    TIEBREAK_POLICY,
    TIEBREAK_TIP,
    toggleLabel
} from './autoPass';

export interface Toggle {
    toggle: string;
    // the name shows its card on hover: a Skill Card, the sheet that prints an ability, a Quorum Card
    parts: Part[];
    label: string;
    // its narrower toggles, for some of its offers only (contextsOf)
    contexts: string[];
    // what the name says on hover, where it names no card
    tip?: string;
    // shown but not to change: it decides nothing in this game
    disabled?: boolean;
}

export interface Section {
    title: string;
    // apart from the box for all, above its other options: the tiebreak policy, which passes none of the cards
    policy?: Toggle;
    toggles: Toggle[];
    // its toggles under heads of their own: the settings' abilities, by character
    groups?: Group[];
    // closed until its name is clicked, its box for all at hand meanwhile: the settings' long lists
    collapsed?: boolean;
    // as wide as the table's dialog, its toggles in the dialog's columns
    wide?: boolean;
}

export interface Group {
    // apart from its title: two of the characters may have one name
    key: string;
    title: string;
    // what the title names, on hover: a character's sheet
    art: ArtRef | null;
    toggles: Toggle[];
}

/**
 * The cards of a section as a hand lies (table/skillCards.ts): by color, then by name. The two with a toggle for every
 * roll come last, so that "Strategic Planning" is right before "Calculations", and their lists are side by side in the
 * dialog's columns.
 */
export function cardToggles(types: string[]): Toggle[] {
    const toggles = sortSkillCards(types.map((type) => ({type, value: 0}))).map(({type}): Toggle => {
        const label = constantLabel('SkillCardType', type);
        const name = {text: label, skillColor: skillCardColor(type), art: enumArt('SkillCardType', type)};
        return {toggle: cardToggle(type), parts: [name], label, contexts: contextsOf(cardToggle(type))};
    });
    const everyRoll = ({contexts}: Toggle) => contexts.length > 1;
    return [...toggles.filter((toggle) => !everyRoll(toggle)), ...toggles.filter(everyRoll)];
}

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
        parts: [...miracle, {text: label, art: enumArt('CharacterAbility', ability)}, ...(character ? [{text: ` · ${character}`}] : [])],
        label,
        contexts: contextsOf(abilityToggle(ability)),
    };
}

/**
 * Which of the tied interrupt cards stays: "Keep first" for the closest other player's.
 *
 * @param noTies in a game that doesn't wait for interrupt cards, where it is disabled
 */
export function tiebreakToggle(noTies = false): Toggle {
    const label = toggleLabel(TIEBREAK_POLICY);
    return {
        toggle: TIEBREAK_POLICY,
        parts: [{text: label}],
        label,
        contexts: [],
        tip: noTies ? NO_TIES_TIP : TIEBREAK_TIP,
        disabled: noTies,
    };
}

export function quorumToggleOf(card: string): Toggle {
    const label = constantLabel('QuorumCard', card);
    return {toggle: quorumToggle(card), parts: [{text: label, art: enumArt('QuorumCard', card)}], label, contexts: []};
}

interface ToggleProps {
    modes: PassModes;
    onChange(toggles: string[], mode: PassMode): void;
}

/**
 * The auto-pass toggles by section, each with a box for all of its options: the table's dialog (AutoPassDialog) and
 * the settings' defaults (SettingsPage). The boxes lie in one column at the right.
 *
 * @param onChange the toggles to set to the mode, at once
 */
export function AutoPassToggles({sections, modes, onChange}: ToggleProps & { sections: Section[] }) {
    return (
        <>
            {sections.map((section) => (
                <ToggleSection key={section.title} section={section} modes={modes} onChange={onChange}/>
            ))}
        </>
    );
}

function ToggleSection({section, modes, onChange}: ToggleProps & { section: Section }) {
    const [open, setOpen] = useState(!section.collapsed);
    const body = useId();
    const groups = section.groups ?? [];
    const title = section.collapsed
        ? <button type="button" className="link auto-pass-expand" aria-expanded={open} aria-controls={body} onClick={() => setOpen(!open)}>{section.title}</button>
        : section.title;
    return (
        <section className={`auto-pass-section${section.wide ? ' wide' : ''}`} aria-label={section.title}>
            <SectionHead heading={<h3>{title}</h3>} label={section.title}
                         toggles={[...section.toggles, ...groups.flatMap((group) => group.toggles)]} modes={modes}
                         onChange={onChange}/>
            <div id={body} className="auto-pass-options" hidden={!open}>
                {section.policy && <ModeRow {...section.policy} modes={modes} onChange={onChange}/>}
                {section.toggles.map((toggle) => (
                    <ModeRow key={toggle.toggle} {...toggle} modes={modes} onChange={onChange}/>
                ))}
                {groups.map((group) => (
                    <section key={group.key} className="auto-pass-group" aria-label={group.title}>
                        <SectionHead heading={<h4><Words parts={[{text: group.title, art: group.art}]}/></h4>} label={group.title}
                                     toggles={group.toggles} modes={modes} onChange={onChange}/>
                        {group.toggles.map((toggle) => (
                            <ModeRow key={toggle.toggle} {...toggle} modes={modes} onChange={onChange}/>
                        ))}
                    </section>
                ))}
            </div>
        </section>
    );
}

// a section's or a group's name with the box for all its options, which says what they do where they agree
function SectionHead({heading, label, toggles, modes, onChange}: ToggleProps & {
    heading: ReactNode;
    label: string;
    toggles: Toggle[];
}) {
    const keys = toggles.map(({toggle}) => toggle);
    const contexts = toggles.flatMap((toggle) => toggle.contexts);
    const passes = (toggle: string) => modeOf(modes, toggle) === 'PASS';
    // a card that passes covers its narrower toggles
    const mode = keys.every(passes) ? 'PASS' : [...keys, ...contexts].some(passes) ? null : 'ASK';
    return (
        <div className="auto-pass-row auto-pass-section-head">
            {heading}
            {keys.length > 0 && (
                // back to "Ask" clears the narrower toggles too, or some would go on passing
                <ModeSwitch label={`${label}: all`} mode={mode} pass="PASS" forAll
                            onChange={(next) => onChange(next === 'ASK' ? [...keys, ...contexts] : keys, next)}/>
            )}
        </div>
    );
}

// a card or an ability with its narrower toggles under it
function ModeRow({toggle, parts, label, contexts, tip, disabled, modes, onChange}: Toggle & ToggleProps) {
    const mode = modeOf(modes, toggle);
    return (
        <div className="auto-pass-card">
            <div className={`auto-pass-row${disabled ? ' disabled' : ''}`}>
                {tip
                    ? <TipName label={label} tip={tip}/>
                    : <span className="auto-pass-name"><Words parts={parts}/></span>}
                <ModeSwitch label={label} mode={mode} pass={passModeOf(toggle)} disabled={disabled}
                            onChange={(next) => onChange([toggle], next)}/>
            </div>
            {contexts.length > 0 && (
                <div className="auto-pass-contexts" role="group" aria-label={`${label}: pass only…`}>
                    <p className="auto-pass-more">Pass only…</p>
                    {contexts.map((context) => (
                        <div key={context} className={`auto-pass-row auto-pass-context${mode !== 'ASK' ? ' covered' : ''}`}
                             title={mode !== 'ASK' ? `${label} is passed whenever it is offered` : undefined}>
                            {/* a narrower toggle under its card's, which covers it while it doesn't ask */}
                            {context.split('|')[1] === OTHER_ROLL
                                ? <TipName label={contextLabel(OTHER_ROLL)} tip={OTHER_ROLL_TIP}/>
                                : <span className="auto-pass-name">{contextLabel(context.split('|')[1])}</span>}
                            <ModeSwitch label={toggleLabel(context)} mode={modeOf(modes, context)} pass={passModeOf(context)}
                                        onChange={(next) => onChange([context], next)}/>
                        </div>
                    ))}
                </div>
            )}
        </div>
    );
}

// a name that explains itself on hover: the rolls "on any other roll" covers, too many to name in its row, and what the
// tiebreak policy does
function TipName({label, tip: text}: { label: string; tip: string }) {
    const {anchor, tip} = useInfoTip<HTMLSpanElement>(text);
    return (
        <>
            <span className="auto-pass-name auto-pass-tip" tabIndex={0} {...anchor}>{label}</span>
            {tip}
        </>
    );
}

/**
 * One box, as on a switchboard: gray with "Ask", or amber with what the toggle does instead, "Pass" or the tiebreak
 * policy's "Keep first". A click changes it to the other.
 *
 * @param mode   null where the toggles a box for all sets differ: it is blank, and a click passes them all
 * @param forAll a checkbox to a screen reader, as a switch has no mixed state
 */
function ModeSwitch({label, mode, pass, forAll, disabled, onChange}: {
    label: string;
    mode: PassMode | null;
    pass: PassMode;
    forAll?: boolean;
    disabled?: boolean;
    onChange(mode: PassMode): void
}) {
    const on = mode === pass;
    return (
        <button type="button" role={forAll ? 'checkbox' : 'switch'} className={`mode-switch cf${pass === 'PASS' ? '' : ' wide'}`}
                aria-label={label} aria-checked={mode === null ? 'mixed' : on} disabled={disabled}
                onClick={() => onChange(on ? 'ASK' : pass)}>
            {/* the space keeps a blank box as high as the others */}
            {mode === null ? '\u00a0' : MODE_LABELS[on ? pass : 'ASK']}
        </button>
    );
}
