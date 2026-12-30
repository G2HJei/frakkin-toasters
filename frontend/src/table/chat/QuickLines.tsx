import { useState, type ReactNode } from 'react';
import { useCardsForCheck } from '../../input/cardsForCheck';
import { constantLabel } from '../../labels/describe';
import { useChatStore } from '../../live/chatStore';
import { useGameStore } from '../../live/gameStore';
import type { GameProjection, PlayerProjection } from '../../wire/types';
import { useTable } from '../tableContext';
import { lineText, LINE_KINDS, momentOf, pledgeOf, TALK, type LineKind, type Moment, type Pledged, type SimpleTemplate, type TalkLine } from './lines';

export interface Speaker {
  game: GameProjection;
  me: PlayerProjection;
}

/** The player whose lines count at this table: nobody listens to a revealed Cylon or an eliminated player. */
export function useSpeaker(): Speaker | null {
  const { game } = useTable();
  const viewer = game?.viewer;
  if (!game || game.outcome || viewer?.kind !== 'PlayerViewer') {
    return null;
  }
  const me = (game.players ?? []).find((player) => player.number === viewer.playerNumber);
  return me?.character && !me.revealedCylon && !me.eliminated ? { game, me } : null;
}

interface SayProps extends Speaker {
  say(text: string): void;
}

export interface QuickLinesProps extends SayProps {
  id?: string;
}

/** The lines the bots understand, those that fit now first: a click says one. */
export function QuickLines({ id, game, me, say }: QuickLinesProps) {
  const log = useGameStore((state) => state.log);
  const messages = useChatStore((state) => state.messages);
  const moment = momentOf(game, me, log, messages);
  const others = LINE_KINDS.filter((kind) => !moment.fits.includes(kind));
  const row = (kind: LineKind) => <LineRow key={kind} kind={kind} game={game} me={me} moment={moment} say={say} />;
  return (
    <div id={id} className="quick-lines" role="group" aria-label="quick lines">
      {moment.fits.length > 0 && (
        <ul className="quick-list" aria-label="for now">
          {moment.fits.map(row)}
        </ul>
      )}
      <ul className={moment.fits.length > 0 ? 'quick-list other' : 'quick-list'} aria-label="other lines">
        {others.map(row)}
      </ul>
    </div>
  );
}

interface RowProps extends SayProps {
  moment: Moment;
}

function LineRow({ kind, ...props }: RowProps & { kind: LineKind }) {
  const { say, moment } = props;
  switch (kind) {
    case 'PLEDGE':
    case 'PLAYING':
      return <CardsRow template={kind} {...props} />;
    case 'SOLO':
      return <SoloRow say={say} />;
    case 'OFFER':
      // another card asked for is another offer
      return <OfferRow key={moment.asked} {...props} />;
    case 'SAVE':
      return (
        <>
          <Row line={{ template: 'SAVE_CANT_PASS' }} say={say} />
          <Row line={{ template: 'SAVE_COSTS_LITTLE' }} say={say} />
        </>
      );
    case 'ORDER':
      return <OrderRow {...props} />;
    case 'ROLL':
      return <Row line={{ template: 'ROLL' }} say={say} />;
    case 'CLAIM':
      return <ClaimRow key={moment.seen?.character} {...props} />;
    case 'DENIAL':
      return <Row line={{ template: 'DENIAL' }} say={say} />;
  }
}

function Row({ line, say, children }: { line: TalkLine; say(text: string): void; children?: ReactNode }) {
  const text = lineText(line);
  return (
    <li>
      <button type="button" className="quick-line cf" onClick={() => say(text)}>
        {text}
      </button>
      {children}
    </li>
  );
}

const KINDS = ['high', 'mid', 'low'] as const;
// more than a hand holds
const MOST = 10;

type CardsTemplate = 'PLEDGE' | 'PLAYING';

const CARDS_LABELS: Record<CardsTemplate, string> = { PLEDGE: 'the cards you promise', PLAYING: 'the cards you play' };

// His counts start from the cards he picked, and again as he picks others.
function CardsRow({ template, game, say }: RowProps & { template: CardsTemplate }) {
  const picked = pledgeOf(
    useCardsForCheck((state) => state.cards),
    template === 'PLEDGE' ? game.skillCheck : null,
  );
  return <Counters key={KINDS.map((kind) => picked[kind]).join()} template={template} picked={picked} say={say} />;
}

function Counters({ template, picked, say }: { template: CardsTemplate; picked: Pledged; say(text: string): void }) {
  const [counts, setCounts] = useState(picked);
  const none = KINDS.every((kind) => counts[kind] === 0);
  const text = lineText({ template, ...counts });
  return (
    <li>
      <button type="button" className="quick-line cf" disabled={none} onClick={() => say(text)}>
        {none ? `${text}…` : text}
      </button>
      <span className="quick-counters" role="group" aria-label={CARDS_LABELS[template]}>
        {KINDS.map((kind) => (
          <span key={kind} className="quick-counter" role="group" aria-label={`${kind} cards`}>
            <button type="button" aria-label={`one ${kind} card less`} disabled={counts[kind] === 0} onClick={() => setCounts({ ...counts, [kind]: counts[kind] - 1 })}>
              −
            </button>
            <span title={BRACKET_TITLES[kind]}>
              <b>{counts[kind]}</b> {kind}
            </span>
            <button type="button" aria-label={`one ${kind} card more`} disabled={counts[kind] === MOST} onClick={() => setCounts({ ...counts, [kind]: counts[kind] + 1 })}>
              +
            </button>
          </span>
        ))}
      </span>
    </li>
  );
}

const BRACKET_TITLES: Record<(typeof KINDS)[number], string> = {
  high: `strength ${TALK.brackets.HIGH} or 6`,
  mid: `strength ${TALK.brackets.MID} or ${TALK.brackets.HIGH - 1}`,
  low: `strength 0 to ${TALK.brackets.MID - 1}`,
};

const ALONE = '';

function SoloRow({ say }: { say(text: string): void }) {
  const [card, setCard] = useState(ALONE);
  return (
    <Row line={card === ALONE ? { template: 'SOLO' } : { template: 'SOLO_WITH', card }} say={say}>
      <select aria-label="the card it takes" value={card} onChange={(event) => setCard(event.target.value)}>
        <option value={ALONE}>without another card</option>
        {TALK.soloCards.map((one) => (
          <option key={one} value={one}>
            with {TALK.cards[one]}
          </option>
        ))}
      </select>
    </Row>
  );
}

function OfferRow({ me, moment, say }: RowProps) {
  const cards = Object.keys(TALK.cards);
  const held = cards.filter((card) => (me.skillCards?.cards ?? []).some((one) => one.type === card));
  const rest = cards.filter((card) => !held.includes(card));
  const [chosen, setCard] = useState<string | null>(null);
  const card = chosen ?? moment.asked ?? held[0] ?? rest[0];
  const options = (some: string[]) =>
    some.map((one) => (
      <option key={one} value={one}>
        {TALK.cards[one]}
      </option>
    ));
  return (
    <Row line={{ template: 'OFFER', card }} say={say}>
      <select aria-label="the card to play" value={card} onChange={(event) => setCard(event.target.value)}>
        {held.length > 0 && <optgroup label="In your hand">{options(held)}</optgroup>}
        <optgroup label="Not in your hand">{options(rest)}</optgroup>
      </select>
    </Row>
  );
}

const PROMISES: (SimpleTemplate | 'ORDER_USE_LOCATION')[] = ['ORDER', 'ORDER_ESCORT', 'ORDER_ATTACK', 'ORDER_PLAY_CARD', 'ORDER_USE_LOCATION'];

function OrderRow({ game, me, say }: RowProps) {
  const inSickbay = me.location === 'SICKBAY';
  const promises = inSickbay ? [...PROMISES, 'ORDER_LEAVE_SICKBAY' as const] : PROMISES;
  const locations = locationsOf(game);
  const [chosen, setPromise] = useState<string | null>(null);
  const [place, setPlace] = useState<string | null>(null);
  const promise = promises.find((one) => one === chosen) ?? (inSickbay ? 'ORDER_LEAVE_SICKBAY' : 'ORDER');
  const location = place ?? (me.location && locations.includes(me.location) ? me.location : locations[0]);
  return (
    <Row line={promise === 'ORDER_USE_LOCATION' ? { template: promise, location } : { template: promise }} say={say}>
      <select aria-label="what you promise" value={promise} onChange={(event) => setPromise(event.target.value)}>
        {promises.map((one) => (
          <option key={one} value={one}>
            {promiseLabel(one)}
          </option>
        ))}
      </select>
      {promise === 'ORDER_USE_LOCATION' && (
        <select aria-label="the location" value={location} onChange={(event) => setPlace(event.target.value)}>
          {locations.map((one) => (
            <option key={one} value={one}>
              {TALK.locations[one]}
            </option>
          ))}
        </select>
      )}
    </Row>
  );
}

// the promise after the colon, a location still to choose
function promiseLabel(template: string): string {
  const promise = (TALK.templates[template] ?? '').split(': ')[1];
  return promise ? promise.replace(/\{\w+}/, '…') : 'without a promise';
}

function locationsOf(game: GameProjection): string[] {
  return [
    ...(game.galactica?.locations ?? []),
    ...(game.pegasus?.locations ?? []),
    ...(game.demetrius ?? []),
    ...(game.rebelBasestar?.locations ?? []),
    ...(game.newCaprica?.locations ?? []),
  ].flatMap(({ location }) => (location && TALK.locations[location] ? [location as string] : []));
}

function ClaimRow({ game, me, moment, say }: RowProps) {
  const players = (game.players ?? []).filter((player) => player.number !== me.number && player.character && !player.revealedCylon);
  const [chosen, setCharacter] = useState<string | null>(null);
  const [verdict, setVerdict] = useState<'CYLON' | 'HUMAN' | null>(null);
  if (players.length === 0) {
    return null;
  }
  const character = chosen ?? moment.seen?.character ?? (players[0].character as string);
  const template = verdict ?? (moment.seen && !moment.seen.cylon ? 'HUMAN' : 'CYLON');
  return (
    <Row line={{ template, character }} say={say}>
      <select aria-label="the character" value={character} onChange={(event) => setCharacter(event.target.value)}>
        {players.map((player) => (
          <option key={player.number} value={player.character as string}>
            {constantLabel('Character', player.character)}
          </option>
        ))}
      </select>
      <select aria-label="human or Cylon" value={template} onChange={(event) => setVerdict(event.target.value === 'HUMAN' ? 'HUMAN' : 'CYLON')}>
        <option value="CYLON">a Cylon</option>
        <option value="HUMAN">human</option>
      </select>
    </Row>
  );
}
