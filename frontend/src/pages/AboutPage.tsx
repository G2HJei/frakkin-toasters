import {useEffect} from 'react';
import {Link, useLocation} from 'react-router';
import {usePageTitle} from './pageTitle';
import {DISCORD_URL, REPOSITORY_URL} from './Site';

const FANTASY_FLIGHT_URL = 'https://www.fantasyflightgames.com';
const UPDATED = '28 December 2026';

const THANKED = [
    {id: 'c471ea45-6a63-48f8-8a0b-e461db614049', name: 'Aerrie'},
    {id: 'ee8396bc-936c-4f56-bde9-535bf93f4cad', name: 'digicube'},
    {id: 'b7793c82-4235-43e6-8705-4582f75548b0', name: 'EtTuBaguette'},
    {id: '433c4d85-7fbe-4438-a285-ec882bbf3d29', name: 'Gezgin/Creative'},
    {id: '21162442-c458-4db4-9b8a-9222028cbad3', name: 'HighChronicler'},
    {id: 'edceedb4-5416-4c25-8b99-a6040737f78a', name: 'jhsa'},
    {id: '61104d6e-4bc1-4281-b058-e0da02c674bf', name: 'Meester'},
    {id: 'dda7f3ff-f894-487d-b0ba-c373fd884ee1', name: 'Melly'},
    {id: '51698456-afc6-4e51-a674-fee93fb93bd9', name: 'Pixie'},
    {id: '5934f531-cb36-46d0-9fde-5df5d3ccac50', name: 'Sir_Alex'},
    {id: '5e64a916-d285-48bf-91af-122217780ff2', name: 'TheLivingArt'},
];

export function AboutPage() {
    usePageTitle('About');
    const {hash} = useLocation();
    // the router doesn't scroll to an anchor by itself: the login page links to both
    useEffect(() => {
        if (hash) {
            document.getElementById(hash.slice(1))?.scrollIntoView();
        }
    }, [hash]);

    return (
        <main className="page about">
            <header className="page-head">
                <h1 className="label">About</h1>
                <p className="flavor">So say we all.</p>
            </header>

            <section className="panel prose" aria-labelledby="about-site">
                <h2 id="about-site">Frakkin Toasters</h2>
                <p>
                    A free, non-commercial fan project: the Battlestar Galactica board game in the browser, so the
                    people who own it can play it
                    together when they can't sit at one table. The code is open source, on{' '}
                    <a href={REPOSITORY_URL} target="_blank" rel="noreferrer">
                        GitHub
                    </a>
                    .
                </p>
                <p>
                    <strong>You need your own copy of the game and its expansions.</strong> The board game was published
                    by{' '}
                    <a href={FANTASY_FLIGHT_URL} target="_blank" rel="noreferrer">
                        Fantasy Flight Games
                    </a>
                    . Its names, rules, images and artwork belong to their owners, and this site is not affiliated with
                    or endorsed by Fantasy Flight
                    Games or the owners of Battlestar Galactica.
                </p>
            </section>

            <section id="terms" className="panel prose" aria-labelledby="terms-title">
                <h2 id="terms-title">Terms of Service</h2>
                <p className="muted small">Last updated {UPDATED}.</p>
                <ol>
                    <li>
                        <strong>Registering.</strong> Your first login registers you. By registering you accept these
                        terms and confirm that you own a
                        physical copy of the Battlestar Galactica board game and its expansions. If you don't, don't
                        register.
                    </li>
                    <li>
                        <strong>The site.</strong> A free fan project for playing the board game online. The game's
                        material is shown only so that its
                        owners can play it here.
                    </li>
                    <li>
                        <strong>Your account.</strong> You log in through Google or Discord, and you are responsible for
                        what is done with your account.
                        Choose a name that is not offensive and does not impersonate anyone.
                    </li>
                    <li>
                        <strong>Conduct.</strong> No unlawful content in names or chat. Don't disrupt games on purpose,
                        exploit bugs, or flood the site with automated requests. Hosts may remove or ban users from
                        their games, and we may remove content, games or accounts that break these terms.
                    </li>
                    <li>
                        <strong>No warranty.</strong> The site is free and provided as is, without any promise that it
                        works, keeps your games or stays online. We may change it or shut it down at any time.
                    </li>
                    <li>
                        <strong>Liability.</strong> As far as the law allows, we are not liable for any loss or damage
                        from using the site.
                    </li>
                    <li>
                        <strong>Changes.</strong> We may change these terms, and the date above shows when we last did.
                        Using the site after a change means you accept the new terms.
                    </li>
                </ol>
            </section>

            <section id="privacy" className="panel prose" aria-labelledby="privacy-title">
                <h2 id="privacy-title">Privacy Policy</h2>
                <p className="muted small">Last updated {UPDATED}.</p>
                <dl>
                    <dt>What we store</dt>
                    <dd>
                        Your account: your email address (the one Google or Discord gives for your account, or the one
                        you log in with), which provider you log in with (Google or Discord) and its id for your
                        account, your display name, your settings and which notifications you want, and what you choose
                        for
                        your page: a portrait, a short bio and your time zone, if you add them. Nothing else of your
                        Google or Discord profile, not your picture either. For each app you installed on a phone or
                        tablet and turned push notifications on in, the address its browser gave us to send them to. The
                        login code we email you, until it is used or expires. Your games: the games you host, join or
                        watch, every move in them, your seats and votes, your chat messages and the problems you report,
                        with their times, and the notes you save in them. Your login session.
                    </dd>
                    <dt>Why</dt>
                    <dd>
                        Only to run your account and your games. There are no ads, no analytics and no tracking, and we
                        neither sell nor share your data.
                    </dd>
                    <dt>Who sees it</dt>
                    <dd>
                        Logged in users see your display name in the user list, the lobbies and the games, and your page
                        with what you chose for it, your bio and time zone too. The players
                        and observers of a game see its moves and chat; the rules decide what each of them sees of the
                        hidden cards. Your notes in a game show to no other player. Nobody else sees your email address.
                    </dd>
                    <dt>Cookies and browser storage</dt>
                    <dd>
                        Only what the site needs to work: a session cookie that keeps you logged in, a security cookie
                        against forged requests, and, in your browser's storage, where you last read each game's log and
                        chat.
                    </dd>
                    <dt>Notifications</dt>
                    <dd>
                        When a game waits for you while you are away, we email you through our mail provider, with the
                        game's name, unless you turn it off in
                        your <Link to="/settings#notifications">settings</Link>. Push notifications say the same. They
                        come only to an app you turned them on in, through its browser's push service (Google's,
                        Apple's,
                        Mozilla's or Microsoft's), which gets them encrypted and can't read them.
                    </dd>
                    <dt>Login providers</dt>
                    <dd>Google and Discord handle your login under their own privacy policies. A login code goes to
                        your email address through our mail provider.
                    </dd>
                    <dt>The trailer</dt>
                    <dd>The home page's trailer is a YouTube video. Nothing is loaded from YouTube until you press
                        play; then YouTube plays it in its privacy-enhanced mode, under Google's privacy policy.
                    </dd>
                    <dt>The Spotify player</dt>
                    <dd>The table can play a Spotify playlist. It is off, and nothing is loaded from Spotify, until you
                        turn it on in a table's settings; then Spotify plays it, with its own cookies, under Spotify's
                        privacy policy.
                    </dd>
                    <dt>How long</dt>
                    <dd>As long as your account exists. A game stays with its moves and chat, so that its players can
                        look back on it.
                    </dd>
                    <dt>Your rights</dt>
                    <dd>
                        You can change your name in your <Link to="/settings">settings</Link>. To get a copy of your
                        data,
                        have it corrected or deleted, use the <a href={DISCORD_URL} target="_blank"
                                                                 rel="noreferrer">contact</a> link. You may also
                        complain to
                        your data protection authority.
                    </dd>
                </dl>
            </section>

            <section id="credits" className="panel prose" aria-labelledby="credits-title">
                <h2 id="credits-title">Credits</h2>
                <p>A big thank you for their considerable help during the testing of Frakking Toasters goes to:</p>
                <ul>
                    {THANKED.map(({id, name}) => (
                        <li key={id}>
                            <Link to={`/users/${id}`}>{name}</Link>
                        </li>
                    ))}
                </ul>
            </section>
        </main>
    );
}
