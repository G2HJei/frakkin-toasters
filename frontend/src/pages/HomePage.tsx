import {useState} from 'react';
import {Link} from 'react-router';
import {useMe} from '../api/queries';
import {assetUrl} from '../art/assets';
import {GameNight} from '../home/GameNight';
import {ShipsLog} from '../home/ShipsLog';
import {YourMove} from '../home/YourMove';
import {useHoldReload} from '../live/newBuild';
import {HostLink, PracticeLink} from './HostButtons';
import {usePageTitle} from './pageTitle';

const TRAILER_URL = 'https://www.youtube-nocookie.com/embed/8FTXibxVr8s?autoplay=1&rel=0';

// our own poster until the visitor plays it: the page asks nothing of YouTube before that (the privacy policy's "no
// tracking")
function Trailer() {
    const [playing, setPlaying] = useState(false);
    useHoldReload(playing);
    return (
        <section className="trailer" aria-label="the trailer">
            {playing ? (
                <div className="trailer-frame cf">
                    <iframe
                        src={TRAILER_URL}
                        title="Frakkin Toasters trailer"
                        allow="autoplay; encrypted-media; picture-in-picture; web-share"
                        allowFullScreen
                        referrerPolicy="strict-origin-when-cross-origin"
                    />
                </div>
            ) : (
                <button type="button" className="trailer-frame" onClick={() => setPlaying(true)}>
                    <img src={assetUrl('Site/trailer-poster')} alt="" loading="lazy"/>
                    <span className="trailer-label">Play the trailer</span>
                </button>
            )}
        </section>
    );
}

export function HomePage() {
    usePageTitle('Home');

    return (
        <main className="home">
            <div className="home-space">
                <div className="home-page">
                    <div className="home-welcome home-inner">
                        <Prophecy/>
                        <Trailer/>
                        <GetStarted/>
                    </div>
                </div>
                <YourMove/>
            </div>
            <ShipsLog/>
            <div className="home-page home-last">
                <GameNight/>
                <section className="home-seat home-inner" aria-labelledby="your-seat">
                    <div>
                        <h2 id="your-seat" className="home-title">Your seat is ready</h2>
                        <p>
                            Free, for three to seven players. Head for Kobol, Earth, the Ionian Nebula or New Caprica.
                        </p>
                    </div>
                    <div className="home-seat-buttons">
                        <HostLink/>
                        <PracticeLink/>
                    </div>
                </section>
            </div>
        </main>
    );
}

function Prophecy() {
    return (
        <figure className="quote">
            <img className="home-basestar" src={assetUrl('Board/basestar')} alt="" width={454} height={234}/>
            <blockquote>All of this has happened before, and all of this will happen again.</blockquote>
            <figcaption>The Book of Pythia</figcaption>
        </figure>
    );
}

function GetStarted() {
    const me = useMe();
    return (
        <section className="cta cf" aria-label="get started">
            <div className="cta-row">
                {me.data ? (
                    <>
                        <div>
                            <p className="cta-kicker">God has a plan for you, {me.data.name}</p>
                        </div>
                        <Link className="button primary cta-play" to="/play">
                            Play
                        </Link>
                    </>
                ) : (
                    <>
                        <div>
                            <p className="cta-kicker">Are you alive?</p>
                            <p className="cta-text"> Prove it. Register and take a seat. </p>
                        </div>
                        <div className="cta-buttons">
                            <Link className="button primary" to="/login">
                                Register
                            </Link>
                            <Link className="button" to="/login">
                                Log in
                            </Link>
                        </div>
                    </>
                )}
            </div>
        </section>
    );
}
