import { useEffect, useState, type CSSProperties, type ReactNode } from 'react';
import { assetUrl } from '../art/assets';
import { reducedMotion } from '../table/motion';

const DIFFICULTY = 10;
const DEAL_MILLIS = 520;

interface Way {
  name: string;
  against: [title: string, text: string][];
  answers: [title: string, text: string][];
}

// the four cards against, then the four answers to them, each with its value
const AGAINST = [-3, -2, -2, -1];
const ANSWERS: [value: number, skill: string][] = [
  [6, 'leadership'],
  [5, 'tactics'],
  [4, 'engineering'],
  [3, 'politics'],
];
const VALUES = [...AGAINST, ...ANSWERS.map(([value]) => value)];

const WAYS: Way[] = [
  {
    name: 'Around a table',
    against: [
      ['One free evening', 'Everyone has to have it, on the same day, in the same room.'],
      ['Four boxes', 'Sort the decks of the game and its expansions. Afterwards, sort them back.'],
      ['Page 27', 'Stop the game, find the rule, argue about what it means.'],
      ['One short', 'Somebody cancels, and it is a different game or no game.'],
    ],
    answers: [
      ['In your own time', 'Live in one evening, or a move or two a day for weeks.'],
      ['Already set up', 'Open the page. Every expansion is sorted, shuffled and on the board.'],
      ['It knows the rules', 'The table applies every card, and links the page if you want to check.'],
      ['No empty chairs', 'A bot takes the seat, and plays it to the end.'],
    ],
  },
  {
    name: 'Vassal or Tabletop Simulator',
    against: [
      ['Everyone installs it', 'The program and the module first, on a computer that runs them.'],
      ['You are the rules', 'You get the pieces. Knowing what happens next is still your job.'],
      ['Wrong pile', 'One card dragged to the wrong place, and the game stops while you sort it out.'],
      ['Where were we?', 'Somebody has to save the game, and load it again for everyone else.'],
    ],
    answers: [
      ['It is a web page', 'On a computer, a tablet or a phone. No program to install, and none to buy.'],
      ['It knows the rules', 'The table deals, rolls and resolves every card. You only decide.'],
      ['Only legal moves', 'What you can do lights up. Nothing can land in the wrong pile.'],
      ['It keeps your place', 'Close the page at any time. The game and its log are there when you return.'],
    ],
  },
  {
    name: 'By forum',
    against: [
      ['Wait for the thread', 'A check that takes a minute at a table can take days of posts.'],
      ['Gone silent', 'One player stops posting, and everyone else waits.'],
      ['Find your place', 'Read back through the thread before you can make a move.'],
      ['Is it me?', 'Any new post could be the one that waits for you, so you read them all.'],
    ],
    answers: [
      ['Answer ahead', 'Choose your cards for a check early. It resolves once everyone is in.'],
      ['No empty chairs', 'Vote, and give the seat to someone who is watching, or to a bot.'],
      ['The whole board', 'Ships, hands and resources as they stand, and what you can do now.'],
      ['It calls you', 'An email or your phone tells you when the fleet is waiting for you.'],
    ],
  },
];

/** The cards are dealt one by one when the visitor asks for a check, not as he scrolls to them. */
export function GameNight() {
  const [way, setWay] = useState(WAYS[0]);
  const [dealt, setDealt] = useState(VALUES.length);
  useEffect(() => {
    if (dealt === VALUES.length) {
      return;
    }
    const timer = window.setTimeout(() => setDealt(dealt + 1), DEAL_MILLIS);
    return () => window.clearTimeout(timer);
  }, [dealt]);

  const check = (next: Way) => {
    setWay(next);
    setDealt(reducedMotion() ? VALUES.length : 0);
  };
  const total = VALUES.slice(0, dealt).reduce((sum, value) => sum + value, 0);
  const passed = total >= DIFFICULTY;
  const verdict = passed
    ? 'You pass.'
    : dealt <= AGAINST.length
      ? 'This is not going well.'
      : 'Frakkin Toasters plays its cards.';
  return (
    <section className="game-night" aria-labelledby="game-night">
      <div className="home-inner">
        <header className="home-head">
          <h2 id="game-night" className="home-title">
            Getting a game together is the hardest skill check in the box
          </h2>
          <div className="night-ways">
            <span id="night-ways">How do you play it now?</span>
            <div role="group" aria-labelledby="night-ways">
              {WAYS.map((one) => (
                <button key={one.name} type="button" aria-pressed={one === way} onClick={() => check(one)}>
                  {one.name}
                </button>
              ))}
            </div>
          </div>
        </header>
        <div className="night-check">
          <article className="night-crisis cf">
            <header>
              <b>{DIFFICULTY}</b>
              <h3>Game Night</h3>
            </header>
            <div className="night-picture">
              <i />
              <img src={assetUrl('Site/table')} alt="The table, ready to play" loading="lazy" />
            </div>
            <p className="night-flavor">“We really should play that again some time.”</p>
            <dl>
              <dt className="pass">Pass</dt>
              <dd>You play. Tonight, or over the next few weeks.</dd>
              <dt className="fail">Fail</dt>
              <dd>−1 morale, and the box goes back on the shelf.</dd>
            </dl>
          </article>
          <div className="night-cards">
            <div className="night-hands">
              <h3 className="con">{way.name}</h3>
              {way.against.map(([title, text], at) => (
                <NightCard key={at} at={at} side="con" skill={at === 0 ? 'treachery worst' : 'treachery'} value={AGAINST[at]} title={title} dealt={at < dealt}>
                  {text}
                </NightCard>
              ))}
              <h3 className="pro">On Frakkin Toasters</h3>
              {way.answers.map(([title, text], at) => (
                <NightCard
                  key={at}
                  at={at}
                  side="pro"
                  skill={ANSWERS[at][1]}
                  value={ANSWERS[at][0]}
                  title={title}
                  dealt={AGAINST.length + at < dealt}
                >
                  {text}
                </NightCard>
              ))}
            </div>
            <div className={`night-total ${passed ? 'passed' : total < 0 ? 'negative' : ''}`}>
              <b>{signed(total)}</b>
              <div>
                <p aria-live="polite">
                  Difficulty {DIFFICULTY}. {verdict}
                </p>
                <i style={{ '--level': `${Math.max(0, Math.min(1, total / DIFFICULTY)) * 100}%` } as CSSProperties} />
              </div>
              <button type="button" onClick={() => check(way)}>
                Check again
              </button>
            </div>
          </div>
        </div>
      </div>
    </section>
  );
}

interface NightCardProps {
  at: number;
  side: 'con' | 'pro';
  skill: string;
  value: number;
  title: string;
  dealt: boolean;
  children: ReactNode;
}

function NightCard({ at, side, skill, value, title, dealt, children }: NightCardProps) {
  return (
    <div className={`night-card ${side} ${skill}${dealt ? ' dealt' : ''}`} style={{ '--row': at + 2 } as CSSProperties}>
      <h4>
        <b>{signed(value)}</b> <span>{title}</span>
      </h4>
      <p>{children}</p>
    </div>
  );
}

function signed(value: number): string {
  return String(value).replace('-', '−');
}
