import { useLayoutEffect, useMemo, useRef, useState, type ReactNode } from 'react';
import { ArtImg, ArtStrip } from '../../art/Art';
import { characterArt } from '../../art/images';
import { partArt, partIcon, Words } from '../../art/Words';
import { PassIcon } from '../../input/ArtSlot';
import { constantLabel, playerLabel } from '../../labels/describe';
import type { FactContext } from '../../labels/facts';
import { useGameStore } from '../../live/gameStore';
import { entryTargets, useFlash } from '../flash';
import { useTable } from '../tableContext';
import { logStory, type LogLine, type TurnStory } from './story';
import { useFollowBottom } from './useFollowBottom';
import { useStagger } from './useStagger';

export interface LogPanelProps {
  // the switch to the chat, over the panel's top right; a sandbox has no chat and shows its "Facts" switch there
  toggle?: ReactNode;
  // how many entries the viewer had seen at his last decision: a red line goes above the first one after them
  seenBefore?: number | null;
  // a click on the red line: all is seen
  onSeen?(): void;
}

export function LogPanel({ toggle, seenBefore = null, onSeen }: LogPanelProps = {}) {
  const table = useTable();
  const log = useGameStore((state) => state.log);
  const players = table.game?.players;
  const titles = table.game?.titles;
  // a player named in a line shows his portrait and his sheet on hover, and so does a title's holder (the story knows
  // the characters and the holders then; these are the holders now, for the lines before the first title changes)
  const words: FactContext = useMemo(() => {
    const playerOf = (character: string | null | undefined) => players?.find((player) => player.character === character)?.number ?? null;
    const holders: Record<string, string | null | undefined> = { PRESIDENT: titles?.president, ADMIRAL: titles?.admiral, CAG: titles?.cag };
    return {
      ...table,
      artOf: partArt,
      iconOf: partIcon,
      titleHolder: (title: string) => (holders[title] ? playerOf(holders[title]) : null),
    };
  }, [table, players, titles]);
  const story = useMemo(() => logStory(log, words), [log, words]);
  const { hidden, entering } = useStagger(log, story);
  const turns = useMemo(() => shownStory(story, hidden), [story, hidden]);
  // the first line of an entry the viewer hadn't seen at his last decision
  const firstUnseen = useMemo(() => {
    if (seenBefore === null || seenBefore >= log.length) {
      return null;
    }
    const index = new Map(log.map((entry, at) => [entry, at]));
    for (const turn of turns) {
      for (const step of turn.steps) {
        const line = step.lines.find((candidate) => (index.get(candidate.entry) ?? -1) >= seenBefore);
        if (line) {
          return line.key;
        }
      }
    }
    return null;
  }, [log, turns, seenBefore]);
  const { scrollRef, contentRef, following, unseen, onScroll, toBottom } = useFollowBottom(log);
  const [factsShown, setFactsShown] = useState(false);
  const withFacts = table.sandbox && factsShown;
  return (
    <section className="panel cf log" aria-label="log">
      {/* over the top right of the lines, which scroll behind it */}
      {table.sandbox ? (
        <button
          type="button"
          className={factsShown ? 'log-toggle cf on' : 'log-toggle cf'}
          aria-pressed={factsShown}
          title={factsShown ? 'Hide the facts under each line' : 'Show the facts under each line'}
          onClick={() => setFactsShown(!factsShown)}
        >
          Facts
        </button>
      ) : (
        toggle
      )}
      {/* the body scrolls, so the log can take whatever height its column leaves it */}
      <div className="log-body" ref={scrollRef} onScroll={onScroll}>
        <div ref={contentRef}>
          {turns.map((turn, index) => (
            // open once: a turn the user closes stays closed
            <details key={`${turn.turn}-${index}`} className="turn" open>
              <summary>
                {turn.turn === 0 ? 'Setup' : `Turn ${turn.turn}`}
                {turn.turn > 0 && turn.player !== null && (
                  <>
                    {' · '}
                    <span className="turn-player">{playerLabel(turn.player, turn.character)}</span>
                  </>
                )}
              </summary>
              {turn.steps.map((step, at) => (
                <div key={at} className="log-step">
                  {step.step && <h4 className="step-name">{constantLabel('GameStep', step.step)}</h4>}
                  <ol className="lines">
                    {step.lines.map((line) => (
                      <LineWithMark
                        key={line.key}
                        line={line}
                        withFacts={withFacts}
                        unseenFromHere={line.key === firstUnseen}
                        onSeen={onSeen}
                        entering={entering.has(line.key)}
                      />
                    ))}
                  </ol>
                </div>
              ))}
            </details>
          ))}
        </div>
      </div>
      {!following && (
        <button
          type="button"
          className={unseen ? 'log-to-bottom cf unseen' : 'log-to-bottom cf'}
          aria-label="Go to bottom"
          title={unseen ? 'New entries below' : 'Go to bottom'}
          onClick={toBottom}
        >
          <svg viewBox="0 0 24 24" aria-hidden="true">
            <path d="M12 5v14M6 13l6 6 6-6" />
          </svg>
        </button>
      )}
    </section>
  );
}

// What shows of the story: the lines still to come, and a step or a turn that has none of its lines yet.
function shownStory(turns: TurnStory[], hidden: ReadonlySet<string>): TurnStory[] {
  if (hidden.size === 0) {
    return turns;
  }
  return turns.flatMap((turn) => {
    const steps = turn.steps.flatMap((step) => {
      const lines = step.lines.filter((line) => !hidden.has(line.key));
      return lines.length === 0 && step.lines.length > 0 ? [] : [{ ...step, lines }];
    });
    return steps.length === 0 && turn.steps.length > 0 ? [] : [{ ...turn, steps }];
  });
}

function LineWithMark({ line, withFacts, unseenFromHere, onSeen, entering }: {
  line: LogLine;
  withFacts: boolean;
  unseenFromHere: boolean;
  onSeen?(): void;
  entering: boolean;
}) {
  return (
    <>
      {unseenFromHere && (
        <li className="last-seen" aria-label="new since your last move">
          <button type="button" className="link" title="Mark all as seen" onClick={() => onSeen?.()}>
            new since your last move
          </button>
        </li>
      )}
      <Line line={line} withFacts={withFacts} entering={entering} />
    </>
  );
}

// a line that came after the ones before it slides in, lit for a moment
const ENTER: Keyframe[] = [
  { opacity: 0, transform: 'translateY(6px)', backgroundColor: 'rgba(143, 208, 255, 0.18)' },
  { opacity: 1, transform: 'none', offset: 0.25 },
  { backgroundColor: 'rgba(143, 208, 255, 0)' },
];

function Line({ line, withFacts, entering }: { line: LogLine; withFacts: boolean; entering: boolean }) {
  const table = useTable();
  const flash = () => useFlash.getState().flash(entryTargets(line.entry, table.game));
  const token = line.character ? characterArt(line.character) : null;
  const ref = useRef<HTMLLIElement>(null);
  // once, as it comes: a turn closed and opened again shows it as it is
  const enters = useRef(entering);
  useLayoutEffect(() => {
    if (enters.current && typeof ref.current?.animate === 'function') {
      ref.current.animate(ENTER, { duration: 1200, easing: 'ease-out' });
    }
  }, []);
  return (
    <li ref={ref} className={line.actor !== null ? 'scope' : 'scope game'} onClick={flash}>
      {line.actor !== null && <span className="line-token">{token && <ArtImg art={token} />}</span>}
      <div className="line-body">
        {line.actor !== null && (
          <>
            <span className="actor">{line.namedAs ?? (line.namesUser ? (table.userName(line.actor) ?? `Player ${line.actor}`) : playerLabel(line.actor, line.character))}</span>{' '}
          </>
        )}
        {/* the server answered for him: it was his only answer, so it skipped ahead like a pass */}
        {line.automatic && (
          <span className="auto-icon" role="img" aria-label="automatic" title="The only answer, taken automatically">
            <PassIcon />
          </span>
        )}
        <span className="event">
          <Words parts={line.words} />
        </span>
        {line.source && ' '}
        {line.source && (
          <span className="source-tag">
            <Words parts={[line.source]} />
          </span>
        )}
        {/* his token leads the line already */}
        <ArtStrip refs={token ? line.art.filter((ref) => ref.key !== token.key) : line.art} />
        {withFacts && line.facts.length > 0 && (
          <ul className="facts">
            {line.facts.map((fact, index) => (
              <li key={index}>
                <Words parts={fact} />
              </li>
            ))}
          </ul>
        )}
      </div>
    </li>
  );
}
