import {type ReactNode, useId, useState} from 'react';
import {type ArtRef, enumArt} from '../art/images';
import {partIcon, Words} from '../art/Words';
import {constantLabel, type Part} from '../labels/describe';
import {useInfoTip} from '../pages/InfoTip';
import {sortSkillCards} from '../table/skillCards';
import {abilityCharacter, isMiracle, skillCardColor} from '../wire/schema';
import {PassMode_VALUES} from '../wire/types';
import {
    abilityToggle,
    CARDS_INTO_CHECK,
    cardToggle,
    contextLabel,
    contextsOf,
    MODE_LABELS,
    modeOf,
    modesFor,
    NO_TIES_TIP,
    OTHER_ROLL,
    OTHER_ROLL_TIP,
    type PassMode,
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
    // apart from the switch for all, above its other options: the tiebreak policy, which passes none of the cards
    policy?: Toggle;
    toggles: Toggle[];
    // its toggles under heads of their own: the settings' abilities, by character
    groups?: Group[];
    // closed until its name is clicked, its switch for all at hand meanwhile: the settings' long lists
    collapsed?: boolean;
}

export interface Group {
    title: string;
    // what the title names, on hover: a character's sheet
    art: ArtRef | null;
    toggles: Toggle[];
}

// the cards of a section as a hand lies (table/skillCards.ts): by color, then by name
export const cardToggles = (types: string[]): Toggle[] => sortSkillCards(types.map((type) => ({type, value: 0})))
    .map((card) => card.type)
    .map((type) => {
        const label = constantLabel('SkillCardType', type);
        const name = {text: label, skillColor: skillCardColor(type), art: enumArt('SkillCardType', type)};
        return {toggle: cardToggle(type), parts: [name], label, contexts: contextsOf(cardToggle(type))};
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
        parts: [...miracle, {text: label, art: enumArt('CharacterAbility', ability)}, ...(character ? [{text: ` · ${character}`}] : [])],
        label,
        contexts: contextsOf(abilityToggle(ability)),
    };
}

// putting no card into a skill check: "Pass once" for the next check only
export function cardsIntoCheckToggle(): Toggle {
    const label = toggleLabel(CARDS_INTO_CHECK);
    return {toggle: CARDS_INTO_CHECK, parts: [{text: label}], label, contexts: []};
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

const ALL_MODES: PassMode[] = [...PassMode_VALUES];

interface ToggleProps {
    modes: PassModes;
    // the modes the switches offer, of those each toggle takes
    offered: PassMode[];
    onChange(toggles: string[], mode: PassMode): void;
}

/**
 * The auto-pass toggles by section, each with a switch for all of its options: the table's dialog (AutoPassDialog)
 * and the settings' defaults (SettingsPage). The switches lie in one column at the right.
 *
 * @param offered all modes by default; the settings' leave out "Pass once" (DEFAULT_MODES)
 * @param onChange the toggles to set to the mode, at once
 */
export function AutoPassToggles({sections, modes, offered = ALL_MODES, onChange}: Omit<ToggleProps, 'offered'> & {
    sections: Section[];
    offered?: PassMode[]
}) {
    return (
        <>
            {sections.map((section) => (
                <ToggleSection key={section.title} section={section} modes={modes} offered={offered} onChange={onChange}/>
            ))}
        </>
    );
}

function ToggleSection({section, modes, offered, onChange}: ToggleProps & { section: Section }) {
    const [open, setOpen] = useState(!section.collapsed);
    const body = useId();
    const groups = section.groups ?? [];
    const title = section.collapsed
        ? <button type="button" className="link auto-pass-expand" aria-expanded={open} aria-controls={body} onClick={() => setOpen(!open)}>{section.title}</button>
        : section.title;
    return (
        <section className="auto-pass-section" aria-label={section.title}>
            <SectionHead heading={<h3>{title}</h3>} label={section.title}
                         toggles={[...section.toggles, ...groups.flatMap((group) => group.toggles)]} modes={modes} offered={offered}
                         onChange={onChange}/>
            <div id={body} hidden={!open}>
                {section.policy && <ModeRow {...section.policy} modes={modes} offered={offered} onChange={onChange}/>}
                {section.toggles.map((toggle) => (
                    <ModeRow key={toggle.toggle} {...toggle} modes={modes} offered={offered} onChange={onChange}/>
                ))}
                {groups.map((group) => (
                    <section key={group.title} className="auto-pass-group" aria-label={group.title}>
                        <SectionHead heading={<h4><Words parts={[{text: group.title, art: group.art}]}/></h4>} label={group.title}
                                     toggles={group.toggles} modes={modes} offered={offered} onChange={onChange}/>
                        {group.toggles.map((toggle) => (
                            <ModeRow key={toggle.toggle} {...toggle} modes={modes} offered={offered} onChange={onChange}/>
                        ))}
                    </section>
                ))}
            </div>
        </section>
    );
}

// a section's or a group's name with the switch for all its options
function SectionHead({heading, label, toggles, modes, offered, onChange}: ToggleProps & {
    heading: ReactNode;
    label: string;
    toggles: Toggle[];
}) {
    const keys = toggles.map(({toggle}) => toggle);
    const contexts = toggles.flatMap((toggle) => toggle.contexts);
    // the mode every option has, none while they differ; "Ask" only while no narrower toggle passes either, as "Ask"
    // for all clears them too
    const modesOf = new Set(keys.map((toggle) => modeOf(modes, toggle)));
    const [only] = modesOf;
    const shared = modesOf.size === 1 && !(only === 'ASK' && contexts.some((context) => modeOf(modes, context) !== 'ASK')) ? only : null;
    // the modes every option takes
    const options = offered.filter((mode) => keys.every((toggle) => modesFor(toggle).includes(mode)));
    return (
        <div className="auto-pass-row auto-pass-section-head">
            {heading}
            {keys.length > 0 && (
                <ModeSwitch label={`${label}: all`} mode={shared} options={options}
                            onChange={(mode) => onChange(mode === 'ASK' ? [...keys, ...contexts] : keys, mode)}/>
            )}
        </div>
    );
}

// a card or an ability with its narrower toggles under it
function ModeRow({toggle, parts, label, contexts, tip, disabled, modes, offered, onChange}: Toggle & ToggleProps) {
    const mode = modeOf(modes, toggle);
    const optionsOf = (key: string) => modesFor(key).filter((option) => offered.includes(option));
    return (
        <div className="auto-pass-card">
            <div className={`auto-pass-row${disabled ? ' disabled' : ''}`}>
                {tip
                    ? <TipName label={label} tip={tip}/>
                    : <span className="auto-pass-name"><Words parts={parts}/></span>}
                <ModeSwitch label={label} mode={mode} options={optionsOf(toggle)} disabled={disabled}
                            onChange={(option) => onChange([toggle], option)}/>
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
                            <ModeSwitch label={toggleLabel(context)} mode={modeOf(modes, context)} options={optionsOf(context)}
                                        onChange={(option) => onChange([context], option)}/>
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

// Ask, Pass once, Pass, Keep first, those offered that the toggles take, as one control; none of them chosen for a section whose
// options differ
function ModeSwitch({label, mode, options, disabled = false, onChange}: {
    label: string;
    mode: PassMode | null;
    options: PassMode[];
    disabled?: boolean;
    onChange(mode: PassMode): void
}) {
    const name = useId();
    return (
        <div className="pass-modes" role="radiogroup" aria-label={label} aria-disabled={disabled || undefined}>
            {options.map((option) => (
                <label key={option} className={option === mode ? 'on' : undefined}>
                    <input type="radio" name={name} value={option} checked={option === mode} disabled={disabled}
                           onChange={() => onChange(option)}/>
                    {MODE_LABELS[option]}
                </label>
            ))}
        </div>
    );
}
