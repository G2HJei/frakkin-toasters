import { Fragment, useEffect, useId, useRef, useState, type FormEvent, type ReactNode } from 'react';
import { create } from 'zustand';
import { ArtImg } from '../../art/Art';
import { Glyph } from '../../art/Glyph';
import { characterArt } from '../../art/images';
import { useCardsForCheck } from '../../input/cardsForCheck';
import { constantLabel, shortName } from '../../labels/describe';
import { useHotkey } from '../hotkey';
import { useReference } from '../reference/ReferenceDrawer';
import { Segmented } from '../settings/Setting';
import { TableDialog } from '../TableDialog';
import { CardCounters } from './CardCounters';
import { LineChoice, LinePill } from './LinePill';
import { countsText, holds, lineText, locationsOf, othersOf, pledgeOf, promisesOf, TALK, type LineKind, type Pledged, type SimpleTemplate, type TalkLine } from './lines';
import { questionsNow, type Question } from './replies';
import { useTableTalk, type TableTalk } from './tableTalk';
import { questionLine, soloCards } from './typeAhead';

interface QuickLinesState {
  open: boolean;
  // the bot his questions name, by its character; null for everyone
  asked: string | null;
  show(asked?: string | null): void;
  ask(character: string | null): void;
  hide(): void;
}

/** Whether the quick lines lie over the table: the chat's button, a bot's portrait in it and the Q key open them. */
export const useQuickLines = create<QuickLinesState>((set) => ({
  open: false,
  asked: null,
  show: (asked = null) => {
    useReference.getState().close();
    set({ open: true, asked });
  },
  ask: (asked) => set({ asked }),
  hide: () => set({ open: false }),
}));

const hide = () => useQuickLines.getState().hide();

// Q opens the quick lines and closes them again
function toggleQuickLines() {
  const lines = useQuickLines.getState();
  if (lines.open) {
    lines.hide();
  } else {
    lines.show();
  }
}

/** The lines the bots understand, for a player they listen to. Each opening starts afresh, from what fits now. */
export function QuickLinesDialog() {
  const talk = useTableTalk();
  return talk && <Dialog talk={talk} />;
}

function Dialog({ talk }: { talk: TableTalk }) {
  const open = useQuickLines((state) => state.open);
  useHotkey('q', toggleQuickLines);
  return (
    <TableDialog open={open} label="quick lines" title="Quick lines" className="quick-lines-dialog" onClose={hide}>
      {open && <QuickLines talk={talk} />}
    </TableDialog>
  );
}

// What he chose in the lines, each from what fits the moment until then.
interface Choices {
  counts?: Pledged;
  solo?: string;
  offer?: string;
  promise?: string;
  location?: string;
  character?: string;
  verdict?: 'CYLON' | 'HUMAN';
  play?: string;
}

interface QuickLine {
  id: string;
  line: TalkLine;
  // its words with the choices in their place, where it has any
  words?: ReactNode;
  // what he counts beside it
  counters?: ReactNode;
}

/** He picks a line, reads it as it will be said, and says it. A choice he makes in a line picks that one. */
function QuickLines({ talk }: { talk: TableTalk }) {
  const { game, bots } = talk;
  const group = useId();
  const chosenBot = useQuickLines((state) => state.asked);
  const asked = bots.some((bot) => bot.character === chosenBot) ? chosenBot : null;
  const cards = useCardsForCheck((state) => state.cards);
  const [choices, setChoices] = useState<Choices>({});
  const [pickedId, setPicked] = useState<string | null>(null);
  const change = (id: string, change: Choices) => {
    setChoices({ ...choices, ...change });
    setPicked(id);
  };

  const lines = talk.moment.fits.flatMap((kind) => linesOf(kind, talk, cards, choices, change));
  const questions = bots.length > 0 ? questionsNow(game).map((question) => questionOf(question, asked, choices, change)) : [];
  const picked = [...lines, ...questions].find(({ id, line }) => id === pickedId && !isEmpty(line))?.line;
  const text = picked ? lineText(picked) : null;

  const say = (event: FormEvent) => {
    event.preventDefault();
    if (text !== null && talk.say(text)) {
      hide();
    }
  };
  const pill = ({ id, line, words, counters }: QuickLine) => {
    const label = isEmpty(line) ? `${lineText(line)}…` : lineText(line);
    const one = (
      <LinePill key={id} group={group} text={label} picked={id === pickedId && !isEmpty(line)} disabled={isEmpty(line)} onPick={() => setPicked(id)}>
        {words ?? label}
      </LinePill>
    );
    return counters ? (
      <div key={id} className="quick-counted">
        {one}
        {counters}
      </div>
    ) : (
      one
    );
  };
  return (
    <form className="quick-lines" onSubmit={say}>
      <div className="quick-scroll">
        <div className="quick-list" role="group" aria-label="lines for now">
          {lines.map(pill)}
        </div>
        {questions.length > 0 && (
          <Questions talk={talk} asked={asked}>
            {questions.map(pill)}
          </Questions>
        )}
      </div>
      <div className="quick-say">
        <p className={text === null ? 'quick-preview muted' : 'quick-preview'} aria-live="polite">
          {text === null ? (
            'Pick a line to say'
          ) : (
            <>
              <Glyph name="LINES" />
              {text}
            </>
          )}
        </p>
        <button type="submit" className="primary" disabled={text === null}>
          Say it
        </button>
      </div>
    </form>
  );
}

const EVERYONE = 'EVERYONE';

/** What the bots answer now: of everyone, whoever has something to say; a bot asked by name always. */
function Questions({ talk, asked, children }: { talk: TableTalk; asked: string | null; children: ReactNode }) {
  // opened from a bot's portrait for these, which stand last
  const section = useRef<HTMLDivElement>(null);
  const [named] = useState(asked !== null);
  useEffect(() => {
    if (named) {
      section.current?.scrollIntoView?.({ block: 'nearest' });
    }
  }, [named]);
  const names = talk.bots.map((bot) => ({ character: bot.character as string, full: constantLabel('Character', bot.character) }));
  // Saul and Ellen Tigh share their short one
  const shared = (name: string) => names.filter(({ full }) => shortName(full) === shortName(name)).length > 1;
  return (
    <div ref={section} className="ask-bots" role="group" aria-label="ask the bots">
      <Segmented
        name="whom to ask"
        options={[EVERYONE, ...names.map(({ character }) => character)]}
        labels={{
          [EVERYONE]: 'Everyone',
          ...Object.fromEntries(
            names.map(({ character, full }) => [
              character,
              <>
                <Portrait character={character} />
                {shared(full) ? full : shortName(full)}
              </>,
            ]),
          ),
        }}
        value={asked ?? EVERYONE}
        onChange={(character) => useQuickLines.getState().ask(character === EVERYONE ? null : character)}
      />
      <div className="quick-list" role="group" aria-label="questions">
        {children}
      </div>
    </div>
  );
}

function Portrait({ character }: { character: string }) {
  const portrait = characterArt(character);
  return (
    portrait && (
      <span aria-hidden="true">
        <ArtImg art={portrait} preview={false} />
      </span>
    )
  );
}

// a pledge of no cards yet
function isEmpty(line: TalkLine): boolean {
  return 'high' in line && countsText(line) === '';
}

// The template's words, with what stands for each thing it names.
function wordsOf(template: string, named: Record<string, ReactNode> = {}): ReactNode {
  return (TALK.templates[template] ?? '').split(/\{(\w+)}/).map((piece, at) => <Fragment key={at}>{at % 2 === 1 ? named[piece] : piece}</Fragment>);
}

const simple = (template: SimpleTemplate): QuickLine => ({ id: template, line: { template } });

const ALONE = '';

type Change = (id: string, change: Choices) => void;

function linesOf(kind: LineKind, { game, me, moment }: TableTalk, cards: Parameters<typeof pledgeOf>[0], choices: Choices, change: Change): QuickLine[] {
  switch (kind) {
    case 'PLEDGE':
    case 'PLAYING': {
      const counts = choices.counts ?? pledgeOf(cards, kind === 'PLEDGE' ? game.skillCheck : null);
      const line: TalkLine = { template: kind, ...counts };
      return [
        {
          id: kind,
          line,
          counters: <CardCounters label={kind === 'PLEDGE' ? 'the cards you promise' : 'the cards you play'} counts={counts} onChange={(next) => change(kind, { counts: next })} />,
        },
      ];
    }
    case 'SOLO': {
      const solo = lineText({ template: 'SOLO' });
      const askable = soloCards(moment);
      const card = askable.find((one) => one === choices.solo);
      return [
        {
          id: kind,
          line: card ? { template: 'SOLO_WITH', card } : { template: 'SOLO' },
          words: (
            <>
              {solo}{' '}
              {askable.length > 0 && (
                <LineChoice label="the card it takes" value={card ?? ALONE} onChange={(value) => change(kind, { solo: value })}>
                  <option value={ALONE}>without another card</option>
                  {askable.map((one) => (
                    <option key={one} value={one}>
                      {lineText({ template: 'SOLO_WITH', card: one }).slice(solo.length).trim()}
                    </option>
                  ))}
                </LineChoice>
              )}
            </>
          ),
        },
      ];
    }
    case 'OFFER': {
      const held = moment.playable.filter((card) => holds(me, card));
      // a hidden Cylon may offer one he doesn't hold
      const rest = moment.playable.filter((card) => !held.includes(card));
      const card = moment.playable.find((one) => one === choices.offer) ?? moment.asked ?? held[0] ?? rest[0];
      const words = wordsOf(kind, {
        card: (
          <LineChoice label="the card to play" value={card} onChange={(value) => change(kind, { offer: value })}>
            {held.length > 0 && <optgroup label="In your hand">{held.map(cardOption)}</optgroup>}
            {rest.length > 0 && <optgroup label="Not in your hand">{rest.map(cardOption)}</optgroup>}
          </LineChoice>
        ),
      });
      return [{ id: kind, line: { template: kind, card }, words }];
    }
    case 'SAVE':
      return [simple('SAVE_CANT_PASS'), simple('SAVE_COSTS_LITTLE'), simple('CAN_PASS')];
    case 'ORDER': {
      const promises = promisesOf(me);
      const locations = locationsOf(game);
      const promise = promises.find((one) => one === choices.promise) ?? (me.location === 'SICKBAY' ? 'ORDER_LEAVE_SICKBAY' : 'ORDER');
      const location = choices.location ?? (me.location && locations.includes(me.location) ? me.location : locations[0]);
      const words = (
        <>
          {wordsOf(kind)}{' '}
          <LineChoice label="what you promise" value={promise} onChange={(value) => change(kind, { promise: value })}>
            {promises.map((one) => (
              <option key={one} value={one}>
                {promiseLabel(one)}
              </option>
            ))}
          </LineChoice>{' '}
          {promise === 'ORDER_USE_LOCATION' && (
            <LineChoice label="the location" value={location} onChange={(value) => change(kind, { location: value })}>
              {locations.map((one) => (
                <option key={one} value={one}>
                  {TALK.locations[one]}
                </option>
              ))}
            </LineChoice>
          )}
        </>
      );
      return [{ id: kind, line: promise === 'ORDER_USE_LOCATION' ? { template: promise, location } : { template: promise }, words }];
    }
    case 'ROLL':
    case 'DENIAL':
      return [simple(kind)];
    case 'CLAIM': {
      const characters = othersOf(game, me);
      if (characters.length === 0) {
        return [];
      }
      const character = choices.character ?? moment.seen?.character ?? characters[0];
      const verdict = choices.verdict ?? (moment.seen && !moment.seen.cylon ? 'HUMAN' : 'CYLON');
      const words = (
        <>
          <LineChoice label="the character" value={character} onChange={(value) => change(kind, { character: value })}>
            {characters.map((one) => (
              <option key={one} value={one}>
                {TALK.characters[one]}
              </option>
            ))}
          </LineChoice>{' '}
          <LineChoice label="human or Cylon" value={verdict} onChange={(value) => change(kind, { verdict: value === 'HUMAN' ? 'HUMAN' : 'CYLON' })}>
            {(['CYLON', 'HUMAN'] as const).map((one) => (
              <option key={one} value={one}>
                {(TALK.templates[one] ?? '').replace('{character}', '').trim()}
              </option>
            ))}
          </LineChoice>
        </>
      );
      return [{ id: kind, line: { template: verdict, character }, words }];
    }
  }
}

function questionOf(question: Question, asked: string | null, choices: Choices, change: Change): QuickLine {
  const id = `ASK_${question}`;
  const card = choices.play ?? TALK.soloCards[0] ?? '';
  const line = questionLine(question, asked, card);
  const words = wordsOf(line.template, {
    character: asked && TALK.characters[asked],
    card: (
      <LineChoice label="the card to ask for" value={card} onChange={(value) => change(id, { play: value })}>
        {TALK.soloCards.map(cardOption)}
      </LineChoice>
    ),
  });
  return { id, line, words };
}

function cardOption(card: string) {
  return (
    <option key={card} value={card}>
      {TALK.cards[card]}
    </option>
  );
}

// the promise after the colon, a location still to choose
function promiseLabel(template: string): string {
  const promise = (TALK.templates[template] ?? '').split(': ')[1];
  return promise ? promise.replace(/\{\w+}/, '…') : 'without a promise';
}
