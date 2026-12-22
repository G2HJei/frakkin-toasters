import { Fragment, useEffect, useId, useLayoutEffect, useMemo, useRef, useState, type ReactNode } from 'react';
import { ArtImg, ArtStrip } from '../../art/Art';
import { Glyph, type GlyphName } from '../../art/Glyph';
import { characterArt, skillBackArt, skillCardArt } from '../../art/images';
import { Words } from '../../art/Words';
import { PassIcon } from '../../input/ArtSlot';
import { dateAndTime, timeOfDay } from '../../labels/clock';
import { constantLabel, playerLabel, SKILL_CHECK_POPOVERS, SKILL_CHECK_ROWS, skillCardLabel } from '../../labels/describe';
import { isNewTo, useChatStore } from '../../live/chatStore';
import { useGameStore } from '../../live/gameStore';
import type { ChatLine, LogEntry, SkillCard } from '../../wire/types';
import { ChatCompose, ChatLineItem, continues, useCharactersSaid } from '../chat/ChatPanel';
import { storyLines, usePlayback } from '../playback';
import { NewMark } from '../NewMark';
import { revealSkillBacks, revealSkillCards, sectionsByPlayer, useRevealHandlers, type RevealCard, type RevealSection } from '../reveal';
import { useTable } from '../tableContext';
import { checkPiles, faceDownBy, type CheckCount, type CheckPile, type CheckStory, type LogLine, type TurnStory } from './story';
import { useFollowBottom } from './useFollowBottom';
import { placeChat } from './withChat';

export interface LogPanelProps {
  // the switch to the chat, over the panel's top right
  toggle?: ReactNode;
  // how many entries the viewer has seen (useTalk): the red line goes above the first one after them. With the chat in the
  // log it goes above the first new entry or message after the last of either that he has seen: what comes before that
  // counts as seen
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
  const log = useGameStore((state) => state.log);
  const messages = useChatStore((state) => (chat ? state.messages : NO_MESSAGES));
  // the story as far as the table has played it (TablePlayback)
  const story = usePlayback((state) => state.story);
  const hidden = usePlayback((state) => state.hidden);
  const entering = usePlayback((state) => state.entering);
  const played = usePlayback((state) => state.played);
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
  const characterSaid = useCharactersSaid();
  const chatSeen = useChatStore((state) => state.seen);
  const firstUnseen = useMemo(() => {
    if (seenBefore === null) {
      return null;
    }
    const index = new Map(log.map((entry, at) => [entry, at]));
    const ofMessage = (message: ChatLine) => ({
      key: saidKey(message),
      seen: chatSeen !== null && message.id <= chatSeen,
      isNew: isNewTo(message, chatSeen, chat?.myId),
    });
    const ofLine = (line: LogLine) => {
      const at = index.get(line.entry);
      return { key: line.key, seen: at !== undefined && at < seenBefore, isNew: at !== undefined && at >= seenBefore };
    };
    const shown = [
      ...said.leading.map(ofMessage),
      ...storyLines(turns).flatMap((line) => [ofLine(line), ...(said.after.get(line.key) ?? []).map(ofMessage)]),
      ...said.last.map(ofMessage),
    ];
    const lastSeen = shown.findLastIndex((one) => one.seen);
    return shown.find((one, at) => at > lastSeen && one.isNew)?.key ?? null;
  }, [log, turns, seenBefore, said, chatSeen, chat?.myId]);
  const content = useMemo(() => [log, messages], [log, messages]);
  const { scrollRef, contentRef, following, unseen, onScroll, toBottom, keep } = useFollowBottom(content);
  // the skill checks with a line still to come, which stay open until it has come
  const waiting = useMemo(() => new Set(storyLines(story).flatMap((line) => (line.check && hidden.has(line.key) ? [line.check.key] : []))), [story, hidden]);
  const view: LineView = {
    firstUnseen,
    onSeen,
    entering,
    said: said.after,
    characterSaid,
    keep,
    played,
    // the lines after it go and come again at the end
    replay: (line) => {
      usePlayback.getState().replay(line);
      toBottom();
    },
  };
  return (
    <section className="panel cf log" aria-label="log">
      {/* over the top right of the lines, which scroll behind it */}
      {toggle}
      {/* the body scrolls, so the log can take whatever height its column leaves it */}
      <div className="log-body" ref={scrollRef} onScroll={onScroll}>
        <div ref={contentRef}>
          {said.leading.length > 0 && (
            <ol className="lines">
              <Said messages={said.leading} characterOf={characterSaid} firstUnseen={firstUnseen} onSeen={onSeen} />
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
                    {runsOf(step.lines).map((run) =>
                      run.check ? (
                        <CheckGroup
                          key={`${run.check.key}-${run.lines[0].key}`}
                          check={run.check}
                          lines={run.lines}
                          done={run.check.over && !waiting.has(run.check.key)}
                          view={view}
                        />
                      ) : (
                        <LineItem key={run.lines[0].key} line={run.lines[0]} view={view} />
                      ),
                    )}
                  </ol>
                </div>
              ))}
            </details>
          ))}
          {said.last.length > 0 && (
            <ol className="lines">
              <Said messages={said.last} characterOf={characterSaid} firstUnseen={firstUnseen} onSeen={onSeen} />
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

// How the lines show: the red line, the line coming in, the chat said after each; and `keep`, which holds a group the
// user opens or closes in its place on the screen.
interface LineView {
  firstUnseen: string | null;
  onSeen?(): void;
  entering: string | null;
  said: ReadonlyMap<string, ChatLine[]>;
  // the character a message's seat played when it was said
  characterSaid(message: ChatLine): string | null;
  keep(element: HTMLElement | null): () => void;
  // the lines the table can go back to, and play on from
  played: ReadonlySet<string>;
  replay(line: string): void;
}

// A line alone, or the lines of one skill check.
interface Run {
  check: CheckStory | null;
  lines: LogLine[];
}

function runsOf(lines: LogLine[]): Run[] {
  const runs: Run[] = [];
  for (const line of lines) {
    const last = runs[runs.length - 1];
    if (line.check && last?.check === line.check) {
      last.lines.push(line);
    } else {
      runs.push({ check: line.check ?? null, lines: [line] });
    }
  }
  return runs;
}

function LineItem({ line, view }: { line: LogLine; view: LineView }) {
  return (
    <>
      <LineWithMark line={line} view={view} entering={line.key === view.entering} />
      <Said messages={view.said.get(line.key)} characterOf={view.characterSaid} firstUnseen={view.firstUnseen} onSeen={view.onSeen} />
    </>
  );
}

// how long the last line of a skill check shows before its group folds, a little longer than it takes to come in
const FOLD_AFTER = 1500;

// A skill check's lines under its title, open while the check runs, when it can't be closed. Once it is over and its
// last line has come, it folds into its overview and, under a rule, the lines of what it did to the game; a click
// switches between that and all its lines.
function CheckGroup({ check, lines, done, view }: { check: CheckStory; lines: LogLine[]; done: boolean; view: LineView }) {
  const enters = lines.some((line) => line.key === view.entering);
  const [open, setOpen] = useState(!done || enters);
  // it folded on its own, or the user opened or closed it: it doesn't fold on its own (again)
  const [settled, setSettled] = useState(done && !enters);
  const itemRef = useRef<HTMLLIElement>(null);
  const headRef = useRef<HTMLButtonElement>(null);
  const restore = useRef<(() => void) | null>(null);
  const bodyId = useId();
  // its title comes in with the line that says the check begins, which it stands for
  const titleEnters = useRef(lines.some((line) => line.checkPart === 'start' && line.key === view.entering));
  useLayoutEffect(() => {
    if (titleEnters.current && typeof itemRef.current?.animate === 'function') {
      itemRef.current.animate(ENTER, { duration: 1200, easing: 'ease-out' });
    }
  }, []);
  useEffect(() => {
    if (!done) {
      // an undo took its end back
      setOpen(true);
      setSettled(false);
      return;
    }
    if (settled) {
      return;
    }
    const timer = window.setTimeout(() => {
      setOpen(false);
      setSettled(true);
    }, FOLD_AFTER);
    return () => window.clearTimeout(timer);
  }, [done, settled]);
  useLayoutEffect(() => {
    restore.current?.();
    restore.current = null;
  }, [open]);
  const toggle = () => {
    restore.current = view.keep(headRef.current);
    setSettled(true);
    setOpen(!open);
  };
  const effects = lines.filter((line) => line.checkPart === 'effect');
  // a line folded away that the red line would go above: it goes above the group
  const unseenFolded = !open && lines.some((line) => line.key === view.firstUnseen && line.checkPart !== 'effect');
  return (
    <>
      {unseenFolded && <NewMark onSeen={view.onSeen} />}
      <li ref={itemRef} className={`check ${open ? 'open' : 'folded'} ${done ? 'over' : 'running'}`}>
        <button
          ref={headRef}
          type="button"
          className="check-head"
          data-line={lines.find((line) => line.checkPart === 'start')?.key}
          aria-expanded={open}
          aria-controls={bodyId}
          disabled={!done}
          title={!done ? 'The skill check is under way' : open ? 'Show what the skill check came to' : 'Show all the lines of the skill check'}
          onClick={toggle}
        >
          <svg className="check-chevron" viewBox="0 0 24 24" aria-hidden="true">
            <path d="M9 5l7 7-7 7" />
          </svg>
          <span className="check-name">
            <Words parts={check.title} />
          </span>
        </button>
        <div id={bodyId} className="check-body">
          {open ? (
            <ol className="lines">
              {lines.map((line) =>
                // the title says it begins: only the red line and the chat after it show
                line.checkPart === 'start' ? (
                  <Fragment key={line.key}>
                    {line.key === view.firstUnseen && <NewMark onSeen={view.onSeen} />}
                    <Said messages={view.said.get(line.key)} characterOf={view.characterSaid} firstUnseen={view.firstUnseen} onSeen={view.onSeen} />
                  </Fragment>
                ) : (
                  <LineItem key={line.key} line={line} view={view} />
                ),
              )}
            </ol>
          ) : (
            <>
              <CheckOverview check={check} />
              {effects.length > 0 && (
                <ol className="lines check-result">
                  {effects.map((line) => (
                    <LineWithMark key={line.key} line={line} view={view} entering={false} />
                  ))}
                </ol>
              )}
            </>
          )}
        </div>
      </li>
      {/* what was said during the check, after it while it is folded, grouped as between its lines */}
      {!open && lines.map((line) => <Said key={line.key} messages={view.said.get(line.key)} characterOf={view.characterSaid} firstUnseen={view.firstUnseen} onSeen={view.onSeen} />)}
    </>
  );
}

// What a skill check came to, as the turn panel showed it: who it was about, the cards played before it by who played
// them, how many each player put in face down, then under a rule the piles the cards were divided into, which name who
// put a card in face up, the interrupt cards played, then its strength and its result.
function CheckOverview({ check }: { check: CheckStory }) {
  const tone = check.result === 'PASS' ? 'pass' : check.result === 'PARTIAL_PASS' ? 'partial' : check.result === 'FAIL' ? 'fail' : '';
  const faceDown = faceDownBy(check.faceDown, check.faceDown.reduce((sum, one) => sum + one.count, 0));
  const piles = checkPiles(check.matching, check.notMatching, check.faceUp);
  return (
    <dl className="check-overview">
      {check.target && (
        <div className="target">
          <dt>{SKILL_CHECK_ROWS.target}</dt>
          <dd>
            <CheckPlayer player={check.target.player} character={check.target.character} />
            <span className="actor">{playerLabel(check.target.player, check.target.character)}</span>
          </dd>
        </div>
      )}
      {check.before.length > 0 && (
        <CardsRow label={SKILL_CHECK_ROWS.before} reveal={cardsReveal(`${check.key}-before`, SKILL_CHECK_POPOVERS.before, check.before)}>
          <CardsByPlayer list={check.before} />
        </CardsRow>
      )}
      {faceDown.length > 0 && (
        <CardsRow className="face-down" label={SKILL_CHECK_ROWS.faceDown} reveal={faceDownReveal(`${check.key}-face-down`, faceDown)}>
          <CountsByPlayer list={faceDown} />
        </CardsRow>
      )}
      {faceDown.length > 0 && piles.length > 0 && <div className="piles-rule" role="presentation" />}
      <PileRows id={check.key} piles={piles} />
      {check.interrupts.length > 0 && (
        <CardsRow label={SKILL_CHECK_ROWS.interrupts} reveal={cardsReveal(`${check.key}-interrupts`, SKILL_CHECK_POPOVERS.interrupts, check.interrupts)}>
          <CardsByPlayer list={check.interrupts} />
        </CardsRow>
      )}
      {(check.strength !== null || check.outcome) && (
        <div className={`total ${tone}`.trim()}>
          <dt>{check.strength !== null ? SKILL_CHECK_ROWS.strength : SKILL_CHECK_ROWS.result}</dt>
          <dd>
            {check.strength !== null && <strong className="check-figure">{check.strength}</strong>}
            {check.outcome && (
              <span className="check-outcome">
                <Words parts={check.outcome} />
              </span>
            )}
          </dd>
        </div>
      )}
    </dl>
  );
}

interface RowReveal {
  id: string;
  title: string;
  sections: RevealSection[];
}

// A row of cards, whose cards show all at once on hover as a turn panel's frame shows its group: each player's under his
// portrait and name, large. So a card or a portrait in it has no preview or tooltip of its own.
function CardsRow({ className, label, reveal, children }: { className?: string; label: string; reveal: RowReveal; children: ReactNode }) {
  const handlers = useRevealHandlers(reveal.id, reveal.title, reveal.sections);
  return (
    <div className={className}>
      <dt>{label}</dt>
      <dd {...handlers}>{children}</dd>
    </div>
  );
}

// the popover's sections by player, each named by the character he had then, as the lines name him
function byPlayer(groups: { player: number | null; character: string | null; cards: RevealCard[] }[], nobody = ''): RevealSection[] {
  return sectionsByPlayer(
    groups.map(({ player, character, cards }) => ({ player: player === null ? null : { name: playerLabel(player, character), portrait: character ? characterArt(character) : null }, cards })),
    nobody,
  );
}

function cardsReveal(id: string, title: string, list: { player: number | null; character: string | null; cards: SkillCard[] }[], nobody = ''): RowReveal {
  return { id, title, sections: byPlayer(list.map((one) => ({ ...one, cards: revealSkillCards(one.cards) })), nobody) };
}

// the backs by player, as the turn panel's face-down frame shows them; none where nobody is known, as the row shows it all
function faceDownReveal(id: string, list: CheckCount[]): RowReveal {
  const known = list.some((one) => one.player !== null);
  const sections = known ? byPlayer(list.map((one) => ({ ...one, cards: revealSkillBacks(one.count) })), SKILL_CHECK_POPOVERS.destiny) : [];
  return { id, title: SKILL_CHECK_POPOVERS.faceDown, sections };
}

// each player's portrait, then his cards; the cards nobody is known to have played have none: the Destiny cards
function CardsByPlayer({ list }: { list: { player: number | null; character: string | null; cards: SkillCard[] }[] }) {
  return list.map((one) => (
    <span key={one.player ?? 'nobody'} className="check-by">
      {one.player !== null && <CheckPlayer player={one.player} character={one.character} inRow />}
      <CardImages cards={one.cards} />
    </span>
  ));
}

// each player's portrait, then the backs of the cards he put in face down; the Destiny cards have none. Where a player
// is known the row's popover counts them, otherwise their tooltip does
function CountsByPlayer({ list }: { list: CheckCount[] }) {
  const back = skillBackArt();
  const known = list.some((one) => one.player !== null);
  return list.map((one) => {
    const words = `${one.count} Skill Card${one.count === 1 ? '' : 's'}`;
    return (
      <span key={one.player ?? 'nobody'} className="check-by">
        {one.player !== null && <CheckPlayer player={one.player} character={one.character} inRow />}
        <span className="check-cards" role="img" aria-label={words} title={known ? undefined : words}>
          {back ? Array.from({ length: one.count }, (_, at) => <ArtImg key={at} art={back} preview={false} />) : words}
        </span>
      </span>
    );
  });
}

// a row per pile that holds cards, its cards by who put them in face up; the id is the check's or the shuffle line's
function PileRows({ id, piles }: { id: string; piles: CheckPile[] }) {
  return piles.map((pile) => (
    <CardsRow
      key={pile.matching ? 'matching' : 'not-matching'}
      className={pile.matching ? 'matching' : 'not-matching'}
      label={pile.matching ? SKILL_CHECK_ROWS.matching : SKILL_CHECK_ROWS.notMatching}
      reveal={cardsReveal(
        `${id}-${pile.matching ? 'matching' : 'not-matching'}`,
        pile.matching ? SKILL_CHECK_POPOVERS.matching : SKILL_CHECK_POPOVERS.notMatching,
        pile.cards,
        SKILL_CHECK_POPOVERS.putInFaceDown,
      )}
    >
      <CardsByPlayer list={pile.cards} />
    </CardsRow>
  ));
}

// a player's portrait, his initial before he has a character; in a row of cards, whose popover names him, without a
// tooltip or a preview of its own
function CheckPlayer({ player, character, inRow = false }: { player: number; character: string | null; inRow?: boolean }) {
  const portrait = character ? characterArt(character) : null;
  const name = playerLabel(player, character);
  return (
    <span className="check-player" title={inRow ? undefined : name}>
      {portrait ? <ArtImg art={portrait} preview={!inRow} /> : <span className="initial">{name.slice(0, 1)}</span>}
    </span>
  );
}

// the same card may be there twice, so by place; the row's popover shows them
function CardImages({ cards }: { cards: SkillCard[] }) {
  return (
    <span className="check-cards">
      {cards.map((card, index) => {
        const art = skillCardArt(card);
        return art ? <ArtImg key={index} art={art} preview={false} /> : <span key={index}>{skillCardLabel(card)}</span>;
      })}
    </span>
  );
}

function LineWithMark({ line, view, entering }: { line: LogLine; view: LineView; entering: boolean }) {
  return (
    <>
      {line.key === view.firstUnseen && <NewMark onSeen={view.onSeen} />}
      <Line line={line} entering={entering} onReplay={view.played.has(line.key) ? view.replay : undefined} />
    </>
  );
}

function ReplayButton({ onClick }: { onClick(): void }) {
  return (
    <button type="button" className="replay-line" aria-label="Replay from here" title="Replay from here" onClick={onClick}>
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <path d="M4.5 12a7.5 7.5 0 1 0 2.4-5.5M4.5 4v4.5H9" />
        <path className="solid" d="M10 8.5l5.5 3.5-5.5 3.5z" />
      </svg>
    </button>
  );
}

// the messages of the chat in the log at one place among its lines, with no line between them: a writer's in a row go
// under his name once, the red line breaking them
function Said({ messages = [], characterOf, firstUnseen, onSeen }: { messages?: ChatLine[]; characterOf(message: ChatLine): string | null; firstUnseen: string | null; onSeen?(): void }) {
  return messages.map((message, at) => {
    const unseenFromHere = saidKey(message) === firstUnseen;
    return (
      <Fragment key={saidKey(message)}>
        {unseenFromHere && <NewMark onSeen={onSeen} />}
        <ChatLineItem line={message} character={characterOf(message)} continued={!unseenFromHere && continues(messages[at - 1], message)} />
      </Fragment>
    );
  });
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

// what leads the traces of the host's tools instead of a portrait, and that of the players' vote for more time
const HOST_GLYPHS: Partial<Record<LogEntry['kind'], GlyphName>> = { UndoLog: 'UNDO', WaitRevealedLog: 'REVEAL', TimeAddedLog: 'TIMER' };

function Line({ line, entering, onReplay }: { line: LogLine; entering: boolean; onReplay?(line: string): void }) {
  const table = useTable();
  const token = line.character ? characterArt(line.character) : null;
  const hostGlyph = HOST_GLYPHS[line.entry.kind];
  const ref = useRef<HTMLLIElement>(null);
  // once, as it comes: a turn closed and opened again shows it as it is
  const enters = useRef(entering);
  useLayoutEffect(() => {
    if (enters.current && typeof ref.current?.animate === 'function') {
      ref.current.animate(ENTER, { duration: 1200, easing: 'ease-out' });
    }
  }, []);
  if (line.piles) {
    // the rows of the check's overview, in the words' column
    return (
      <li ref={ref} className="scope game piles" data-line={line.key}>
        <span className="line-token" />
        <dl className="check-overview">
          <PileRows id={line.key} piles={line.piles} />
        </dl>
        {onReplay && <ReplayButton onClick={() => onReplay(line.key)} />}
      </li>
    );
  }
  return (
    <li ref={ref} className={line.actor !== null ? 'scope' : 'scope game'} data-line={line.key}>
      <span className="line-token">
        {hostGlyph ? <Glyph name={hostGlyph} /> : token && <ArtImg art={token} />}
      </span>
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
        {onReplay && <ReplayButton onClick={() => onReplay(line.key)} />}
      </div>
    </li>
  );
}
