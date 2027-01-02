import {useEffect, useState} from 'react';
import {useLocation} from 'react-router';
import {
    useAutoPassDefaults,
    useLinkedLogins,
    useLogins,
    useMe,
    useNotificationSettings,
    useUpdateAutoPassDefaults,
    useUpdateMe
} from '../api/queries';
import {ArtPreview} from '../art/Art';
import {characterSheetArt} from '../art/images';
import {
    BEFORE_CHECK_CARDS,
    INTERRUPT_CARDS,
    type PassModes,
    QUORUM_CARDS,
    RECOMMENDED,
    RECOMMENDED_TITLE,
    skippableAbilities,
    withModes,
} from '../input/autoPass';
import {
    abilityToggleOf,
    AutoPassToggles,
    cardToggles,
    quorumToggleOf,
    type Section,
    tiebreakToggle
} from '../input/AutoPassToggles';
import {constantLabel} from '../labels/describe';
import {useHoldReload} from '../live/newBuild';
import {NotificationSwitches} from '../notifications/NotificationSwitches';
import {enumValues} from '../wire/schema';
import {LinkedLogins} from './LinkedLogins';
import {usePageTitle} from './pageTitle';

export function SettingsPage() {
    usePageTitle('Settings');
    const me = useMe();
    const update = useUpdateMe();
    const [name, setName] = useState<string | null>(null);
    const shown = name ?? me.data?.name ?? '';
    const changed = shown.trim() !== (me.data?.name ?? '');
    useHoldReload(changed);
    const {hash} = useLocation();
    const filled = [useLogins(), useLinkedLogins(), useNotificationSettings(), useAutoPassDefaults()].every((query) => !query.isPending);
    // The router doesn't scroll to an anchor by itself: a notification mail links to #notifications, and a provider comes
    // back to #logins. Once the panels are filled, as the page is too short to scroll before.
    useEffect(() => {
        if (hash && filled) {
            document.getElementById(hash.slice(1))?.scrollIntoView();
        }
    }, [hash, filled]);

    return (
        <main className="page">
            <header className="page-head">
                <h1 className="label">Settings</h1>
            </header>
            <div className="settings-columns">
                <div>
                    <form
                        className="panel form-panel"
                        onSubmit={(event) => {
                            event.preventDefault();
                            if (changed) {
                                update.mutate({name: shown});
                            }
                        }}
                    >
                        <div className="field">
                            <label className="field-name" htmlFor="settings-name">Name</label>
                            <div className="settings-name">
                                <input id="settings-name" value={shown} maxLength={40}
                                       onChange={(event) => setName(event.target.value)}/>
                                {changed ? (
                                    <button type="submit" className="primary" disabled={update.isPending || !shown.trim()}>
                                        Save
                                    </button>
                                ) : (
                                    update.isSuccess && <span className="saved" role="status">Saved.</span>
                                )}
                            </div>
                        </div>
                        {update.error && <p className="error">{update.error.message}</p>}
                        {me.data?.email && (
                            <div className="field">
                                <span className="field-name">Email</span>
                                <span>
                                    {me.data.email}{' '}
                                    <span className="muted small">· you log in with it, and nobody else sees it</span>
                                </span>
                            </div>
                        )}
                    </form>
                    <LinkedLogins/>
                    <section id="notifications" className="panel form-panel notification-settings"
                             aria-labelledby="notifications-title">
                        <h2 id="notifications-title" className="label">Notifications</h2>
                        <NotificationSwitches/>
                    </section>
                </div>
                <AutoPassDefaults/>
            </div>
            <ArtPreview/>
        </main>
    );
}

// every toggle the engine knows but the cards into a skill check (a check at a time, from the table): the abilities of
// each character with any, by the character's name; the long lists closed until clicked
const SECTIONS: Section[] = [
    {title: 'Interrupt cards', policy: tiebreakToggle(), toggles: cardToggles(INTERRUPT_CARDS)},
    {title: 'Before a skill check', toggles: cardToggles(BEFORE_CHECK_CARDS)},
    {
        title: 'Character abilities',
        toggles: [],
        groups: enumValues('Character')
            .map((character) => ({
                key: character,
                title: constantLabel('Character', character),
                art: characterSheetArt(character),
                toggles: skippableAbilities(character).map((ability) => abilityToggleOf(ability, false)),
            }))
            .filter((group) => group.toggles.length > 0)
            .sort((one, other) => one.title.localeCompare(other.title)),
        collapsed: true,
    },
    {title: 'Quorum Cards in play', toggles: QUORUM_CARDS.map(quorumToggleOf), collapsed: true},
];

/**
 * The auto-pass toggles a game starts with: each game the user joins from now on copies them, and keeps its own after
 * (the table's Auto-pass changes those). A change is saved at once, and never reaches a game he is in.
 */
function AutoPassDefaults() {
    const defaults = useAutoPassDefaults();
    const update = useUpdateAutoPassDefaults();
    // shown at once, until the saved ones come back
    const [changed, setChanged] = useState<PassModes | null>(null);
    const modes = changed ?? defaults.data ?? {};
    const save = (next: PassModes) => {
        setChanged(next);
        update.mutate(next, {onSettled: () => setChanged(null)});
    };
    return (
        <section className="panel form-panel auto-pass-defaults" aria-label="Auto-pass defaults">
            <h2 className="label">Auto-pass defaults</h2>
            <p className="muted">
                This is your default auto-pass setup. It is applied to every new game you join.
            </p>
            {defaults.data && (
                <>
                    <button
                        type="button"
                        title={RECOMMENDED_TITLE}
                        onClick={() => window.confirm('Replace your auto-pass defaults with the recommended ones?') && save(RECOMMENDED)}
                    >
                        Recommended defaults
                    </button>
                    <AutoPassToggles sections={SECTIONS} modes={modes}
                                     onChange={(toggles, mode) => save(withModes(modes, toggles, mode))}/>
                </>
            )}
            {(defaults.error ?? update.error) && <p className="error">{(defaults.error ?? update.error)?.message}</p>}
        </section>
    );
}
