// What a player's page says of what he chose for it: his statistics, the slots still locked, and the time where he is.
import type { Slots } from '../api/queries';
import { numbers, whole } from '../statistics/numbers';
import { summarize } from '../statistics/summary';
import { Achievement_VALUES, type Achievement, type ProfileStatistic, type Side, type Statistics } from '../wire/types';
import { achievementHow, achievementName, tierLabel } from './achievements';
import {
  gameFacts,
  headline,
  officeFigures,
  resultFigures,
  SECTORS,
  sectorTip,
  sideBars,
  spaceFigures,
  troubleFigures,
  type Figure,
  type Shown,
} from './statistics';

/** A statistic as the page shows it, by its name in the profile. Nothing was counted for one that isn't there. */
export type Fact = Pick<Figure, 'name' | 'value' | 'tip'>;

type FactOf = (shown: Shown) => Fact | undefined;

const figure =
  <K extends string>(figures: (shown: Shown) => Figure<K>[], key: K): FactOf =>
  (shown) =>
    figures(shown).find((one) => one.key === key);

const wins =
  (side: Side, name: string): FactOf =>
  (shown) => {
    const bar = sideBars(shown).find(({ key }) => key === side);
    return bar?.part ? { name, value: whole(bar.part), tip: bar.tip } : undefined;
  };

const sector =
  (key: string, name: string): FactOf =>
  (shown) => {
    const counted = SECTORS.find((one) => one.key === key)!;
    const n = counted.of(shown.own.games);
    return n > 0 ? { name, value: whole(n), tip: sectorTip(counted, shown.own.games, null, '', false) } : undefined;
  };

const gamesWon: FactOf = (shown) => {
  const { figure: won, words } = headline(shown);
  return won === '0' ? undefined : { name: 'Games won', value: won, tip: `Games won\n${won} ${words}` };
};

const FACTS: Record<ProfileStatistic, FactOf> = {
  GAMES_WON: gamesWon,
  WON_AS_HUMAN: wins('HUMAN', 'Won as a human'),
  WON_AS_CYLON: wins('CYLON', 'Won as a Cylon'),
  WON_AS_CYLON_LEADER: wins('CYLON_LEADER', 'Won as a Cylon Leader'),
  WON_AS_UNREVEALED_CYLON: figure(resultFigures, 'WON_UNREVEALED'),
  LONE_CYLON_GAMES: figure(resultFigures, 'LONE_CYLON'),
  WON_FROM_ZERO: figure(resultFigures, 'WON_FROM_ZERO'),
  LOST_TO_PERSONAL_GOALS: figure(resultFigures, 'LOST_ON_GOALS'),
  RAIDERS_DESTROYED: figure(spaceFigures, 'RAIDER'),
  HEAVY_RAIDERS_DESTROYED: figure(spaceFigures, 'HEAVY_RAIDER'),
  BASESTARS_DESTROYED: figure(spaceFigures, 'BASESTAR'),
  CENTURIONS_DESTROYED: figure(spaceFigures, 'CENTURION'),
  CIVILIAN_SHIPS_ESCORTED: figure(spaceFigures, 'CIVILIAN'),
  TIMES_SHOT_DOWN: figure(spaceFigures, 'SHOT_DOWN'),
  RAPTORS_LOST_SCOUTING: figure(spaceFigures, 'RAPTOR'),
  POPULATION_LOST_TO_JUMPS: figure(spaceFigures, 'POPULATION'),
  DIE_ROLLS: figure(spaceFigures, 'DIE'),
  LOCATIONS_ACTIVATED: sector('locations', 'Locations activated'),
  ABILITIES_USED: sector('abilities', 'Character abilities used'),
  SKILL_CARDS_PLAYED: sector('texts', 'Skill Cards played for text'),
  CARDS_INTO_SKILL_CHECKS: sector('checks', 'Cards into skill checks'),
  CRISIS_CARDS_DRAWN: figure(troubleFigures, 'CRISIS_CARDS'),
  BECAME_CYLON: figure(troubleFigures, 'BECAME_CYLON'),
  REVEALED_AS_CYLON: figure(troubleFigures, 'REVEALED'),
  TURNS_AS_HIDDEN_CYLON: figure(troubleFigures, 'HIDDEN'),
  PERSONAL_GOALS_REVEALED: figure(troubleFigures, 'PERSONAL_GOALS'),
  MOTIVE_CARDS_REVEALED: figure(troubleFigures, 'MOTIVE_CARDS'),
  SENT_TO_BRIG: figure(troubleFigures, 'BRIG'),
  SENT_TO_SICKBAY: figure(troubleFigures, 'SICKBAY'),
  TIMES_EXECUTED: figure(troubleFigures, 'EXECUTED'),
  TIMES_ELIMINATED: figure(troubleFigures, 'ELIMINATED'),
  TIMES_PRESIDENT: figure(officeFigures, 'PRESIDENT'),
  TIMES_ADMIRAL: figure(officeFigures, 'ADMIRAL'),
  TIMES_CAG: figure(officeFigures, 'CAG'),
  TIMES_MUTINEER: figure(officeFigures, 'MUTINEER'),
  QUORUM_CARDS_PLAYED: figure(officeFigures, 'QUORUM_CARDS'),
  MUTINY_CARDS_PLAYED: figure(officeFigures, 'MUTINY_CARDS'),
  EXECUTIVE_ORDERS_RECEIVED: figure(officeFigures, 'EXECUTIVE_ORDERS'),
  DISTANCE_TRAVELED: figure(gameFacts, 'distance'),
  BOTS_PLAYED_AGAINST: figure(gameFacts, 'bots'),
  VACANT_SEATS_FILLED: figure(gameFacts, 'filled'),
};

/** What each statistic comes to over all the games of a person, his practice games too. */
export function factsOf(statistics: Statistics): (statistic: ProfileStatistic) => Fact | undefined {
  const own = summarize(statistics, { objective: null, practice: true });
  const shown: Shown = { site: false, own, numbers: numbers(false, own.games.playedIn), average: null };
  return (statistic) => FACTS[statistic](shown);
}

/** An achievement's name, what it is for and the tier earned, a line each. */
export function achievementTip(achievement: Achievement, tier: number): string {
  return [achievementName(achievement), achievementHow(achievement), tierLabel(achievement, tier)].filter(Boolean).join('\n');
}

const ALL = Achievement_VALUES.length;

/** What opens the next slot for an achievement; none once all are open. */
export function nextAchievementSlot({ open, nextAt, have }: Slots): string | null {
  return nextAt === null ? null : [`Slot ${open + 1} is locked`, nextAt === ALL ? `It opens with all ${ALL} achievements.` : `It opens at ${nextAt} achievements.`, `You have ${have}.`].join('\n');
}

const ORDINALS = ['a', 'a second', 'a third'];

/** The same of the next statistic. */
export function nextStatistic({ open, nextAt, have }: Slots): { line: string; tip: string } | null {
  return nextAt === null ? null : { line: `Finish ${nextAt} games to show ${ORDINALS[open]} statistic`, tip: `Locked for now\nYou finished ${have} of the ${nextAt} games it takes.` };
}

/** How many of the open slots are filled, and when the next one opens. */
export function slotsLine(filled: number, { open, nextAt, have }: Slots, unit: string): string {
  const next = nextAt === null ? '' : ` ${open === 0 ? 'The first' : 'The next'} slot opens at ${nextAt} ${unit}, you have ${have}.`;
  return `${open === 0 ? 'No slot is open yet.' : `${filled} of ${open} ${open === 1 ? 'slot' : 'slots'} filled.`}${next}`;
}

const MINUTE = 60_000;

/** The time zone of this browser. */
export function viewersTimeZone(): string {
  return Intl.DateTimeFormat().resolvedOptions().timeZone;
}

/** "16:40 in Toronto, 6 h behind you", without the difference where there is no viewer to compare with. */
export function localTime(timeZone: string, now: number, viewer?: string): string {
  const city = timeZone.split('/').at(-1)!.replaceAll('_', ' ');
  try {
    const time = new Intl.DateTimeFormat('en-GB', { hour: '2-digit', minute: '2-digit', hourCycle: 'h23', timeZone }).format(now);
    return `${time} in ${city}${viewer ? `, ${difference(offset(timeZone, now) - offset(viewer, now))}` : ''}`;
  } catch {
    // a zone the server knows and this browser doesn't yet
    return city;
  }
}

function difference(minutes: number): string {
  if (minutes === 0) {
    return 'same time as you';
  }
  const hours = Math.floor(Math.abs(minutes) / 60);
  const rest = Math.abs(minutes) % 60;
  return `${[hours > 0 && `${hours}\u00a0h`, rest > 0 && `${rest}\u00a0min`].filter(Boolean).join(' ')} ${minutes > 0 ? 'ahead of' : 'behind'} you`;
}

/** How far a time zone's clocks are ahead of UTC, in minutes. */
function offset(timeZone: string, now: number): number {
  const parts = new Intl.DateTimeFormat('en-US', { timeZone, hourCycle: 'h23', year: 'numeric', month: 'numeric', day: 'numeric', hour: 'numeric', minute: 'numeric' }).formatToParts(now);
  const of = (type: Intl.DateTimeFormatPartTypes) => Number(parts.find((part) => part.type === type)?.value);
  return Date.UTC(of('year'), of('month') - 1, of('day'), of('hour'), of('minute')) / MINUTE - Math.floor(now / MINUTE);
}

/** Every time zone by its region, with the one he has already where this browser doesn't list it. */
export function timeZones(chosen: string | null): { region: string; zones: { id: string; name: string }[] }[] {
  const listed = Intl.supportedValuesOf('timeZone');
  const regions = new Map<string, { id: string; name: string }[]>();
  for (const id of chosen && !listed.includes(chosen) ? [chosen, ...listed] : listed) {
    const [region, ...place] = id.replaceAll('_', ' ').split('/');
    const [key, name] = place.length > 0 ? [region, place.join(', ')] : ['Other', region];
    regions.set(key, [...(regions.get(key) ?? []), { id, name }]);
  }
  return [...regions].map(([region, zones]) => ({ region, zones }));
}
