// What the pickers of the answers share: the name above them, the count of what is picked beside their buttons, the hold
// a pick has on the input's Pass, and the picker of one card.
import { createContext, type ReactNode, useCallback, useContext, useEffect, useId, useMemo, useState } from 'react';
import { ArtStrip } from '../art/Art';
import type { ArtRef } from '../art/images';
import { Words } from '../art/Words';
import { stagedPart } from '../labels/describe';
import type { Move } from './answers';
import { hoverProps } from './boardAnswers';
import { CardFace, CardRow, isReadable } from './CardRow';
import { CardViewSwitch, useSmallCards } from './cardView';
import { useChosen } from './selection';

/**
 * What the pause line above the answers says (`pauseTitles`), which no title under it repeats. Empty where no pause line
 * is above them: the board's popover and the anytime panel.
 */
export const SaidAbove = createContext<string[]>([]);

/**
 * A group's name, where a skill check's play of cards marks the word that tells the two apart, "before" or "into", so a
 * player sees at once which cards he plays.
 */
export function TitleWords({ title, kind }: { title: string; kind: string | null | undefined }) {
  return <Words parts={[stagedPart(title, kind)]} />;
}

/** The name of a group of answers or of a picker, none where the pause line says it already. */
export function GroupTitle({ title, kind, art = [], detail }: { title: string; kind?: string | null; art?: ArtRef[]; detail?: string | null }) {
  const said = useContext(SaidAbove);
  if (!detail && said.includes(title)) {
    return null;
  }
  return (
    <div className="group-title">
      <ArtStrip refs={art} />
      <span><TitleWords title={title} kind={kind} /></span>
      {detail && <small className="detail">{detail}</small>}
    </div>
  );
}

export function PickCount({ picked, most, ok, word = 'selected' }: { picked: number; most: number; ok: boolean; word?: string }) {
  return <span className={`pick-count ${ok ? 'count-ok' : 'count-off'}`}>{picked} of {most} {word}</span>;
}

const Holds = createContext<{ held: boolean; hold(picker: string, picked: boolean): void }>({ held: false, hold: () => undefined });

/** The pickers and the Pass under it: while one of them holds a pick, the Pass is disabled. */
export function PassHold({ children }: { children: ReactNode }) {
  const [pickers, setPickers] = useState<string[]>([]);
  const hold = useCallback((picker: string, picked: boolean) => {
    setPickers((now) => (now.includes(picker) === picked ? now : picked ? [...now, picker] : now.filter((other) => other !== picker)));
  }, []);
  const value = useMemo(() => ({ held: pickers.length > 0, hold }), [pickers, hold]);
  return <Holds.Provider value={value}>{children}</Holds.Provider>;
}

/** Holds the Pass while the picker has a pick, and lets go of it when the picker goes. */
export function useHoldsPass(picked: boolean) {
  const picker = useId();
  const { hold } = useContext(Holds);
  useEffect(() => {
    hold(picker, picked);
    return () => hold(picker, false);
  }, [hold, picker, picked]);
}

export function usePassHeld(): boolean {
  return useContext(Holds).held;
}

/** A card that is an answer: a click picks it, and the picker's button sends its move. */
export interface AnswerCard {
  art: ArtRef | null;
  label: string;
  // the label says more of the answer than the card
  worded?: boolean;
  title?: string;
  move: Move;
  onClick(): void;
}

/** A card that can't be picked, with the reason. */
export interface LeftCard {
  art: ArtRef | null;
  label: string;
  note: string;
}

/** Cards of which one is picked, then sent by the button under them. A click on the picked one lets go of it. */
export function OneCardPicker({ cards, left = [], look, title, sendLabel, counted = false, rows }: {
  cards: AnswerCard[];
  // after the others
  left?: LeftCard[];
  look: 'hand' | 'choice';
  title?: ReactNode;
  sendLabel: string;
  counted?: boolean;
  // the answers as rows, which send by themselves, in place of small cards and their button
  rows?: ReactNode;
}) {
  const asRows = useSmallCards() && rows !== undefined;
  const readable = cards.some((card) => isReadable(card.art));
  const [own, setPicked] = useState<number | null>(null);
  const picked = asRows ? null : own;
  useHoldsPass(picked !== null);
  useChosen(picked === null ? null : cards[picked].move);
  const tiles = (
    <>
      {title}
      <CardRow className="picker one-card" picked={String(picked)} readable={readable}>
        {cards.map((card, at) => (
          <button key={at} type="button" className={`tile card-pick ${look}-card ${picked === at ? 'picked' : ''}`.trim()} aria-label={card.label}
                  aria-pressed={picked === at} title={card.title} onClick={() => setPicked(picked === at ? null : at)} {...hoverProps(card.move)}>
            <CardFace art={card.art} label={card.label} worded={card.worded} />
          </button>
        ))}
        {left.map((card, at) => (
          <div key={`left:${at}`} className="tile card-pick card-left">
            <CardFace art={card.art} label={card.label} />
            <span className="left-note">{card.note}</span>
          </div>
        ))}
      </CardRow>
    </>
  );
  return (
    <>
      {asRows ? rows : tiles}
      <div className="actions">
        {!asRows && (
          <>
            <button type="button" className="primary" disabled={picked === null} onClick={() => picked !== null && cards[picked].onClick()}>
              {sendLabel}
            </button>
            {/* a pick of the hand disables the Pass: the way back to it is in sight */}
            {look === 'hand' && (
              <button type="button" className="link" disabled={picked === null} onClick={() => setPicked(null)}>
                Clear
              </button>
            )}
            {counted && <PickCount picked={picked === null ? 0 : 1} most={1} ok={picked !== null} />}
          </>
        )}
        {readable && <CardViewSwitch rows={rows !== undefined} />}
      </div>
    </>
  );
}
