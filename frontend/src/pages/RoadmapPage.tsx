import type {ReactNode} from 'react';
import {type ArtRef, cardArt, characterArt, deckBackArt, resourceIconArt, titleIcon, tokenArt} from '../art/images';
import {assetUrl} from '../art/assets';
import {ObjectiveCard_VALUES} from '../wire/types';
import {usePageTitle} from './pageTitle';
import {REPOSITORY_URL} from './Site';

interface Detail {
    title: string;
    text: string;
}

interface Waypoint {
    id: string;
    kicker: string;
    title: string;
    text: string;
    details: Detail[];
    scene: () => ReactNode;
    // a jump the fleet has made: playable now, with a check mark for a number
    reached?: boolean;
}

const WAYPOINTS: Waypoint[] = [
    {
        id: 'bots',
        kicker: 'Machines at the table',
        title: 'Bot players',
        text: 'Fill a table when the players are short, or play a whole game against the machines.',
        details: [
            {title: 'Fill a seat', text: 'A bot sits in where a player is missing: at the start, or in a seat its player left.'},
            {title: 'Practice', text: 'Learn the game at a table of bots, at your own pace.'},
            {title: 'Fair play', text: 'A bot plays by the same rules and sees only what its seat may see.'},
        ],
        scene: DradisScene,
        reached: true,
    },
    {
        id: 'email',
        kicker: 'In your own time',
        title: 'Play by email',
        text: 'A game that runs over days or weeks: nobody has to be online at the same time. An email tells you when a game waits for you, with a link to the table.',
        details: [
            {
                title: 'Your move is due',
                text: 'When a game waits for you and you are not at the table, an email brings you back to it, once until you move.',
            },
            {title: 'On your terms', text: 'On or off for all your games, on the Settings page that every email links to.'},
        ],
        scene: MailScene,
        reached: true,
    },
    {
        id: 'mobile',
        kicker: 'In your pocket',
        title: 'A mobile app',
        text: 'Install the site on your phone or tablet from its Settings page, and it pings you when a game needs you.',
        details: [
            {title: 'On your home screen', text: 'The site installs like an app, with its own icon, a tap away.'},
            {title: 'Push notifications', text: 'Your move is due, on the phone or tablet you installed it on, beside the email.'},
        ],
        scene: PhoneScene,
        reached: true,
    },
    {
        id: 'lobby',
        kicker: 'Setting the table',
        title: 'More lobby options',
        text: 'The host shapes the game before anyone sits down.',
        details: [
            {title: 'Character bans', text: 'The host leaves characters out of the game, or the players ban them in turn before they choose.'},
            {
                title: 'Starting resources',
                text: 'More or less fuel, food, morale or population at the start, for a table of new players or of old hands.',
            },
            {
                title: 'House rules',
                text: 'The Personal Goals and the Final Five in or out, a truly blind jump, balanced Motives, and a handicap for a Cylon who plays alone.',
            },
        ],
        scene: LobbyScene,
        reached: true,
    },
    {
        id: 'replays',
        kicker: 'The record',
        title: 'Replays of finished games',
        text: 'Look back on a finished game move by move, and find out who was a Cylon all along, and when they turned.',
        details: [
            {title: 'Step by step', text: 'Every move of the game, forward and back, with the log beside the board.'},
            {title: 'From any seat', text: 'What each player saw at the time, or what the observers saw.'},
            {title: 'Cards on the table', text: 'Once the game is over, every hand and every Loyalty Card face up.'},
        ],
        scene: ReplayScene,
    },
    {
        id: 'stats',
        kicker: 'Service record',
        title: 'Player statistics',
        text: 'What you have done over your finished games, on your page: your wins, your characters and how you played them.',
        details: [
            {title: 'Your record', text: 'How often you won as a human and as a Cylon, for each objective and number of players.'},
            {title: 'Your characters', text: 'Who you played, how often, and how often you won with each.'},
            {title: 'Your play', text: 'Skill Cards put into checks, Crisis Cards drawn, abilities used and trips to the Brig, over all your games.'},
        ],
        scene: StatsScene,
    },
    {
        id: 'ranked',
        kicker: 'Rank and file',
        title: 'Ranked games and tournaments',
        text: 'Games that count, for the players who want them to: a rating and tournaments to play for.',
        details: [
            {title: 'Ranked games', text: 'A rating from the games you play to the end, as a human and as a Cylon.'},
            {title: 'Tournaments', text: 'Rounds of tables played at once, a schedule and the standings.'},
        ],
        scene: BracketScene,
    },
    {
        id: 'achievements',
        kicker: 'Decorations',
        title: 'Player achievements',
        text: "Milestones you reach over your games, shown on your page and announced at the end of the game that earned them.",
        details: [
            {title: 'For the moments', text: 'A win on each side and for each objective, a Cylon who stayed hidden to the end, a jump made with the fleet in the red.'},
            {title: 'For the characters', text: 'A win as each character of the game.'},
            {title: 'Not a rating', text: 'An achievement says what you did; the rating says how well you play.'},
        ],
        scene: MedalsScene,
    },
    {
        id: 'variants',
        kicker: 'Official variants',
        title: 'Game variants',
        text: "The variants of the rulebook's appendix, chosen at the lobby like any other option and played by the same rules engine: nothing to upload, nothing to referee.",
        details: [
            {
                title: 'Two players',
                text: "Each player takes one character, and nobody holds a Loyalty Card until the Sleeper Agent phase, whose deck gets another “You Are Not a Cylon” for each resource in the red.",
            },
            {
                title: 'Single player',
                text: 'Lead the fleet alone, as Admiral and President, with a second character assisting you who may turn out to be a Cylon.',
            },
            {
                title: 'Cylon Attack Cards',
                text: "Play without the Cylon Fleet board: the base game's Cylon attack cards go back into the Crisis and Super Crisis decks.",
            },
            {
                title: 'Fully cooperative',
                text: 'No Cylon players and no Loyalty deck: everyone works together, in a fleet that starts with less.',
            },
        ],
        scene: VariantsScene,
    },
    {
        id: 'fan-made',
        kicker: 'New faces aboard',
        title: 'Fan-made characters, allies and more',
        text: "Cards and characters the game's fans made, built in like the variants and chosen at the lobby: a table that leaves them out plays the official game.",
        details: [
            {title: 'Characters', text: 'New characters to pick, each with a sheet and abilities of their own.'},
            {title: 'Allies', text: 'More allies to meet on the way to the Ionian Nebula.'},
            {title: 'And more', text: 'Other fan-made cards, added the same way and played by the same rules engine.'},
            {title: "The host's choice", text: 'Which of them a game plays with, set before the start: nothing to upload, nothing to referee.'},
        ],
        scene: FanMadeScene,
    },
    {
        id: 'profile',
        kicker: 'Your quarters',
        title: 'Player profile customization',
        text: 'Make your page your own: what the other players see when they look you up.',
        details: [
            {title: 'Portraits', text: 'A portrait for your page, from the ones you unlock as you play.'},
            {title: 'Titles', text: 'A title under your name, earned in your games.'},
            {title: 'Achievement showcase', text: 'The achievements you are proudest of, up front on your page.'},
            {title: 'Bio and time zone', text: 'A few words about yourself, and your time zone, so a table knows when you are around.'},
        ],
        scene: ProfileScene,
    },
];

export function RoadmapPage() {
    usePageTitle('Roadmap');
    const objectives = ObjectiveCard_VALUES.map((objective) => cardArt('ObjectiveCard', objective)).filter((art) => art !== null);
    const plotted = WAYPOINTS.filter((waypoint) => !waypoint.reached);
    const next = plotted[0];
    return (
        <main className="page wide roadmap">
            <header className="page-head">
                <h1 className="label">Roadmap</h1>
                <p className="flavor">Good hunting.</p>
            </header>
            <p className="roadmap-lead muted">
                Kobol, Earth, the Ionian Nebula and New Caprica are in reach today, with bots to fill the seats, games by
                email, the site on your phone and house rules at the lobby. After them come the jumps plotted ahead, with no dates: the fleet jumps
                when the jump is ready.
            </p>

            <ol className="route">
                <li className="waypoint reached" id="kobol">
                    <span className="waypoint-marker" aria-hidden="true">
                        <span>
                            <CheckIcon/>
                        </span>
                    </span>
                    <article className="waypoint-card cf">
                        <p className="kicker">
                            You are here <span className="badge">Playable now</span>
                        </p>
                        <h2>Kobol, Earth, the Ionian Nebula and New Caprica</h2>
                        <p className="waypoint-text">
                            The whole game, played to any of its four objectives: every Crisis, Super Crisis,
                            Destination, Skill, Quorum, Mutiny, Loyalty, Motive and Mission Card, the 99 character
                            abilities, Pegasus, the Cylon Leaders, Demetrius and the Rebel Basestar, whose allegiance can
                            turn, the trauma that wears on everyone, the allies met on the way, the Crossroads that put
                            every player to the test, and the occupation of New Caprica, at a live table or in the
                            sandbox.
                        </p>
                    </article>
                    <div className="waypoint-scene scene-cards" aria-hidden="true">
                        {objectives.map((art) => (
                            <img key={art.key} className="scene-card" src={art.url} alt=""/>
                        ))}
                    </div>
                </li>
                {WAYPOINTS.map((waypoint) => (
                    <li key={waypoint.id}
                        className={waypoint.reached ? 'waypoint reached' : waypoint === next ? 'waypoint next' : 'waypoint'}
                        id={waypoint.id}>
                        <span className="waypoint-marker" aria-hidden="true">
                            <span>
                                {waypoint.reached ? (
                                    <CheckIcon/>
                                ) : waypoint === next ? (
                                    <img src="/logo.svg" alt=""/>
                                ) : (
                                    plotted.indexOf(waypoint) + 1
                                )}
                            </span>
                        </span>
                        <article className="waypoint-card cf">
                            <p className="kicker">
                                {waypoint.kicker}
                                {waypoint.reached && <span className="badge">Playable now</span>}
                                {waypoint === next && <span className="badge">Next jump</span>}
                            </p>
                            <h2>{waypoint.title}</h2>
                            <p className="waypoint-text">{waypoint.text}</p>
                            <ul className="waypoint-details">
                                {waypoint.details.map((detail) => (
                                    <li key={detail.title} className="waypoint-detail cf">
                                        <h3>{detail.title}</h3>
                                        <p>{detail.text}</p>
                                    </li>
                                ))}
                            </ul>
                        </article>
                        <div className="waypoint-scene" aria-hidden="true">
                            <waypoint.scene/>
                        </div>
                    </li>
                ))}
            </ol>

            <p className="route-end">
                The course is plotted, not fixed. Missing a jump? Tell us on{' '}
                <a href={`${REPOSITORY_URL}/issues`} target="_blank" rel="noreferrer">
                    GitHub
                </a>
                .
            </p>
        </main>
    );
}

// the stamp's perforation: holes along its edges, in the paper's color
const STAMP = {x: 222, y: 20, width: 58, height: 70};
const PERFORATION = [
    ...Array.from({length: 7}, (_, index) => STAMP.x + 1 + index * 9.3).flatMap((cx) => [
        {cx, cy: STAMP.y},
        {cx, cy: STAMP.y + STAMP.height},
    ]),
    ...Array.from({length: 8}, (_, index) => STAMP.y + 1 + index * 9.7).flatMap((cy) => [
        {cx: STAMP.x, cy},
        {cx: STAMP.x + STAMP.width, cy},
    ]),
];

// an airmail envelope stamped with a move that waits, and another game's letter under it
function MailScene() {
    return (
        <svg className="scene-mail" viewBox="0 0 420 280">
            <defs>
                <pattern id="roadmap-airmail" width="28" height="28" patternUnits="userSpaceOnUse"
                         patternTransform="rotate(45)">
                    <rect className="mail-paper" width="28" height="28"/>
                    <rect className="mail-stripe red" width="9" height="28"/>
                    <rect className="mail-stripe blue" x="14" width="9" height="28"/>
                </pattern>
            </defs>
            <g className="mail-letter behind" transform="translate(96 26) rotate(8)">
                <Envelope/>
                <rect className="mail-stamp" x={STAMP.x} y={STAMP.y} width={STAMP.width} height={STAMP.height}/>
            </g>
            <g className="mail-letter" transform="translate(40 72) rotate(-4)">
                <Envelope/>
                <image href="/logo.svg" x="22" y="22" width="24" height="24"/>
                <rect className="mail-ink" x="54" y="26" width="72" height="5" rx="2"/>
                <rect className="mail-ink" x="54" y="36" width="48" height="4" rx="2"/>

                <rect className="mail-stamp" x={STAMP.x} y={STAMP.y} width={STAMP.width} height={STAMP.height}/>
                {PERFORATION.map(({cx, cy}) => (
                    <circle key={`${cx} ${cy}`} className="mail-paper" cx={cx} cy={cy} r="2.6"/>
                ))}
                <rect className="mail-stamp-art" x={STAMP.x + 6} y={STAMP.y + 6} width={STAMP.width - 12}
                      height={STAMP.height - 12}/>
                <image href="/logo.svg" x={STAMP.x + 11} y={STAMP.y + 17} width="36" height="36"/>

                <g className="mail-postmark">
                    <circle cx="214" cy="92" r="24"/>
                    <circle cx="214" cy="92" r="19"/>
                    <text x="214" y="95" textAnchor="middle">DAY 3</text>
                    <path d="M118 84 q8 -5 16 0 t16 0 t16 0 t16 0 M118 92 q8 -5 16 0 t16 0 t16 0 t16 0 M118 100 q8 -5 16 0 t16 0 t16 0 t16 0"/>
                </g>

                <rect className="mail-ink" x="146" y="124" width="110" height="6" rx="2"/>
                <rect className="mail-ink" x="146" y="138" width="80" height="6" rx="2"/>
                <rect className="mail-ink" x="146" y="152" width="96" height="6" rx="2"/>

                <g transform="rotate(-10 74 129)">
                    <g className="mail-mark">
                        <rect x="16" y="112" width="116" height="34" rx="3"/>
                        <text x="74" y="134" textAnchor="middle">Your move</text>
                    </g>
                </g>
            </g>
        </svg>
    );
}

// the airmail border, with the paper inside it
function Envelope() {
    return (
        <>
            <rect width="300" height="184" rx="6" fill="url(#roadmap-airmail)"/>
            <rect className="mail-paper" x="9" y="9" width="282" height="166" rx="2"/>
        </>
    );
}

// a phone over Galactica, with the notification of a move
function PhoneScene() {
    return (
        <div className="scene-phone">
            <div className="phone-screen" style={{backgroundImage: `url(${assetUrl('Board/galactica')})`}}>
                <div className="phone-toast">
                    <img src="/logo.svg" alt=""/>
                    <div>
                        <strong>Your move</strong>
                        <span>The Crisis step waits for you.</span>
                    </div>
                    <small>now</small>
                </div>
            </div>
        </div>
    );
}

// the replayed game's turns: the timeline plays from 8% to 96% of them, turn 4 to 48 (.replay-turn's keyframes)
const REPLAY_TURNS = 50;

// Galactica in a frame with a timeline under it, the turn counting up as it plays (the turn is the styles' counter,
// in step with the timeline's animation)
function ReplayScene() {
    return (
        <div className="scene-replay cf">
            <div className="replay-frame" style={{backgroundImage: `url(${assetUrl('Board/galactica')})`}}>
                <span className="replay-chip">Replay</span>
                <span className="replay-move">
                    Turn <span className="replay-turn"/> / {REPLAY_TURNS}
                </span>
            </div>
            <div className="replay-bar">
                <span className="replay-played">
                    <span className="replay-head"/>
                </span>
            </div>
            <div className="replay-controls">
                <ControlIcon path="M6 5v14M19 5l-9 7 9 7z"/>
                <ControlIcon path="M17 5l-9 7 9 7z"/>
                <ControlIcon path="M8 5l11 7-11 7z" lit/>
                <ControlIcon path="M7 5l9 7-9 7z"/>
                <ControlIcon path="M18 5v14M5 5l9 7-9 7z"/>
            </div>
        </div>
    );
}

function ControlIcon({path, lit}: { path: string; lit?: boolean }) {
    return (
        <svg className={lit ? 'lit' : undefined} viewBox="0 0 24 24">
            <path d={path}/>
        </svg>
    );
}

const ENTRANTS = ['KARA_STARBUCK_THRACE', 'GAIUS_BALTAR', 'LAURA_ROSLIN', 'SAUL_TIGH'];

// four seats played down to one, under the Admiral's insignia
function BracketScene() {
    const tokens = ENTRANTS.map(characterArt);
    const admiral = titleIcon('ADMIRAL');
    const slots = [28, 88, 168, 228];
    return (
        <svg className="scene-bracket" viewBox="0 0 400 260">
            <defs>
                <clipPath id="roadmap-token">
                    <rect x="0" y="0" width="34" height="40" rx="4"/>
                </clipPath>
            </defs>
            <path className="bracket-line" d="M150 28 H176 V58 H200 M150 88 H176 V58"/>
            <path className="bracket-line" d="M150 168 H176 V198 H200 M150 228 H176 V198"/>
            <path className="bracket-line final" d="M300 58 H322 V128 H340 M300 198 H322 V128"/>
            {slots.map((y, index) => (
                <g key={y} transform={`translate(10 ${y - 20})`}>
                    <rect className="bracket-slot" width="140" height="40" rx="3"/>
                    {tokens[index] && (
                        <image href={tokens[index].url} width="34" height="40" clipPath="url(#roadmap-token)"
                               preserveAspectRatio="xMidYMid slice"/>
                    )}
                    <rect className="bracket-name" x="46" y="14" width={index % 2 ? 58 : 74} height="5" rx="2"/>
                    <rect className="bracket-name dim" x="46" y="24" width="36" height="4" rx="2"/>
                </g>
            ))}
            {[58, 198].map((y) => (
                <g key={y} transform={`translate(200 ${y - 16})`}>
                    <rect className="bracket-slot" width="100" height="32" rx="3"/>
                    <rect className="bracket-name" x="12" y="13" width="60" height="5" rx="2"/>
                </g>
            ))}
            <g transform="translate(340 98)">
                <rect className="bracket-slot winner" width="52" height="60" rx="3"/>
                {admiral && <image href={admiral} x="6" y="8" width="40" height="44"/>}
            </g>
        </svg>
    );
}

// the wins by side over a player's games, a ring of how many he won, and his most played character's share
function StatsScene() {
    const bars = [
        {x: 40, human: 70, cylon: 26},
        {x: 92, human: 96, cylon: 40},
        {x: 144, human: 58, cylon: 62},
        {x: 196, human: 112, cylon: 34},
    ];
    const won = 0.62;
    const ring = 2 * Math.PI * 44;
    return (
        <svg className="scene-stats" viewBox="0 0 400 260">
            <path className="stats-axis" d="M24 30 V214 H250"/>
            {[70, 120, 170].map((y) => (
                <path key={y} className="stats-grid" d={`M24 ${y} H250`}/>
            ))}
            {bars.map(({x, human, cylon}) => (
                <g key={x}>
                    <rect className="stats-bar human" x={x} y={214 - human} width="16" height={human}/>
                    <rect className="stats-bar cylon" x={x + 18} y={214 - cylon} width="16" height={cylon}/>
                </g>
            ))}
            <g transform="translate(326 92)">
                <circle className="stats-ring" r="44"/>
                <circle className="stats-ring won" r="44" strokeDasharray={`${ring * won} ${ring}`} transform="rotate(-90)"/>
                <rect className="stats-label" x="-20" y="-6" width="40" height="7" rx="3"/>
                <rect className="stats-label dim" x="-13" y="7" width="26" height="5" rx="2"/>
            </g>
            <g transform="translate(282 176)">
                <rect className="stats-label dim" width="88" height="5" rx="2"/>
                <rect className="stats-label" y="14" width="64" height="7" rx="3"/>
                <rect className="stats-label dim" y="32" width="76" height="5" rx="2"/>
            </g>
        </svg>
    );
}

// three decorations, the one just earned lit
function MedalsScene() {
    const hexagon = 'M0 -46 L40 -23 L40 23 L0 46 L-40 23 L-40 -23 Z';
    return (
        <svg className="scene-medals" viewBox="0 0 400 260">
            {[
                {x: 90, y: 150, glyph: 'M-14 -4 L0 -18 L14 -4 L0 10 Z M-14 10 L0 24 L14 10'},
                {x: 200, y: 112, glyph: 'M0 -22 L6 -7 L22 -7 L9 3 L14 19 L0 9 L-14 19 L-9 3 L-22 -7 L-6 -7 Z', earned: true},
                {x: 310, y: 150, glyph: 'M-18 -10 H18 M-18 0 H18 M-18 10 H18'},
            ].map(({x, y, glyph, earned}) => (
                <g key={x} className={earned ? 'medal earned' : 'medal'} transform={`translate(${x} ${y})`}>
                    <path className="medal-ribbon" d="M-22 -40 L-30 -96 H30 L22 -40"/>
                    <path className="medal-face" d={hexagon}/>
                    <path className="medal-glyph" d={glyph}/>
                </g>
            ))}
        </svg>
    );
}

const BANNABLE = ['WILLIAM_ADAMA', 'GAIUS_BALTAR', 'CAPRICA_SIX'];
const RESOURCES = ['FUEL', 'FOOD', 'MORALE', 'POPULATION'];

// characters to pick from, one of them banned, and the resources with more of each
function LobbyScene() {
    const characters = BANNABLE.map(characterArt).filter((art): art is ArtRef => art !== null);
    const resources = RESOURCES.map(resourceIconArt).filter((art): art is ArtRef => art !== null);
    return (
        <div className="scene-lobby">
            <div className="lobby-picks">
                {characters.map((art, index) => (
                    <span key={art.key} className={index === 1 ? 'lobby-pick banned' : 'lobby-pick'}>
                        <img src={art.url} alt=""/>
                    </span>
                ))}
            </div>
            <div className="lobby-resources">
                {resources.map((art) => (
                    <span key={art.key} className="lobby-resource cf">
                        <img src={art.url} alt=""/>
                        <b>+1</b>
                    </span>
                ))}
            </div>
        </div>
    );
}

const VARIANT_DECKS = ['LOYALTY', 'CRISIS', 'SUPER_CRISIS'];

function VariantsScene() {
    const backs = VARIANT_DECKS.map(deckBackArt).filter((art): art is ArtRef => art !== null);
    return (
        <div className="scene-fan">
            {backs.map((art) => (
                <img key={art.key} src={art.url} alt=""/>
            ))}
        </div>
    );
}

// a Centurion on the dradis, swept like any other contact
function DradisScene() {
    const centurion = tokenArt('CENTURION');
    return (
        <div className="scene-dradis">
            <span className="dradis-sweep"/>
            <span className="dradis-blip" style={{left: '24%', top: '30%'}}/>
            <span className="dradis-blip" style={{left: '72%', top: '64%', animationDelay: '-1.4s'}}/>
            <span className="dradis-blip" style={{left: '64%', top: '22%', animationDelay: '-2.6s'}}/>
            {centurion && <img src={centurion.url} alt=""/>}
        </div>
    );
}

// an ally card from the game, and beside it a character sheet and a card still being drawn up in pencil
function FanMadeScene() {
    const ally = deckBackArt('ALLY');
    return (
        <svg className="scene-fan-made" viewBox="0 0 400 260">
            {ally && (
                <image className="fan-card-art" href={ally.url} x="10" y="92" width="160" height="110"
                       transform="rotate(-10 90 147)"/>
            )}
            <g className="fan-draft" transform="rotate(10 338 128)">
                <rect x="290" y="58" width="96" height="136" rx="6"/>
                <path className="fan-plus" d="M346 106 V150 M324 128 H368"/>
            </g>
            <g className="fan-sheet" transform="rotate(-2 210 130)">
                <rect x="140" y="26" width="140" height="208" rx="6"/>
                <circle className="fan-portrait" cx="210" cy="78" r="30"/>
                <g className="fan-silhouette">
                    <circle cx="210" cy="70" r="10"/>
                    <path d="M190 102 q20 -24 40 0"/>
                </g>
                <rect className="fan-ink" x="160" y="126" width="100" height="6" rx="2"/>
                <rect className="fan-ink dim" x="160" y="142" width="84" height="5" rx="2"/>
                <rect className="fan-ink dim" x="160" y="156" width="92" height="5" rx="2"/>
                <path className="fan-pencil-line" pathLength="1" d="M160 180 q12 -6 24 0 t24 0 t24 0 t20 0"/>
            </g>
            <g className="fan-pencil">
                <path className="fan-pencil-body" d="M262 159 L322 99 L334 111 L274 171 Z"/>
                <path className="fan-pencil-tip" d="M262 159 L274 171 L254 179 Z"/>
            </g>
        </svg>
    );
}

const PORTRAITS = ['LEE_APOLLO_ADAMA', 'KARL_HELO_AGATHON', 'HELENA_CAIN'];

// a player's page: the portrait chosen from the unlocked ones, a title, a bio, the time zone and three achievements on
// show, one of them lit
function ProfileScene() {
    const [portrait, ...unlocked] = PORTRAITS.map(characterArt);
    const hexagon = 'M0 -18 L16 -9 L16 9 L0 18 L-16 9 L-16 -9 Z';
    return (
        <svg className="scene-profile" viewBox="0 0 400 260">
            <defs>
                <clipPath id="roadmap-portrait">
                    <rect x="44" y="44" width="92" height="108" rx="4"/>
                </clipPath>
            </defs>
            <rect className="profile-card" x="24" y="24" width="352" height="212" rx="6"/>

            <rect className="profile-portrait-frame" x="41" y="41" width="98" height="114" rx="6"/>
            {portrait && (
                <image href={portrait.url} x="44" y="44" width="92" height="108" clipPath="url(#roadmap-portrait)"
                       preserveAspectRatio="xMidYMid slice"/>
            )}
            {unlocked.map((art, index) => (
                <g key={index} transform={`translate(${44 + index * 34} 166)`}>
                    <rect className="profile-thumb" width="26" height="30" rx="3"/>
                    {art && <image href={art.url} width="26" height="30" preserveAspectRatio="xMidYMid slice" opacity="0.7"/>}
                </g>
            ))}
            <g transform="translate(112 166)">
                <rect className="profile-thumb locked" width="26" height="30" rx="3"/>
                <path className="profile-lock" d="M8 15 V11 a5 5 0 0 1 10 0 V15 M6 15 H20 V24 H6 Z"/>
            </g>

            <rect className="profile-ink" x="158" y="50" width="118" height="9" rx="3"/>
            <g className="profile-title">
                <rect x="158" y="68" width="120" height="20" rx="2"/>
                <text x="218" y="82" textAnchor="middle">Fleet veteran</text>
            </g>
            <rect className="profile-ink dim" x="158" y="104" width="190" height="5" rx="2"/>
            <rect className="profile-ink dim" x="158" y="116" width="172" height="5" rx="2"/>
            <rect className="profile-ink dim" x="158" y="128" width="120" height="5" rx="2"/>

            <g className="profile-clock" transform="translate(318 60)">
                <circle r="13"/>
                <path className="profile-hand" d="M0 0 V-8"/>
                <path className="profile-hand minute" d="M0 0 V-10"/>
                <text x="-4" y="32" textAnchor="middle">UTC+2</text>
            </g>

            {[194, 246, 298].map((x, index) => (
                <g key={x} className={index === 1 ? 'medal earned' : 'medal'} transform={`translate(${x} 190)`}>
                    <path className="medal-face" d={hexagon}/>
                    <path className="medal-glyph" d="M0 -8 L2.6 -2.6 L8 -2.6 L3.6 1 L5.4 7 L0 3.4 L-5.4 7 L-3.6 1 L-8 -2.6 L-2.6 -2.6 Z"/>
                </g>
            ))}
        </svg>
    );
}

function CheckIcon() {
    return (
        <svg className="waypoint-check" viewBox="0 0 24 24">
            <path d="M5 12.5l4.5 4.5L19 7.5"/>
        </svg>
    );
}
