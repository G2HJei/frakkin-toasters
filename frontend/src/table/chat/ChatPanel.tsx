import { Fragment, useEffect, useRef, useState, type ReactNode } from 'react';
import { ArtImg } from '../../art/Art';
import { characterArt } from '../../art/images';
import { dateAndTime, timeOfDay } from '../../labels/clock';
import { constantLabel } from '../../labels/describe';
import { useChatStore } from '../../live/chatStore';
import type { ChatLine } from '../../wire/types';
import { useFollowBottom } from '../log/useFollowBottom';
import { useTable } from '../tableContext';

export const MAX_LENGTH = 500;

export interface ChatPanelProps {
  // over the lines: the table's switch to the log, the lobby's heading
  head: ReactNode;
  // whether the viewer writes: a player or an observer of the game; whoever only watches a finished game reads
  writes: boolean;
  // the last message the viewer had seen when he opened the chat: the red line goes under it
  seenBefore: number | null;
  send(text: string): boolean;
  // the box takes the focus when the switch opened the chat, not where it shows from the start
  autoFocus?: boolean;
}

export function ChatPanel({ head, writes, seenBefore, send, autoFocus = false }: ChatPanelProps) {
  const messages = useChatStore((state) => state.messages);
  const { scrollRef, contentRef, following, unseen, onScroll, toBottom } = useFollowBottom(messages);
  const firstUnseen = seenBefore === null ? null : (messages.find((line) => line.id > seenBefore)?.id ?? null);

  return (
    <section className="panel cf log chat" aria-label="chat">
      {head}
      <div className="log-body chat-body" ref={scrollRef} onScroll={onScroll}>
        <div ref={contentRef}>
          {messages.length === 0 ? (
            <p className="muted chat-empty">Nothing said yet.</p>
          ) : (
            <ol className="chat-lines">
              {messages.map((line) => (
                <Fragment key={line.id}>
                  {line.id === firstUnseen && (
                    <li className="last-seen" aria-label="new since you last looked">
                      <span>new</span>
                    </li>
                  )}
                  <ChatLineItem line={line} />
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

/**
 * A message: the character of the seat its writer held in amber, then his name (only the name in the lobby, where nobody
 * plays one yet) or his name and "observer", the time and the words. An admin line is the site's own, as on the play
 * page: its mark, its name and "admin".
 */
export function ChatLineItem({ line }: { line: ChatLine }) {
  const table = useTable();
  const writer = useChatStore((state) => (line.userId ? state.names[line.userId] : undefined));
  // the site's own lines carry its name on the play page too
  const name = line.admin ? 'Frakkin Toasters' : (writer ?? '');
  const character = line.playerNumber !== null ? (table.game?.players?.find((player) => player.number === line.playerNumber)?.character ?? null) : null;
  const portrait = character ? characterArt(character) : null;
  const token = line.admin ? <img src="/logo.svg" alt="" /> : portrait ? <ArtImg art={portrait} /> : <span className="initial">{name.slice(0, 1) || '?'}</span>;
  return (
    <li className={line.admin ? 'chat-line admin' : 'chat-line'}>
      <span className="line-token">{token}</span>
      <div className="line-body">
        <span className="chat-head">
          {character && <span className="actor">{constantLabel('Character', character)} </span>}
          <span className="chat-name">{name}</span>
          {line.admin ? <span className="chat-admin">admin</span> : line.playerNumber === null && <span className="muted"> observer</span>}
          {/* as the log's steps tell their times, which it shows among them in the log */}
          {line.at && (
            <time className="muted" dateTime={line.at} title={dateAndTime(line.at)}>
              {' '}
              {timeOfDay(line.at)}
            </time>
          )}
        </span>
        <span className="chat-text">{line.text}</span>
      </div>
    </li>
  );
}
