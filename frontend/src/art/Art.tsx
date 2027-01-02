// The images on the table. A thumbnail is too small to read, so hovering one shows it large in the preview. A target of
// the pending input says there at once what a click on it does (`TargetHint`).
import { createContext, useContext, useEffect, useId, useRef, useState, type ReactNode } from 'react';
import { create } from 'zustand';
import { characterArt, deckBackArt, skillBackArt, type ArtRef, type Cut } from './images';
import { closesOnClick, isTap, tapOpener } from './closeOnClick';
import { usePlaceNear, type Point } from './nearPointer';
import { constantLabel } from '../labels/describe';

interface Hint {
  id: string;
  text: string;
  element: Element;
}

interface PreviewState {
  art: ArtRef | null;
  source: Element | null;
  extra: ReactNode;
  hints: Hint[];
  pointer: Point | null;
  // the key of an image that stays on the screen beside a question, which no hover shows again
  pinned: string | null;
  show(art: ArtRef, pointer: Point, extra: ReactNode, source: Element): void;
  move(pointer: Point): void;
  hide(art: ArtRef): void;
  hideKey(key: string): void;
  hint(hint: Hint, pointer: Point): void;
  rehint(id: string, text: string): void;
  unhint(id: string): void;
  tap(target: Element): void;
  dismiss(): void;
  pin(key: string): void;
  unpin(key: string): void;
}

export const usePreview = create<PreviewState>((set, get) => ({
  art: null,
  source: null,
  extra: null,
  hints: [],
  pointer: null,
  pinned: null,
  show: (art, pointer, extra, source) => {
    if (art.key !== get().pinned) {
      set({ art, pointer, extra, source });
    }
  },
  move: (pointer) => {
    const { art, hints, pointer: before } = get();
    if ((art || hints.length > 0) && (before?.x !== pointer.x || before?.y !== pointer.y)) {
      set({ pointer });
    }
  },
  hide: (art) => get().hideKey(art.key),
  hideKey: (key) => {
    if (get().art?.key === key) {
      set({ art: null, source: null, extra: null, pointer: get().hints.length > 0 ? get().pointer : null });
    }
  },
  hint: (hint, pointer) => set({ hints: [...get().hints.filter((other) => other.id !== hint.id), hint], pointer }),
  rehint: (id, text) => {
    if (get().hints.some((hint) => hint.id === id && hint.text !== text)) {
      set({ hints: get().hints.map((hint) => (hint.id === id ? { ...hint, text } : hint)) });
    }
  },
  unhint: (id) => {
    const hints = get().hints.filter((hint) => hint.id !== id);
    if (hints.length !== get().hints.length) {
      set({ hints, pointer: hints.length > 0 || get().art ? get().pointer : null });
    }
  },
  tap: (target) => {
    const { art, source, hints } = get();
    const kept = hints.filter((hint) => hint.element.contains(target));
    const keepArt = source?.contains(target) ?? false;
    if (kept.length !== hints.length || (art && !keepArt)) {
      set({ hints: kept, ...(keepArt ? {} : { art: null, source: null, extra: null }) });
    }
  },
  dismiss: () => set({ art: null, source: null, extra: null, hints: [], pointer: null }),
  pin: (key) => {
    get().hideKey(key);
    set({ pinned: key });
  },
  unpin: (key) => {
    if (get().pinned === key) {
      set({ pinned: null });
    }
  },
}));

function innermost(hints: Hint[]): Hint | null {
  return hints.find((hint) => !hints.some((other) => other !== hint && hint.element.contains(other.element))) ?? null;
}

function showingFor(): Element | null {
  const { art, source, hints } = usePreview.getState();
  return art ? source : (innermost(hints)?.element ?? null);
}

const tapOpens = tapOpener();

export function previewHandlers<E extends Element = Element>(
  art: ArtRef,
  extra?: ReactNode,
  shows?: (showing: boolean) => void,
  wanted: (element: E) => boolean = () => true,
) {
  if (art.preview.length === 0) {
    return {};
  }
  const show = (event: React.PointerEvent<E>) => {
    usePreview.getState().show(art, { x: event.clientX, y: event.clientY }, extra ?? null, event.currentTarget);
    shows?.(true);
  };
  return {
    onPointerEnter: (event: React.PointerEvent<E>) => {
      if (!isTap(event) && wanted(event.currentTarget)) {
        show(event);
      }
    },
    onPointerMove: (event: React.PointerEvent<E>) => {
      if (!isTap(event)) {
        usePreview.getState().move({ x: event.clientX, y: event.clientY });
      }
    },
    onPointerLeave: (event: React.PointerEvent<E>) => {
      if (!isTap(event)) {
        usePreview.getState().hide(art);
        shows?.(false);
      }
    },
    onPointerUp: (event: React.PointerEvent<E>) => {
      if (wanted(event.currentTarget) && tapOpens(event)) {
        usePreview.getState().tap(event.target as Element);
        show(event);
      }
    },
  };
}

/**
 * Inside a target of the pending input, whose hint says what a click does: an image there names itself to a screen
 * reader only, so no tooltip of its name comes up over the hint.
 */
export const InTarget = createContext(false);

/**
 * What a click on a target of the pending input does, shown on hover. Of targets in one another, the innermost shows,
 * which takes the click. A target that stops being one takes its hint with it: no mouse leaves it. Without `taps`, for
 * a target that a tap doesn't answer, only a mouse's hover shows it.
 */
export function TargetHint({ text, html = false, taps = true }: { text: string; html?: boolean; taps?: boolean }) {
  const id = useId();
  const [element, setElement] = useState<Element | null>(null);
  // what a pointer entering the target finds, also after the moves changed under it
  const current = useRef(text);
  useEffect(() => {
    current.current = text;
    usePreview.getState().rehint(id, text);
  }, [id, text]);
  useEffect(() => {
    const target = element?.parentElement;
    if (!target) {
      return;
    }
    const show = (event: PointerEvent) => usePreview.getState().hint({ id, text: current.current, element: target }, { x: event.clientX, y: event.clientY });
    const enter = (event: PointerEvent) => !isTap(event) && show(event);
    const move = (event: PointerEvent) => !isTap(event) && usePreview.getState().move({ x: event.clientX, y: event.clientY });
    const leave = (event: PointerEvent) => !isTap(event) && usePreview.getState().unhint(id);
    const tap = (event: PointerEvent) => {
      if (taps && isTap(event)) {
        usePreview.getState().tap(event.target as Element);
        show(event);
      }
    };
    target.addEventListener('pointerenter', enter);
    target.addEventListener('pointermove', move);
    target.addEventListener('pointerleave', leave);
    target.addEventListener('pointerup', tap);
    return () => {
      target.removeEventListener('pointerenter', enter);
      target.removeEventListener('pointermove', move);
      target.removeEventListener('pointerleave', leave);
      target.removeEventListener('pointerup', tap);
      usePreview.getState().unhint(id);
    };
  }, [element, id, taps]);
  return html ? (
    <span ref={setElement} hidden>
      {text}
    </span>
  ) : (
    <desc ref={setElement}>{text}</desc>
  );
}

export function ArtPreview() {
  const art = usePreview((state) => state.art);
  const pointer = usePreview((state) => state.pointer);
  const extra = usePreview((state) => state.extra);
  const hint = innermost(usePreview((state) => state.hints));
  const ref = useRef<HTMLDivElement>(null);
  usePlaceNear(ref, pointer);
  useEffect(() => closesOnClick({ shown: () => ref.current, showing: showingFor, close: () => usePreview.getState().dismiss() }), []);
  if (!art && !hint) {
    return null;
  }
  return (
    <div ref={ref} className={`hover-pop${hint ? ' with-hint' : ''}`} aria-hidden="true">
      {hint && <div className="target-hint">{hint.text}</div>}
      {art && <PreviewBox art={art} extra={extra} />}
    </div>
  );
}

/** What hovering an image shows, also where it stays beside a question (`pinned`). */
export function PreviewBox({ art, extra }: { art: ArtRef; extra?: ReactNode }) {
  return (
    <div className={`art-preview preview-${art.shape}${extra ? ' with-extra' : ''}`}>
      <div className="art-preview-art">
        <div className="art-preview-images">
          {art.preview.map((url) => (
            <img key={url} src={url} alt="" />
          ))}
        </div>
      </div>
      {extra && <div className="art-preview-extra">{extra}</div>}
    </div>
  );
}

export function CharacterToken({ character, cylon, eliminated = false }: { character: string | null; cylon: boolean | null; eliminated?: boolean }) {
  const art = characterArt(character);
  return (
    <span className={`history-portrait${cylon ? ' cylon' : ''}${eliminated ? ' crossed-out' : ''}`} aria-hidden="true">
      {art && <ArtImg art={art} preview={false} />}
    </span>
  );
}

const share = (part: number) => `${(100 * part).toFixed(1)}%`;

export function cutStyle({ x, y, width }: Cut) {
  return { width: share(1 / width), translate: `${share(-x)} ${share(-y)}` };
}

function isScaledDown(image: HTMLImageElement): boolean {
  return image.width < image.naturalWidth;
}

/**
 * An image that goes away under the pointer, e.g. on the button just clicked, takes its preview with it: no mouse
 * leaves it.
 */
export function ArtImg({ art, className = '', preview = true, lazy = true, motion }: {
  art: ArtRef;
  className?: string;
  preview?: boolean | 'scaled-down';
  lazy?: boolean;
  motion?: string;
}) {
  // by its key: a render makes new refs of the same image
  const { key } = art;
  // only the preview this image showed: a preview can show the same image again (a standee's, with his mat), which
  // StrictMode mounts twice
  const showing = useRef(false);
  useEffect(
    () => () => {
      if (showing.current) {
        usePreview.getState().hideKey(key);
      }
    },
    [key],
  );
  if (art.cut) {
    return (
      <span
        className={`art art-${art.shape} art-cut ${className}`.trim()}
        data-art={art.key}
        data-motion={motion}
        {...(preview ? previewHandlers(art, undefined, (shown) => (showing.current = shown)) : {})}
      >
        <img src={art.url} alt={art.label} loading={lazy ? 'lazy' : 'eager'} draggable={false} style={cutStyle(art.cut)} />
      </span>
    );
  }
  return (
    <img
      src={art.url}
      alt={art.label}
      loading={lazy ? 'lazy' : 'eager'}
      draggable={false}
      className={`art art-${art.shape} ${className}`.trim()}
      data-art={art.key}
      data-motion={motion}
      {...(preview
        ? previewHandlers<HTMLImageElement>(art, undefined, (shown) => (showing.current = shown), preview === 'scaled-down' ? isScaledDown : undefined)
        : {})}
    />
  );
}

export type CardSize = 'xs' | 'sm' | 'md' | 'lg' | 'full';

export function CardTile({ art, label, size = 'sm', className = '', caption, preview = true }: {
  art: ArtRef | null;
  label: string;
  size?: CardSize;
  className?: string;
  caption?: string;
  preview?: boolean;
}) {
  if (!art) {
    return (
      <span className={`tile ${className}`.trim()} data-motion={`card:${label}`}>
        {caption ? `${caption}: ` : ''}
        {label}
      </span>
    );
  }
  return (
    <span className={`tile card-tile size-${size} ${className}`.trim()} data-motion={`card:${label}`}>
      <ArtImg art={art} preview={preview && size === 'full' && art.preview.length === 1 ? 'scaled-down' : preview} />
      {caption && <span className="card-caption">{caption}</span>}
    </span>
  );
}

/** The words stay for a screen reader and where there is no image. */
export function CardBack({ deck, color, count, size = 'sm', label }: {
  deck?: string | null;
  color?: string | null;
  count: number;
  size?: CardSize;
  label?: string;
}) {
  const back = deck ? deckBackArt(deck) : null;
  const words = label ?? (color ? `${count} ${constantLabel('SkillCardColor', color).toLowerCase()}` : `${count} face down`);
  return (
    <span className={`tile back card-back size-${size} ${color ? `back-${color.toLowerCase()}` : ''}`.trim()} title={words} data-motion={`back:${words}`}>
      {back && <ArtImg art={back} />}
      <span className="back-count" aria-label={words}>
        {back || color ? `×${count}` : words}
      </span>
    </span>
  );
}

export function SkillCardBack({ count, size = 'sm' }: { count: number; size?: CardSize }) {
  const back = skillBackArt();
  const words = `${count} Skill Card${count === 1 ? '' : 's'}`;
  return (
    <span className={`tile back card-back size-${size}`} title={words} data-motion={`back:${words}`}>
      {back && <ArtImg art={back} />}
      <span className="back-count" aria-label={words}>
        {back ? `×${count}` : words}
      </span>
    </span>
  );
}

export function ArtStrip({ refs, className = '' }: { refs: ArtRef[]; className?: string }) {
  if (refs.length === 0) {
    return null;
  }
  return (
    <span className={`art-strip ${className}`.trim()}>
      {/* the same image may be there more than once ("Broadcast" spends 3 miracle tokens), so by place */}
      {refs.map((art, index) => (
        <ArtImg key={`${index}-${art.key}`} art={art} />
      ))}
    </span>
  );
}

export function SvgArt({ art, x, y, width, height, className, title, preview = true, previewExtra, transform, cover = false, motion }: {
  art: ArtRef;
  x: number;
  y: number;
  width: number;
  height: number;
  className?: string;
  title?: string;
  preview?: boolean;
  previewExtra?: ReactNode;
  transform?: string;
  cover?: boolean;
  motion?: string;
}) {
  const inTarget = useContext(InTarget);
  const name = title ?? art.label;
  return (
    <image
      href={art.url}
      x={x}
      y={y}
      width={width}
      height={height}
      preserveAspectRatio={cover ? 'xMidYMin slice' : 'xMidYMid meet'}
      className={className}
      transform={transform}
      data-art={art.key}
      data-motion={motion}
      aria-label={inTarget ? name : undefined}
      {...(preview ? previewHandlers(art, previewExtra) : {})}
    >
      {!inTarget && <title>{name}</title>}
    </image>
  );
}
