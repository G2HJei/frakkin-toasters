import {type ToggleEvent, useId, useRef} from 'react';
import {Words} from '../art/Words';
import {constantLabel, type Part} from '../labels/describe';
import {sortSkillCards} from '../table/skillCards';
import {useTable} from '../table/tableContext';
import {abilityCharacter, skillCardColor} from '../wire/schema';
import {
    abilityToggle,
    BEFORE_CHECK_CARDS,
    cardToggle,
    INTERRUPT_CARDS,
    modeOf,
    PASS_MODES,
    type PassMode,
    skippableMiracles,
    useAutoPass
} from './autoPass';

const MODE_LABELS: Record<PassMode, string> = {ASK: 'Ask', PASS_ONCE: 'Pass once', PASS: 'Pass'};

const WIDTH = 380;
const GAP = 6;
const MARGIN = 8;
// less room than this under the button, and more above it, opens it upward
const LEAST_HEIGHT = 260;

// the cards of a section as a hand lies (table/skillCards.ts): by color, then by name
const byColor = (types: string[]) => sortSkillCards(types.map((type) => ({
    type,
    value: 0
}))).map((card) => card.type as string);

interface Toggle {
    toggle: string;
    parts: Part[];
    label: string;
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
    const modes = useAutoPass((state) => state.modes);
    const viewer = table.game?.viewer;
    // the players the viewer answers for: his own, every one in a sandbox
    const own = (table.game?.players ?? []).filter((player) => table.sandbox || (viewer?.kind === 'PlayerViewer' && viewer.playerNumber === player.number));
    const miracles = [...new Set(own.flatMap((player) => skippableMiracles(player.character)))];
    const card = (type: string): Toggle => {
        const label = constantLabel('SkillCardType', type);
        return {toggle: cardToggle(type), parts: [{text: label, skillColor: skillCardColor(type)}], label};
    };
    const sections: { title: string; toggles: Toggle[] }[] = [
        {title: 'Interrupt cards', toggles: byColor(INTERRUPT_CARDS).map(card)},
        {title: 'Before a skill check', toggles: byColor(BEFORE_CHECK_CARDS).map(card)},
        {
            title: miracles.length > 1 ? 'Miracle abilities' : 'Miracle ability',
            toggles: miracles.map((ability) => {
                const label = constantLabel('CharacterAbility', ability);
                // a sandbox's players each have theirs: named with the character
                const character = own.length > 1 ? constantLabel('Character', abilityCharacter(ability)) : null;
                return {
                    toggle: abilityToggle(ability),
                    parts: [{text: label}, ...(character ? [{text: ` · ${character}`}] : [])],
                    label
                };
            }),
        },
    ].filter((section) => section.toggles.length > 0);
    const skipping = sections.some((section) => section.toggles.some(({toggle}) => modeOf(modes, toggle) !== 'ASK'));

    // placed before it shows, under the button and ending with it, in the document's coordinates (absolute in the top
    // layer); above it where the screen leaves more room there
    const place = (event: ToggleEvent<HTMLDivElement>) => {
        const anchor = button.current?.getBoundingClientRect();
        if (event.newState !== 'open' || !anchor) {
            return;
        }
        const viewport = document.documentElement.clientWidth;
        const width = Math.min(WIDTH, viewport - 2 * MARGIN);
        const left = Math.max(MARGIN, Math.min(anchor.right - width, viewport - width - MARGIN));
        const below = window.innerHeight - anchor.bottom - GAP - MARGIN;
        const above = anchor.top - GAP - MARGIN;
        const up = below < LEAST_HEIGHT && above > below;
        const style = event.currentTarget.style;
        style.width = `${width}px`;
        style.left = `${left + window.scrollX}px`;
        style.top = `${(up ? anchor.top - GAP : anchor.bottom + GAP) + window.scrollY}px`;
        style.translate = up ? '0 -100%' : 'none';
        style.maxHeight = `${Math.max(up ? above : below, 120)}px`;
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
            <div id={id} popover="auto" role="dialog" aria-label="Auto-pass" className="auto-pass-pop"
                 onBeforeToggle={place}>
                <p className="auto-pass-hint"> Automatically pass on playing some cards and abilities. </p>
                {sections.map((section) => {
                    const toggles = section.toggles.map(({toggle}) => toggle);
                    // the mode every option of the section has, none while they differ
                    const shared = new Set(toggles.map((toggle) => modeOf(modes, toggle)));
                    return (
                        <section key={section.title} className="auto-pass-section" aria-label={section.title}>
                            <div className="auto-pass-row auto-pass-section-head">
                                <h3>{section.title}</h3>
                                <ModeSwitch label={`${section.title}: all`}
                                            mode={shared.size === 1 ? [...shared][0] : null}
                                            onChange={(mode) => useAutoPass.getState().setAll(toggles, mode)}/>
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

function ModeRow({toggle, parts, label}: Toggle) {
    const mode = useAutoPass((state) => modeOf(state.modes, toggle));
    return (
        <div className="auto-pass-row">
      <span className="auto-pass-name">
        <Words parts={parts}/>
      </span>
            <ModeSwitch label={label} mode={mode} onChange={(option) => useAutoPass.getState().set(toggle, option)}/>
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
