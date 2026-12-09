import {type ToggleEvent, useEffect, useId, useRef} from 'react';
import {placeAtButton} from '../table/placePopover';
import {sandboxUser, useTable} from '../table/tableContext';
import {characterType} from '../wire/schema';
import {
    BEFORE_CHECK_CARDS,
    INTERRUPT_CARDS,
    modeOf,
    skippableAbilities,
    skippableQuorumCards,
    useAutoPass
} from './autoPass';
import {abilityToggleOf, AutoPassToggles, cardToggles, quorumToggleOf, type Section} from './AutoPassToggles';

const WIDTH = 380;

/**
 * The auto-pass toggles (autoPass.ts) behind a button at the right of the input's heading: those of the cards and the
 * abilities the viewer's players may be offered in this game. A native popover, in the top layer: the panel's chamfer (a
 * clip-path) would cut off anything inside it. It covers the hover layer, so a name shows no card.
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
    const sections: Section[] = [
        {title: 'Interrupt cards', toggles: playsCards ? cardToggles(INTERRUPT_CARDS) : []},
        {title: 'Before a skill check', toggles: playsCards ? cardToggles(BEFORE_CHECK_CARDS) : []},
        {
            title: abilities.length > 1 ? 'Character abilities' : 'Character ability',
            // a sandbox's players each have theirs: named with the character
            toggles: abilities.map((ability) => abilityToggleOf(ability, own.length > 1)),
        },
        {
            title: quorumCards.length > 1 ? 'Quorum Cards in play' : 'Quorum Card in play',
            toggles: quorumCards.map(quorumToggleOf),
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
                title={skipping ? 'Some passes are made for you' : 'Pass for me on cards and abilities I don’t want to be asked about'}
            >
                Auto-pass
            </button>
            <div ref={pop} id={id} popover="auto" role="dialog" aria-label="Auto-pass" className="auto-pass-pop"
                 onBeforeToggle={place} onToggle={closed}>
                <p className="auto-pass-hint"> Automatically pass on playing some cards and abilities, also while you
                    are away. Your profile sets what a new game starts with. </p>
                <AutoPassToggles sections={sections} modes={modes} highlight={highlight}
                                 onChange={(toggles, mode) => useAutoPass.getState().setAll(toggles, mode)}/>
            </div>
        </>
    );
}
