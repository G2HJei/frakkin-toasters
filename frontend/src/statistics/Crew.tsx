import { useState } from 'react';
import { characterArt } from '../art/images';
import type { PlayedCharacter } from '../labels/statistics';
import { Bars, useFirst, Usual } from './marks';

const share = (n: number, whole: number) => ({ width: `${(100 * n) / whole}%` });

export function Crew({ characters, limit }: { characters: PlayedCharacter[]; limit: number }) {
  const [chosen, choose] = useState<string | null>(null);
  const { first, more } = useFirst(characters, limit);
  const most = characters[0].n;
  const shown = characters.find(({ character }) => character === chosen) ?? characters[0];
  return (
    <div className="stats-crew">
      <ul>
        {first.map(({ character, name, n, won, usual, value, tip }) => (
          <li key={character}>
            <button type="button" className="link" aria-label={name} aria-pressed={character === shown.character} onClick={() => choose(character)} data-tip={tip}>
              <img src={characterArt(character)?.url} alt="" loading="lazy" />
              <b>{value}</b>
              <span>
                {won > 0 && <i style={share(won, most)} />}
                {won < n && <i className="rest" style={share(n - won, most)} />}
                <Usual n={usual} whole={most} />
              </span>
            </button>
          </li>
        ))}
      </ul>
      <div className="stats-crew-foot">
        {more}
        <p>
          <i /> won <i className="rest" /> lost or left
        </p>
      </div>
      <div className="stats-crewman">
        <div>
          <h4>{shown.name}</h4>
          <p>{shown.sentence}</p>
        </div>
        {shown.abilities.length > 0 && <Bars bars={shown.abilities} />}
      </div>
    </div>
  );
}
