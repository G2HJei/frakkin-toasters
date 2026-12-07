import { type MouseEvent, type ReactNode, useEffect, useRef, useState } from 'react';
import { ArtImg } from '../art/Art';
import { skillCardArt } from '../art/images';
import { skillCardLabel } from '../labels/describe';
import type { SkillCard } from '../wire/types';

/** A card of a picker as the full size view shows it, or the picker's "none". */
export interface FullCard {
  card: SkillCard | null;
  // undefined where a click sends rather than picks
  pressed?: boolean;
  implied?: boolean;
  disabled?: boolean;
  // its place in an ordered pick
  order?: number;
  title?: string;
  onClick(): void;
}

export interface FullHandSection {
  name?: ReactNode;
  cards: FullCard[];
}

/**
 * The Skill Cards of a picker as large as they are printed, so their text reads: the button opens them over the table,
 * where a click picks as one on its tile does, above the picker's own actions. A modal dialog, in the top layer: the
 * panel's chamfer (a clip-path) would cut off anything inside it. A click that sends closes it first.
 */
export function FullHand({ title, detail, sections, sends = false, actions }: {
  title: string;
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
        <FullHandDialog title={title} detail={detail} sections={sections} sends={sends} actions={actions} onClosed={() => setOpen(false)} />
      )}
    </>
  );
}

function FullHandDialog({ title, detail, sections, sends, actions, onClosed }: {
  title: string;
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
  return (
    <dialog ref={ref} className="full-hand" aria-label={title} onClose={onClosed} onClick={outside}>
      <div className="full-hand-body panel cf">
        <header className="full-hand-head">
          <button type="button" className="modal-close" aria-label="Close" title="Close" onClick={close}>
            ✕
          </button>
          <div>
            <h2>{title}</h2>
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

function FullCardTile({ card, pressed, implied = false, disabled = false, order, title, onClick }: FullCard) {
  const art = card && skillCardArt(card);
  const label = card ? skillCardLabel(card) : 'none';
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
      {art ? <ArtImg art={art} preview={false} /> : <span className="full-card-name">{label}</span>}
      {order !== undefined && <b className="order">{order}</b>}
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
