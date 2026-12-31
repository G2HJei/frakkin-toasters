import { useRef, useState } from 'react';
import { assetUrl } from '../art/assets';
import { characterArt, dieArt, shipArt, titleIcon } from '../art/images';
import { HostLink } from '../pages/HostButtons';

type Station = 'WEAPONS_CONTROL' | 'COMMAND' | 'FTL_CONTROL';

interface Move {
  name: string;
  offer: string;
  spot: { left: string; top: string; width: string };
  rolls: number[];
  /** the raiders it destroys, as indexes of RAIDERS */
  hits: number[];
  shots?: string;
  title: string;
  text: string;
}

const MOVES: Record<Station, Move> = {
  WEAPONS_CONTROL: {
    name: 'Weapons Control',
    offer: 'Attack a Cylon ship with Galactica',
    spot: { left: '18.2%', top: '7.2%', width: '11.1%' },
    rolls: [7],
    hits: [3],
    shots: 'M270 250L340 86M286 262L352 92',
    title: 'A 7. One raider fewer.',
    text: 'You chose once. The table rolled, read the attack table and took the raider off the board.',
  },
  COMMAND: {
    name: 'Command',
    offer: 'Send out two unmanned vipers',
    spot: { left: '18.2%', top: '44.8%', width: '11.1%' },
    rolls: [5, 8],
    hits: [2, 3],
    shots: 'M338 138L306 108M418 116L388 64',
    title: 'A 5 and an 8. Two raiders down.',
    text: 'You chose once. The table sent both vipers in, rolled for each and kept count of the raiders that are left.',
  },
  FTL_CONTROL: {
    name: 'FTL Control',
    offer: 'Jump now, and risk the population',
    spot: { left: '5.4%', top: '26%', width: '11.3%' },
    rolls: [8],
    hits: [],
    title: 'The fleet jumps. Nobody is left behind.',
    text: 'You chose once. The table checked the jump track, rolled for the population and cleared the space around you.',
  },
};
const STATIONS = Object.keys(MOVES) as Station[];

// left and top, in percent of the board
const RAIDERS = [
  [10, 12],
  [19, 5],
  [28, 11],
  [37, 4],
  [1, 22],
  [0, 34],
  [46, 10],
];
// An unmanned viper moves or attacks, not both (rule 11.1): the two that attack are in the raiders' space area already.
const VIPERS = [
  { at: [36, 20], attacking: [34, 18.5], turn: 45 },
  { at: [44, 18.5], attacking: [40.5, 15.5], turn: 55 },
  { at: [28, 90] },
  { at: [66, 90] },
];

export function YourMove() {
  const [chosen, setChosen] = useState<Station | null>(null);
  const heading = useRef<HTMLHeadingElement>(null);
  const move = chosen && MOVES[chosen];
  const jumped = chosen === 'FTL_CONTROL';
  // the button just clicked goes away, and the focus with it
  const choose = (station: Station | null) => {
    setChosen(station);
    heading.current?.focus({ preventScroll: true });
  };
  return (
    <section className="home-page home-move" aria-label="Your move">
      <div className="home-move-inner home-inner">
        <div className="panel move-panel">
          <p className="move-player">
            <img className="home-portrait" src={characterArt('WILLIAM_ADAMA')?.url} alt="William Adama" />
            <img className="move-title-icon" src={titleIcon('ADMIRAL')} alt="" />
            The Admiral
          </p>
          {move && (
            <div className="move-dice">
              {move.rolls.map((roll) => (
                <img key={roll} src={dieArt(roll)?.url} alt={`Rolled: ${roll}`} width={140} height={150} />
              ))}
            </div>
          )}
          <h1 ref={heading} tabIndex={-1} className={move ? 'move-result' : undefined}>
            {move ? move.title : 'It’s your move'}
          </h1>
          <p className="move-text">
            {move
              ? move.text
              : 'Battlestar Galactica: The Board Game, online and free, with every expansion. Seven raiders are closing in. Choose a station.'}
          </p>
          {move ? (
            <div className="move-actions">
              <HostLink />
              <button type="button" onClick={() => choose(null)}>
                Take it back
              </button>
            </div>
          ) : (
            <div className="move-offers">
              {STATIONS.map((station) => (
                <button key={station} type="button" onClick={() => choose(station)}>
                  <b>{MOVES[station].name}</b> <span>{MOVES[station].offer}</span>
                </button>
              ))}
            </div>
          )}
        </div>

        <div className={jumped ? 'move-board jumped' : 'move-board'}>
          <svg className="move-space" viewBox="0 0 940 700" aria-hidden="true">
            <ellipse cx="490" cy="380" rx="470" ry="300" opacity=".28" />
            <ellipse cx="490" cy="380" rx="360" ry="225" opacity=".2" />
            <path d="M490 90V210M490 560V680M30 150L250 270M950 150L730 270M30 610L250 490M950 610L730 490" opacity=".6" />
          </svg>
          <div className="move-galactica">
            <img src={assetUrl('Board/galactica')} alt="Galactica seen from above, with her stations" width={1659} height={753} />
            {STATIONS.map((station) => (
              <button
                key={station}
                type="button"
                className={station === chosen ? 'move-station chosen' : 'move-station'}
                aria-label={MOVES[station].name}
                style={MOVES[station].spot}
                disabled={chosen !== null}
                onClick={() => choose(station)}
              />
            ))}
          </div>
          {RAIDERS.map(([left, top], raider) => (
            <span
              key={raider}
              className={move?.hits.includes(raider) ? 'move-raider hit' : 'move-raider'}
              style={{ left: `${left}%`, top: `${top}%` }}
            >
              <img src={shipArt('RAIDER')?.url} alt="" />
            </span>
          ))}
          {VIPERS.map((viper, at) => {
            const attacking = chosen === 'COMMAND' && viper.attacking;
            const [left, top] = attacking || viper.at;
            return (
              <img
                key={at}
                className="move-viper"
                src={shipArt('VIPER')?.url}
                alt=""
                style={{ left: `${left}%`, top: `${top}%`, rotate: attacking ? `${viper.turn}deg` : undefined }}
              />
            );
          })}
          {move?.shots && (
            <svg className="move-shots" viewBox="0 0 940 700" aria-hidden="true">
              <path d={move.shots} />
            </svg>
          )}
        </div>
      </div>
      {jumped && <div className="move-flash" aria-hidden="true" />}
    </section>
  );
}
