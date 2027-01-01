// What a player's counts are called, in a finished game's results and over all his games, or the site's.

import type { Numbers } from '../statistics/numbers';
import { average, percent, whole } from '../statistics/numbers';
import { results, type Games, type Summary } from '../statistics/summary';
import { abilityCharacter, skillCardColor } from '../wire/schema';
import { SkillCardColor_VALUES, Title_VALUES, TraumaToken_VALUES, type Character, type Location, type ObjectiveCard, type Side, type SkillCardColor, type Title } from '../wire/types';
import { constantLabel, inSentence } from './describe';
import { CHARACTER_TYPES, versionLabel } from './gameOptions';

/** The counts of one kind of thing, by the constant of the enum that names it. */
export type Counts = Partial<Record<string, number>> | null | undefined;

export function total(counts: Counts): number {
  return Object.values(counts ?? {}).reduce<number>((sum, count) => sum + (count ?? 0), 0);
}

/** The most first: "3 Launch Scout, 1 Executive Order". */
export function breakdown(enumName: string, counts: Counts): string {
  return ranked(enumName, counts)
    .map(({ label, count }) => `${count} ${label}`)
    .join(', ');
}

export function ranked(enumName: string, counts: Counts): { constant: string; label: string; count: number }[] {
  return Object.entries(counts ?? {})
    .map(([constant, count]) => ({ constant, label: constantLabel(enumName, constant), count: count ?? 0 }))
    .filter(({ count }) => count > 0)
    .sort((a, b) => b.count - a.count || a.label.localeCompare(b.label));
}

/** What the page shows: a person's games or the site's, each figure by the page's `numbers`. */
export interface Shown {
  site: boolean;
  own: Summary;
  numbers: Numbers;
  // the site's games a person's compare with; none on the site's own page, or while there are none
  average: Summary | null;
}

/** What a figure tells of, for the same one of other games to compare with: `n` counted over `of`, and how the two are told. */
export interface Source {
  n: number;
  of: number;
  told(n: number, of: number): string;
}

/** A figure with its picture's name. Nothing was counted for one that isn't there. */
export interface Figure<K extends string = string> {
  key: K;
  name: string;
  value: string;
  detail?: string;
  // how much of it the detail is about, 0 to 1
  part?: number;
  // and how much on the site's average
  usual?: number;
  source?: Source;
  tip: string;
}

/** A bar of a chart, `part` of its `n` set off from the rest. */
export interface Bar {
  key: string;
  name: string;
  side?: keyof typeof SIDES;
  n: number;
  part?: number;
  // what the site's average comes to over as many games: of the `part` where it has one, or else of the `n`
  usual?: number;
  end: string;
  tip: string;
}

function plural(n: number, one: string, many = `${one}s`): string {
  return `${whole(n)} ${n === 1 ? one : many}`;
}

const lines = (...text: (string | false | undefined)[]) => text.filter(Boolean).join('\n');
// a game counts once for each of its players on the site
const each = (site: boolean) => (site ? 'per player in a game' : 'per game');
const inAll = ({ site, own }: Shown, n: number) => `${whole(n)} in all, ${average(n, own.games.playedIn)} ${each(site)}`;
const inGames = (n: number, games: number) => `${whole(n)} in all, ${average(n, games)} per game`;
const sum = (list: { count: number }[]) => list.reduce((all, { count }) => all + count, 0);

/** The site's average of a count a person's games have. */
interface Usual {
  // what it comes to over as many games as the person's
  n: number;
  line: string;
}

/** @param over what the count is divided by: the games, or what else it happens in */
function usualCount({ own, average: site }: Shown, count: (games: Games) => number, over = ({ playedIn }: Games) => playedIn): Usual | undefined {
  const all = site ? over(site.games) : 0;
  return site && all > 0 ? { n: (count(site.games) / all) * over(own.games), line: `${SITE_AVERAGE}: ${average(count(site.games), all)}` } : undefined;
}

/** The same of a part of something, told as its percentage. */
function usualShare(shown: Shown, part: (games: Games) => number, of: (games: Games) => number): Usual | undefined {
  const usual = usualCount(shown, part, of);
  return usual && shown.average ? { n: usual.n, line: `${SITE_AVERAGE}: ${percent(part(shown.average.games), of(shown.average.games))}` } : undefined;
}

/** Where a figure's own part would be on the site's average, 0 to 1. */
function usualPart(shown: Shown, part: (games: Games) => number, of: (games: Games) => number): Usual | undefined {
  const usual = usualShare(shown, part, of);
  return usual && { ...usual, n: usual.n / of(shown.own.games) };
}

interface Counted<K extends string> extends Omit<Figure<K>, 'value' | 'tip'> {
  n: number;
  note?: string;
}

/**
 * Counted in the games: added up, or per game.
 *
 * @param games the ones it was counted in, where it is the table's and not a player's
 */
function count<K extends string>(shown: Shown, { n, note, ...figure }: Counted<K>, games?: number): Figure<K>[] {
  return n === 0 ? [] : [{ ...figure, value: shown.numbers.count(n, games), source: { n, of: games ?? shown.own.games.playedIn, told: average }, tip: lines(figure.name, games === undefined ? inAll(shown, n) : inGames(n, games), note) }];
}

/** The games something is true of: how many, or their percentage. */
function games<K extends string>({ numbers }: Shown, { n, note, ...figure }: Counted<K>, of: number, unit = 'game'): Figure<K>[] {
  return n === 0 ? [] : [{ ...figure, value: numbers.share(n, of), source: { n, of, told: percent }, tip: lines(figure.name, `${plural(n, unit)}, ${percent(n, of)}`, note) }];
}

export function headline({ site, own, numbers }: Shown): { figure: string; words: string } {
  const { games: all, humanWins } = own.games.table;
  if (site) {
    return numbers.perGame
      ? { figure: percent(humanWins, all), words: `won by the humans and ${percent(all - humanWins, all)} by the Cylons, of ${plural(all, 'finished game')}` }
      : { figure: whole(all), words: `finished ${all === 1 ? 'game' : 'games'}, ${whole(humanWins)} won by the humans and ${whole(all - humanWins)} by the Cylons` };
  }
  const won = total(own.games.results.won);
  return numbers.perGame
    ? { figure: percent(won, all), words: `won of ${plural(all, 'finished game')}` }
    : { figure: whole(won), words: `won and ${whole(all - won)} lost, of ${plural(all, 'finished game')}` };
}

const SIDES = { HUMAN: 'Human', CYLON: 'Cylon', CYLON_LEADER: 'Cylon Leader' } as const;

function wonOf(numbers: Numbers, won: number, of: number): string {
  return numbers.perGame ? `${percent(won, of)} won` : `${whole(won)} of ${whole(of)}`;
}

/** The games by the side a player was on at their end, and how many of those that side won. */
export function sideBars(shown: Shown): Bar[] {
  const { own, numbers } = shown;
  return Object.entries(SIDES).flatMap(([key, name]) => {
    const side = key as keyof typeof SIDES;
    const won = (games: Games) => games.results.won?.[side] ?? 0;
    const played = (games: Games) => won(games) + (games.results.lost?.[side] ?? 0);
    const wins = won(own.games);
    const n = played(own.games);
    const usual = usualShare(shown, won, played);
    const tip = lines(`${name} at the end`, `${plural(n, 'game')}, ${percent(n, results(own))}`, `${whole(wins)} won, ${whole(n - wins)} lost`, wonUsually(usual));
    return n === 0 ? [] : [{ key, name, side, n, part: wins, usual: usual?.n, end: wonOf(numbers, wins, n), tip }];
  });
}

const wonUsually = (usual: Usual | undefined) => usual && `${usual.line} won`;

export type ResultFigure = 'LONE_CYLON' | 'WON_UNREVEALED' | 'WON_FROM_ZERO' | 'LOST_ON_GOALS';

export function resultFigures(shown: Shown): Figure<ResultFigure>[] {
  const { site, own } = shown;
  const { table, results: seats } = own.games;
  // at the site's tables, or the games the player won and lost himself
  const { comebacks, lostOnGoals } = site ? table : seats;
  const ended = site ? table.games : results(own);
  const loneCylon = usualPart(shown, (games) => games.table.loneCylonWins, (games) => games.table.loneCylonGames);
  return [
    ...games(
      shown,
      {
        key: 'LONE_CYLON',
        name: 'Lone Cylon games',
        n: table.loneCylonGames,
        detail: loneCylonDetail(shown),
        part: table.loneCylonWins / table.loneCylonGames,
        usual: loneCylon?.n,
        note: lines('Two “You Are a Cylon” cards were shuffled in at the start, and one was never dealt', loneCylon && `${loneCylon.line} won by the Cylon`),
      },
      table.games,
    ),
    ...games(shown, { key: 'WON_UNREVEALED', name: 'Won as an unrevealed Cylon', n: seats.wonUnrevealed }, results(own)),
    ...games(shown, { key: 'WON_FROM_ZERO', name: 'Won from 0 of a resource', n: comebacks, note: 'The humans won after a resource had been at 0' }, ended),
    ...games(shown, { key: 'LOST_ON_GOALS', name: 'Lost to Personal Goals', n: lostOnGoals, note: 'The humans lost to the resources that unrevealed Personal Goals took at the end' }, ended),
  ];
}

function loneCylonDetail({ site, own, numbers }: Shown): string {
  const { loneCylonGames, loneCylonWins } = own.games.table;
  if (loneCylonWins === 0) {
    return 'none won by the Cylon';
  }
  const mine = own.games.results.loneCylonWins;
  const ownWins = site ? '' : mine === 0 ? ', none by this player' : `, ${whole(mine)} by this player`;
  return `${numbers.share(loneCylonWins, loneCylonGames)} won by the Cylon${ownWins}`;
}

export function objectiveShots(shown: Shown): Shot<ObjectiveCard>[] {
  const { own, numbers, average: site } = shown;
  const { games: all } = own.games.table;
  return ranked('ObjectiveCard', own.objectives).map(({ constant, label, count: n }) => {
    const objective = constant as ObjectiveCard;
    const usual = usualShare(shown, () => site?.objectives[objective] ?? 0, finished);
    return { key: objective, name: label, n, usual: usual?.n, value: numbers.share(n, all), tip: lines(label, `${plural(n, 'game')}, ${percent(n, all)}`, usual?.line) };
  });
}

const finished = ({ table }: Games) => table.games;

const CYLONS_AT_START = ['No Cylon', '1 Cylon', '2 Cylons'];

/** The games by how many Cylons they began with, and how many of those the humans won. */
export function humanWinBars(shown: Shown): Bar[] {
  return CYLONS_AT_START.flatMap((name, cylons) =>
    humanWins(
      shown,
      name,
      ({ table }) => table.cylonsAtStart?.[cylons] ?? 0,
      ({ table }) => table.humanWinsByCylonsAtStart?.[cylons] ?? 0,
      `${name} at the start`,
    ),
  );
}

/** The games by how many played, and how many of those the humans won. */
export function playerCountBars(shown: Shown): Bar[] {
  return Object.keys(shown.own.games.table.playerCounts ?? {}).flatMap((players) =>
    humanWins(
      shown,
      `${players} players`,
      ({ table }) => table.playerCounts?.[players] ?? 0,
      ({ table }) => table.humanWinsByPlayerCount?.[players] ?? 0,
    ),
  );
}

function humanWins(shown: Shown, name: string, played: (games: Games) => number, wins: (games: Games) => number, told = name): Bar[] {
  const { own, numbers } = shown;
  const n = played(own.games);
  const won = wins(own.games);
  const usual = usualShare(shown, wins, played);
  const tip = lines(told, `${plural(n, 'game')}, ${percent(n, own.games.table.games)}`, `The humans won ${whole(won)}`, wonUsually(usual));
  return n === 0 ? [] : [{ key: name, name, n, part: won, usual: usual?.n, end: wonOf(numbers, won, n), tip }];
}

/** Why the humans lost, the most frequent first. Each resource that ran out counts, so a game can have more than one. */
export function lossBars(shown: Shown): Bar[] {
  const { own, numbers } = shown;
  const { humansLostBy, ranOut } = own.games.table;
  const humansLost = ({ table }: Games) => table.games - table.humanWins;
  const lost = humansLost(own.games);
  const together = total(ranOut) > (humansLostBy?.RESOURCES_DEPLETED ?? 0) && 'More than one resource can run out in a game';
  return [
    ...ranked('Resource', ranOut).map(({ constant, label, count: n }) => ({ key: constant, name: `Out of ${inSentence(label)}`, n, of: ({ table }: Games) => (table.ranOut as Counts)?.[constant] ?? 0, note: together })),
    ...ranked('Ending', humansLostBy)
      .filter(({ constant }) => constant !== 'RESOURCES_DEPLETED')
      .map(({ constant, label, count: n }) => ({ key: constant, name: label, n, of: ({ table }: Games) => (table.humansLostBy as Counts)?.[constant] ?? 0, note: LOSS_NOTES[constant] })),
  ]
    .sort((a, b) => b.n - a.n)
    .map(({ note, of, ...bar }) => {
      const usual = usualShare(shown, of, humansLost);
      return { ...bar, usual: usual?.n, end: numbers.share(bar.n, lost), tip: lines(bar.name, `${plural(bar.n, 'game')}, ${percent(bar.n, lost)} of the ones the humans lost`, usual?.line, note) };
    });
}

const LOSS_NOTES: Partial<Record<string, string>> = {
  GALACTICA_BOARDED: 'Centurions took Galactica',
  NO_HUMAN_LEFT: 'The Trial left no human',
  NO_CHARACTER_LEFT: 'No character was left to replace the executed one',
  CYLON_HANDICAP: 'The humans only just made it, and a “You Are a Cylon” card was never dealt',
};

const CHECK_RESULTS = { PASS: 'Passed', PARTIAL_PASS: 'Partially passed', FAIL: 'Failed' } as const;

/** How the skill checks of the games ended, whoever began them. */
export function checkResultBars(shown: Shown): Bar[] {
  const { own, numbers } = shown;
  const checks = ({ table }: Games) => total(table.skillChecks);
  const all = checks(own.games);
  return Object.entries(CHECK_RESULTS).flatMap(([key, name]) => {
    const ended = ({ table }: Games) => table.skillChecks?.[key as keyof typeof CHECK_RESULTS] ?? 0;
    const n = ended(own.games);
    const usual = usualShare(shown, ended, checks);
    return n === 0 ? [] : [{ key, name, n, usual: usual?.n, end: numbers.share(n, all), tip: lines(`${name}: ${percent(n, all)} of the skill checks`, inGames(n, own.games.table.games), usual?.line) }];
  });
}

export interface Column {
  key: string;
  // what it stands at: the last turn of its five, or a number of the die
  at: number;
  n: number;
  // what the site's average comes to over as many
  usual?: number;
  value: string;
  tip: string;
}

const DIE = [1, 2, 3, 4, 5, 6, 7, 8];

/** How often each number was rolled, before anything changed it. */
export function dieColumns(shown: Shown): Column[] {
  const { own, numbers } = shown;
  const rolls = ({ play }: Games) => total(play.dieRolls);
  const all = rolls(own.games);
  return all === 0
    ? []
    : DIE.map((at) => {
        const rolled = ({ play }: Games) => play.dieRolls?.[at] ?? 0;
        const n = rolled(own.games);
        const usual = usualShare(shown, rolled, rolls);
        return { key: `${at}`, at, n, usual: usual?.n, value: numbers.share(n, all), tip: lines(`Rolled ${at}`, `${plural(n, 'time')}, ${percent(n, all)}`, usual?.line) };
      });
}

const pips = (dieRolls: Counts) => Object.entries(dieRolls ?? {}).reduce((all, [face, n]) => all + Number(face) * (n ?? 0), 0);

export function averageRoll(dieRolls: Counts): string {
  return average(pips(dieRolls), total(dieRolls));
}

export interface Dice {
  columns: Column[];
  // the average roll, and the site's
  roll: { value: string; n: number; usual?: number; tip: string };
  halves: Halves;
}

const HIGH = 5;

/** The faces the die showed, what they come to on average, and how the low ones and the high ones share them. */
export function dice(shown: Shown): Dice | null {
  const columns = dieColumns(shown);
  if (columns.length === 0) {
    return null;
  }
  const { own, numbers } = shown;
  const { dieRolls } = own.games.play;
  const all = total(dieRolls);
  const rolls = shown.average?.games.play.dieRolls;
  const usual = total(rolls) > 0 ? pips(rolls) / total(rolls) : undefined;
  const value = averageRoll(dieRolls);
  const high = columns.filter(({ at }) => at >= HIGH).reduce((n, column) => n + column.n, 0);
  const halves = [
    { name: `from 1 to ${HIGH - 1}`, n: all - high },
    { name: `from ${HIGH} to 8`, n: high },
  ];
  return {
    columns,
    roll: { value, n: pips(dieRolls) / all, usual, tip: lines('Average roll', `${value} over ${plural(all, 'roll')}`, 'An even die averages 4.5', usual !== undefined && `${SITE_AVERAGE}: ${averageRoll(rolls)}`) },
    halves: {
      key: 'halves',
      halves: halves.map((half) => ({ ...half, value: numbers.share(half.n, all) })),
      tip: halves.map(({ name, n }) => `${whole(n)} ${name}, ${percent(n, all)}`).join('\n'),
    },
  };
}

export function lengthColumns(shown: Shown): Column[] {
  const { own, numbers } = shown;
  const { games: all, lengths } = own.games.table;
  const ends = Object.keys(lengths ?? {}).map(Number);
  if (ends.length === 0) {
    return [];
  }
  const first = Math.min(...ends);
  return Array.from({ length: (Math.max(...ends) - first) / 5 + 1 }, (_, index) => {
    const at = first + index * 5;
    const n = lengths?.[at] ?? 0;
    const usual = usualShare(shown, ({ table }) => table.lengths?.[at] ?? 0, finished);
    return { key: `${at}`, at, n, usual: usual?.n, value: numbers.share(n, all), tip: lines(`${at - 4} to ${at} turns`, `${plural(n, 'game')}, ${percent(n, all)}`, usual?.line) };
  });
}

export interface Halves {
  key: string;
  halves: { name: string; n: number; value: string }[];
  tip: string;
}

export function gameHalves({ own, numbers }: Shown): Halves[] {
  const { live, table } = own.games;
  const halves = (key: string, ...kinds: [string, number][]): Halves => {
    const all = kinds.reduce((games, [, n]) => games + n, 0);
    const some = kinds.filter(([, n]) => n > 0);
    return {
      key,
      halves: some.map(([name, n]) => ({ name, n, value: numbers.share(n, all) })),
      tip: some.map(([name, n]) => `${whole(n)} ${name}, ${percent(n, all)}`).join('\n'),
    };
  };
  return [
    halves('pace', ['by email', table.games - live], ['live', live]),
    ...(own.practice > 0 ? [halves('kind', ['regular', own.regular], ['practice', own.practice])] : []),
  ];
}

export function gameFacts(shown: Shown): Figure[] {
  const { site, own } = shown;
  const { table, bots, left, seatsFilled } = own.games;
  const held = results(own) + left;
  const sandboxes: Figure = { key: 'sandboxes', name: 'Sandboxes created', value: whole(own.sandboxes), tip: 'Nothing else counts them' };
  return [
    ...count(shown, { key: 'distance', name: 'Distance traveled', n: table.distance }, table.games),
    ...count(shown, { key: 'bots', name: site ? 'Bots at the tables' : 'Bots played against', n: bots }, table.games),
    ...games(shown, { key: 'filled', name: 'Vacant seats filled', n: seatsFilled }, held),
    ...games(shown, { key: 'left', name: 'Left before the end', n: left }, held),
    ...(own.sandboxes > 0 ? [sandboxes] : []),
  ];
}

export type Station = 'CARDS' | 'SPACE' | 'ABOARD' | 'CREW';

export const STATIONS: { station: Station; name: string }[] = [
  { station: 'CARDS', name: 'Skill Cards' },
  { station: 'SPACE', name: 'In space' },
  { station: 'ABOARD', name: 'Aboard' },
  { station: 'CREW', name: 'Characters and titles' },
];

/** A part of the play, with the station that shows more of it. */
export interface Sector {
  key: string;
  name: string;
  station: Station;
  one: string;
  many: string;
  of(games: Games): number;
}

const cylonsDestroyed = ({ play }: Games) => total(play.cylonShipsDestroyed) + play.centurionsDestroyed;

export const SECTORS: Sector[] = [
  { key: 'checks', name: 'Skill checks', station: 'CARDS', one: 'card into or before a skill check', many: 'cards into and before skill checks', of: ({ play }) => total(play.cardsIntoChecks) + total(play.cardsBeforeChecks) },
  { key: 'texts', name: 'Card texts', station: 'CARDS', one: 'Skill Card played for its text', many: 'Skill Cards played for their text', of: ({ play }) => total(play.skillCardsPlayed) },
  { key: 'combat', name: 'Combat', station: 'SPACE', one: 'Cylon ship or centurion destroyed', many: 'Cylon ships and centurions destroyed', of: cylonsDestroyed },
  { key: 'escorts', name: 'Escorts', station: 'SPACE', one: 'civilian ship escorted', many: 'civilian ships escorted', of: ({ play }) => play.civilianShipsEscorted },
  { key: 'locations', name: 'Locations', station: 'ABOARD', one: 'location activated', many: 'locations activated', of: ({ play }) => total(play.locationsActivated) },
  {
    key: 'trouble',
    name: 'Trouble',
    station: 'ABOARD',
    one: 'time sent to the “Brig” or “Sickbay”, executed or eliminated',
    many: 'times sent to the “Brig” or “Sickbay”, executed or eliminated',
    of: ({ play }) => play.brigByVote + play.brigOtherwise + play.sentToSickbay + total(play.executions) + play.eliminated,
  },
  {
    key: 'titles',
    name: 'Titles',
    station: 'CREW',
    one: 'title gained, Quorum or Mutiny Card played',
    many: 'titles gained, Quorum and Mutiny Cards played',
    of: ({ play }) => total(play.titlesGained) + play.quorumCardsPlayed + play.mutinyCardsPlayed,
  },
  { key: 'abilities', name: 'Abilities', station: 'CREW', one: 'character ability used', many: 'character abilities used', of: ({ play }) => total(play.abilitiesUsed) },
];

export const SITE_AVERAGE = 'Frakkin Toasters average';
export const OBJECTIVES_AVERAGE = 'average of all objectives';

/** Whether a line of a tip is about the average, and not about what the tip is of. */
export function tellsAverage(line: string): boolean {
  return line.startsWith(SITE_AVERAGE) || line.startsWith(OBJECTIVES_AVERAGE);
}

const perGame = (sector: Sector, games: Games) => (games.playedIn > 0 ? sector.of(games) / games.playedIn : 0);

/** How much of a sector a game has, of what the average game has: 1 is the average. */
export function againstAverage(sector: Sector, own: Games, others: Games | null): number {
  const usual = others ? perGame(sector, others) : 0;
  return usual > 0 ? perGame(sector, own) / usual : 0;
}

export function sectorTip(sector: Sector, own: Games, others: Games | null, averageName: string, site: boolean): string {
  const n = sector.of(own);
  return lines(
    `${whole(n)} ${n === 1 ? sector.one : sector.many}`,
    `${average(n, own.playedIn)} ${each(site)}`,
    others !== null && `${averageName}: ${average(sector.of(others), others.playedIn)}`,
  );
}

const ALIKE = 0.05;

/** What a sector comes to in a sentence, whose figure is on its own; none where nothing was counted. */
export function comparison(sector: Sector, { site, own, numbers }: Shown, others: Games | null): { figure: string; words: string } | null {
  const n = sector.of(own.games);
  if (n === 0) {
    return null;
  }
  const mine = perGame(sector, own.games);
  const usual = others ? perGame(sector, others) : 0;
  const named = numbers.perGame ? `${sector.many} ${each(site)}` : `${n === 1 ? sector.one : sector.many}, ${average(n, own.games.playedIn)} ${each(site)}`;
  let against = '';
  if (!site && usual > 0) {
    against =
      Math.abs(mine / usual - 1) < ALIKE
        ? `, like the ${SITE_AVERAGE}`
        : `, ${percent(Math.abs(mine - usual), usual)} ${mine > usual ? 'above' : 'below'} the ${SITE_AVERAGE} of ${average(usual, 1)}`;
  }
  return { figure: numbers.count(n), words: named + against };
}

export interface Shot<K extends string = string> {
  key: K;
  name: string;
  n: number;
  // what the site's average comes to over as many games
  usual?: number;
  value: string;
  color?: SkillCardColor;
  tip: string;
}

export function locationShots(shown: Shown): Shot<Location>[] {
  const { play } = shown.own.games;
  return ranked('Location', play.locationsActivated).map(({ constant, label, count: n }) => {
    const passed = play.locationChecksPassed?.[constant as Location] ?? 0;
    const usual = usualCount(shown, (games) => games.play.locationsActivated?.[constant as Location] ?? 0);
    return {
      key: constant as Location,
      name: label,
      n,
      usual: usual?.n,
      value: shown.numbers.count(n),
      tip: lines(label, `activated: ${inAll(shown, n)}`, usual?.line, passed > 0 && `skill checks passed: ${whole(passed)}`),
    };
  });
}

export function skillCardShots(shown: Shown): Shot[] {
  const { play } = shown.own.games;
  return ranked('SkillCardType', play.skillCardsPlayed).map(({ constant, label, count: n }) => {
    const color = skillCardColor(constant) as SkillCardColor;
    const usual = usualCount(shown, (games) => (games.play.skillCardsPlayed as Counts)?.[constant] ?? 0);
    return { key: constant, name: label, n, usual: usual?.n, value: shown.numbers.count(n), color, tip: lines(`${label}, ${constantLabel('SkillCardColor', color)}`, `played for its text: ${inAll(shown, n)}`, usual?.line) };
  });
}

/** A whole made of parts, each of the color of its kind. */
export interface ColorBar {
  key: string;
  name: string;
  value: string;
  colors: { color: SkillCardColor | Side; name: string; n: number; share: string; tip: string }[];
}

/** What became of the Skill Cards, by color: each use is a whole of its own. */
export function skillCardUses(shown: Shown): ColorBar[] {
  const { play } = shown.own.games;
  const played: Partial<Record<string, number>> = {};
  for (const [type, n] of Object.entries(play.skillCardsPlayed ?? {})) {
    const color = skillCardColor(type) ?? '';
    played[color] = (played[color] ?? 0) + (n ?? 0);
  }
  const uses: [string, Counts][] = [
    ['Drawn', play.skillCardsDrawn],
    ['Played for the text', played],
    ['Before skill checks', play.cardsBeforeChecks],
    ['Into skill checks', play.cardsIntoChecks],
  ];
  return uses
    .filter(([, counts]) => total(counts) > 0)
    .map(([name, counts]) => {
      const all = total(counts);
      const colors = SkillCardColor_VALUES.flatMap((color) => {
        const n = counts?.[color] ?? 0;
        const label = constantLabel('SkillCardColor', color);
        return n === 0 ? [] : [{ color, name: label, n, share: percent(n, all), tip: lines(`${name}: ${label}, ${percent(n, all)}`, inAll(shown, n)) }];
      });
      return { key: name, name, value: shown.numbers.count(all), colors };
    });
}

export interface CheckStrength {
  key: 'PLAYERS' | 'DESTINY';
  // whose cards, where not only the player's are told
  whose?: string;
  hurt: number;
  helped: number;
  // how much of it hurts on the site's average, 0 to 1
  usual?: number;
  hurtBy: string;
  helpedBy: string;
  tip: string;
}

/** The strength the players' cards took from skill checks and gave them, and on the site the Destiny deck's. */
export function checkStrengths(shown: Shown): CheckStrength[] {
  const { play, site, table } = shown.own.games;
  const usual = usualPart(shown, (games) => games.play.strengthAgainstChecks, (games) => games.play.strengthForChecks + games.play.strengthAgainstChecks);
  const strength = (key: CheckStrength['key'], whose: string, helped: number, hurt: number, games?: number): CheckStrength[] => {
    const all = (n: number) => (games === undefined ? inAll(shown, n) : inGames(n, games));
    return hurt + helped === 0
      ? []
      : [
          {
            key,
            whose: shown.site ? whose : undefined,
            hurt,
            helped,
            usual: usual?.n,
            hurtBy: shown.numbers.count(hurt, games),
            helpedBy: shown.numbers.count(helped, games),
            tip: lines(shown.site && whose, helped > 0 && `Helped skill checks by ${all(helped)}`, hurt > 0 && `Hurt them by ${all(hurt)}`, usual && `${usual.line} of the strength hurts`),
          },
        ];
  };
  return [
    ...strength('PLAYERS', 'The cards of the players', play.strengthForChecks, play.strengthAgainstChecks),
    ...(shown.site ? strength('DESTINY', 'The Destiny deck', site.destinyForChecks, site.destinyAgainstChecks, table.games) : []),
  ];
}

export type SpaceFigure = 'RAIDER' | 'HEAVY_RAIDER' | 'BASESTAR' | 'CENTURION' | 'CIVILIAN' | 'SHOT_DOWN' | 'RAPTOR' | 'POPULATION' | 'DIE';

const DESTROYED = { RAIDER: 'Raiders destroyed', HEAVY_RAIDER: 'Heavy raiders destroyed', BASESTAR: 'Basestars destroyed' } as const;

export function spaceFigures(shown: Shown): Figure<SpaceFigure>[] {
  const { play } = shown.own.games;
  return [
    ...Object.entries(DESTROYED).flatMap(([ship, name]) => {
      const key = ship as keyof typeof DESTROYED;
      return count<SpaceFigure>(shown, { key, name, n: play.cylonShipsDestroyed?.[key] ?? 0 });
    }),
    ...count(shown, { key: 'CENTURION', name: 'Centurions destroyed', n: play.centurionsDestroyed }),
    ...count(shown, { key: 'CIVILIAN', name: 'Civilian ships escorted', n: play.civilianShipsEscorted }),
    ...count(shown, { key: 'SHOT_DOWN', name: 'Shot down while piloting', n: play.shotDown, note: 'The ship was damaged or destroyed with its pilot in it' }),
    ...count(shown, { key: 'RAPTOR', name: 'Raptors lost to Launch Scout', n: play.raptorsLostScouting }),
    ...count(shown, { key: 'POPULATION', name: 'Population lost to early jumps', n: play.populationLostToJumps, note: 'Jumps made from “FTL Control”' }),
    ...count(shown, {
      key: 'DIE',
      name: 'Die rolls',
      n: total(play.dieRolls),
      detail: play.rollsChanged > 0 ? `${shown.numbers.count(play.rollsChanged)} ${play.rollsChanged === 1 ? 'outcome' : 'outcomes'} changed` : undefined,
    }),
  ];
}

const FLEET_SHIPS = {
  CIVILIAN: 'Civilian ships lost',
  VIPER: 'Vipers lost',
  VIPER_MARK_VII: 'Vipers Mk VII lost',
  RAPTOR: 'Raptors lost',
  ASSAULT_RAPTOR: 'Assault raptors lost',
} as const;

export type FleetFigure = keyof typeof FLEET_SHIPS | 'VIPERS_DAMAGED' | 'LOCATIONS_DAMAGED' | 'JUMP_PREPARATION' | 'NUKES';

/** What the fleet lost, by nobody's doing in particular: only the site counts it. */
export function fleetFigures(shown: Shown): Figure<FleetFigure>[] {
  const { site, table } = shown.own.games;
  const lost = (key: FleetFigure, name: string, n: number) => count<FleetFigure>(shown, { key, name, n }, table.games);
  return shown.site
    ? [
        ...Object.entries(FLEET_SHIPS).flatMap(([ship, name]) => lost(ship as keyof typeof FLEET_SHIPS, name, site.shipsLost?.[ship as keyof typeof FLEET_SHIPS] ?? 0)),
        ...lost('VIPERS_DAMAGED', 'Vipers damaged', site.vipersDamaged),
        ...lost('LOCATIONS_DAMAGED', 'Locations damaged', site.locationsDamaged),
        ...lost('JUMP_PREPARATION', 'Jump preparation lost', site.jumpPreparationLost),
        ...lost('NUKES', 'Nukes used', site.nukesUsed),
      ]
    : [];
}

export type TroubleFigure = 'BECAME_CYLON' | 'REVEALED' | 'HIDDEN' | 'PERSONAL_GOALS' | 'MOTIVE_CARDS' | 'BRIG' | 'SICKBAY' | 'EXECUTED' | 'ELIMINATED' | 'CRISIS_CARDS';

export function troubleFigures(shown: Shown): Figure<TroubleFigure>[] {
  const { numbers, own } = shown;
  const { play } = own.games;
  const became = ranked('CylonOrigin', play.becameCylon);
  const revealed = ranked('Reveal', play.revealed);
  const executed = ranked('ExecutionMeans', play.executions);
  const turns = (n: number) => n > 0 && `${numbers.count(n)} ${n === 1 ? 'turn' : 'turns'} begun there`;
  const brig = [play.brigByVote > 0 && `${numbers.count(play.brigByVote)} by a vote`, turns(play.turnsStartedInBrig)].filter(Boolean).join(', ');
  return [
    ...count(shown, { key: 'BECAME_CYLON', name: 'Became a Cylon', n: sum(became), detail: kinds(numbers, became), note: every(became) }),
    ...count(shown, { key: 'REVEALED', name: 'Revealed as a Cylon', n: sum(revealed), detail: kinds(numbers, revealed), note: every(revealed) }),
    ...hidden(shown, sum(revealed)),
    ...count(shown, { key: 'PERSONAL_GOALS', name: 'Personal Goals revealed', n: play.personalGoalsRevealed }),
    ...count(shown, { key: 'MOTIVE_CARDS', name: 'Motive Cards revealed', n: play.motiveCardsRevealed, note: 'Before the end of the game, which reveals the others' }),
    ...count(shown, { key: 'BRIG', name: 'Sent to the “Brig”', n: play.brigByVote + play.brigOtherwise, detail: brig || undefined }),
    ...count(shown, { key: 'SICKBAY', name: 'Sent to “Sickbay”', n: play.sentToSickbay, detail: turns(play.turnsStartedInSickbay) || undefined }),
    ...count(shown, { key: 'EXECUTED', name: 'Executed', n: sum(executed), detail: kinds(numbers, executed, asNamed), note: every(executed, asNamed) }),
    // among what only the Ionian Nebula has on the site
    ...(shown.site ? [] : count(shown, { key: 'ELIMINATED', name: 'Eliminated at the Crossroads', n: play.eliminated } as const)),
    ...count(shown, { key: 'CRISIS_CARDS', name: 'Crisis Cards drawn', n: play.crisisCards }),
  ];
}

// Per game is per reveal here: a game without one tells nothing of how long a Cylon hides.
function hidden({ numbers, own }: Shown, reveals: number): Figure<TroubleFigure>[] {
  const { turnsHidden, revealTurns } = own.games.play;
  const turn = `turn ${average(revealTurns, reveals)}${reveals > 1 ? ' on average' : ''}`;
  return reveals === 0
    ? []
    : [
        {
          key: 'HIDDEN',
          name: 'Turns as a hidden Cylon',
          value: numbers.count(turnsHidden, reveals),
          source: { n: turnsHidden, of: reveals, told: average },
          detail: `revealed on ${turn}`,
          tip: lines('Turns as a hidden Cylon, until the reveal', `${whole(turnsHidden)} in all, ${average(turnsHidden, reveals)} per reveal`, `${plural(reveals, 'reveal')}, on ${turn}`),
        },
      ];
}

/** Whom the Trial eliminated, by their side: a person himself, and on the site everyone. */
export function eliminatedBars(shown: Shown): ColorBar[] {
  const { site, own, numbers } = shown;
  const eliminated = site ? own.games.site.eliminated : own.games.results.eliminated;
  const all = total(eliminated);
  const games = site ? own.objectives.IONIAN_NEBULA : undefined;
  const colors = Object.entries(SIDES).flatMap(([key, name]) => {
    const n = eliminated?.[key as Side] ?? 0;
    return n === 0 ? [] : [{ color: key as Side, name, n, share: percent(n, all), tip: lines(`${name}: ${percent(n, all)}`, games === undefined ? inAll(shown, n) : inGames(n, games)) }];
  });
  return all === 0 ? [] : [{ key: 'ELIMINATED', name: 'Eliminated as', value: numbers.count(all, games), colors }];
}

/** Of the players a passed skill check condemned, the Cylons nobody knew of: only the site counts them. */
export function condemnedFigures({ site, own, numbers }: Shown): Figure<Location>[] {
  const { condemned, condemnedCylons } = own.games.site;
  return site
    ? ranked('Location', condemned).map(({ constant, label, count: all }) => {
        const cylons = condemnedCylons?.[constant as Location] ?? 0;
        const tip = lines(label, `${whole(cylons)} of the ${plural(all, 'condemned player')} were hidden Cylons, ${percent(cylons, all)}`, 'Revealed Cylons and Cylon Leaders aren’t counted');
        return { key: constant as Location, name: label, value: numbers.share(cylons, all), detail: `of ${whole(all)}`, part: cylons / all, tip };
      })
    : [];
}

export type ObjectiveFigure = 'MISSIONS' | 'ELIMINATED' | 'SHIPS_PREPARED' | 'SHIPS_LOST' | 'OCCUPATION_FORCES';

/** What only the games of one objective have, per game of that objective: only the site counts it. */
export function objectiveFigures(shown: Shown): Figure<ObjectiveFigure>[] {
  if (!shown.site) {
    return [];
  }
  const { numbers, own } = shown;
  const { missions, eliminated, shipsPrepared, shipsLostOnNewCaprica, occupationForcesDestroyed } = own.games.site;
  const passed = missions?.PASSED ?? 0;
  const played = total(missions);
  const crossroads = own.objectives.IONIAN_NEBULA ?? 0;
  const newCaprica = own.objectives.NEW_CAPRICA ?? 0;
  return [
    ...(played === 0
      ? []
      : [{ key: 'MISSIONS' as const, name: 'Missions passed', value: numbers.share(passed, played), detail: `of ${whole(played)}`, part: passed / played, tip: lines('Missions passed', `${whole(passed)} of ${whole(played)}, ${percent(passed, played)}`) }]),
    ...count(shown, { key: 'ELIMINATED', name: 'Eliminated at the Crossroads', n: total(eliminated) }, crossroads),
    ...count(shown, { key: 'SHIPS_PREPARED', name: 'Civilian ships prepared', n: shipsPrepared }, newCaprica),
    ...count(shown, { key: 'SHIPS_LOST', name: 'Civilian ships lost on New Caprica', n: shipsLostOnNewCaprica, note: 'The ones Galactica left behind too' }, newCaprica),
    ...count(shown, { key: 'OCCUPATION_FORCES', name: 'Occupation forces destroyed', n: occupationForcesDestroyed }, newCaprica),
  ];
}

/** The skill checks of the locations' actions that passed, of the ones a player's activation began. */
export function checkFigures(shown: Shown): Figure<Location>[] {
  const { numbers, own } = shown;
  return ranked('Location', own.games.play.locationChecksPassed).map(({ constant, label, count: passed }) => {
    const location = constant as Location;
    const begun = ({ play }: Games) => play.locationsActivated?.[location] ?? play.locationChecksPassed?.[location] ?? 0;
    const checks = begun(own.games);
    const usual = usualPart(shown, ({ play }) => play.locationChecksPassed?.[location] ?? 0, begun);
    const tip = lines(label, `${whole(passed)} of ${plural(checks, 'skill check')} passed, ${percent(passed, checks)}`, usual?.line);
    return { key: location, name: label, value: numbers.share(passed, checks), detail: `of ${whole(checks)}`, part: passed / checks, usual: usual?.n, tip };
  });
}

const NAMED_KINDS = 2;
const asNamed = (label: string) => label.replace(/^(an?|the) /, '');

// the most frequent by name, the rest together
function kinds(numbers: Numbers, list: { label: string; count: number }[], named = inSentence): string {
  const first = list.length > NAMED_KINDS + 1 ? list.slice(0, NAMED_KINDS) : list;
  const rest = sum(list.slice(first.length));
  return [...first.map(({ label, count: n }) => `${numbers.count(n)} ${named(label)}`), ...(rest > 0 ? [`${numbers.count(rest)} otherwise`] : [])].join(', ');
}

const every = (list: { label: string; count: number }[], named = inSentence) => list.map(({ label, count: n }) => `${whole(n)} ${named(label)}`).join('\n');

export interface TokenRow {
  key: 'TRAUMA' | 'ALLIES';
  name: string;
  value: string;
  tokens: { token: string; label: string; value: string; tip: string }[];
}

/** The trauma tokens by their kind, and the allies by the token that was on them. */
export function tokenRows(shown: Shown): TokenRow[] {
  const { numbers, own } = shown;
  const { play } = own.games;
  const row = (key: TokenRow['key'], name: string, counts: Counts): TokenRow[] =>
    total(counts) === 0
      ? []
      : [
          {
            key,
            name,
            value: numbers.count(total(counts)),
            tokens: TraumaToken_VALUES.flatMap((token) => {
              const n = counts?.[token] ?? 0;
              const label = constantLabel('TraumaToken', token);
              return n === 0 ? [] : [{ token, label, value: numbers.count(n), tip: lines(`${name}: ${label.toLowerCase()}`, inAll(shown, n)) }];
            }),
          },
        ];
  return [...row('TRAUMA', 'Trauma tokens drawn', play.traumaDrawn), ...row('ALLIES', 'Allies met, by their token', play.allyTokens)];
}

export interface PlayedCharacter {
  character: Character;
  name: string;
  n: number;
  won: number;
  // how many of the `n` the site's average wins
  usual?: number;
  value: string;
  sentence: string;
  tip: string;
  abilities: Bar[];
}

export function playedCharacters(shown: Shown): PlayedCharacter[] {
  const { site, own, numbers } = shown;
  const { play, results: seats, playedIn } = own.games;
  const abilities = ranked('CharacterAbility', play.abilitiesUsed);
  return ranked('Character', play.characters).map(({ constant, label, count: n }) => {
    const character = constant as Character;
    const version = versionLabel(character);
    const name = version ? `${label}, ${inSentence(version)}` : label;
    const won = seats.wonWith?.[character] ?? 0;
    const times = ({ play: played }: Games) => played.characters?.[character] ?? 0;
    const usual = usualShare(shown, ({ results: ended }) => ended.wonWith?.[character] ?? 0, times);
    const often = site ? `${plural(n, 'time')}, by ${percent(n, playedIn)} of the players` : `in ${plural(n, 'game')}, ${percent(n, playedIn)}`;
    return {
      character,
      name,
      n,
      won,
      usual: usual?.n,
      value: numbers.share(n, playedIn),
      sentence: `Played ${often}. ${won === 0 ? 'Won none of them.' : `Won ${whole(won)} of them, ${percent(won, n)}.`}`,
      tip: lines(name, `played ${often}`, won > 0 && `won with in ${whole(won)}, ${percent(won, n)}`, wonUsually(usual)),
      abilities: abilities
        .filter((ability) => abilityCharacter(ability.constant) === character)
        .map(({ constant: ability, label: called, count: used }) => {
          const usually = usualCount(shown, (games) => (games.play.abilitiesUsed as Counts)?.[ability] ?? 0, times);
          return { key: ability, name: called, n: used, usual: usually?.n, end: numbers.count(used, n), tip: lines(called, `${inGames(used, n)} with this character`, usually?.line) };
        }),
    };
  });
}

export function startingTypes(shown: Shown): Figure[] {
  const { play, playedIn } = shown.own.games;
  return [...CHARACTER_TYPES]
    .sort((a, b) => (play.startingTypes?.[b] ?? 0) - (play.startingTypes?.[a] ?? 0))
    .flatMap((type) => games(shown, { key: type, name: constantLabel('CharacterType', type), n: play.startingTypes?.[type] ?? 0 }, playedIn, shown.site ? 'player' : 'game'));
}

/** The turns that began with the title held, and how many of those by a Cylon nobody knew of. */
export function titleTurnFigures(shown: Shown): Figure<Title>[] {
  const { play } = shown.own.games;
  const cylon = shown.site ? 'by a hidden Cylon' : 'as a hidden Cylon';
  return Title_VALUES.flatMap((title) => {
    const n = play.turnsWithTitle?.[title] ?? 0;
    const hiddenTurns = play.turnsWithTitleHidden?.[title] ?? 0;
    const usual = usualPart(shown, (games) => games.play.turnsWithTitleHidden?.[title] ?? 0, (games) => games.play.turnsWithTitle?.[title] ?? 0);
    const suspect = hiddenTurns > 0 && { detail: `${shown.numbers.share(hiddenTurns, n)} ${cylon}`, part: hiddenTurns / n, usual: usual?.n, note: lines(`${whole(hiddenTurns)} ${cylon}, ${percent(hiddenTurns, n)}`, usual?.line) };
    return count(shown, { key: title, name: constantLabel('Title', title), n, ...suspect });
  });
}

export type OfficeFigure = Title | 'QUORUM_CARDS' | 'MUTINY_CARDS' | 'MUTINEER' | 'EXECUTIVE_ORDERS';

export function officeFigures(shown: Shown): Figure<OfficeFigure>[] {
  const { numbers, own } = shown;
  const { play } = own.games;
  const lost = (n: number) => (n > 0 ? `lost title ${numbers.count(n)} ${n === 1 && !numbers.perGame ? 'time' : 'times'}` : undefined);
  const deck = (key: OfficeFigure, name: string, playedOf: (games: Games) => number, drawnOf: (games: Games) => number): Figure<OfficeFigure>[] => {
    const played = playedOf(own.games);
    const drawn = drawnOf(own.games);
    const usual = drawn > 0 ? usualPart(shown, playedOf, drawnOf) : undefined;
    return drawn + played === 0
      ? []
      : [
          {
            key,
            name,
            value: numbers.count(played),
            detail: `of ${numbers.count(drawn)} drawn`,
            part: drawn > 0 ? Math.min(1, played / drawn) : undefined,
            usual: usual && Math.min(1, usual.n),
            tip: lines(name, inAll(shown, played), `drawn: ${inAll(shown, drawn)}`, usual && `${usual.line} of the drawn ones`),
          },
        ];
  };
  return [
    ...Title_VALUES.flatMap((title) =>
      count(shown, { key: title, name: `Times ${inSentence(constantLabel('Title', title))}`, n: play.titlesGained?.[title] ?? 0, detail: lost(play.titlesLost?.[title] ?? 0), note: 'Times the title was gained, from the start of a game too' }),
    ),
    ...count(shown, { key: 'MUTINEER', name: 'Times the Mutineer', n: play.mutineer }),
    ...deck(
      'QUORUM_CARDS',
      'Quorum Cards played',
      (games) => games.play.quorumCardsPlayed,
      (games) => games.play.quorumCardsDrawn,
    ),
    ...deck(
      'MUTINY_CARDS',
      'Mutiny Cards played',
      (games) => games.play.mutinyCardsPlayed,
      (games) => games.play.mutinyCardsDrawn,
    ),
    ...count(shown, { key: 'EXECUTIVE_ORDERS', name: 'Executive Orders received', n: play.executiveOrders }),
  ];
}
