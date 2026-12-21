import { Fragment, useEffect, useMemo, useRef, useState, type ReactNode } from 'react';
import { ArtImg } from '../../art/Art';
import { characterArt } from '../../art/images';
import { dateAndTime, timeOfDay } from '../../labels/clock';
import { constantLabel, playerLabel } from '../../labels/describe';
import { seatChangeText } from '../../labels/seatChange';
import { isNewTo, useChatStore } from '../../live/chatStore';
import { useGameStore } from '../../live/gameStore';
import type { ChatLine } from '../../wire/types';
import { useFollowBottom } from '../log/useFollowBottom';
import { charactersSaid } from '../log/withChat';
import { NewMark } from '../NewMark';
import { useTable } from '../tableContext';

export const MAX_LENGTH = 500;

export interface ChatPanelProps {
  // over the lines: the table's switch to the log, the lobby's heading
  head: ReactNode;
  // whether the viewer writes: a player or an observer of the game; whoever only watches a finished game reads
  writes: boolean;
  // his own messages are never new to him
  myId: string | undefined;
  send(text: string): boolean;
  // the box takes the focus when the switch opened the chat, not where it shows from the start
  autoFocus?: boolean;
}

export function ChatPanel({ head, writes, myId, send, autoFocus = false }: ChatPanelProps) {
  const messages = useChatStore((state) => state.messages);
  const { scrollRef, contentRef, following, unseen, onScroll, toBottom } = useFollowBottom(messages);
  const firstNew = useChatStore((state) => state.messages.find((line) => isNewTo(line, state.seen, myId))?.id);
  const markSeen = useChatStore((state) => state.markSeen);
  const characterOf = useCharactersSaid();

  return (
    <section className="panel cf log chat" aria-label="chat">
      {head}
      <div className="log-body chat-body" ref={scrollRef} onScroll={onScroll}>
        <div ref={contentRef}>
          {messages.length === 0 ? (
            <p className="muted chat-empty">Nothing said yet.</p>
          ) : (
            <ol className="chat-lines">
              {messages.map((line, at) => (
                <Fragment key={line.id}>
                  {line.id === firstNew && <NewMark onSeen={markSeen} />}
                  <ChatLineItem line={line} character={characterOf(line)} continued={line.id !== firstNew && continues(messages[at - 1], line)} />
                </Fragment>
              ))}
            </ol>
          )}
        </div>
      </div>
      {!following && (
        <button type="button" className={unseen ? 'log-to-bottom cf unseen' : 'log-to-bottom cf'} aria-label="Go to bottom" title={unseen ? 'New messages below' : 'Go to bottom'} onClick={toBottom}>
          <svg viewBox="0 0 24 24" aria-hidden="true">
            <path d="M12 5v14M6 13l6 6 6-6" />
          </svg>
        </button>
      )}
      <ChatCompose writes={writes} send={send} autoFocus={autoFocus} />
    </section>
  );
}

export interface ChatComposeProps {
  writes: boolean;
  send(text: string): boolean;
  autoFocus?: boolean;
}

/** The box under the chat, or under the log with the chat in it, and why the server refused the last message. */
export function ChatCompose({ writes, send, autoFocus = false }: ChatComposeProps) {
  const rejected = useChatStore((state) => state.rejected);
  const [draft, setDraft] = useState('');
  const input = useRef<HTMLTextAreaElement>(null);

  useEffect(() => {
    if (autoFocus) {
      input.current?.focus();
    }
    // only when it opens
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const submit = () => {
    const text = draft.trim();
    if (!text || !writes) {
      return;
    }
    useChatStore.getState().clearRejected();
    if (send(text)) {
      setDraft('');
    }
  };

  return (
    <>
      {writes ? (
        <form
          className="chat-compose"
          onSubmit={(event) => {
            event.preventDefault();
            submit();
          }}
        >
          <textarea
            ref={input}
            value={draft}
            maxLength={MAX_LENGTH}
            rows={1}
            aria-label="message"
            placeholder="Say something at the table"
            onChange={(event) => setDraft(event.target.value)}
            onKeyDown={(event) => {
              // the reference's R and the other keys of the table stay out of the field
              event.stopPropagation();
              if (event.key === 'Enter' && !event.shiftKey) {
                event.preventDefault();
                submit();
              }
            }}
          />
          {draft.length > MAX_LENGTH - 50 && <small className="muted">{MAX_LENGTH - draft.length} left</small>}
        </form>
      ) : (
        <p className="muted chat-readonly">Only the players and observers of the game write here.</p>
      )}
      {rejected && (
        <p className="rejected" role="alert">
          {rejected}
        </p>
      )}
    </>
  );
}

// a writer's messages in a row, each said within this long of the one before, go under his name once
const GROUPED_WITHIN = 5 * 60_000;

// the site's own line: an admin line, or a seat line, which names the user who took or left the seat
function sitesOwn(line: ChatLine): boolean {
  return line.admin || line.seatChange !== null;
}

/**
 * Whether a message goes under the name of the one before it: the same writer in the same seat (or both the site's
 * own), said less than 5 minutes after it. The caller knows what lies between them: a line of the log, the red line.
 */
export function continues(before: ChatLine | undefined, line: ChatLine): boolean {
  if (!before || !before.at || !line.at || sitesOwn(before) !== sitesOwn(line)) {
    return false;
  }
  if (!sitesOwn(line) && (before.userId !== line.userId || before.playerNumber !== line.playerNumber)) {
    return false;
  }
  const gap = Date.parse(line.at) - Date.parse(before.at);
  return gap >= 0 && gap < GROUPED_WITHIN;
}

/**
 * The character each message's seat played when its writer said it, at the table (`charactersSaid`); none in the
 * lobby, where nobody plays one yet.
 */
export function useCharactersSaid(): (line: ChatLine) => string | null {
  const atTable = useTable().game != null;
  const log = useGameStore((state) => state.log);
  return useMemo(() => (atTable ? charactersSaid(log) : () => null), [atTable, log]);
}

/**
 * A message: the character of the seat its writer held then (`useCharactersSaid`) in amber, then his name (only the
 * name in the lobby) or his name and "observer", the time and the words. The site's own line is as on the play page:
 * its mark, its name and "admin"; a seat line's words tell who took or left which seat (in the lobby, the table). One
 * that continues the message before it (`continues`) is its words alone, its time on hover.
 */
export function ChatLineItem({ line, character: said, continued = false }: { line: ChatLine; character: string | null; continued?: boolean }) {
  const writer = useChatStore((state) => (line.userId ? state.names[line.userId] : undefined));
  const site = sitesOwn(line);
  // the site's own lines carry its name on the play page too
  const name = site ? 'Frakkin Toasters' : (writer ?? '');
  const character = site ? null : said;
  const portrait = character ? characterArt(character) : null;
  // a lobby's seat line has no seat: the start closes them up
  const text = line.seatChange ? seatChangeText(line.seatChange, writer ?? 'Someone', line.playerNumber === null ? null : playerLabel(line.playerNumber, said)) : line.text;
  if (continued) {
    return (
      <li className={site ? 'chat-line continued admin' : 'chat-line continued'} title={line.at ? dateAndTime(line.at) : undefined}>
        <span className="line-token" aria-hidden="true" />
        <div className="line-body">
          <span className="chat-text">{text}</span>
        </div>
      </li>
    );
  }
  const token = site ? <img src="/logo.svg" alt="" /> : portrait ? <ArtImg art={portrait} /> : <span className="initial">{name.slice(0, 1) || '?'}</span>;
  return (
    <li className={site ? 'chat-line admin' : 'chat-line'}>
      <span className="line-token">{token}</span>
      <div className="line-body">
        <span className="chat-head">
          {character && <span className="actor">{constantLabel('Character', character)} </span>}
          <span className="chat-name">{name}</span>
          {site ? <span className="chat-admin">admin</span> : line.playerNumber === null && <span className="muted"> observer</span>}
          {/* as the log's steps tell their times, which it shows among them in the log */}
          {line.at && (
            <time className="muted" dateTime={line.at} title={dateAndTime(line.at)}>
              {' '}
              {timeOfDay(line.at)}
            </time>
          )}
        </span>
        <span className="chat-text">{text}</span>
      </div>
    </li>
  );
}
