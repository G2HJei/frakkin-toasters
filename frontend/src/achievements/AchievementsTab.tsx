import { useState } from 'react';
import type { Standing } from '../api/queries';
import { rankPinArt } from '../art/images';
import {
  ACHIEVEMENT_GROUPS,
  achievementHow,
  achievementName,
  dateLabel,
  isCharacterAchievement,
  progressLabel,
  RANKS,
  tierLabel,
  TIERS,
} from '../labels/achievements';
import { constantLabel } from '../labels/describe';
import { achievementTiers } from '../wire/schema';
import { AchievementTile } from './AchievementTile';

/**
 * @param standings every achievement on the user's own page, only the unlocked ones on someone else's, which shows no
 *                  progress
 */
export function AchievementsTab({ standings, mine }: { standings: Standing[]; mine: boolean }) {
  const [chosen, choose] = useState(ACHIEVEMENT_GROUPS[0].name);
  if (standings.length === 0) {
    return <p className="muted">No achievements yet.</p>;
  }
  const of = new Map(standings.map((standing) => [standing.achievement, standing]));
  const groups = ACHIEVEMENT_GROUPS.map((group) => ({ ...group, standings: group.achievements.flatMap((achievement) => of.get(achievement) ?? []) })).filter(
    (group) => group.standings.length > 0,
  );
  const open = groups.find((group) => group.name === chosen) ?? groups[0];
  const ranks = of.get('CHAIN_OF_COMMAND');
  return (
    <>
      {mine && standings.some(isDue) && <p className="muted">Your earlier games count too: what they unlock comes with the next game you finish.</p>}
      <div className="achievements">
        {ranks && <Rank standing={ranks} mine={mine} />}
        {open && (
          <section className="panel cf" aria-label="Achievements">
            <div className="achievements-head">
              <div className="stats-stations" role="tablist">
                {groups.map(({ name }) => (
                  <button key={name} type="button" role="tab" className="link" aria-selected={name === open.name} onClick={() => choose(name)}>
                    {name}
                  </button>
                ))}
              </div>
              <span className="achievements-count">
                {open.standings.filter(({ tier }) => tier > 0).length}
                {mine && ` of ${open.standings.length}`}
              </span>
            </div>
            <div role="tabpanel" aria-label={open.name}>
              {mine && open.how && <p className="muted">{open.how}</p>}
              <ul className="achievement-rows">
                {open.standings.map((standing) => (
                  <Row key={standing.achievement} standing={standing} mine={mine} />
                ))}
              </ul>
            </div>
          </section>
        )}
      </div>
    </>
  );
}

// what the count reached already, which only the end of a game awards
function isDue({ achievement, tier, count }: Standing): boolean {
  const needed = achievementTiers(achievement)[tier];
  return needed !== undefined && count >= needed;
}

function Rank({ standing: { tier, count }, mine }: { standing: Standing; mine: boolean }) {
  const needed = achievementTiers('CHAIN_OF_COMMAND');
  const rank = RANKS[tier - 1];
  const pin = rankPinArt(rank ?? RANKS[0]).url;
  return (
    <section className={rank ? 'panel cf rank' : 'panel cf rank locked'} aria-label="Rank">
      <div className="rank-now">
        <img src={pin} alt="" />
        <h2>{rank ?? 'No rank yet'}</h2>
      </div>
      {mine && tier < RANKS.length && (
        <>
          <p>{achievementHow('CHAIN_OF_COMMAND')}</p>
          {/* the first rank takes a single game, so there is nothing on the way to it */}
          {rank && <Progress count={count} needed={needed[tier]} label={`${Math.min(count, needed[tier])}/${needed[tier]}`} />}
        </>
      )}
      <ol className="ranks">
        {RANKS.map((name, index) => (
          <li key={name} className={index + 1 === tier ? 'reached now' : index < tier ? 'reached' : undefined}>
            <img src={rankPinArt(name).url} alt="" />
            {name}
            <span>{needed[index]}</span>
          </li>
        )).reverse()}
      </ol>
    </section>
  );
}

function Row({ standing: { achievement, tier, at, count }, mine }: { standing: Standing; mine: boolean }) {
  const tiers = achievementTiers(achievement);
  const needed = tiers[tier];
  const earned = tier > 0 ? [tierLabel(achievement, tier), at && dateLabel(at)].filter(Boolean).join(' · ') : null;
  const character = isCharacterAchievement(achievement);
  return (
    <li className={`${character ? 'crew' : ''} ${tier === 0 ? 'locked' : ''}`}>
      <AchievementTile achievement={achievement} tier={tier} wide />
      <div>
        <h3>{achievementName(achievement)}</h3>
        <p>{character ? constantLabel('Character', achievement) : achievementHow(achievement)}</p>
        {earned && <p className="earned">{earned}</p>}
        {/* a tier that takes a single one has nothing on the way to it */}
        {mine && needed > 1 && <Progress count={count} needed={needed} metal={tiers.length > 1 ? TIERS[tier] : undefined} label={progressLabel(Math.min(count, needed), needed, tier, tiers.length)} />}
      </div>
    </li>
  );
}

function Progress({ count, needed, metal = '', label }: { count: number; needed: number; metal?: string; label: string }) {
  return (
    <div className={`achievement-progress ${metal}`}>
      <span aria-hidden>
        <i style={{ width: `${Math.min(100, (100 * count) / needed)}%` }} />
      </span>
      {label}
    </div>
  );
}
