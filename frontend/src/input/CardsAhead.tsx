import { useEffect, useState } from 'react';
import { pauseTitles } from '../labels/pause';
import { useTable } from '../table/tableContext';
import type { SkillCard } from '../wire/types';
import { PickWidget } from './AnswerPanel';
import { type Answer, cardsAheadMove, pickElements } from './answers';
import { SaidAbove } from './PickerParts';

export const WILL_BE_PLAYED = 'Will be played';

/**
 * The positions of the held cards among the picker's, each card once: two equal cards are two positions.
 */
export function heldPositions(held: SkillCard[], elements: SkillCard[]): number[] {
  const positions: number[] = [];
  for (const card of held) {
    const at = elements.findIndex((element, position) => !positions.includes(position) && element.type === card.type && element.value === card.value);
    if (at >= 0) {
      positions.push(at);
    }
  }
  return positions;
}

/**
 * "Auto-play cards into the skill check": a player asked for his cards after others picks them while they decide, in
 * the picker his turn would show, and the engine puts them in for him as it reaches him (GameEngine.chooseCardsAhead in
 * core). The server holds them (the game's cardsAhead), so the picker stays while it does, the cards marked, to change
 * or take back; his turn, the end of the check and "Don't play cards into this skill check" drop them.
 */
export function CardsAhead({ onSend }: { onSend(event: Answer | null): void }) {
  const table = useTable();
  const ahead = table.game?.cardsAhead ?? null;
  const held = ahead?.cards ?? [];
  const [open, setOpen] = useState(false);
  // once the server holds them the picker stays for them, and goes when they are dropped
  useEffect(() => {
    if (held.length > 0) {
      setOpen(false);
    }
  }, [held.length]);
  const move = cardsAheadMove(ahead?.answers);
  if (!ahead || !move || table.game?.outcome) {
    return null;
  }
  if (held.length === 0 && !open) {
    return (
      <button type="button" className="cards-ahead-open cf" onClick={() => setOpen(true)} title="Pick your cards now: they are played for you when your turn to put cards into the skill check comes">
        Auto-play cards into the skill check
      </button>
    );
  }
  const marked = heldPositions(held, pickElements(move.pick!) as SkillCard[]);
  const count = held.length === 1 ? 'This card goes' : `These ${held.length} cards go`;
  return (
    <section className={['cards-ahead', held.length > 0 && 'held'].filter(Boolean).join(' ')} aria-label="Auto-play cards into the skill check">
      {held.length > 0 && (
        <p className="cards-ahead-held" role="status">
          {count} into the skill check for you when your turn comes.
        </p>
      )}
      <SaidAbove.Provider value={pauseTitles(table.game?.input, table)}>
        <PickWidget
          // the server's cards start the picks anew
          key={marked.join()}
          move={move}
          says="PLEDGE"
          initial={marked}
          marked={marked}
          markLabel={WILL_BE_PLAYED}
          sendLabel={held.length > 0 ? 'Change' : 'Confirm'}
          note={held.length === 0 && <p className="cards-ahead-note">You can pre-select the cards to play into the skill check</p>}
          onSend={onSend}
          actions={
            held.length > 0 ? (
              <button type="button" className="link" onClick={() => onSend(null)}>
                Don't auto-play
              </button>
            ) : (
              <button type="button" className="link" onClick={() => setOpen(false)}>
                Cancel
              </button>
            )
          }
        />
      </SaidAbove.Provider>
    </section>
  );
}
