import type { ReactNode } from 'react';
import { cardArt, characterArt, MUTINEER_ICON, skillCardArt, tokenArt, traumaArt, type CardEnum, type TokenName } from '../../art/images';
import { ArtImg, CardBack, CardTile, SkillCardBack, TargetHint } from '../../art/Art';
import { Glyph } from '../../art/Glyph';
import { constantLabel, playerLabel, skillCardLabel } from '../../labels/describe';
import type { HiddenCards, PlayerProjection, QuorumCardInPlay, SkillCard, SkillHand } from '../../wire/types';
import { faceDown, Revealing, useRevealHandlers, type RevealSection } from '../reveal';
import { knowingPlayer, placedCivilian, shownCharacter, useTable, type SeatState } from '../tableContext';
import { sortSkillCards } from '../skillCards';
import { CargoIcons } from '../board/resources';
import { signed, useChanges } from '../changes';
import { anchorOf, litHint, useAnswering, usePiece } from '../../input/boardAnswers';
import { targetKey, type Target } from '../../input/answers';
import { characterSkillSet, characterType } from '../../wire/schema';
import { NotesButton } from '../notes/NotesDrawer';
import { BotVisor } from '../session/BotMenu';
import { Badge, TitleBadge } from './Badge';
import { SeatTimer } from './SeatTimer';

/**
 * A sandbox shows the backs too, like a live game, and what they hide on hover.
 */
export function PlayersPanel() {
  const table = useTable();
  const players = table.game?.players ?? [];
  const you = players.findIndex((player) => viewerIs(table.game, player.number));
  const ordered = you > 0 ? [...players.slice(you), ...players.slice(0, you)] : players;
  return (
    <section className="players" aria-label="players">
      <div className="mats">
        {ordered.map((player) => (
          <PlayerMat key={player.number} player={player} />
        ))}
      </div>
    </section>
  );
}

export function SeatPresence({ state }: { state: SeatState | null }) {
  if (!state) {
    return null;
  }
  if (state === 'vacant') {
    return <span className="presence-chip vacant">vacant seat</span>;
  }
  // a bot is always there: never away
  if (state === 'bot') {
    return <BotVisor />;
  }
  return (
    <>
      <span className={`presence ${state}`} role="img" aria-label={state === 'online' ? 'connected' : 'disconnected'} title={state === 'online' ? 'Connected' : 'Disconnected'} />
      {state === 'away' && <span className="presence-chip">away</span>}
    </>
  );
}

export function PlayerMatOf({ playerNumber }: { playerNumber: number }) {
  const player = useTable().game?.players?.find((candidate) => candidate.number === playerNumber);
  return player ? <PlayerMat player={player} preview /> : null;
}

function PlayerMat({ player, preview = false }: { player: PlayerProjection; preview?: boolean }) {
  const table = useTable();
  const mine = viewerIs(table.game, player.number);
  const game = table.game;
  const titles = game?.titles;
  const turn = game?.turn;
  const holds = (character: string | null | undefined) => !!character && character === player.character;
  const president = holds(titles?.president);
  const pictured = shownCharacter(player);
  const portrait = characterArt(pictured);
  const user = table.userName(player.number);
  const acting = turn?.actingPlayer === player.number;
  const where = player.eliminated ? 'out of the game' : player.location ? constantLabel('Location', player.location) : player.character ? 'off the board' : 'no character yet';
  // the Loyalty Cards of his that the viewer saw, whether he still holds them or not
  const knowing = knowingPlayer(table);
  const seen =
    knowing && knowing.number !== player.number
      ? (knowing.seenLoyaltyCards ?? []).flatMap((look) => (look.ownerPlayerNumber === player.number && look.card ? [look.card] : []))
      : [];
  const { offer, onTarget } = useAnswering();
  // named as a player, by his character, or as whose turn it is
  const named: Target[] = [
    { type: 'player', playerNumber: player.number },
    ...(player.character ? [{ type: 'piece', piece: `character:${player.character}` } as const] : []),
    ...(turn?.currentPlayer === player.number ? [{ type: 'piece', piece: 'current-player' } as const] : []),
  ];
  const target = named.find((candidate) => offer.targets.has(targetKey(candidate)));
  const lit = target !== undefined;
  const ability = usePiece(`ability:${player.number}`);
  const classes = ['player', 'mat', preview ? 'cf' : '', acting ? 'acting' : '', player.revealedCylon ? 'cylon' : '', player.eliminated ? 'eliminated' : '', lit ? 'target' : '', named.some((candidate) => offer.picked.has(targetKey(candidate))) ? 'picked' : '']
    .join(' ')
    .trim();
  return (
    <article
      className={classes}
      data-player={player.number}
      data-flight={`mat-${player.number}`}
      data-motion-in={`mat-${player.number}`}
      onClick={target ? (event) => onTarget(target, anchorOf(event)) : undefined}
    >
      <div className="mat-side">
        <div className="portrait">
          <span
            className={['avatar-frame', player.eliminated ? 'crossed-out' : '', ability.lit ? 'target' : '', ability.picked ? 'picked' : ''].join(' ').trim()}
            data-motion={`portrait:${pictured ?? ''}${player.eliminated ? ':out' : ''}`}
            aria-label={ability.hint ?? undefined}
            {...ability.handlers}
          >
            {ability.hint && <TargetHint text={ability.hint} html />}
            {portrait ? <ArtImg art={portrait} className="avatar" preview={!ability.lit} /> : <span className="avatar empty" />}
          </span>
          {/* a revealed Cylon draws 2 cards of any colors instead (rule 8.2.2.3), a Cylon Leader his skill set, infiltrating or not (rule 8.2.2.4) */}
          {(!player.revealedCylon || characterType(player.character) === 'CYLON_LEADER') && <SkillStrip character={player.character} />}
        </div>
        <p className="badges">
          {president && <TitleBadge title="PRESIDENT" />}
          {holds(titles?.admiral) && <TitleBadge title="ADMIRAL" />}
          {holds(titles?.admiral) && (game?.nukes ?? 0) > 0 && <Badge className="token nukes" art={tokenArt('NUKE')} label={`${game?.nukes} nuke${game?.nukes === 1 ? '' : 's'}`} piece="nukes" />}
          {holds(titles?.admiral) && <NukesDelta />}
          {holds(titles?.cag) && <TitleBadge title="CAG" />}
          {player.infiltrating && <TitleBadge title="INFILTRATING" />}
          {player.mutineer && <Badge className="mutineer" art={cardArt('LoyaltyCard', 'MUTINEER')} icon={MUTINEER_ICON} label="Mutineer" />}
          {player.revealedCylon && <Badge className="cylon" art={null} label="Cylon" />}
          {/* the Trial put him out of the game: his seat stays, and he has lost (rules 15.4.1.1, 16.4) */}
          {player.eliminated && <Badge className="eliminated" art={null} label="Eliminated" />}
          {/* a Cylon Leader who isn't infiltrating */}
          {player.human === false && !player.revealedCylon && <Badge className="cylon" art={null} label="Not human" />}
          {player.miracleTokens > 0 && <TokenBadge token="MIRACLE" label={player.miracleTokens > 1 ? `${player.miracleTokens} miracles` : 'Miracle'} />}
        </p>
      </div>
      <div className="mat-body">
        <header className="who">
          <strong data-motion={`name:${pictured ?? ''}`}>{playerLabel(player.number, pictured)}</strong>
          {user && <span className="user">{user}</span>}
          <SeatPresence state={table.seatState(player.number)} />
          {table.hostSeat === player.number && <span className="presence-chip host">host</span>}
          {mine && <em className="you">you</em>}
        </header>
        <p className="where" data-motion={`where:${where}`}>
          <Glyph name="LOCATION" />
          {where}
        </p>
        <Hand hand={player.skillCards} owner={player.number} />
        <div className="piles">
          <Pile label="Loyalty" cards={player.loyaltyCards} enumName="LoyaltyCard" deck="LOYALTY" pile="LOYALTY" owner={player.number} seen={seen} />
          <Pile label="Motive" cards={player.motiveCards} enumName="MotiveCard" deck="MOTIVE" pile="MOTIVE" owner={player.number} />
          <Pile label="Mutiny" cards={player.mutinyCards} enumName="MutinyCard" deck="MUTINY" pile="MUTINY" owner={player.number} />
          <Pile label="Super Crisis" cards={player.superCrisisCards} enumName="SuperCrisisCard" deck="SUPER_CRISIS" pile="SUPER_CRISIS" owner={player.number} />
          <TraumaPile player={player} />
          {president && <Pile label="Quorum" cards={game?.presidentHand ?? null} enumName="QuorumCard" deck="QUORUM" pile="PRESIDENT" owner={player.number} />}
          {/* the Quorum Card "Popular Influence" left him to play or discard */}
          {(player.quorumCards?.count ?? 0) > 0 && (
            <Pile label="Quorum to play" cards={player.quorumCards} enumName="QuorumCard" deck="QUORUM" pile="QUORUM" owner={player.number} />
          )}
        </div>
        <InPlay cards={quorumCardsInPlay(game?.quorumCardsInPlay ?? [], player.number, president)} owner={player.number} />
        <Learned player={player} />
        <div className="mat-foot">
          {!player.eliminated && <SeatTimer seat={player.number} approximate={!mine && !preview} />}
          {mine && !preview && <NotesButton />}
        </div>
      </div>
    </article>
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

// The Quorum Cards in play: the ones given to him, and the ones without a holder ("Accept Prophecy") with the
// President.
function quorumCardsInPlay(cards: QuorumCardInPlay[], playerNumber: number, president: boolean): string[] {
  return cards
    .filter((card) => card.holderPlayerNumber === playerNumber || (card.holderPlayerNumber === null && president))
    .flatMap((card) => (card.card ? [card.card] : []));
}

function InPlay({ cards, owner }: { cards: string[]; owner: number }) {
  const table = useTable();
  if (cards.length === 0) {
    return null;
  }
  const tiles = cards.map((card) => ({ art: cardArt('QuorumCard', card), label: constantLabel('QuorumCard', card) }));
  return (
    <Revealing
      id={`in-play-${owner}`}
      title={`${table.playerName(owner)}: Quorum Cards in play`}
      sections={[{ title: '', cards: tiles }]}
      className="in-play"
      flight={`pile-${owner}-IN_PLAY`}
      label="Quorum Cards in play"
    >
      {tiles.map((tile, index) => (
        <Playable key={index} target={{ type: 'card', deck: 'QuorumCard', card: cards[index] }}>
          <CardTile art={tile.art} label={tile.label} preview={false} />
        </Playable>
      ))}
    </Revealing>
  );
}

function viewerIs(game: { viewer?: { kind?: string; playerNumber?: number } | null } | null, playerNumber: number): boolean {
  return game?.viewer?.kind === 'PlayerViewer' && game.viewer.playerNumber === playerNumber;
}

function TokenBadge({ token, label }: { token: TokenName; label: string }) {
  return <Badge className="token" art={tokenArt(token)} label={label} round />;
}

// Face up only in a live game, for the viewer whose cards they are; a sandbox shows backs like an observer sees them,
// but the asked player's own, which the sandbox answers for as he would.
function faceUp<T>(cards: T[] | null, sandbox: boolean, asked = false): cards is T[] {
  return cards !== null && (!sandbox || asked);
}

function Playable({ target, children }: { target: Target; children: ReactNode }) {
  const table = useTable();
  const { offer, onTarget, onUnpick } = useAnswering();
  // an open picker takes each of the cards that are alike, any other answer one of them
  const own = targetKey(target);
  const element = target.type === 'card' && !offer.elements?.has(own) ? { ...target, copy: undefined } : target;
  const key = targetKey(element);
  const lit = offer.targets.has(key);
  const picked = offer.picked.has(key);
  if (!lit && !picked) {
    return <>{children}</>;
  }
  return (
    <button
      type="button"
      className={`playable ${picked ? 'picked' : ''}`.trim()}
      aria-pressed={picked}
      onClick={(event) => {
        event.stopPropagation();
        if (!lit && offer.unpicks?.has(key) && onUnpick) {
          onUnpick(element);
        } else {
          onTarget(element, anchorOf(event));
        }
      }}
    >
      {lit && <TargetHint text={litHint(offer, key, table)} html />}
      {children}
    </button>
  );
}

// which of the cards before it in the hand are like it, and itself
function copyOf<T>(cards: T[], index: number, same: (one: T, other: T) => boolean = Object.is): number {
  return cards.slice(0, index + 1).filter((card) => same(card, cards[index])).length;
}

const sameSkillCard = (one: SkillCard, other: SkillCard) => one.type === other.type && one.value === other.value;

function NukesDelta() {
  const { changes, version } = useChanges();
  return changes.nukes !== 0 ? (
    <span key={version} data-motion="" className={`float-delta ${changes.nukes < 0 ? 'loss' : 'gain'}`}>
      {signed(changes.nukes)} nuke{Math.abs(changes.nukes) === 1 ? '' : 's'}
    </span>
  ) : null;
}

export function Hand({ hand, owner }: { hand: SkillHand | null; owner: number }) {
  const table = useTable();
  if (!hand || hand.count === 0) {
    return null;
  }
  const cards = hand.cards ? sortSkillCards(hand.cards) : null;
  const open = faceUp(cards, table.sandbox, table.askedPlayer === owner);
  const id = `hand-${owner}`;
  const title = `${table.playerName(owner)}: Skill Cards`;
  const sections: RevealSection[] = [
    { title: 'Skill Cards', cards: (cards ?? []).map((card) => ({ art: skillCardArt(card), label: skillCardLabel(card) })), hidden: !open, hand: true },
  ];
  if (open) {
    return (
      <Revealing id={id} title={title} sections={sections} className="hand" flight={`pile-${owner}-SKILL`}>
        {cards.map((card, index) => (
          <Playable key={index} target={{ type: 'card', deck: 'SkillCard', card, copy: copyOf(cards, index, sameSkillCard) }}>
            <CardTile art={skillCardArt(card)} label={skillCardLabel(card)} className={`skill-${(card.type ?? '').toLowerCase()}`} preview={false} />
          </Playable>
        ))}
      </Revealing>
    );
  }
  return (
    <Hidden id={id} title={title} sections={sections} className="hand" flight={`pile-${owner}-SKILL`}>
      {/* the backs don't show the colors: one back with how many */}
      <SkillCardBack count={hand.count} size="xs" />
    </Hidden>
  );
}

function Pile<T extends string>({ label, cards, enumName, deck, pile, owner, seen = [] }: {
  label: string;
  cards: HiddenCards<T> | null;
  enumName: CardEnum;
  deck: string;
  pile: string;
  owner: number;
  // the cards of his the viewer looked at, whether he still holds them or not: the popover lists them without telling
  // which of the face down cards they are
  seen?: T[];
}) {
  const table = useTable();
  if (!cards) {
    return null;
  }
  const revealed = cards.revealed ?? [];
  // who may see the pile gets all of it, the revealed cards among them
  const down = cards.cards ? faceDown(cards.cards, revealed) : null;
  const downCount = down ? down.length : cards.count;
  const open = faceUp(down, table.sandbox, table.askedPlayer === owner);
  const looked = open ? [] : seen;
  if (revealed.length === 0 && downCount === 0 && looked.length === 0) {
    return null;
  }
  const tile = (card: T, key: string, copy?: number) => (
    <Playable key={key} target={{ type: 'card', deck: enumName, card, copy }}>
      <CardTile art={cardArt(enumName, card)} label={constantLabel(enumName, card)} size="xs" preview={false} />
    </Playable>
  );
  const asTiles = (list: T[]) => list.map((card) => ({ art: cardArt(enumName, card), label: constantLabel(enumName, card) }));
  const title = `${table.playerName(owner)}: ${label}`;
  const sections: RevealSection[] = [
    { title: label, cards: asTiles(down ?? []), hidden: true },
    { title: `${label} Cards seen`, cards: asTiles(looked) },
  ];
  const shown: RevealSection[] = [
    { title: 'Revealed', cards: asTiles(revealed) },
    { title: label, cards: open ? asTiles(down) : [] },
  ];
  return (
    <div className="pile" data-flight={`pile-${owner}-${pile}`} data-motion={`pile:${label}`}>
      <span className="pile-cards">
        {(revealed.length > 0 || (open && down.length > 0)) && (
          <Revealing id={`${deck}-${owner}-face-up`} title={title} sections={shown} className="pile-cards">
            {revealed.map((card, index) => tile(card, `revealed-${index}`))}
            {open && down.map((card, index) => tile(card, `down-${index}`, copyOf(down, index)))}
          </Revealing>
        )}
        {!open && (downCount > 0 || looked.length > 0) && (
          <Hidden id={`${deck}-${owner}`} title={title} sections={sections} className={looked.length > 0 ? 'known' : ''}>
            <CardBack deck={deck} count={downCount} size="xs" label={`${downCount} face down`} />
          </Hidden>
        )}
      </span>
      <span className="pile-name">{label}</span>
    </div>
  );
}

// The Ionian Nebula's trauma tokens: face up only to their player, as his cards are (rule 4.5.3).
export function TraumaPile({ player }: { player: PlayerProjection }) {
  const table = useTable();
  const piece = usePiece(`trauma:${player.number}`);
  const trauma = player.trauma;
  const { lit, picked, hint, handlers } = piece;
  // he may be about to draw his first
  if (!trauma || (trauma.count === 0 && !lit && !picked)) {
    return null;
  }
  const cards = trauma.cards;
  const open = trauma.count > 0 && faceUp(cards, table.sandbox, table.askedPlayer === player.number);
  const back = traumaArt(null);
  return (
    <div className={['pile trauma', lit ? 'target' : '', picked ? 'picked' : ''].join(' ').trim()} aria-label={hint ?? undefined} {...handlers} data-flight={`pile-${player.number}-TRAUMA`} data-motion="pile:Trauma">
      {hint && <TargetHint text={hint} html />}
      <span className="pile-cards">
        {open
          ? cards.map((token, index) => {
              const art = traumaArt(token);
              return (
                art && (
                  <span key={index} data-motion={`token:${token}`}>
                    <Playable target={{ type: 'card', deck: 'TraumaToken', card: token }}>
                      <ArtImg art={art} className="round trauma-token" />
                    </Playable>
                  </span>
                )
              );
            })
          : back && (
              <span className="trauma-back" title={`${trauma.count} face down`} data-motion={`tokens:${trauma.count}`}>
                <ArtImg art={back} className="round trauma-token" preview={false} />
                <span className="back-count">×{trauma.count}</span>
              </span>
            )}
      </span>
      <span className="pile-name">Trauma</span>
    </div>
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

function Hidden({ id, title, sections, className = '', flight, children }: {
  id: string;
  title: string;
  sections: RevealSection[];
  className?: string;
  flight?: string;
  children: ReactNode;
}) {
  const handlers = useRevealHandlers(id, title, sections);
  return (
    <span className={`hidden-cards ${className}`.trim()} data-flight={flight} {...handlers}>
      {children}
    </span>
  );
}
