import {modeOf, useAutoPass} from './autoPass';
import {useOwnSections} from './AutoPassDialog';

/**
 * The button at the right of the input's heading that opens the auto-pass toggles of this game (AutoPassDialog): amber
 * while some pass, not there while the viewer's players have none.
 */
export function AutoPassButton() {
    const sections = useOwnSections();
    const modes = useAutoPass((state) => state.modes);
    const open = useAutoPass((state) => state.open);
    const skipping = sections.some((section) => section.toggles.some(({toggle, contexts}) => [toggle, ...contexts].some((key) => modeOf(modes, key) !== 'ASK')));
    if (sections.length === 0) {
        return null;
    }
    return (
        <button
            type="button"
            className={['auto-pass-open', 'cf', skipping && 'on', open && 'open'].filter(Boolean).join(' ')}
            aria-haspopup="dialog"
            aria-expanded={open}
            title={skipping ? 'Some passes are made for you' : 'Pass for me on cards and abilities I don’t want to be asked about'}
            onClick={() => useAutoPass.getState().show()}
        >
            Auto-pass
        </button>
    );
}
