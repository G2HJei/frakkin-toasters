import { useState, type ReactNode } from 'react';
import { create } from 'zustand';
import { Glyph } from '../../art/Glyph';
import type { SkillCard } from '../../wire/types';
import { countsText, lineText, pledgeOf, type Pledged } from './lines';
import { CardCounters } from './CardCounters';
import { useTableTalk } from './tableTalk';

const KEY = 'frakkin:say-cards';

// kept in this browser for every game; storage can be off or full (a private window), and the table then forgets
function readChoice(): boolean {
  try {
    return window.localStorage.getItem(KEY) !== 'NO';
  } catch {
    return true;
  }
}

interface SayCardsState {
  says: boolean;
  set(says: boolean): void;
}

/** Whether the viewer's cards into a skill check are said in the chat as he confirms them: yes, until he unchecks it. */
export const useSayCardsChoice = create<SayCardsState>((set) => ({
  says: readChoice(),
  set: (says) => {
    try {
      window.localStorage.setItem(KEY, says ? 'YES' : 'NO');
    } catch {
      // forgotten, see above
    }
    set({ says });
  },
}));

export interface SayCards {
  box: ReactNode;
  // as he confirms the cards: nothing where he unchecked it
  say(): void;
}

/**
 * "Say it in the chat" beside the cards picked for a skill check, at a table with bots who listen to him. The line says
 * what the cards are until he changes its words, which hold for these cards only.
 *
 * @param template how it says them, null for a picker of anything else
 */
export function useSayCards(template: 'PLEDGE' | 'PLAYING' | null, cards: SkillCard[]): SayCards | null {
  const talk = useTableTalk();
  const { says: checked, set } = useSayCardsChoice();
  const [open, setOpen] = useState(false);
  const [changed, setChanged] = useState<{ cards: string; words: Pledged } | null>(null);
  if (!talk || template === null || talk.bots.length === 0) {
    return null;
  }
  const truth = pledgeOf(cards, template === 'PLEDGE' ? talk.game.skillCheck : null);
  const picked = JSON.stringify(cards);
  const words = changed?.cards === picked ? changed.words : truth;
  const text = countsText(words) === '' ? null : lineText({ template, ...words });
  const says = checked && cards.length > 0 && text !== null;
  const lies = countsText(words) !== countsText(truth);
  const box = (
    <div className={checked ? 'say-cards cf' : 'say-cards cf off'}>
      <div className="say-cards-head">
        <label>
          <input type="checkbox" checked={checked} onChange={(event) => set(event.target.checked)} />
          Say it in the chat
        </label>
        {checked && cards.length > 0 && (
          <button type="button" className="link" aria-expanded={open} onClick={() => setOpen(!open)}>
            {open ? 'Close' : 'Change the words'}
          </button>
        )}
      </div>
      {checked && cards.length > 0 && (
        <>
          <p className="say-cards-line">
            <Glyph name="LINES" />
            {text ?? 'Nothing to say: none of these cards counts for the check'}
          </p>
          {open && <CardCounters label="the cards you name" counts={words} onChange={(next) => setChanged({ cards: picked, words: next })} />}
          {lies && (
            <p className="say-cards-truth">
              {countsText(truth) === '' ? 'None of your cards counts for the check.' : `Your cards are ${countsText(truth)}.`} Only you see this.{' '}
              <button type="button" className="link" onClick={() => setChanged(null)}>
                Say what they are
              </button>
            </p>
          )}
        </>
      )}
    </div>
  );
  return { box, say: () => says && text !== null && talk.say(text) };
}
