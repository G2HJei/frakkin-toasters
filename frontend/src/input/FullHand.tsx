import { type CSSProperties, type MouseEvent, type ReactNode, useEffect, useRef, useState } from 'react';
import { ArtImg } from '../art/Art';
import type { ArtRef } from '../art/images';

/** A card of a picker as the full size view shows it: its image, or its name alone, e.g. the picker's "none". */
export interface FullCard {
  art: ArtRef | null;
  label: string;
  // undefined where a click sends rather than picks
  pressed?: boolean;
  implied?: boolean;
  disabled?: boolean;
  // its place in an ordered pick
  order?: number;
  // what the picker says of it above and below the card, e.g. where a placement puts it
  above?: ReactNode;
  below?: ReactNode;
  title?: string;
  onClick(): void;
}

export interface FullHandSection {
  name?: ReactNode;
  cards: FullCard[];
}

/**
 * The cards of a picker as large as they are printed, so their text reads: the button opens them over the table,
 * where a click picks as one on its tile does, above the picker's own actions. A modal dialog, in the top layer: the
 * panel's chamfer (a clip-path) would cut off anything inside it. A click that sends closes it first.
 */
export function FullHand({ title, heading, detail, sections, sends = false, actions }: {
  title: string;
  // the title as the picker shows it, e.g. with a word in color; the title's text by default
  heading?: ReactNode;
  // the picker's line under its name, e.g. how many are picked
  detail?: ReactNode;
  sections: FullHandSection[];
  // a click on a card sends its answer, as the hand's tiles do
  sends?: boolean;
  // the picker's actions; a send calls close first
  actions?(close: () => void): ReactNode;
}) {
  const [open, setOpen] = useState(false);
  return (
    <>
      <button type="button" className="link full-hand-open" title="Show these cards full size" onClick={() => setOpen(true)}>
        <ExpandIcon />
        Full size
      </button>
      {open && (
        <FullHandDialog title={title} heading={heading} detail={detail} sections={sections} sends={sends} actions={actions} onClosed={() => setOpen(false)} />
      )}
    </>
  );
}

function FullHandDialog({ title, heading, detail, sections, sends, actions, onClosed }: {
  title: string;
  heading?: ReactNode;
  detail?: ReactNode;
  sections: FullHandSection[];
  sends: boolean;
  actions?(close: () => void): ReactNode;
  onClosed(): void;
}) {
  const ref = useRef<HTMLDialogElement>(null);
  useEffect(() => {
    const dialog = ref.current;
    if (!dialog || dialog.open) {
      return;
    }
    // jsdom has no showModal
    if (typeof dialog.showModal === 'function') {
      dialog.showModal();
    } else {
      dialog.setAttribute('open', '');
    }
  }, []);
  // the native close gives the focus back to the button that opened it
  const close = () => {
    ref.current?.close?.();
    onClosed();
  };
  // a click outside the panel lands on the dialog itself, which only the backdrop shows
  const outside = (event: MouseEvent) => event.target === event.currentTarget && close();
  // the cards are as large as the window lets the most of a section lie in a row, and every section fit its height
  const size = { '--cards': Math.max(1, ...sections.map((section) => section.cards.length)), '--sections': sections.length } as CSSProperties;
  const sided = sections.some((section) => section.cards.some((card) => Boolean(card.above || card.below)));
  return (
    <dialog ref={ref} className={sided ? 'full-hand sided' : 'full-hand'} style={size} aria-label={title} onClose={onClosed} onClick={outside}>
      <div className="full-hand-body panel cf">
        <header className="full-hand-head">
          <button type="button" className="modal-close" aria-label="Close" title="Close" onClick={close}>
            ✕
          </button>
          <div>
            <h2>{heading ?? title}</h2>
            {detail && <p className="constraint">{detail}</p>}
          </div>
        </header>
        <div className="full-hand-sections">
          {sections.map((section, at) => (
            <section key={at} className="full-hand-section">
              {section.name && <p className="part-name">{section.name}</p>}
              <div className="full-hand-cards">
                {section.cards.map((card, index) => (
                  <FullCardTile key={index} {...card} onClick={() => {
                    if (sends) {
                      close();
                    }
                    card.onClick();
                  }} />
                ))}
              </div>
            </section>
          ))}
        </div>
        {actions && <div className="actions">{actions(close)}</div>}
      </div>
    </dialog>
  );
}

function FullCardTile({ art, label, pressed, implied = false, disabled = false, order, above, below, title, onClick }: FullCard) {
  return (
    <button
      type="button"
      className={['tile', 'full-card', pressed ? 'picked' : '', implied ? 'implied' : ''].filter((name) => name).join(' ')}
      aria-pressed={pressed}
      aria-label={label}
      title={title}
      disabled={disabled}
      onClick={onClick}
    >
      {above}
      {art ? <ArtImg art={art} preview={false} /> : <span className="full-card-name">{label}</span>}
      {order !== undefined && <b className="order">{order}</b>}
      {below}
    </button>
  );
}

function ExpandIcon() {
  return (
    <svg className="expand-icon" viewBox="0 0 24 24" width="14" height="14" aria-hidden="true" focusable="false">
      <path d="M4 9V4h5M20 9V4h-5M4 15v5h5M20 15v5h-5" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  );
}
