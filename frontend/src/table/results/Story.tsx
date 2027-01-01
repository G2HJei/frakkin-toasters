import { useMemo, useRef, type CSSProperties } from 'react';
import { assetUrl } from '../../art/assets';
import { ArtImg } from '../../art/Art';
import { Glyph, type GlyphName } from '../../art/Glyph';
import { cardArt, deckBackArt, jumpIconArt, shipArt, titleIconArt, tokenArt } from '../../art/images';
import { Words } from '../../art/Words';
import { constantLabel } from '../../labels/describe';
import { changeLabel, endingHeading, momentParts, RESOURCE_NAMES, titleChangeParts, turnsLabel } from '../../labels/results';
import { useMedia } from '../../useMedia';
import type { GameReport, Moment } from '../../wire/types';
import { axisOf, chaptersOf, leastWidths, titleTerms, type Chapter, type Told } from './chapters';
import { Portrait } from './Portrait';
import { ResourcesChart } from './ResourcesChart';
import { cylonsOf } from './seats';
import { useSize } from './useSize';
import { useWords } from './useWords';

// the same as in the styles, which lay out what these measure
const STACKED = '(max-width: 1100px), (max-height: 500px)';
const COMPACT = '(max-width: 1600px)';

const LEAST_WIDTH = 189;
const LEAST_COMPACT_WIDTH = 145;

const CHART_PAD = { left: 26, right: 96 };

/** Each chapter over its turns of the chart; under one another where the page is narrow. */
export function Story({ report }: { report: GameReport }) {
  const stacked = useMedia(STACKED);
  const compact = useMedia(COMPACT);
  const pane = useRef<HTMLDivElement>(null);
  const { width } = useSize(pane, { width: 1000, height: 600 });
  const chapters = useMemo(() => chaptersOf(report), [report]);
  const titles = useMemo(() => titleTerms(report.titles ?? []), [report]);
  const cylons = useMemo(() => cylonsOf(report), [report]);
  const resources = report.resources ?? [];
  const least = stacked ? 0 : compact ? LEAST_COMPACT_WIDTH : LEAST_WIDTH;
  const full = Math.max(width, least * chapters.length);
  const axis = resources.length < 2 ? null : axisOf(resources, chapters, full, CHART_PAD, leastWidths(chapters, full, least));
  return (
    <div className="results-story" ref={pane}>
      <div className="results-board" style={axis && !stacked ? { width: axis.width } : undefined}>
        <div className="results-chapters">
          {chapters.map((chapter, index) => (
            <ChapterColumn
              key={index}
              chapter={chapter}
              report={report}
              cylons={cylons}
              style={axis && !stacked ? { width: axis.edges[index + 1] - axis.edges[index] } : undefined}
            />
          ))}
        </div>
        {axis && <ResourcesChart resources={resources} axis={axis} pad={CHART_PAD} jumps={(report.story ?? []).filter(({ kind }) => kind === 'JUMPED')} titles={titles} distances={stacked} />}
      </div>
    </div>
  );
}

function ChapterColumn({ chapter, report, cylons, style }: { chapter: Chapter; report: GameReport; cylons: ReadonlySet<string | null>; style?: CSSProperties }) {
  const { jump, told, changes } = chapter;
  const reached = !jump && report.winner === 'HUMANS' ? (report.story ?? []).find(({ kind }) => kind === 'GAME_ENDED')?.objective : null;
  const name = jump ? constantLabel('DestinationCard', jump.destination) : reached ? constantLabel('ObjectiveCard', reached) : 'The end';
  // the fleet was still on its way when the game ended: nobody saw where to
  const art = jump ? cardArt('DestinationCard', jump.destination) : reached ? cardArt('ObjectiveCard', reached) : deckBackArt('DESTINATION');
  return (
    <section className={reached ? 'results-chapter reached' : 'results-chapter'} aria-label={name} style={style}>
      <header>
        {art && <ArtImg art={art} />}
        <div>
          <h3>{name}</h3>
          <p>{turnsLabel(chapter.from, chapter.to)}</p>
          <p>{reached ? endingHeading(report.winner) : `Distance ${jump ? (jump.distance ?? 0) : report.distance}`}</p>
        </div>
      </header>
      <p className="results-changes">
        {changes.map(({ resource, change }) => (
          <span key={resource}>
            <span className={`swatch ${resource}`} aria-hidden="true" />
            <b>{changeLabel(change)}</b> {RESOURCE_NAMES[resource].toLowerCase()}
          </span>
        ))}
      </p>
      {told.length > 0 && (
        <ol>
          {told.map((one, index) => (
            <ToldLine key={index} told={one} cylons={cylons} />
          ))}
        </ol>
      )}
    </section>
  );
}

function ToldLine({ told: { turn, moment, title }, cylons }: { told: Told; cylons: ReadonlySet<string | null> }) {
  const words = useWords();
  return (
    <li className={`moment ${moment ? (moment.kind?.toLowerCase() ?? '') : 'title_changed'}`}>
      <span className="moment-turn" title={`Turn ${turn}`}>
        {turn}
      </span>
      {moment?.character ? (
        <Portrait character={moment.character} cylon={cylons.has(moment.character)} />
      ) : (
        <span className="moment-icon">{moment ? <MomentIcon moment={moment} /> : <Picture url={title.title ? titleIconArt(title.title)?.url : undefined} />}</span>
      )}
      <span className="moment-words">
        <Words parts={moment ? momentParts(moment, words) : titleChangeParts(title, words)} />
      </span>
    </li>
  );
}

const MOMENT_GLYPHS: Partial<Record<string, GlyphName>> = { SLEEPER_AGENT_PHASE: 'SLEEPER', WORST_TURN: 'LOSS', GAME_ENDED: 'WINNER' };

function MomentIcon({ moment }: { moment: Moment }) {
  const glyph = moment.kind && MOMENT_GLYPHS[moment.kind];
  return glyph ? <Glyph name={glyph} /> : <Picture url={pictureOf(moment)} />;
}

// of a moment that is nobody's
function pictureOf(moment: Moment): string | undefined {
  switch (moment.kind) {
    case 'JUMPED':
      return jumpIconArt()?.url;
    case 'LEGENDARY_DISCOVERY':
      return cardArt('CrisisCard', 'LEGENDARY_DISCOVERY')?.url;
    case 'MISSION_COMPLETED':
      return cardArt('MissionCard', moment.mission)?.url;
    case 'CYLON_CIVIL_WAR':
      return tokenArt(moment.allegiance === 'HUMAN' ? 'REBEL_BASESTAR_HUMAN' : 'REBEL_BASESTAR_CYLON')?.url;
    case 'BASESTAR_DESTROYED':
      return shipArt('BASESTAR')?.url;
    case 'GALACTICA_BOARDED':
      return tokenArt('CENTURION')?.url;
    case 'PEGASUS_DESTROYED':
      return assetUrl('Board/pegasus');
    case 'LEFT_NEW_CAPRICA':
      return cardArt('ObjectiveCard', 'NEW_CAPRICA')?.url;
    default:
      return undefined;
  }
}

// the words name what it shows
function Picture({ url }: { url: string | undefined }) {
  return url ? <img src={url} alt="" draggable={false} /> : null;
}
