import { useEffect, useState, type CSSProperties } from 'react';
import { assetUrl } from '../art/assets';
import { cardArt, characterArt, deckBackArt, skillCardArt } from '../art/images';

const DAY_MILLIS = 4200;

interface Entry {
  weekday: string;
  character: string;
  who: string;
  where: string;
  text: string;
  head: string;
  note: string;
  picture: { url?: string; alt: string };
  /** as GAUGES */
  levels: number[];
  sky: 'blue' | 'red' | 'gold';
}

const GAUGES = [
  { name: 'Fuel', max: 8 },
  { name: 'Food', max: 8 },
  { name: 'Morale', max: 10 },
  { name: 'Population', max: 12 },
  { name: 'Distance', max: 8 },
];

const LOG: Entry[] = [
  {
    weekday: 'Mon',
    character: 'LAURA_ROSLIN',
    who: 'Laura Roslin, President',
    where: 'Lisbon, 20:30, kitchen table',
    text: 'Everyone happened to be online, so we got through three turns in the first hour. Nobody trusts Baltar. Nobody has a reason yet.',
    head: 'As fast as you are.',
    note: 'A game by email moves the moment the next player does.',
    picture: { url: assetUrl('Site/table-first-turn'), alt: 'The table on the first evening' },
    levels: [8, 8, 10, 12, 0],
    sky: 'blue',
  },
  {
    weekday: 'Tue',
    character: 'KARA_STARBUCK_THRACE',
    who: 'Kara “Starbuck” Thrace',
    where: 'Leeds, 08:10, on the bus',
    text: 'Launched from the Hangar Deck, shot down two raiders, and got off at my stop.',
    head: 'In your pocket.',
    note: 'The phone says when the fleet is waiting, and the whole table fits on it.',
    picture: { url: assetUrl('Site/table-phone'), alt: 'The table on a phone' },
    levels: [7, 8, 10, 12, 1],
    sky: 'blue',
  },
  {
    weekday: 'Wed',
    character: 'WILLIAM_ADAMA',
    who: 'William Adama, Admiral',
    where: 'Oslo, 13:05, lunch break',
    text: 'Water Sabotaged. We should have passed. There were two cards in there that nobody will admit to.',
    head: 'No chasing.',
    note: 'Everyone adds cards when they have a minute. The table shuffles, counts and says nothing about who.',
    picture: { url: cardArt('CrisisCard', 'WATER_SABOTAGED')?.url, alt: 'Water Sabotaged, a Crisis Card' },
    levels: [7, 6, 9, 12, 1],
    sky: 'blue',
  },
  {
    weekday: 'Thu',
    character: 'SHARON_BOOMER_VALERII',
    who: 'Sharon “Boomer” Valerii',
    where: 'Turin, 23:40, sofa',
    text: 'I read the log back to the first turn. It has to be Baltar. I have told everybody that it has to be Baltar.',
    head: 'It is all in the log.',
    note: 'Every move, check and discard since the start, for whoever wants to build a case.',
    picture: {
      url: skillCardArt({ type: 'INVESTIGATIVE_COMMITTEE', value: 3 })?.url,
      alt: 'Investigative Committee, a Skill Card',
    },
    levels: [6, 6, 8, 11, 3],
    sky: 'blue',
  },
  {
    weekday: 'Fri',
    character: 'GAIUS_BALTAR',
    who: 'Gaius Baltar',
    where: 'Lisbon, 18:00, still at work',
    text: 'I was away for two days and they put it to a vote. I would like it noted that I came back in time.',
    head: 'No dead games.',
    note: 'If a player disappears, the others can vote and give the seat to someone else, or to a bot.',
    picture: { url: deckBackArt('QUORUM')?.url, alt: 'A Quorum Card, face down' },
    levels: [6, 5, 8, 10, 3],
    sky: 'blue',
  },
  {
    weekday: 'Sat',
    character: 'SHARON_BOOMER_VALERII',
    who: 'Sharon “Boomer” Valerii',
    where: 'Turin, 10:15, breakfast',
    text: 'Distance four, so we all got a new Loyalty Card. I read mine twice. Then I made more coffee.',
    head: 'Only you can see it.',
    note: 'No one across the table to notice your face.',
    picture: { url: deckBackArt('LOYALTY')?.url, alt: 'A Loyalty Card, face down' },
    levels: [5, 5, 7, 9, 4],
    sky: 'blue',
  },
  {
    weekday: 'Sun',
    character: 'SHARON_BOOMER_VALERII',
    who: 'Sharon “Boomer” Valerii',
    where: 'Turin, 21:00, sofa',
    text: 'It was never Baltar. It was me. The Admiral is in the Brig now. Sorry, everyone. I am having a wonderful time.',
    head: 'Your moment, resolved at once.',
    note: 'Reveal when it hurts most, and play on for the other side.',
    picture: { url: cardArt('LoyaltyCard', 'CYLON_SEND_TO_BRIG')?.url, alt: 'You Are a Cylon, a Loyalty Card' },
    levels: [3, 4, 5, 7, 5],
    sky: 'red',
  },
  {
    weekday: 'Mon',
    character: 'KARA_STARBUCK_THRACE',
    who: 'Kara “Starbuck” Thrace',
    where: 'Leeds, 07:55, on the bus',
    text: 'One fuel, three morale, a basestar behind us and one Cylon still hiding. I nearly missed my stop.',
    head: 'It waits for you.',
    note: 'Close the page whenever you like. The game is where you left it.',
    picture: { url: cardArt('DestinationCard', 'CYLON_AMBUSH')?.url, alt: 'Cylon Ambush, a Destination Card' },
    levels: [1, 3, 3, 5, 8],
    sky: 'red',
  },
  {
    weekday: 'Tue',
    character: 'WILLIAM_ADAMA',
    who: 'William Adama, Admiral',
    where: 'Oslo, 19:20, home',
    text: 'Jumped. Kobol, with one fuel left. The other Cylon was the President all along. Baltar would like an apology in writing.',
    head: 'Again?',
    note: 'A rematch seats the same people at a new table.',
    picture: { url: cardArt('ObjectiveCard', 'KOBOL')?.url, alt: 'Kobol, the Objective Card' },
    levels: [1, 3, 2, 4, 8],
    sky: 'gold',
  },
];
const LAST = LOG.length - 1;

/** Nothing here starts by itself or follows the scrolling, which has to stay still: the visitor plays it. */
export function ShipsLog() {
  const [day, setDay] = useState(0);
  const [playing, setPlaying] = useState(false);
  useEffect(() => {
    if (!playing) {
      return;
    }
    const timer = window.setTimeout(() => {
      setDay(day + 1);
      setPlaying(day + 1 < LAST);
    }, DAY_MILLIS);
    return () => window.clearTimeout(timer);
  }, [playing, day]);

  const pick = (picked: number) => {
    setPlaying(false);
    setDay(picked);
  };
  const toggle = () => {
    setPlaying(!playing);
    if (!playing && day === LAST) {
      setDay(0);
    }
  };
  return (
    <section className={`home-page ships-log ${LOG[day].sky}`} aria-labelledby="ships-log">
      <div className="home-inner">
        <header className="home-head">
          <h2 id="ships-log" className="home-title">
            Five friends, four cities, nine days, two Cylons
          </h2>
          <div className="ships-log-lead">
            <p>That was one action. Here is how a whole game can go when nobody has a Saturday to spare.</p>
            <button type="button" onClick={toggle}>
              {playing ? 'Pause the log' : 'Play the log'}
            </button>
          </div>
        </header>
        <div className="ships-log-days" role="group" aria-label="Days of the game">
          {LOG.map(({ weekday }, at) => (
            <button key={at} type="button" className={at < day ? 'past' : undefined} aria-pressed={at === day} onClick={() => pick(at)}>
              <b>{at + 1}</b> {weekday}
            </button>
          ))}
        </div>
        <div className="panel ships-log-sheet">
          {/* every day takes the place of the longest, so the page below stays where it is as the log plays */}
          {LOG.map((entry, at) => (
            <article key={at} className="ships-log-entry" aria-label={`Day ${at + 1}`} aria-hidden={at !== day}>
              <div className="ships-log-text">
                <header>
                  <img className="home-portrait" src={characterArt(entry.character)?.url} alt="" />
                  <p>
                    <b>{entry.who}</b>
                    <span>{entry.where}</span>
                  </p>
                </header>
                <p className="ships-log-words">{entry.text}</p>
                <p className="ships-log-note">
                  <strong>{entry.head}</strong> {entry.note}
                </p>
              </div>
              <div className="ships-log-picture">
                <img src={entry.picture.url} alt={entry.picture.alt} loading="lazy" />
              </div>
            </article>
          ))}
        </div>
        <ul className="ships-log-gauges">
          {GAUGES.map(({ name, max }, at) => {
            const level = LOG[day].levels[at];
            const low = name !== 'Distance' && level <= max / 2;
            return (
              <li key={name} className={name === 'Distance' ? 'distance' : low ? 'low' : undefined}>
                <span>{name}</span>
                <span>{level}</span>
                <i style={{ '--level': `${(level / max) * 100}%` } as CSSProperties} />
              </li>
            );
          })}
        </ul>
      </div>
    </section>
  );
}
