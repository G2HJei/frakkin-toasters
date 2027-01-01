import { Fragment, useEffect, useMemo, useRef, useState, type ReactNode } from 'react';
import { ArtImg } from '../../art/Art';
import { Glyph } from '../../art/Glyph';
import { characterArt } from '../../art/images';
import { useCardsForCheck } from '../../input/cardsForCheck';
import { dateAndTime, timeOfDay } from '../../labels/clock';
import { constantLabel, playerLabel } from '../../labels/describe';
import { seatChangeText } from '../../labels/seatChange';
import { isNewTo, lastOfPeople, useChatStore } from '../../live/chatStore';
import { useGameStore } from '../../live/gameStore';
import { Face } from '../../profile/Photo';
import type { Character, ChatLine } from '../../wire/types';
import { useFollowBottom } from '../log/useFollowBottom';
import { NOBODY, speakersOf, type Speaker } from '../log/withChat';
import { NewMark } from '../NewMark';
import { useTable } from '../tableContext';
import { useTip } from '../Tip';
import { TipButton } from '../TipButton';
import { useShownMessages } from './botLines';
import { lineText } from './lines';
import { useQuickLines } from './QuickLines';
import { sayWith, useTableTalk } from './tableTalk';
import { completionOf } from './typeAhead';

export const MAX_LENGTH = 500;

export interface ChatPanelProps {
  head: ReactNode;
  // whether the viewer writes: a player or an observer of the game; whoever only watches a finished game reads
  writes: boolean;
  // his own messages are never new to him
  myId: string | undefined;
  send(text: string): boolean;
  // in a lobby, where nobody has the character yet whose picture shows by his lines at the table
  portraitOf?: (userId: string) => Character | null;
  // the box takes the focus when the switch opened the chat, not where it shows from the start
  autoFocus?: boolean;
}

export function ChatPanel({ head, writes, myId, send, portraitOf, autoFocus = false }: ChatPanelProps) {
  const messages = useShownMessages();
  const { scrollRef, contentRef, following, unseen, onScroll, toBottom } = useFollowBottom(lastOfPeople(messages));
  const firstNew = useChatStore((state) => state.messages.find((line) => isNewTo(line, state.seen, myId))?.id);
  const markSeen = useChatStore((state) => state.markSeen);
  const speakerOf = useSpeakers();

  return (
    <section className="panel log chat" aria-label="chat">
      {head}
      <div className="log-view">
        <div className="log-body chat-body" ref={scrollRef} onScroll={onScroll}>
          <div ref={contentRef}>
            {messages.length === 0 ? (
              <p className="muted chat-empty">Nothing said yet.</p>
            ) : (
              <ol className="chat-lines">
                {messages.map((line, at) => (
                  <Fragment key={line.id}>
                    {line.id === firstNew && <NewMark onSeen={markSeen} />}
                    <ChatLineItem
                      line={line}
                      speaker={speakerOf(line)}
                      continued={line.id !== firstNew && continues(messages[at - 1], line, speakerOf)}
                      portrait={(line.userId && portraitOf?.(line.userId)) || null}
                    />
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
      </div>
      <ChatCompose writes={writes} send={send} autoFocus={autoFocus} />
    </section>
  );
}

export interface ChatComposeProps {
  writes: boolean;
  send(text: string): boolean;
  autoFocus?: boolean;
}

export function ChatCompose({ writes, send, autoFocus = false }: ChatComposeProps) {
  const rejected = useChatStore((state) => state.rejected);
  const talk = useTableTalk();
  const [draft, setDraft] = useState('');
  const input = useRef<HTMLTextAreaElement>(null);
  const completion = useCompletion(draft);

  useEffect(() => {
    if (autoFocus) {
      input.current?.focus();
    }
    // only when it opens
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const submit = () => {
    const text = draft.trim();
    if (text && writes && sayWith(send, text)) {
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
          {completion && (
            // a tap leaves the focus, and with it a phone's keyboard, in the box
            <button type="button" className="type-ahead cf" aria-keyshortcuts="Tab" onMouseDown={(event) => event.preventDefault()} onClick={() => setDraft(completion)}>
              <span>{completion}</span>
              <kbd aria-hidden="true">Tab</kbd>
            </button>
          )}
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
              } else if (event.key === 'Tab' && !event.shiftKey && completion) {
                event.preventDefault();
                setDraft(completion);
              }
            }}
          />
          {draft.length > MAX_LENGTH - 50 && <small className="muted">{MAX_LENGTH - draft.length} left</small>}
          {talk && <QuickLinesButton />}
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

function QuickLinesButton() {
  const open = useQuickLines((state) => state.open);
  return (
    <TipButton
      name="Quick lines"
      hotkey="Q"
      note="The bots understand them"
      className="quick-toggle cf"
      aria-haspopup="dialog"
      aria-expanded={open}
      aria-label="Quick lines"
      onClick={() => useQuickLines.getState().show()}
    >
      <Glyph name="LINES" />
    </TipButton>
  );
}

// The line he is typing, null where none fits or nobody listens to him.
function useCompletion(draft: string): string | null {
  const talk = useTableTalk();
  const picked = useCardsForCheck((state) => state.cards);
  return useMemo(
    () => (talk && draft.trim() !== '' ? completionOf(draft, { ...talk, bots: talk.bots.map((bot) => bot.character as string), picked }) : null),
    [talk, draft, picked],
  );
}

const GROUPED_WITHIN = 5 * 60_000;

// the site's own line: an admin line, or a seat line, which names the user who took or left the seat
function sitesOwn(line: ChatLine): boolean {
  return line.admin || line.seatChange !== null;
}

/** The caller knows what lies between them: a line of the log, the red line. */
export function continues(before: ChatLine | undefined, line: ChatLine, speakerOf: (line: ChatLine) => Speaker): boolean {
  if (!before || !before.at || !line.at || sitesOwn(before) !== sitesOwn(line)) {
    return false;
  }
  if (!sitesOwn(line) && (before.userId !== line.userId || before.playerNumber !== line.playerNumber)) {
    return false;
  }
  // under its own portrait once he revealed as a Cylon or plays another character
  if (!sitesOwn(line) && (speakerOf(before).cylon !== speakerOf(line).cylon || speakerOf(before).character !== speakerOf(line).character)) {
    return false;
  }
  const gap = Date.parse(line.at) - Date.parse(before.at);
  return gap >= 0 && gap < GROUPED_WITHIN;
}

/** Who said each message, as he was then, at the table (`speakersOf`); nobody in the lobby, where no one plays yet. */
export function useSpeakers(): (line: ChatLine) => Speaker {
  const atTable = useTable().game != null;
  const log = useGameStore((state) => state.log);
  return useMemo(() => (atTable ? speakersOf(log) : () => NOBODY), [atTable, log]);
}

/** The site's own line carries its name and "admin"; a seat line's words tell who took or left which seat. */
export function ChatLineItem({ line, speaker, continued = false, portrait = null }: { line: ChatLine; speaker: Speaker; continued?: boolean; portrait?: Character | null }) {
  const writer = useChatStore((state) => (line.userId ? state.names[line.userId] : undefined));
  const site = sitesOwn(line);
  const className = site ? 'chat-line admin' : line.bot ? 'chat-line bot' : 'chat-line';
  // the site's own lines carry its name on the play page too
  const name = site ? 'Frakkin Toasters' : (writer ?? '');
  const character = site ? null : speaker.character;
  const art = character ? characterArt(character) : null;
  // a lobby's seat line has no seat: the start closes them up
  const text = line.seatChange ? seatChangeText(line.seatChange, writer ?? 'Someone', line.playerNumber === null ? null : playerLabel(line.playerNumber, speaker.character)) : line.text;
  const words = (
    <>
      <span className="chat-text">
        {line.understood && <UnderstoodMark />}
        {text}
      </span>
      <Replies line={line} />
    </>
  );
  if (continued) {
    return (
      <li className={`${className} continued`} title={line.at ? dateAndTime(line.at) : undefined}>
        <span className="line-token" aria-hidden="true" />
        <div className="line-body">
          {words}
        </div>
      </li>
    );
  }
  const token = site ? (
    <img src="/logo.svg" alt="" />
  ) : art ? (
    <ArtImg art={art} />
  ) : portrait ? (
    <Face portrait={portrait} />
  ) : (
    <span className="initial">{name.slice(0, 1) || '?'}</span>
  );
  return (
    <li className={className}>
      <SpeakersToken line={line} character={character} cylon={!site && speaker.cylon}>
        {token}
      </SpeakersToken>
      <div className="line-body">
        <span className="chat-head">
          {character && <span className="actor">{constantLabel('Character', character)} </span>}
          <span className="chat-name">{name}</span>
          {site ? <span className="chat-admin">admin</span> : line.playerNumber === null && <span className="muted"> observer</span>}
          {line.at && (
            <time className="muted" dateTime={line.at} title={dateAndTime(line.at)}>
              {' '}
              {timeOfDay(line.at)}
            </time>
          )}
        </span>
        {words}
      </div>
    </li>
  );
}

const UNDERSTOOD = 'The bots understand this line';

function UnderstoodMark() {
  const { anchor, tip } = useTip<HTMLSpanElement>(UNDERSTOOD, { onTap: true });
  return (
    <>
      <span className="chat-understood" role="img" aria-label={UNDERSTOOD} {...anchor}>
        <Glyph name="LINES" />
      </span>
      {tip}
    </>
  );
}

// a bot who answers questions is asked by a click on its portrait
function SpeakersToken({ line, character, cylon, children }: { line: ChatLine; character: string | null; cylon: boolean; children: ReactNode }) {
  const talk = useTableTalk();
  if (!talk || !line.bot || !talk.bots.some((bot) => bot.number === line.playerNumber && bot.character === character)) {
    return <span className={cylon ? 'line-token cylon' : 'line-token'}>{children}</span>;
  }
  const label = `Ask ${constantLabel('Character', character)}`;
  return (
    <TipButton name={label} className={cylon ? 'line-token ask cylon' : 'line-token ask'} aria-label={label} onClick={() => useQuickLines.getState().show(character)}>
      {children}
    </TipButton>
  );
}

function Replies({ line }: { line: ChatLine }) {
  const talk = useTableTalk();
  // until his answer comes back from the server
  const [answered, setAnswered] = useState(false);
  const replies = talk?.replies.get(line.id);
  if (!talk || !replies || answered) {
    return null;
  }
  return (
    <span className="chat-replies" role="group" aria-label="your answers">
      {replies.map((reply) => {
        const text = lineText(reply);
        return (
          <TipButton key={text} name="Say it in the chat" className="chat-reply cf" onClick={() => setAnswered(talk.say(text))}>
            <Glyph name="REPLY" />
            {text}
          </TipButton>
        );
      })}
    </span>
  );
}
