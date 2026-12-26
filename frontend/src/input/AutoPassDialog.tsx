import {useEffect, useState} from 'react';
import {fetchAutoPassDefaults} from '../api/queries';
import {TableDialog} from '../table/TableDialog';
import {sandboxUser, useTable} from '../table/tableContext';
import {characterType} from '../wire/schema';
import {
    BEFORE_CHECK_CARDS,
    INTERRUPT_CARDS,
    RECOMMENDED,
    RECOMMENDED_TITLE,
    skippableAbilities,
    skippableQuorumCards,
    useAutoPass
} from './autoPass';
import {
    abilityToggleOf,
    AutoPassToggles,
    cardsIntoCheckToggle,
    cardToggles,
    quorumToggleOf,
    type Section,
    tiebreakToggle
} from './AutoPassToggles';

const hide = () => useAutoPass.getState().hide();

/**
 * The players the viewer answers for: his own, every one in a sandbox.
 */
export function useOwnPlayers() {
    const table = useTable();
    const viewer = table.game?.viewer;
    return (table.game?.players ?? []).filter((player) => sandboxUser(table) || (viewer?.kind === 'PlayerViewer' && viewer.playerNumber === player.number));
}

const INTERRUPT_SECTION = 'Interrupt cards';

/**
 * The sections of toggles for the cards and the abilities the viewer's players may be offered in this game, each only
 * where it has any: none for a player who is never asked.
 */
export function useOwnSections(): Section[] {
    const table = useTable();
    const own = useOwnPlayers();
    // revealed Cylons can't use the abilities of Skill Cards (rule 6.1.2.3), so they are never asked to play one; a
    // Cylon Leader is human only while Infiltrating (rules 6.2.1, 6.2.3.2)
    const playsCards = own.some((player) => player.human === true);
    // a revealed Cylon's character abilities are ignored (rule 6.1.2.2), a Cylon Leader's always apply (rule 6.2.1.2),
    // as PlayerView.hasAbility in core
    const abilities = [...new Set(own
        .filter((player) => !player.revealedCylon || characterType(player.character) === 'CYLON_LEADER')
        .flatMap((player) => skippableAbilities(player.character)))];
    const quorumCards = skippableQuorumCards(table.game, own.map((player) => player.number));
    return [
        {
            title: INTERRUPT_SECTION,
            // a revealed Cylon settles the ties of his turn too
            policy: own.length > 0 ? tiebreakToggle(!table.game?.options?.waitForInterrupts) : undefined,
            toggles: playsCards ? cardToggles(INTERRUPT_CARDS) : [],
        },
        {title: 'Before a skill check', toggles: playsCards ? cardToggles(BEFORE_CHECK_CARDS) : []},
        // a revealed Cylon puts a card into a check too (rule 6.1.2.3)
        {title: 'Into a skill check', toggles: own.length > 0 ? [cardsIntoCheckToggle()] : []},
        {
            title: abilities.length > 1 ? 'Character abilities' : 'Character ability',
            // a sandbox's players each have theirs: named with the character
            toggles: abilities.map((ability) => abilityToggleOf(ability, own.length > 1)),
        },
        {
            title: quorumCards.length > 1 ? 'Quorum Cards in play' : 'Quorum Card in play',
            toggles: quorumCards.map(quorumToggleOf),
        },
    ].filter((section) => section.policy || section.toggles.length > 0);
}

/**
 * The auto-pass toggles (autoPass.ts) of this game, which the button at the right of the input's heading
 * (AutoPassButton) opens: every section open, as only those the viewer may be offered show, the interrupt cards in a
 * column of their own beside the rest. A modal over the table (`TableDialog`), so a name shows its card on hover over
 * it.
 */
export function AutoPassDialog() {
    const open = useAutoPass((state) => state.open);
    const modes = useAutoPass((state) => state.modes);
    const sections = useOwnSections();
    const interrupts = sections.filter((section) => section.title === INTERRUPT_SECTION);
    const rest = sections.filter((section) => section.title !== INTERRUPT_SECTION);
    const columns = [interrupts, rest].filter((column) => column.length > 0);
    // a player left without toggles (a Cylon revealed) doesn't find them open once he has some again
    const none = sections.length === 0;
    useEffect(() => {
        if (none) {
            hide();
        }
    }, [none]);
    const [error, setError] = useState<string | null>(null);
    const yourDefaults = async () => {
        if (!window.confirm("Replace this game's auto-pass toggles with the defaults of your settings?")) {
            return;
        }
        try {
            useAutoPass.getState().replace(await fetchAutoPassDefaults());
            setError(null);
        } catch (failure) {
            setError(failure instanceof Error ? failure.message : String(failure));
        }
    };
    const recommended = () => {
        if (window.confirm("Replace this game's auto-pass toggles with the recommended ones?")) {
            useAutoPass.getState().replace(RECOMMENDED);
            setError(null);
        }
    };
    return (
        <TableDialog open={open && !none} label="Auto-pass" title="Auto-pass"
                     className={`auto-pass-dialog${columns.length > 1 ? ' two-columns' : ''}`} onClose={hide}>
            <div>
                <p className="auto-pass-hint"> Automatically pass on playing some cards and abilities, even while you
                    are away.</p>
                <div className="auto-pass-presets">
                    <button type="button" className="auto-pass-preset cf" title="What your settings set for a new game"
                            onClick={yourDefaults}>
                        Your defaults
                    </button>
                    <button type="button" className="auto-pass-preset cf" title={RECOMMENDED_TITLE}
                            onClick={recommended}>
                        Recommended defaults
                    </button>
                </div>
                {error && <p className="error">{error}</p>}
                <div className="auto-pass-columns">
                    {columns.map((column) => (
                        <div key={column[0].title} className="auto-pass-column">
                            <AutoPassToggles sections={column} modes={modes}
                                             onChange={(toggles, mode) => useAutoPass.getState().setAll(toggles, mode)}/>
                        </div>
                    ))}
                </div>
            </div>
        </TableDialog>
    );
}
