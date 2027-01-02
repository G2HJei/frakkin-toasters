// A player's mat: a strip that tells what he has by icons and counts, and under it, while the mat is open, the titles and
// the cards themselves.
import { Fragment, useLayoutEffect, useRef, useState, type CSSProperties, type ReactNode } from 'react';
import { ArtImg, CardBack, CardTile, SkillCardBack, TargetHint, usePreview } from '../../art/Art';
import { Glyph } from '../../art/Glyph';
import { cardArt, characterArt, deckBackArt, MUTINEER_ICON, skillBackArt, skillCardArt, titleArt, titleIcon, tokenArt, traumaArt, type ArtRef, type CardEnum, type TitleName } from '../../art/images';
import { targetKey, type Target } from '../../input/answers';
import { anchorOf, litHint, useAnswering, usePiece, type Offer } from '../../input/boardAnswers';
import { constantLabel, playerLabel, skillCardLabel } from '../../labels/describe';
import { characterSkillSet, characterType } from '../../wire/schema';
import type { HiddenCards, PlayerProjection, QuorumCardInPlay, SkillCard } from '../../wire/types';
import { CargoIcons } from '../board/resources';
import { signed, useChanges } from '../changes';
import { Notes, NotesButton, useNotes } from '../notes/Notes';
import { faceDown, useRevealHandlers, type RevealSection } from '../reveal';
import { sortSkillCards } from '../skillCards';
import { knowingPlayer, placedCivilian, shownCharacter, useTable } from '../tableContext';
import { Badge, TitleBadge } from './Badge';
import { Cascade, useCardAnswers, useShown, type CardAnswer, type CascadeCard, type Shown } from './Cascade';
import { useUnfolding } from './openMat';
import { SeatPresence } from './SeatPresence';
import { SeatTimer } from './SeatTimer';

export function PlayerMat({ player, open = false, reach = 0, kept = false, home = false, onKeep, onClose }: {
  player: PlayerProjection;
  open?: boolean;
  // how high its open part is at least
  reach?: number;
  // whether it stays open without the mouse
  kept?: boolean;
  // the one that is open while no other is
  home?: boolean;
  // without it the mat is only shown, beside the sheet of a character on the board
  onKeep?(): void;
  onClose?(): void;
}) {
  const table = useTable();
  const game = table.game;
  const turn = game?.turn;
  const mine = viewerIs(game, player.number);
  const pictured = shownCharacter(player);
  const name = playerLabel(player.number, pictured);
  const user = table.userName(player.number);
  const where = player.eliminated ? 'out of the game' : player.location ? constantLabel('Location', player.location) : player.character ? 'off the board' : 'no character yet';
  const { offer, onTarget } = useAnswering();
  // named as a player, by his character, or as whose turn it is
  const named: Target[] = [
    { type: 'player', playerNumber: player.number },
    ...(player.character ? [{ type: 'piece', piece: `character:${player.character}` } as const] : []),
    ...(turn?.currentPlayer === player.number ? [{ type: 'piece', piece: 'current-player' } as const] : []),
  ];
  const target = named.find((candidate) => offer.targets.has(targetKey(candidate)));
  const asked = target !== undefined && asksForPlayer(offer);
  const phase = useUnfolding(open);
  const held = useHeld(player);
  const writes = useNotes((state) => state.open && state.saved !== null) && mine && open;
  const close = writes ? () => useNotes.getState().hide() : onClose;
  const seat = table.seatState(player.number);
  const host = table.hostSeat === player.number;
  const classes = [
    'player',
    'mat',
    onKeep ? '' : 'cf',
    open ? 'open' : '',
    open && kept && !home ? 'kept' : '',
    turn?.actingPlayer === player.number ? 'acting' : '',
    player.revealedCylon ? 'cylon' : '',
    player.eliminated ? 'eliminated' : '',
    asked ? 'target' : '',
    named.some((candidate) => offer.picked.has(targetKey(candidate))) ? 'picked' : '',
  ];
  return (
    <article
      className={classes.filter(Boolean).join(' ')}
      data-player={player.number}
      data-flight={`mat-${player.number}`}
      data-motion-in={`mat-${player.number}`}
      onClick={asked ? (event) => onTarget(target, anchorOf(event)) : onKeep}
    >
      <header
        className="mat-head"
        onClick={
          asked || !onKeep
            ? undefined
            : (event) => {
                event.stopPropagation();
                if (open && kept) {
                  close?.();
                } else {
                  onKeep();
                }
              }
        }
      >
        <Portrait player={player} name={name} picks={asked || !onKeep} />
        <div className="mat-who">
          <p className="who">
            <strong data-motion={`name:${pictured ?? ''}`}>{name}</strong>
          </p>
          <div className="mat-where">
            <p className="where" data-motion={`where:${where}`}>
              <Glyph name="LOCATION" />
              {where}
            </p>
            {!player.eliminated && <SeatTimer seat={player.number} approximate={!mine && !!onKeep} />}
          </div>
          {(mine || user || seat || host) && (
            <p className="mat-user">
              {mine && <em className="you">you</em>}
              <SeatPresence state={seat} />
              {user && <span className="user">{user}</span>}
              {host && <span className="presence-chip host">host</span>}
            </p>
          )}
        </div>
        {open ? (
          <span className="mat-tools">
            {mine && <NotesButton onOpen={onKeep} />}
            <button
              type="button"
              className="mat-close"
              aria-label={writes ? 'Close the notes' : `Close the mat of ${name}`}
              title="Close"
              onClick={(event) => {
                event.stopPropagation();
                close?.();
              }}
            >
              ✕
            </button>
          </span>
        ) : onKeep ? (
          // also opens a mat whose click picks its player
          <button
            type="button"
            className="mat-has"
            aria-label={`Open the mat of ${name}`}
            onClick={(event) => {
              event.stopPropagation();
              onKeep();
            }}
          >
            <Insignias held={held} />
          </button>
        ) : (
          <span className="mat-has">
            <Insignias held={held} />
          </span>
        )}
      </header>
      {writes ? <Notes /> : phase && <OpenPart player={player} held={held} phase={phase} reach={reach} target={asked ? undefined : target} onKeep={asked ? undefined : onKeep} />}
    </article>
  );
}

/**
 * Whether what is asked for is a player, so that a click on his mat picks him: something is picked already, or only
 * players are lit. Before that, e.g. as an action starts with an "Executive Order" in the hand, it opens the mat.
 */
function asksForPlayer(offer: Offer): boolean {
  const started = !offer.elements && (offer.unpicks?.size ?? 0) > 0;
  return started || [...offer.targets.keys()].every((key) => PLAYERS.test(key));
}

const PLAYERS = /^(player:|piece:character:|piece:current-player$)/;

/** The sheet shows on a click, which is the player's where a click picks him, and his ability's where that is lit. */
function Portrait({ player, name, picks }: { player: PlayerProjection; name: string; picks: boolean }) {
  const pictured = shownCharacter(player);
  const art = characterArt(pictured);
  const ability = usePiece(`ability:${player.number}`);
  // the click on a portrait whose sheet shows closes it (closeOnClick.ts)
  const closes = useRef(false);
  const sheet =
    art && !picks && !ability.lit
      ? {
          role: 'button',
          'aria-label': `The character sheet of ${name}`,
          onPointerDown: (event: React.PointerEvent) => {
            closes.current = usePreview.getState().source === event.currentTarget;
          },
          onClick: (event: React.MouseEvent) => {
            event.stopPropagation();
            if (!closes.current) {
              usePreview.getState().show(art, anchorOf(event), null, event.currentTarget);
            }
            closes.current = false;
          },
        }
      : {};
  return (
    <div className="portrait">
      <span
        className={['avatar-frame', player.eliminated ? 'crossed-out' : '', ability.lit ? 'target' : '', ability.picked ? 'picked' : ''].filter(Boolean).join(' ')}
        data-motion={`portrait:${pictured ?? ''}${player.eliminated ? ':out' : ''}`}
        aria-label={ability.hint ?? undefined}
        {...sheet}
        {...ability.handlers}
      >
        {ability.hint && <TargetHint text={ability.hint} html />}
        {art ? <ArtImg art={art} className="avatar" preview={false} /> : <span className="avatar empty" />}
      </span>
      {/* a revealed Cylon draws 2 cards of any colors instead (rule 8.2.2.3), a Cylon Leader his skill set, infiltrating or not (rule 8.2.2.4) */}
      {(!player.revealedCylon || characterType(player.character) === 'CYLON_LEADER') && <SkillStrip character={player.character} />}
    </div>
  );
}

function SkillStrip({ character }: { character: string | null | undefined }) {
  const skillSet = characterSkillSet(character);
  if (skillSet.length === 0) {
    return null;
  }
  const label = `Skills: ${skillSet.map((option) => `${option.count} ${option.colors.map((color) => constantLabel('SkillCardColor', color)).join(' or ')}`).join(', ')}`;
  return (
    <span className="skill-strip" data-motion={`skills:${character}`} role="img" aria-label={label} title={label}>
      {skillSet.flatMap((option, line) =>
        Array.from({ length: option.count }, (_, card) => (
          <span key={`${line}-${card}`} className="skill-cell" data-colors={option.colors.join(' ')} style={{ background: cellBackground(option.colors) }} />
        )),
      )}
    </span>
  );
}

function cellBackground(colors: string[]): string {
  const [first, second] = colors.map((color) => `var(--${color.toLowerCase()})`);
  return second ? `linear-gradient(to bottom right, ${first} 50%, ${second} 50%)` : first;
}

interface HeldPile {
  pile: string;
  label: string;
  // whose back its face down cards show
  back: ArtRef | null;
  deck: string | null;
  // face up to everyone
  revealed: CascadeCard[];
  // face down, but the viewer's own
  own: CascadeCard[];
  // face down to the viewer, with what a sandbox shows of them on hover
  backs: number;
  hidden: RevealSection[];
  // the cards of his the viewer looked at, whether he still holds them or not: nothing tells which of the face down
  // cards they are
  seen: CascadeCard[];
}

interface Held {
  player: PlayerProjection;
  titles: (CascadeCard & { name: TitleName; art: ArtRef })[];
  nukes: number;
  hand: HeldPile | null;
  piles: HeldPile[];
}

const NOT_ASKED: CardAnswer = { lit: false, picked: false, hint: null, act: () => '', answer: () => {} };

/** What a player holds, as the viewer may see it. */
function useHeld(player: PlayerProjection): Held {
  const table = useTable();
  const answers = useCardAnswers();
  const game = table.game;
  const titles = game?.titles;
  const holds = (character: string | null | undefined) => !!character && character === player.character;
  const president = holds(titles?.president);
  // Face up only in a live game, for the viewer whose cards they are; a sandbox shows backs like an observer sees them,
  // but the asked player's own, which the sandbox answers for as he would.
  const ownCards = !table.sandbox || table.askedPlayer === player.number;

  const pile = <T extends string>(name: string, label: string, enumName: CardEnum, cards: HiddenCards<T> | null | undefined, seen: T[] = []): HeldPile | null => {
    if (!cards) {
      return null;
    }
    const revealed = cards.revealed ?? [];
    // who may see the pile gets all of it, the revealed cards among them
    const down = cards.cards ? faceDown(cards.cards, revealed) : null;
    const open = down !== null && ownCards;
    const backs = open ? 0 : (down?.length ?? cards.count);
    const looked = open ? [] : seen;
    if (revealed.length + backs + looked.length + (open ? down.length : 0) === 0) {
      return null;
    }
    const face = (card: T) => <CardTile art={cardArt(enumName, card)} label={constantLabel(enumName, card)} preview={false} />;
    const shown = (card: T, copy?: number): CascadeCard => ({ id: `${name}:${card}:${copy ?? 'revealed'}`, face: face(card), ...answers({ type: 'card', deck: enumName, card, copy }) });
    return {
      pile: name,
      label,
      back: deckBackArt(DECKS[enumName] ?? null),
      deck: DECKS[enumName] ?? null,
      revealed: revealed.map((card) => shown(card)),
      own: open ? down.map((card, index) => shown(card, copyOf(down, index))) : [],
      backs,
      hidden: [{ title: label, cards: (open ? [] : (down ?? [])).map((card) => ({ art: cardArt(enumName, card), label: constantLabel(enumName, card) })), hidden: true }],
      seen: looked.map((card, index) => ({ id: `${name}:${card}:seen:${copyOf(looked, index)}`, face: face(card), ...NOT_ASKED })),
    };
  };

  const hand = (): HeldPile | null => {
    const held = player.skillCards;
    if (!held || held.count === 0) {
      return null;
    }
    const cards = held.cards ? sortSkillCards(held.cards) : null;
    const open = cards !== null && ownCards;
    return {
      pile: 'SKILL',
      label: 'Skill Cards',
      back: skillBackArt(),
      deck: null,
      revealed: [],
      own: open
        ? cards.map((card, index) => {
            const copy = copyOf(cards, index, sameSkillCard);
            return {
              id: `SKILL:${card.type}:${card.value}:${copy}`,
              face: <CardTile art={skillCardArt(card)} label={skillCardLabel(card)} className={`skill-${(card.type ?? '').toLowerCase()}`} preview={false} />,
              ...answers({ type: 'card', deck: 'SkillCard', card, copy }),
            };
          })
        : [],
      backs: open ? 0 : held.count,
      hidden: [{ title: 'Skill Cards', cards: (open ? [] : (cards ?? [])).map((card) => ({ art: skillCardArt(card), label: skillCardLabel(card) })), hidden: true, hand: true }],
      seen: [],
    };
  };

  const knowing = knowingPlayer(table);
  const seen =
    knowing && knowing.number !== player.number
      ? (knowing.seenLoyaltyCards ?? []).flatMap((look) => (look.ownerPlayerNumber === player.number && look.card ? [look.card] : []))
      : [];
  const inPlay = quorumCardsInPlay(game?.quorumCardsInPlay ?? [], player.number, president);
  const title = (name: TitleName, has: boolean) => {
    const art = titleArt(name);
    return has && art
      ? [{ id: `title:${name}`, name, title: name, art, motion: `title:${name}`, face: <ArtImg art={art} preview={false} />, ...answers({ type: 'piece', piece: `title:${name}` }) }]
      : [];
  };
  const admiral = holds(titles?.admiral);
  return {
    player,
    titles: [...title('PRESIDENT', president), ...title('ADMIRAL', admiral), ...title('CAG', holds(titles?.cag)), ...title('INFILTRATING', player.infiltrating)],
    nukes: admiral ? (game?.nukes ?? 0) : 0,
    hand: hand(),
    piles: [
      pile('LOYALTY', 'Loyalty', 'LoyaltyCard', player.loyaltyCards, seen),
      pile('MOTIVE', 'Motive', 'MotiveCard', player.motiveCards),
      pile('MUTINY', 'Mutiny', 'MutinyCard', player.mutinyCards),
      pile('SUPER_CRISIS', 'Super Crisis', 'SuperCrisisCard', player.superCrisisCards),
      president ? pile('PRESIDENT', 'Quorum', 'QuorumCard', game?.presidentHand) : null,
      // the Quorum Card "Popular Influence" left him to play or discard
      pile('QUORUM', 'Quorum to play', 'QuorumCard', player.quorumCards),
      pile('IN_PLAY', 'Quorum in play', 'QuorumCard', { count: 0, revealed: inPlay, cards: null }),
    ].filter((one) => one !== null),
  };
}

const DECKS: Partial<Record<CardEnum, string>> = {
  LoyaltyCard: 'LOYALTY',
  MotiveCard: 'MOTIVE',
  MutinyCard: 'MUTINY',
  SuperCrisisCard: 'SUPER_CRISIS',
  QuorumCard: 'QUORUM',
};

// The Quorum Cards in play: the ones given to him, and the ones without a holder ("Accept Prophecy") with the
// President.
function quorumCardsInPlay(cards: QuorumCardInPlay[], playerNumber: number, president: boolean): string[] {
  return cards
    .filter((card) => card.holderPlayerNumber === playerNumber || (card.holderPlayerNumber === null && president))
    .flatMap((card) => (card.card ? [card.card] : []));
}

// which of the cards before it in the hand are like it, and itself
function copyOf<T>(cards: T[], index: number, same: (one: T, other: T) => boolean = Object.is): number {
  return cards.slice(0, index + 1).filter((card) => same(card, cards[index])).length;
}

const sameSkillCard = (one: SkillCard, other: SkillCard) => one.type === other.type && one.value === other.value;

export function viewerIs(game: { viewer?: { kind?: string; playerNumber?: number } | null } | null, playerNumber: number): boolean {
  return game?.viewer?.kind === 'PlayerViewer' && game.viewer.playerNumber === playerNumber;
}

const marks = (cards: Pick<CardAnswer, 'lit' | 'picked'>[]) => `${cards.some((card) => card.lit) ? ' target' : ''}${cards.some((card) => card.picked) ? ' picked' : ''}`;

/** What a closed mat tells: what lights in it once it is open lights its icon here, which answers nothing itself. */
function Insignias({ held }: { held: Held }) {
  const { player, titles, nukes, hand, piles } = held;
  const nuke = usePiece('nukes');
  const trauma = usePiece(`trauma:${player.number}`);
  const traumaCount = player.trauma?.count ?? 0;
  return (
    <>
      <span className="insignias">
        <States player={player} />
        {titles.map((title) => (
          <Insignia key={title.name} art={title.art} icon={titleIcon(title.name)} label={title.art.label} title={title.name} className={marks([title])} />
        ))}
        {nukes > 0 && <Insignia art={tokenArt('NUKE')} label={nukesLabel(nukes)} count={nukes} className={marks([nuke])} />}
        {titles.some((title) => title.name === 'ADMIRAL') && <NukesDelta />}
        {player.mutineer && <Insignia art={cardArt('LoyaltyCard', 'MUTINEER')} icon={MUTINEER_ICON} label="Mutineer" />}
        {player.miracleTokens > 0 && <Insignia art={tokenArt('MIRACLE')} label={miraclesLabel(player.miracleTokens)} count={player.miracleTokens > 1 ? player.miracleTokens : undefined} />}
      </span>
      <span className="minis">
        {[...(hand ? [hand] : []), ...piles].map(({ pile, label, back, revealed, own, backs, seen }) => {
          const down = own.length + backs;
          return (
            <span key={pile} className="mini-pile" data-flight={`pile-${player.number}-${pile}`} title={`${label}: ${down + revealed.length}`}>
              {(down > 0 || seen.length > 0) && <Mini art={back} count={down} motion={`mini:${down}`} className={`${seen.length > 0 ? ' known' : ''}${marks(own)}`} />}
              {revealed.length > 0 && <Mini face={revealed[0].face} count={revealed.length} motion={`mini:revealed:${revealed.map((card) => card.id).join()}`} className={marks(revealed)} />}
            </span>
          );
        })}
        {(traumaCount > 0 || trauma.lit) && (
          <span className="mini-pile" data-flight={`pile-${player.number}-TRAUMA`} title={`Trauma: ${traumaCount}`}>
            <Mini art={traumaArt(null)} count={traumaCount} motion={`mini:${traumaCount}`} className={` trauma${marks([trauma])}`} />
          </span>
        )}
      </span>
    </>
  );
}

function Insignia({ art, icon, label, count, title, className = '' }: { art: ArtRef | null; icon?: string; label: string; count?: number; title?: string; className?: string }) {
  return (
    <span className={`insignia${className}`} data-motion={`badge:${label}`} data-title={title} title={label}>
      {icon ? <img className="icon" src={icon} alt={label} draggable={false} /> : art && <ArtImg art={art} preview={false} />}
      {count !== undefined && <b>{count}</b>}
    </span>
  );
}

function Mini({ art, face, count, motion, className }: { art?: ArtRef | null; face?: ReactNode; count: number; motion: string; className: string }) {
  return (
    <span className={`mini${className}`} data-motion={motion}>
      {face ?? (art && <ArtImg art={art} preview={false} />)}
      <b>{count}</b>
    </span>
  );
}

const nukesLabel = (nukes: number) => `${nukes} nuke${nukes === 1 ? '' : 's'}`;
const miraclesLabel = (tokens: number) => (tokens > 1 ? `${tokens} miracles` : 'Miracle');

/** What he is and his tokens, over his cards. */
function Chips({ held: { player, titles, nukes } }: { held: Held }) {
  return (
    <>
      {titles.map(({ name }) => (
        <Fragment key={name}>
          <TitleBadge title={name} />
          {name === 'ADMIRAL' && nukes > 0 && <Badge className="token nukes" art={tokenArt('NUKE')} label={nukesLabel(nukes)} piece="nukes" />}
          {name === 'ADMIRAL' && <NukesDelta />}
        </Fragment>
      ))}
      {player.mutineer && <Badge className="mutineer" art={cardArt('LoyaltyCard', 'MUTINEER')} icon={MUTINEER_ICON} label="Mutineer" />}
      <States player={player} />
      {player.miracleTokens > 0 && <Badge className="token" art={tokenArt('MIRACLE')} label={miraclesLabel(player.miracleTokens)} round />}
      <TraumaTokens player={player} />
    </>
  );
}

// what he is, which no card or token shows
function States({ player }: { player: PlayerProjection }) {
  return (
    <>
      {player.revealedCylon && <Badge className="cylon" art={null} label="Cylon" />}
      {/* the Trial put him out of the game: his seat stays, and he has lost (rules 15.4.1.1, 16.4) */}
      {player.eliminated && <Badge className="eliminated" art={null} label="Eliminated" />}
      {/* a Cylon Leader who isn't infiltrating */}
      {player.human === false && !player.revealedCylon && <Badge className="cylon" art={null} label="Not human" />}
    </>
  );
}

function NukesDelta() {
  const { changes, version } = useChanges();
  return changes.nukes !== 0 ? (
    <span key={version} data-motion="" className={`float-delta ${changes.nukes < 0 ? 'loss' : 'gain'}`}>
      {signed(changes.nukes)} nuke{Math.abs(changes.nukes) === 1 ? '' : 's'}
    </span>
  ) : null;
}

// how high the parts are by the width of a column, to even the columns out
const TOP = 0.21;
const FULL = 1.56;
const BACK = 0.95;
const LABEL = 0.1;

function OpenPart({ player, held, phase, reach, target, onKeep }: {
  player: PlayerProjection;
  held: Held;
  phase: string;
  reach: number;
  // what an answer names him by, where a click on the mat doesn't pick him
  target?: Target;
  onKeep?(): void;
}) {
  const table = useTable();
  const { offer, onTarget } = useAnswering();
  const { titles, hand, piles } = held;
  const shown = useShown();
  const [ref, columns] = useColumns();
  const own = hand?.own ?? [];
  // beside a hand the other cards take as little room as they can
  const rests = own.length > 0 ? 'tops' : 'last';
  const height = (cards: number) => (cards === 0 ? 0 : rests === 'last' ? (cards - 1) * TOP + FULL : cards * TOP);
  const parts: { key: string; height: number; part: ReactNode }[] = [
    ...(titles.length > 0
      ? [
          {
            key: 'titles',
            height: titles.length * TOP,
            part: (
              <div className="pile titles">
                <Cascade cards={titles} shown={shown} rests="tops" />
              </div>
            ),
          },
        ]
      : []),
    ...[...(hand && own.length === 0 ? [hand] : []), ...piles].map((pile) => ({
      key: pile.pile,
      height: LABEL + (pile.backs > 0 ? BACK : 0) + height(pile.revealed.length + pile.own.length) + height(pile.seen.length),
      part: <Pile pile={pile} owner={player.number} shown={shown} rests={rests} />,
    })),
  ];
  return (
    <div className={`mat-open ${phase}`} inert={phase === 'closing'} onClickCapture={onKeep}>
      <div className="mat-open-in" ref={ref} style={{ '--cols': columns, '--reach': `${reach}px` } as CSSProperties}>
        <div className="badges">
          {target && (
            <button
              type="button"
              className="mat-pick"
              onClick={(event) => {
                event.stopPropagation();
                onTarget(target, anchorOf(event));
              }}
            >
              <TargetHint text={litHint(offer, targetKey(target), table)} html />
              Choose {playerLabel(player.number, player.character)}
            </button>
          )}
          <Chips held={held} />
        </div>
        <div className="mat-columns mat-piles">
          {evenColumns(parts, columns).map((column, index) => (
            <div key={index} className="mat-column">
              {column.map(({ key, part }) => (
                <Fragment key={key}>{part}</Fragment>
              ))}
            </div>
          ))}
        </div>
        {own.length > 0 && (
          <div className="mat-columns mat-hand" role="group" aria-label="Skill Cards" data-flight={`pile-${player.number}-SKILL`}>
            {inColumns(own, columns).map((cards, index) => (
              <div key={index} className="mat-column">
                <Cascade cards={cards} shown={shown} rests="last" className="skill-cards" />
              </div>
            ))}
          </div>
        )}
        <Learned player={player} />
      </div>
    </div>
  );
}

const LEAST_COLUMNS = 2;
const MOST_COLUMNS = 5;
const COLUMN = 200;

function useColumns() {
  const ref = useRef<HTMLDivElement>(null);
  const [columns, setColumns] = useState(LEAST_COLUMNS);
  useLayoutEffect(() => {
    const element = ref.current!;
    const measure = () => {
      // none while another of a phone's panels shows
      if (element.clientWidth > 0) {
        setColumns(Math.min(Math.max(Math.round(element.clientWidth / COLUMN), LEAST_COLUMNS), MOST_COLUMNS));
      }
    };
    measure();
    const observer = typeof ResizeObserver === 'undefined' ? null : new ResizeObserver(measure);
    observer?.observe(element);
    return () => observer?.disconnect();
  }, []);
  return [ref, columns] as const;
}

function inColumns<T>(cards: T[], columns: number): T[][] {
  const each = Math.ceil(cards.length / columns);
  return Array.from({ length: Math.ceil(cards.length / each) }, (_, at) => cards.slice(at * each, (at + 1) * each));
}

/** Each part goes under the shortest column so far. */
function evenColumns<T extends { height: number }>(parts: T[], columns: number): T[][] {
  const placed = Array.from({ length: columns }, () => ({ height: 0, parts: [] as T[] }));
  for (const part of parts) {
    const column = placed.reduce((least, one) => (one.height < least.height ? one : least));
    column.parts.push(part);
    column.height += part.height;
  }
  return placed.map((column) => column.parts);
}

function Pile({ pile: { pile, label, deck, revealed, own, backs, hidden, seen }, owner, shown, rests }: { pile: HeldPile; owner: number; shown: Shown; rests: 'last' | 'tops' }) {
  const table = useTable();
  const faces = [...revealed, ...own];
  return (
    <div className="pile" data-flight={`pile-${owner}-${pile}`} data-motion={`pile:${pile}`}>
      <span className="pile-name">{label}</span>
      {backs > 0 && (
        <Hidden id={`${pile}-${owner}`} title={`${table.playerName(owner)}: ${label}`} sections={hidden}>
          {deck ? <CardBack deck={deck} count={backs} label={`${backs} face down`} /> : <SkillCardBack count={backs} />}
        </Hidden>
      )}
      {faces.length > 0 && <Cascade cards={faces} shown={shown} rests={rests} />}
      {seen.length > 0 && (
        <>
          <span className="pile-name">{label} seen</span>
          <Cascade cards={seen} shown={shown} rests={rests} className="known" />
        </>
      )}
    </div>
  );
}

// how many backs a stack of them shows, which its count tells besides
const MOST_BACKS = 8;

// The Ionian Nebula's trauma tokens: face up only to their player, as his cards are (rule 4.5.3).
function TraumaTokens({ player }: { player: PlayerProjection }) {
  const table = useTable();
  const answers = useCardAnswers();
  const { lit, picked, hint, handlers } = usePiece(`trauma:${player.number}`);
  const trauma = player.trauma;
  // he may be about to draw his first
  if (!trauma || (trauma.count === 0 && !lit && !picked)) {
    return null;
  }
  const cards = trauma.cards;
  const open = trauma.count > 0 && cards !== null && (!table.sandbox || table.askedPlayer === player.number);
  const back = traumaArt(null);
  return (
    <span className={['trauma-tokens', lit ? 'target' : '', picked ? 'picked' : ''].filter(Boolean).join(' ')} aria-label={hint ?? undefined} {...handlers} data-flight={`pile-${player.number}-TRAUMA`} data-motion="pile:TRAUMA">
      {hint && <TargetHint text={hint} html />}
      {open
        ? cards.map((token, index) => {
            const art = traumaArt(token);
            const card = answers({ type: 'card', deck: 'TraumaToken', card: token });
            const face = art && <ArtImg art={art} className="round trauma-token" />;
            return (
              <span key={index} data-motion={`token:${token}`}>
                {card.lit || card.picked ? (
                  <button
                    type="button"
                    className={`playable${card.picked ? ' picked' : ''}`}
                    aria-pressed={card.picked}
                    onClick={(event) => {
                      event.stopPropagation();
                      card.answer(anchorOf(event));
                    }}
                  >
                    {card.hint && <TargetHint text={card.hint} html />}
                    {face}
                  </button>
                ) : (
                  face
                )}
              </span>
            );
          })
        : back && (
            <span className="trauma-back" title={`Trauma: ${trauma.count} face down`} data-motion={`tokens:${trauma.count}`}>
              {Array.from({ length: Math.min(Math.max(trauma.count, 1), MOST_BACKS) }, (_, index) => (
                <ArtImg key={index} art={back} className="round trauma-token" preview={false} />
              ))}
              <span className="back-count">×{trauma.count}</span>
            </span>
          )}
    </span>
  );
}

// What the player alone knows in a sandbox, where everyone's looks are known: it stays out of sight until hovered, like
// the cards. A live table shows the viewer's: the Loyalty Cards of a player he looked at, and the civilian ships on the
// board.
function Learned({ player }: { player: PlayerProjection }) {
  const table = useTable();
  const seen = player.seenLoyaltyCards ?? [];
  const known = player.knownCivilianShips ?? [];
  if (!table.sandbox || (seen.length === 0 && known.length === 0)) {
    return null;
  }
  const sections: RevealSection[] = [
    { title: 'Loyalty Cards seen', cards: seen.map((look) => ({ art: cardArt('LoyaltyCard', look.card), label: `${table.playerName(look.ownerPlayerNumber)}: ${constantLabel('LoyaltyCard', look.card)}` })), hidden: true },
    {
      title: 'Civilian ships looked at',
      // its number and area tell which one, as the id means nothing on the table
      cards: known.map((id) => {
        const cargo = table.ship(id)?.cargo;
        const name = placedCivilian(table, id) ?? [constantLabel('ShipType', 'CIVILIAN'), table.shipPlace(id)].filter((part) => part !== null).join(' · ');
        return { art: null, label: name, icon: cargo ? <CargoIcons cargo={cargo} /> : undefined };
      }),
      hidden: true,
    },
  ];
  return (
    <Hidden id={`learned-${player.number}`} title={`${table.playerName(player.number)} knows`} sections={sections} className="learned-row">
      <span className="learned muted" data-motion={`knows:${seen.length + known.length}`}>knows {seen.length + known.length} hidden thing{seen.length + known.length > 1 ? 's' : ''}</span>
    </Hidden>
  );
}

function Hidden({ id, title, sections, className = '', children }: { id: string; title: string; sections: RevealSection[]; className?: string; children: ReactNode }) {
  const handlers = useRevealHandlers(id, title, sections);
  return (
    <span className={`hidden-cards ${className}`.trim()} {...handlers}>
      {children}
    </span>
  );
}
