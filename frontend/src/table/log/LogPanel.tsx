import { Fragment, useLayoutEffect, useMemo, useRef, useState, type ReactNode } from 'react';
import { ArtImg, ArtStrip } from '../../art/Art';
import { characterArt } from '../../art/images';
import { Words } from '../../art/Words';
import { PassIcon } from '../../input/ArtSlot';
import { dateAndTime, timeOfDay } from '../../labels/clock';
import { constantLabel, playerLabel } from '../../labels/describe';
import { useChatStore } from '../../live/chatStore';
import { useGameStore } from '../../live/gameStore';
import type { ChatLine } from '../../wire/types';
import { ChatCompose, ChatLineItem } from '../chat/ChatPanel';
import { entryTargets, useFlash } from '../flash';
import { storyLines, usePlayback } from '../playback';
import { useTable } from '../tableContext';
import type { LogLine, TurnStory } from './story';
import { useFollowBottom } from './useFollowBottom';
import { placeChat, saidSince } from './withChat';

export interface LogPanelProps {
  // the switch to the chat, over the panel's top right; a sandbox has no chat and shows its "Facts" switch there
  toggle?: ReactNode;
  // how many entries the viewer had seen at his last decision: a red line goes above the first one after them
  seenBefore?: number | null;
  // a click on the red line: all is seen
  onSeen?(): void;
  // the chat in the log (the settings' "Chat": "In the log"), with its box under the lines
  chat?: LogChat;
}

export interface LogChat {
  writes: boolean;
  send(text: string): boolean;
  // his own messages are never new to him
  myId: string | undefined;
}

const NO_MESSAGES: ChatLine[] = [];

export function LogPanel({ toggle, seenBefore = null, onSeen, chat }: LogPanelProps = {}) {
  const table = useTable();
  const log = useGameStore((state) => state.log);
  const messages = useChatStore((state) => (chat ? state.messages : NO_MESSAGES));
  // the story as far as the table has played it (TablePlayback)
  const story = usePlayback((state) => state.story);
  const hidden = usePlayback((state) => state.hidden);
  const entering = usePlayback((state) => state.entering);
  const turns = useMemo(() => shownStory(story, hidden), [story, hidden]);
  // each message after the last line recorded before it, in the whole story: one after a line still to come shows
  // at the end until the line comes, below the lines that come before it
  const said = useMemo(() => {
    const { leading, after } = placeChat(storyLines(story), messages);
    const last = [...after]
      .filter(([key]) => hidden.has(key))
      .flatMap(([, waiting]) => waiting)
      .sort((a, b) => a.id - b.id);
    return { leading, after, last };
  }, [story, hidden, messages]);
  // the first line of an entry the viewer hadn't seen at his last decision, or the first message someone else said
  // since then
  const firstUnseen = useMemo(() => {
    if (seenBefore === null) {
      return null;
    }
    const index = new Map(log.map((entry, at) => [entry, at]));
    const seenAt = seenBefore > 0 ? log[seenBefore - 1]?.at : null;
    const isNew = (message: ChatLine) => saidSince(message, seenAt, chat?.myId);
    const shownLines = turns.flatMap((turn) => turn.steps.flatMap((step) => step.lines));
    for (const message of said.leading) {
      if (isNew(message)) {
        return saidKey(message);
      }
    }
    for (const line of shownLines) {
      if ((index.get(line.entry) ?? -1) >= seenBefore) {
        return line.key;
      }
      const next = (said.after.get(line.key) ?? []).find(isNew);
      if (next) {
        return saidKey(next);
      }
    }
    const waiting = said.last.find(isNew);
    return waiting ? saidKey(waiting) : null;
  }, [log, turns, seenBefore, said, chat?.myId]);
  const content = useMemo(() => [log, messages], [log, messages]);
  const { scrollRef, contentRef, following, unseen, onScroll, toBottom } = useFollowBottom(content);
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
          {said.leading.length > 0 && (
            <ol className="lines">
              <Said messages={said.leading} firstUnseen={firstUnseen} onSeen={onSeen} />
            </ol>
          )}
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
                  {step.step && (
                    <h4 className="step-name">
                      {constantLabel('GameStep', step.step)}
                      {step.at && (
                        <>
                          {' '}
                          <time className="step-time" dateTime={step.at} title={dateAndTime(step.at)}>
                            {timeOfDay(step.at)}
                          </time>
                        </>
                      )}
                    </h4>
                  )}
                  <ol className="lines">
                    {step.lines.map((line) => (
                      <Fragment key={line.key}>
                        <LineWithMark
                          line={line}
                          withFacts={withFacts}
                          unseenFromHere={line.key === firstUnseen}
                          onSeen={onSeen}
                          entering={line.key === entering}
                        />
                        <Said messages={said.after.get(line.key)} firstUnseen={firstUnseen} onSeen={onSeen} />
                      </Fragment>
                    ))}
                  </ol>
                </div>
              ))}
            </details>
          ))}
          {said.last.length > 0 && (
            <ol className="lines">
              <Said messages={said.last} firstUnseen={firstUnseen} onSeen={onSeen} />
            </ol>
          )}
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
      {chat && <ChatCompose writes={chat.writes} send={chat.send} />}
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
      {unseenFromHere && <LastSeen onSeen={onSeen} />}
      <Line line={line} withFacts={withFacts} entering={entering} />
    </>
  );
}

function LastSeen({ onSeen }: { onSeen?(): void }) {
  return (
    <li className="last-seen" aria-label="new since your last move">
      <button type="button" className="link" title="Mark all as seen" onClick={() => onSeen?.()}>
        new since your last move
      </button>
    </li>
  );
}

// the messages of the chat in the log at one place among its lines
function Said({ messages = [], firstUnseen, onSeen }: { messages?: ChatLine[]; firstUnseen: string | null; onSeen?(): void }) {
  return messages.map((message) => (
    <Fragment key={saidKey(message)}>
      {saidKey(message) === firstUnseen && <LastSeen onSeen={onSeen} />}
      <ChatLineItem line={message} />
    </Fragment>
  ));
}

function saidKey(message: ChatLine): string {
  return `said-${message.id}`;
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
