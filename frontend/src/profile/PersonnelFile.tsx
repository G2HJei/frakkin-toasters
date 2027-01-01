import type { CSSProperties, ReactNode } from 'react';
import { Link } from 'react-router';
import { useStatistics, type Customization, type Profile } from '../api/queries';
import { AchievementTile } from '../achievements/AchievementTile';
import { rankPinArt } from '../art/images';
import { achievementName, isCharacterAchievement, RANKS } from '../labels/achievements';
import { responseTime } from '../labels/clock';
import { achievementTip, factsOf, localTime, nextAchievementSlot, nextStatistic, viewersTimeZone } from '../labels/profile';
import { SITE_AVERAGE } from '../labels/statistics';
import { useNow } from '../pages/useNow';
import { Tips } from '../statistics/Tips';
import { Photo } from './Photo';

/** What of the file is chosen in one place of the panel beside it. */
export type Part = 'portrait' | 'achievements' | 'statistics' | 'about';

interface Props {
  profile: Profile;
  // what he is choosing right now, before it is saved
  chosen: Customization;
  // none on someone else's page, which shows neither what is empty nor what is locked
  onEdit?: (part: Part) => void;
  // whether his name leads to his page, for a file that isn't on it
  linked?: boolean;
}

export function PersonnelFile({ profile, chosen, onEdit, linked = false }: Props) {
  const { id, name, createdAt, averagePbemResponseSeconds: response, achievements } = profile;
  const now = useNow();
  const tiers = new Map(achievements.map(({ achievement, tier }) => [achievement, tier]));
  const rank = RANKS[(tiers.get('CHAIN_OF_COMMAND') ?? 0) - 1];
  const locked = !achievements.some(({ achievement, tier }) => tier > 0 && isCharacterAchievement(achievement));
  const photo = <Photo name={name} portrait={chosen.portrait} size="large" />;
  return (
    <Tips>
      <section className="file" aria-label="Personnel file">
        <div className="file-top">
          {onEdit ? (
            <Editable part="portrait" label="Choose your portrait" tip={locked ? 'Your portrait is locked\nFinish a game to unlock the one of the character you played.' : undefined} onEdit={onEdit}>
              {photo}
            </Editable>
          ) : (
            photo
          )}
          <div className={rank ? 'file-rank' : 'file-rank none'}>
            <img src={rankPinArt(rank ?? RANKS[0]).url} alt="" />
            {rank ?? 'No rank yet'}
          </div>
        </div>
        <h1>{linked ? <Link to={`/users/${id}`}>{name}</Link> : name}</h1>
        {chosen.bio ? <p className="file-bio">{chosen.bio}</p> : onEdit && <Add part="about" onEdit={onEdit}>Add a short bio</Add>}
        <dl>
          {(chosen.timeZone || onEdit) && (
            <>
              <dt>Time zone</dt>
              <dd>{chosen.timeZone ? localTime(chosen.timeZone, now, onEdit ? undefined : viewersTimeZone()) : onEdit && <Add part="about" onEdit={onEdit}>Add yours</Add>}</dd>
            </>
          )}
          <dt>Joined</dt>
          <dd>{new Date(createdAt).toLocaleDateString()}</dd>
          {response !== null && (
            <>
              <dt>Response time</dt>
              <dd data-tip={'Average response time\nHow long a play-by-email game waits each time it comes to them, over the last 10 they completed.'}>{responseTime(response * 1000)}</dd>
            </>
          )}
        </dl>
        <Commendations profile={profile} chosen={chosen} onEdit={onEdit} />
        <Record profile={profile} chosen={chosen} onEdit={onEdit} />
      </section>
    </Tips>
  );
}

function Commendations({ profile: { achievements, unlocks }, chosen, onEdit }: Props) {
  const tiers = new Map(achievements.map(({ achievement, tier }) => [achievement, tier]));
  const shown = chosen.achievements;
  if (shown.length === 0 && !onEdit) {
    return null;
  }
  const free = Math.max(0, (unlocks?.achievements.open ?? 0) - shown.length);
  const next = unlocks && nextAchievementSlot(unlocks.achievements);
  return (
    <>
      <div className="file-head">
        <h2>Commendations</h2>
      </div>
      <ul className="file-medals" aria-label="Commendations">
        {shown.map((achievement) => (
          <li key={achievement}>
            <Editable part="achievements" label={achievementName(achievement)} tip={achievementTip(achievement, tiers.get(achievement) ?? 1)} onEdit={onEdit}>
              <AchievementTile achievement={achievement} tier={tiers.get(achievement) ?? 1} lazy={false} />
            </Editable>
          </li>
        ))}
        {onEdit &&
          Array.from({ length: free }, (_, index) => (
            <li key={index}>
              <Editable part="achievements" label="Choose an achievement" tip={'This slot is open\nChoose an achievement to show here.'} onEdit={onEdit}>
                <Slot sign="free" />
              </Editable>
            </li>
          ))}
        {onEdit && next && (
          <li>
            <span role="img" aria-label="Locked slot" tabIndex={0} data-tip={next}>
              <Slot sign="locked" />
            </span>
          </li>
        )}
      </ul>
    </>
  );
}

function Record({ profile: { statistics, unlocks }, chosen, onEdit }: Props) {
  const site = useStatistics();
  const fact = factsOf(statistics, site.data);
  const shown = chosen.statistics.flatMap((statistic) => {
    const one = fact(statistic);
    return one ? [{ statistic, ...one }] : [];
  });
  if (shown.length === 0 && !onEdit) {
    return null;
  }
  // the bars share one scale, in times the average, with some room behind the longest
  const whole = 1.25 * Math.max(1, ...shown.map(({ times = 0 }) => times));
  const free = Math.max(0, (unlocks?.statistics.open ?? 0) - chosen.statistics.length);
  const next = unlocks && nextStatistic(unlocks.statistics);
  return (
    <>
      <div className="file-head">
        <h2>Record</h2>
        {shown.some(({ times }) => times !== undefined) && (
          <p className="file-key">
            <i />
            {SITE_AVERAGE}
          </p>
        )}
      </div>
      <ul className="file-record" aria-label="Record" style={{ '--usual': `${100 / whole}%` } as CSSProperties}>
        {shown.map(({ statistic, name, value, tip, times }) => (
          <li key={statistic} data-tip={tip}>
            <span>{name}</span>
            <b>{value}</b>
            {times !== undefined ? <i className="file-gauge" style={{ '--level': `${(100 * times) / whole}%` } as CSSProperties} aria-hidden /> : site.isPending && <i className="file-gauge waiting" aria-hidden />}
          </li>
        ))}
        {onEdit &&
          Array.from({ length: free }, (_, index) => (
            <li key={index}>
              <Add part="statistics" onEdit={onEdit}>
                Choose a statistic
              </Add>
            </li>
          ))}
        {onEdit && next && (
          <li className="locked" data-tip={next.tip}>
            <Padlock />
            <span>{next.line}</span>
          </li>
        )}
      </ul>
    </>
  );
}

function Slot({ sign }: { sign: 'free' | 'locked' }) {
  return (
    <span className={`achievement square slot ${sign}`}>
      <span>{sign === 'locked' ? <Padlock /> : <span aria-hidden>+</span>}</span>
    </span>
  );
}

function Padlock() {
  return (
    <svg className="padlock" viewBox="0 0 24 24" aria-hidden>
      <path d="M5 11h14v9H5zM8 11V7.5a4 4 0 0 1 8 0V11" />
    </svg>
  );
}

/** A part of the file, which opens the panel where he chooses it on his own page. */
function Editable({ part, label, tip, onEdit, children }: { part: Part; label: string; tip?: string; onEdit?: (part: Part) => void; children: ReactNode }) {
  return onEdit ? (
    <button type="button" className="link file-part" aria-label={label} data-tip={tip} onClick={() => onEdit(part)}>
      {children}
    </button>
  ) : (
    <span className="file-part" role="img" aria-label={label} tabIndex={tip ? 0 : undefined} data-tip={tip}>
      {children}
    </span>
  );
}

function Add({ part, onEdit, children }: { part: Part; onEdit: (part: Part) => void; children: ReactNode }) {
  return (
    <button type="button" className="link file-add" onClick={() => onEdit(part)}>
      {children}
    </button>
  );
}
