import { useEffect, useRef, useState, type ReactNode } from 'react';
import { constantLabel } from '../labels/describe';
import {
  checkFigures,
  checkResultBars,
  checkStrengths,
  comparison,
  condemnedFigures,
  dieColumns,
  eliminatedBars,
  fleetFigures,
  gameFacts,
  gameHalves,
  headline,
  humanWinBars,
  lengthColumns,
  locationShots,
  lossBars,
  objectiveFigures,
  objectiveShots,
  officeFigures,
  playedCharacters,
  playerCountBars,
  resultFigures,
  SECTORS,
  SITE_AVERAGE,
  sideBars,
  skillCardShots,
  skillCardUses,
  spaceFigures,
  startingTypes,
  STATIONS,
  titleTurnFigures,
  tokenRows,
  troubleFigures,
  type Shown,
  type Station,
} from '../labels/statistics';
import type { ObjectiveCard, Statistics } from '../wire/types';
import { Crew } from './Crew';
import { Dradis } from './Dradis';
import { AverageKey, Bars, Cells, ColorBars, Columns, Facts, Figures, HalfBars, Shots, Strength, Tokens } from './marks';
import { numbers } from './numbers';
import {
  FLEET_PICTURES,
  locationPicture,
  OBJECTIVE_PICTURES,
  objectivePicture,
  OFFICE_PICTURES,
  RESULT_PICTURES,
  skillCardPicture,
  SPACE_PICTURES,
  TROUBLE_PICTURES,
} from './pictures';
import { objectivesOf, summarize, type Choice, type Summary } from './summary';
import { Tips } from './Tips';
import { useNarrow } from './useNarrow';

export interface Filters extends Choice {
  perGame: boolean;
}

export const ALL_GAMES: Filters = { objective: null, practice: true, perGame: false };

interface FiltersProps {
  statistics: Statistics;
  filters: Filters;
  onChange: (filters: Filters) => void;
}

export function StatisticsFilters({ statistics, filters, onChange }: FiltersProps) {
  return (
    <div className="stats-filters">
      <span className="stats-select">
        <select aria-label="Objective" value={filters.objective ?? ''} onChange={({ target }) => onChange({ ...filters, objective: (target.value || null) as ObjectiveCard | null })}>
          <option value="">All objectives</option>
          {objectivesOf(statistics).map((objective) => (
            <option key={objective} value={objective}>
              {constantLabel('ObjectiveCard', objective)}
            </option>
          ))}
        </select>
      </span>
      <Switch name="Include practice games" on={filters.practice} onChange={(practice) => onChange({ ...filters, practice })} />
      <Switch name="Per game" on={filters.perGame} onChange={(perGame) => onChange({ ...filters, perGame })} />
    </div>
  );
}

function Switch({ name, on, onChange }: { name: string; on: boolean; onChange: (on: boolean) => void }) {
  return (
    <label className={on ? 'stats-switch on' : 'stats-switch'}>
      <input type="checkbox" checked={on} onChange={() => onChange(!on)} />
      {name}
      <span className="option-switch" aria-hidden />
    </label>
  );
}

interface PanelsProps {
  statistics: Statistics;
  // whose averages they are compared with, once loaded
  site: Statistics | undefined;
  // whether they are the site's own
  ofSite?: boolean;
  filters: Filters;
}

/** What the chosen games come to, and the parts of their play, one at a time. */
export function StatisticsPanels({ statistics, site, ofSite = false, filters }: PanelsProps) {
  const own = summarize(statistics, filters);
  // an objective's games on the site compare with all of its games, a person's with the site's of the same choice
  const others = site ? summarize(site, ofSite ? { ...filters, objective: null } : filters) : null;
  const average = others && others.games.playedIn > 0 ? others : null;
  const shown: Shown = { site: ofSite, own, numbers: numbers(filters.perGame, own.games.playedIn), average: ofSite ? null : average };
  const each = ofSite && filters.objective === null ? objectivesOf(statistics).map((objective) => summarize(statistics, { ...filters, objective })) : [];
  const narrow = useNarrow();
  const parts = stations(shown, narrow);
  const { station, open, panel } = useStation(STATIONS.map((one) => one.station).filter((one) => parts[one].length > 0));
  if (own.games.table.games === 0) {
    return (
      <Tips>
        <section className="panel cf" aria-label="Results">
          <p className="muted">No finished games here yet.</p>
          <Facts facts={gameFacts(shown)} />
        </section>
      </Tips>
    );
  }
  return (
    <Tips>
      <section className="panel cf stats-results" aria-label="Results">
        <Results shown={shown} />
        <Dradis shown={shown} average={average} each={each.filter(({ games }) => games.playedIn > 0)} station={station} onPick={open} />
        <PlayedGames shown={shown} />
      </section>
      {parts[station].length > 0 && (
        <section className="panel cf stats-play" aria-label="Play" ref={panel}>
          <div className="stats-stations" role="tablist">
            {STATIONS.filter((one) => parts[one.station].length > 0).map(({ station: one, name }) => (
              <button key={one} type="button" role="tab" className="link" aria-selected={one === station} onClick={() => open(one)}>
                {name}
              </button>
            ))}
          </div>
          {shown.average && <AverageKey name={SITE_AVERAGE} />}
          <div role="tabpanel" aria-label={STATIONS.find((one) => one.station === station)?.name}>
            <Comparisons shown={shown} average={average} station={station} />
            <div className={`stats-station ${station}`}>{parts[station]}</div>
          </div>
        </section>
      )}
    </Tips>
  );
}

// the first part of the play that shows, and how much of the window is below it where it would be out of sight
const FIRST: Station = 'ABOARD';
const LOW = 0.7;

function useStation(all: Station[]) {
  const [chosen, choose] = useState<Station>(FIRST);
  const [picks, setPicks] = useState(0);
  const panel = useRef<HTMLElement>(null);
  useEffect(() => {
    const top = panel.current?.getBoundingClientRect().top ?? 0;
    if (picks > 0 && top > window.innerHeight * LOW) {
      const smooth = !window.matchMedia?.('(prefers-reduced-motion: reduce)').matches;
      window.scrollBy({ top: top - window.innerHeight / 3, behavior: smooth ? 'smooth' : 'auto' });
    }
  }, [picks]);
  const open = (station: Station) => {
    choose(station);
    setPicks((count) => count + 1);
  };
  return { station: all.includes(chosen) ? chosen : (all[0] ?? FIRST), open, panel };
}

function Results({ shown }: { shown: Shown }) {
  const { figure, words } = headline(shown);
  const losses = lossBars(shown);
  return (
    <div>
      <p className="stats-headline">
        <b>{figure}</b> <span>{words}</span>
      </p>
      <Bars bars={sideBars(shown)} look="sides" />
      <Figures figures={resultFigures(shown)} picture={(key) => RESULT_PICTURES[key]} look="lines" />
      {losses.length > 0 && (
        <Part title="Why the humans lost">
          <Bars bars={losses} />
        </Part>
      )}
    </div>
  );
}

function PlayedGames({ shown }: { shown: Shown }) {
  return (
    <div>
      {shown.own.objective === null && <Shots shots={objectiveShots(shown)} picture={objectivePicture} look="four" />}
      <Part title="Length of the games">
        <Columns columns={lengthColumns(shown)} unit="turns" />
      </Part>
      <Part title="Won by the humans, by the Cylons at the start">
        <Bars bars={humanWinBars(shown)} look="sides" />
      </Part>
      <Part title="Won by the humans, by the number of players">
        <Bars bars={playerCountBars(shown)} look="sides" />
      </Part>
      <HalfBars bars={gameHalves(shown)} />
      <Facts facts={gameFacts(shown)} />
    </div>
  );
}

function Comparisons({ shown, average, station }: { shown: Shown; average: Summary | null; station: Station }) {
  return (
    <div className="stats-comparisons">
      {SECTORS.filter((sector) => sector.station === station).map((sector) => {
        const compared = comparison(sector, shown, average?.games ?? null);
        return (
          compared && (
            <p key={sector.key}>
              <b>{compared.figure}</b> {compared.words}
            </p>
          )
        );
      })}
    </div>
  );
}

function Part({ title, children }: { title: string; children: ReactNode }) {
  return (
    <section>
      <h3>{title}</h3>
      {children}
    </section>
  );
}

const TEN = 10;

/** What each part of the play has to show: nothing where nothing was counted. */
function stations(shown: Shown, narrow: boolean): Record<Station, ReactNode[]> {
  const uses = skillCardUses(shown);
  const results = checkResultBars(shown);
  const strengths = checkStrengths(shown);
  const cards = skillCardShots(shown);
  const space = spaceFigures(shown);
  const fleet = fleetFigures(shown);
  const rolls = dieColumns(shown);
  const locations = locationShots(shown);
  const checks = checkFigures(shown);
  const condemned = condemnedFigures(shown);
  const trouble = troubleFigures(shown);
  const objectives = objectiveFigures(shown);
  const eliminated = eliminatedBars(shown);
  const tokens = tokenRows(shown);
  const characters = playedCharacters(shown);
  const types = startingTypes(shown);
  const offices = officeFigures(shown);
  const titles = titleTurnFigures(shown);
  const parts = (...all: (false | ReactNode)[]) => all.filter(Boolean);
  return {
    CARDS: parts(
      (uses.length > 0 || results.length > 0 || strengths.length > 0) && (
        <div key="uses" className="stats-parts">
          {uses.length > 0 && (
            <Part title="What became of the cards">
              <ColorBars bars={uses} />
            </Part>
          )}
          {(results.length > 0 || strengths.length > 0) && (
            <Part title="Skill checks">
              <Bars bars={results} />
              {strengths.map((strength) => (
                <Strength key={strength.key} strength={strength} />
              ))}
            </Part>
          )}
        </div>
      ),
      cards.length > 0 && (
        <Part key="texts" title="Most played for the text">
          <Shots shots={cards} picture={skillCardPicture} limit={narrow ? 6 : TEN} look="five" />
        </Part>
      ),
    ),
    SPACE: parts(
      space.length > 0 && <Figures key="space" figures={space} picture={(key) => SPACE_PICTURES[key]} look="cards" />,
      fleet.length > 0 && (
        <Part key="fleet" title="What the fleet lost">
          <Figures figures={fleet} picture={(key) => FLEET_PICTURES[key]} look="cards" />
        </Part>
      ),
      rolls.length > 0 && (
        <Part key="rolls" title="Numbers rolled">
          <Columns columns={rolls} />
        </Part>
      ),
    ),
    ABOARD: parts(
      locations.length > 0 && (
        <Part key="locations" title="Locations activated">
          <Shots shots={locations} picture={locationPicture} limit={TEN} look={narrow ? 'list' : 'ten'} />
        </Part>
      ),
      checks.length > 0 && (
        <Part key="checks" title="Their skill checks passed">
          <Figures figures={checks} picture={locationPicture} look="row" />
        </Part>
      ),
      condemned.length > 0 && (
        <Part key="condemned" title="Hidden Cylons among the condemned">
          <Figures figures={condemned} picture={locationPicture} look="row" />
        </Part>
      ),
      trouble.length > 0 && (
        <Part key="trouble" title="Cylons and trouble">
          <Figures figures={trouble} picture={(key) => TROUBLE_PICTURES[key]} look="cards" />
        </Part>
      ),
      objectives.length > 0 && (
        <Part key="objectives" title="What only some objectives have">
          <Figures figures={objectives} picture={(key) => OBJECTIVE_PICTURES[key]} look="cards" />
        </Part>
      ),
      eliminated.length > 0 && (
        <Part key="eliminated" title="Sides of the eliminated at the Crossroads">
          <ColorBars bars={eliminated} />
        </Part>
      ),
      tokens.length > 0 && (
        <div key="tokens" className="stats-token-rows">
          <Tokens rows={tokens} />
        </div>
      ),
    ),
    CREW: parts(
      characters.length > 0 && <Crew key="characters" characters={characters} limit={narrow ? 8 : TEN} />,
      types.length > 0 && (
        <Part key="types" title="Chosen at the start">
          <Cells figures={types} />
        </Part>
      ),
      offices.length > 0 && (
        <Part key="offices" title="Titles and their cards">
          <Figures figures={offices} picture={(key) => OFFICE_PICTURES[key]} look="cards" />
        </Part>
      ),
      titles.length > 0 && (
        <Part key="titles" title="Turns with the titles">
          <Figures figures={titles} picture={(key) => OFFICE_PICTURES[key]} look="row" />
        </Part>
      ),
    ),
  };
}
