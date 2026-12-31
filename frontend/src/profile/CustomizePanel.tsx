import { useEffect, useRef, type ReactNode } from 'react';
import { Link } from 'react-router';
import { useCustomize, type Customization, type Profile, type Slots } from '../api/queries';
import { AchievementTile } from '../achievements/AchievementTile';
import { ACHIEVEMENT_GROUPS, achievementName, isCharacterAchievement } from '../labels/achievements';
import { constantLabel } from '../labels/describe';
import { achievementTip, factsOf, slotsLine, timeZones, viewersTimeZone } from '../labels/profile';
import { Tips } from '../statistics/Tips';
import { ProfileStatistic_VALUES, type Character } from '../wire/types';
import type { Part } from './PersonnelFile';
import { Photo } from './Photo';

// the server's (ProfileCustomization.MAX_BIO_LENGTH)
const MAX_BIO = 64;

const PARTS: { part: Part; name: string }[] = [
  { part: 'portrait', name: 'Portrait' },
  { part: 'achievements', name: 'Achievements' },
  { part: 'statistics', name: 'Statistics' },
  { part: 'about', name: 'About you' },
];

interface Props {
  profile: Profile;
  // the file beside it shows it as he chooses, and everyone else once he saves
  chosen: Customization;
  part: Part;
  // how many times he asked for a part: each brings the panel into view
  asked: number;
  onChange(chosen: Customization): void;
  onPart(part: Part): void;
  onClose(): void;
}

export function CustomizePanel({ profile, chosen, part, asked, onChange, onPart, onClose }: Props) {
  const panel = useRef<HTMLElement>(null);
  const save = useCustomize(profile.id);
  useEffect(() => {
    panel.current?.scrollIntoView?.({ block: 'nearest' });
  }, [asked]);
  const change = (some: Partial<Customization>) => onChange({ ...chosen, ...some });
  return (
    <Tips>
      <section className="panel customize" aria-label="Customize" ref={panel}>
        <div className="stats-stations" role="tablist">
          {PARTS.map((one) => (
            <button key={one.part} type="button" role="tab" className="link" aria-selected={one.part === part} onClick={() => onPart(one.part)}>
              {one.name}
            </button>
          ))}
        </div>
        <div className="customize-part" role="tabpanel" aria-label={PARTS.find((one) => one.part === part)?.name}>
          {part === 'portrait' && <Portraits profile={profile} chosen={chosen.portrait} onChoose={(portrait) => change({ portrait })} />}
          {part === 'achievements' && <Achievements profile={profile} chosen={chosen} change={change} />}
          {part === 'statistics' && <Facts profile={profile} chosen={chosen} change={change} />}
          {part === 'about' && <About chosen={chosen} change={change} />}
        </div>
        <div className="actions">
          <button type="button" className="primary" disabled={save.isPending} onClick={() => save.mutate(chosen, { onSuccess: onClose })}>
            Save
          </button>
          <button type="button" disabled={save.isPending} onClick={onClose}>
            Cancel
          </button>
          {save.error && <span className="error">{save.error.message}</span>}
        </div>
      </section>
    </Tips>
  );
}

function Portraits({ profile: { name, achievements }, chosen, onChoose }: { profile: Profile; chosen: Character | null; onChoose(portrait: Character | null): void }) {
  const crew = achievements.flatMap(({ achievement, tier }) => (isCharacterAchievement(achievement) ? [{ character: achievement, open: tier > 0, name: constantLabel('Character', achievement) }] : []));
  crew.sort((one, other) => Number(other.open) - Number(one.open) || one.name.localeCompare(other.name));
  return (
    <>
      <p className="muted">Finish a game to unlock the portrait of the character you played.</p>
      <ul className="portraits">
        <li>
          <Portrait name="Your initial" pressed={chosen === null} onClick={() => onChoose(null)}>
            <Photo name={name} portrait={null} />
          </Portrait>
        </li>
        {crew.map(({ character, open, name: called }) => (
          <li key={character}>
            <Portrait name={called} pressed={chosen === character} locked={!open} onClick={() => onChoose(character)}>
              <Photo name={called} portrait={character} />
            </Portrait>
          </li>
        ))}
      </ul>
    </>
  );
}

function Portrait({ name, pressed, locked = false, onClick, children }: { name: string; pressed: boolean; locked?: boolean; onClick(): void; children: ReactNode }) {
  return (
    <button type="button" className="link" aria-label={name} aria-pressed={pressed} aria-disabled={locked} data-tip={locked ? `${name}\nLocked: finish a game with this character.` : name} onClick={locked ? undefined : onClick}>
      {children}
    </button>
  );
}

interface PartProps {
  profile: Profile;
  chosen: Customization;
  change(some: Partial<Customization>): void;
}

const NO_SLOTS: Slots = { open: 0, nextAt: null, have: 0 };

function Achievements({ profile: { achievements, unlocks }, chosen: { achievements: chosen }, change }: PartProps) {
  const slots = unlocks?.achievements ?? NO_SLOTS;
  const tiers = new Map(achievements.map(({ achievement, tier }) => [achievement, tier]));
  // the rank is on every page anyway
  const earned = ACHIEVEMENT_GROUPS.flatMap((group) => group.achievements).filter((achievement) => (tiers.get(achievement) ?? 0) > 0);
  return (
    <>
      <p className="muted">{slotsLine(chosen.length, slots, 'achievements')}</p>
      <ul className="choices">
        {earned.map((achievement) => (
          <li key={achievement}>
            <Choice of={achievement} chosen={chosen} slots={slots.open} tip={achievementTip(achievement, tiers.get(achievement)!)} onChoose={(next) => change({ achievements: next })}>
              <AchievementTile achievement={achievement} tier={tiers.get(achievement)!} />
              <span>{achievementName(achievement)}</span>
            </Choice>
          </li>
        ))}
      </ul>
    </>
  );
}

function Facts({ profile: { statistics, unlocks }, chosen: { statistics: chosen }, change }: PartProps) {
  const slots = unlocks?.statistics ?? NO_SLOTS;
  const fact = factsOf(statistics);
  return (
    <>
      <p className="muted">{slotsLine(chosen.length, slots, 'finished games')}</p>
      <ul className="choices">
        {ProfileStatistic_VALUES.flatMap((statistic) => {
          const one = fact(statistic);
          return one
            ? [
                <li key={statistic}>
                  <Choice of={statistic} chosen={chosen} slots={slots.open} tip={one.tip} onChoose={(next) => change({ statistics: next })}>
                    <span>{one.name}</span>
                    <b>{one.value}</b>
                  </Choice>
                </li>,
              ]
            : [];
        })}
      </ul>
    </>
  );
}

/** Chosen in the order they are clicked, as many as there are slots. */
function Choice<T>({ of, chosen, slots, tip, onChoose, children }: { of: T; chosen: T[]; slots: number; tip: string; onChoose(chosen: T[]): void; children: ReactNode }) {
  const place = chosen.indexOf(of);
  const full = place < 0 && chosen.length >= slots;
  const choose = () => onChoose(place < 0 ? [...chosen, of] : chosen.filter((one) => one !== of));
  return (
    <button type="button" className="link choice" aria-pressed={place >= 0} aria-disabled={full} data-tip={tip} onClick={full ? undefined : choose}>
      {children}
      {place >= 0 && <span className="choice-place">{place + 1}</span>}
    </button>
  );
}

function About({ chosen: { timeZone, bio }, change }: Omit<PartProps, 'profile'>) {
  const here = viewersTimeZone();
  return (
    <div className="customize-about">
      <label className="field">
        <span className="field-name">Bio</span>
        <input value={bio ?? ''} maxLength={MAX_BIO} placeholder="A few words about you" onChange={({ target }) => change({ bio: target.value || null })} />
        <span className="muted small">{`${MAX_BIO - (bio?.length ?? 0)} left`}</span>
      </label>
      <label className="field">
        <span className="field-name">Time zone</span>
        <select value={timeZone ?? ''} onChange={({ target }) => change({ timeZone: target.value || null })}>
          <option value="">Not shown</option>
          {timeZones(timeZone).map(({ region, zones }) => (
            <optgroup key={region} label={region}>
              {zones.map(({ id, name }) => (
                <option key={id} value={id}>
                  {name}
                </option>
              ))}
            </optgroup>
          ))}
        </select>
        {here && here !== timeZone && (
          <button type="button" className="link" onClick={() => change({ timeZone: here })}>
            Use this device's
          </button>
        )}
      </label>
      <p className="muted">It tells the others when you can play: your local time, and how far it is from theirs.</p>
      <p>
        <Link to="/settings">Change your name</Link>
      </p>
    </div>
  );
}
