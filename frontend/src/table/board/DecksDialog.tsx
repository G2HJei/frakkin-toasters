import { useEffect, type CSSProperties } from 'react';
import { ArtImg } from '../../art/Art';
import { deckBackArt, deckCardArt, deckCards, skillBackArt } from '../../art/images';
import { cardLabel, constantLabel } from '../../labels/describe';
import type { DeckProjection } from '../../wire/types';
import { useRevealHandlers } from '../reveal';
import { useTable } from '../tableContext';
import { deckRows, deckSections, FACEDOWN_DISCARDS, hasSkillBack, SKILL_DECKS, useDecks } from './decks';

/**
 * The decks, which the board doesn't show: each deck's back with its draw pile's count, and the top of its discard pile
 * over it with the pile's count. It lies over the table until Escape, a click outside it or its ✕, and the hover reveal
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
          <h2>Decks</h2>
          <button type="button" className="decks-close" aria-label="Close" onClick={hide}>
            ✕
          </button>
        </header>
        <div className="decks-body">
          {deckRows(game).map((row, index) => (
            <div key={index} className="decks-row">
              {row.map((deck) => (
                <DeckCell key={deck.deck} deck={deck} />
              ))}
            </div>
          ))}
        </div>
      </section>
    </div>
  );
}

function DeckCell({ deck }: { deck: DeckProjection }) {
  const id = deck.deck ?? '';
  const name = constantLabel('DeckId', id);
  const sections = deckSections(deck);
  const draw = useRevealHandlers(`deck-${id}`, name, sections);
  const discard = useRevealHandlers(`discard-${id}`, 'Top of discard pile', [{ ...sections[1], title: 'Discarded cards' }]);
  const back = deckBackArt(id) ?? (hasSkillBack(id) ? skillBackArt() : null);
  const faceDown = FACEDOWN_DISCARDS.has(id);
  const top = deck.discardTop !== null && !faceDown ? deckCardArt(deck.discardTop, deckCards(id)) : null;
  const colour = SKILL_DECKS.has(id) ? ({ '--deck-colour': `var(--${id.toLowerCase()})` } as CSSProperties) : undefined;
  return (
    <figure className={`deck-cell${colour ? ' skill' : ''}`} data-deck={id} style={colour}>
      <figcaption>{name}</figcaption>
      <div className="deck-piles">
        <div className="deck-pile draw" data-pile="draw" {...draw}>
          {back && deck.size > 0 ? <ArtImg art={back} preview={false} /> : <span className="deck-empty">{deck.size > 0 ? name : 'empty'}</span>}
          <span className="deck-count" aria-label={`${deck.size} in the draw pile`}>
            {deck.size}
          </span>
        </div>
        <div className={`deck-pile discard${faceDown ? ' face-down' : ''}`} data-pile="discard" {...discard}>
          {deck.discardSize === 0 ? (
            <span className="deck-empty">no discards</span>
          ) : faceDown ? (
            <>
              {back ? <ArtImg art={back} preview={false} /> : <span className="deck-empty">{name}</span>}
              <span className="deck-face-down">face down</span>
            </>
          ) : top ? (
            <ArtImg art={top} preview={false} />
          ) : (
            <span className="deck-empty">{deck.discardTop === null ? name : cardLabel(deck.discardTop)}</span>
          )}
          {deck.discardSize > 0 && (
            <span className="deck-count" aria-label={`${deck.discardSize} in the discard pile`}>
              {deck.discardSize}
            </span>
          )}
        </div>
      </div>
    </figure>
  );
}
