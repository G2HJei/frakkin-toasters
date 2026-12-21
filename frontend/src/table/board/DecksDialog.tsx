import { useEffect, type CSSProperties } from 'react';
import { ArtImg } from '../../art/Art';
import { cardArt, deckBackArt, deckCardArt, deckCards, skillBackArt, traumaArt } from '../../art/images';
import { cardLabel, constantLabel } from '../../labels/describe';
import type { DeckProjection } from '../../wire/types';
import { useRevealHandlers } from '../reveal';
import { useTable } from '../tableContext';
import { deckRows, deckSections, FACEDOWN_DISCARDS, hasSkillBack, SKILL_DECKS, useDecks } from './decks';

/**
 * The decks, which the board doesn't show: each deck's back with its draw pile's count, and the top of its discard pile,
 * if any, over it with the pile's count. It lies over the table until Escape, a click outside it or its ✕, and the hover reveal
 * works as on the board (a sandbox sees the draw piles).
 */
export function DecksDialog() {
  const open = useDecks((state) => state.open);
  const { game } = useTable();

  useEffect(() => {
    if (!open) {
      return;
    }
    const onKey = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        useDecks.getState().hide();
      }
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [open]);
  // a table left with the dialog open doesn't open the next one with it
  useEffect(() => () => useDecks.getState().hide(), []);

  if (!open || !game) {
    return null;
  }
  const hide = () => useDecks.getState().hide();
  return (
    <div className="decks-backdrop" onClick={hide}>
      <section className="decks-dialog panel cf" role="dialog" aria-modal="true" aria-label="Decks" onClick={(event) => event.stopPropagation()}>
        <header className="decks-head">
          <button type="button" className="modal-close" aria-label="Close" title="Close" onClick={hide}>
            ✕
          </button>
          <h2>Decks</h2>
        </header>
        <div className="decks-body">
          {deckRows(game).map((row, index) => (
            <div key={index} className="decks-row">
              {row.map((deck) => (
                <DeckCell
                  key={deck.deck}
                  deck={deck}
                  out={deck.deck === 'ALLY' ? (game.ionianNebula?.alliesOut ?? []) : []}
                  // New Caprica's phase made its cards the Crisis deck, with their back
                  back={deck.deck === 'CRISIS' && game.newCaprica?.step ? 'NEW_CAPRICA_CRISIS' : undefined}
                />
              ))}
              {row.some((deck) => deck.deck === 'ALLY') && <TraumaPool count={game.ionianNebula?.traumaPool ?? 0} />}
            </div>
          ))}
        </div>
      </section>
    </div>
  );
}

// An ally leaves the game rather than for a discard pile: the allies out of it lie face up where its discard pile would.
function DeckCell({ deck, out, back: backOf }: { deck: DeckProjection; out: string[]; back?: string }) {
  const id = deck.deck ?? '';
  const name = constantLabel('DeckId', id);
  const sections = deckSections(deck);
  const draw = useRevealHandlers(`deck-${id}`, name, sections);
  const discard = useRevealHandlers(`discard-${id}`, 'Top of discard pile', [{ ...sections[1], title: 'Discarded cards' }]);
  const back = deckBackArt(backOf ?? id) ?? (hasSkillBack(id) ? skillBackArt() : null);
  const faceDown = FACEDOWN_DISCARDS.has(id);
  const top = deck.discardTop !== null && !faceDown ? deckCardArt(deck.discardTop, deckCards(id)) : null;
  const color = SKILL_DECKS.has(id) ? ({ '--deck-color': `var(--${id.toLowerCase()})` } as CSSProperties) : undefined;
  return (
    <figure className={`deck-cell${color ? ' skill' : ''}`} data-deck={id} data-motion-in={`deck-${id}`} style={color}>
      <figcaption>{name}</figcaption>
      <div className="deck-piles">
        <div className="deck-pile draw" data-pile="draw" {...draw}>
          {back && deck.size > 0 ? (
            <ArtImg art={back} preview={false} motion="draw" />
          ) : (
            <span className="deck-empty" data-motion={`draw:${deck.size > 0}`}>
              {deck.size > 0 ? name : 'empty'}
            </span>
          )}
          <span className="deck-count" data-motion={`size:${deck.size}`} aria-label={`${deck.size} in the draw pile`}>
            {deck.size}
          </span>
        </div>
        {out.length > 0 && <AlliesOut cards={out} />}
        {deck.discarded && (
          <div className={`deck-pile discard${faceDown ? ' face-down' : ''}`} data-pile="discard" data-motion="discard" {...discard}>
            {faceDown ? (
              <>
                {back ? <ArtImg art={back} preview={false} /> : <span className="deck-empty">{name}</span>}
                <span className="deck-face-down">face down</span>
              </>
            ) : top ? (
              <ArtImg art={top} preview={false} motion={`top:${top.key}`} />
            ) : (
              <span className="deck-empty" data-motion={`top:${JSON.stringify(deck.discardTop)}`}>
                {deck.discardTop === null ? name : cardLabel(deck.discardTop, deckCards(id))}
              </span>
            )}
            {/* only a sandbox counts a discard pile: players may not (FAQ) */}
            {deck.discardSize !== null && (
              <span className="deck-count" data-motion={`discarded:${deck.discardSize}`} aria-label={`${deck.discardSize} in the discard pile`}>
                {deck.discardSize}
              </span>
            )}
          </div>
        )}
      </div>
    </figure>
  );
}
function AlliesOut({ cards }: { cards: string[] }) {
  const tiles = cards.map((card) => ({ art: cardArt('AllyCard', card), label: constantLabel('AllyCard', card) }));
  const reveal = useRevealHandlers('allies-out', 'Allies out of the game', [{ title: 'Allies out of the game', cards: tiles }]);
  const top = tiles[tiles.length - 1].art;
  return (
    <div className="deck-pile discard allies-out" data-pile="out" data-motion={`out:${cards.length}`} {...reveal}>
      {top ? <ArtImg art={top} preview={false} /> : <span className="deck-empty">{tiles[tiles.length - 1].label}</span>}
      <span className="deck-count" aria-label={`${cards.length} out of the game`}>
        {cards.length}
      </span>
    </div>
  );
}

// The trauma pool lies face down and mixed: its count, not its make-up (rule 4.5).
function TraumaPool({ count }: { count: number }) {
  const back = traumaArt(null);
  return (
    <figure className="deck-cell trauma-pool" data-deck="TRAUMA" data-motion-in="deck-TRAUMA">
      <figcaption>Trauma pool</figcaption>
      <div className="deck-piles">
        <div className="deck-pile draw" data-pile="draw" data-motion={`pool:${count}`}>
          {back && count > 0 ? <ArtImg art={back} preview={false} /> : <span className="deck-empty">empty</span>}
          <span className="deck-count" aria-label={`${count} in the pool`}>
            {count}
          </span>
        </div>
      </div>
    </figure>
  );
}
