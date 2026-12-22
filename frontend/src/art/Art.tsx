// The images on the table. A thumbnail is too small to read, so hovering one shows it large in the preview, which
// follows the pointer. A target of the pending input says there at once what a click on it does (`TargetHint`), over
// the preview of what is under the pointer.
import { createContext, useContext, useEffect, useId, useRef, useState, type ReactNode } from 'react';
import { create } from 'zustand';
import { characterArt, deckBackArt, skillBackArt, type ArtRef } from './images';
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
  // the element that shows the art: another one of the same image opens it anew
  source: Element | null;
  extra: ReactNode;
  // the hints of the targets under the pointer: a target can lie in another, e.g. a standee in a location
  hints: Hint[];
  // one for the hint and the preview, which show together
  pointer: Point | null;
  show(art: ArtRef, pointer: Point, extra: ReactNode, source: Element): void;
  move(pointer: Point): void;
  hide(art: ArtRef): void;
  hideKey(key: string): void;
  hint(hint: Hint, pointer: Point): void;
  rehint(id: string, text: string): void;
  unhint(id: string): void;
  // a tap is where the pointer goes: what the tapped element doesn't lie in goes, as what a mouse leaves does
  tap(target: Element): void;
  // a click closes the preview and the hints until the pointer enters an image or a target again
  dismiss(): void;
}

export const usePreview = create<PreviewState>((set, get) => ({
  art: null,
  source: null,
  extra: null,
  hints: [],
  pointer: null,
  show: (art, pointer, extra, source) => set({ art, pointer, extra, source }),
  move: (pointer) => {
    const { art, hints, pointer: before } = get();
    // the hint's target and the image in it both follow the pointer: one place a move
    if ((art || hints.length > 0) && (before?.x !== pointer.x || before?.y !== pointer.y)) {
      set({ pointer });
    }
  },
  // only the image that showed the preview hides it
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
}));

// of targets that lie in one another, the click goes to the innermost, and so does the hint
function innermost(hints: Hint[]): Hint | null {
  return hints.find((hint) => !hints.some((other) => other !== hint && hint.element.contains(other.element))) ?? null;
}

// what the layer shows for: the image's element, else the hint's target; a tap on it again closes it
function showingFor(): Element | null {
  const { art, source, hints } = usePreview.getState();
  return art ? source : (innermost(hints)?.element ?? null);
}

const tapOpens = tapOpener();

/**
 * The handlers that show the art's preview while a mouse hovers the element, or once a tap on it, which a click closes.
 * `shows` hears when the element shows it and when the mouse leaves it; `wanted` tells, as the pointer comes, whether the
 * element needs it.
 */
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
 * What a click on a target of the pending input does, shown at once on hover, over the preview of what is under the
 * pointer. Like an SVG `<title>`, it is the hint of the element it lies in: in the board's SVG a `<desc>`, which
 * describes its target to a screen reader too, and in HTML (`html`) a hidden span. Of targets in one another, the
 * innermost shows. A target that stops being one takes its hint with it: no mouse leaves it.
 */
export function TargetHint({ text, html = false }: { text: string; html?: boolean }) {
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
      if (isTap(event)) {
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
  }, [element, id]);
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
      {art && (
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
      )}
    </div>
  );
}

// a player's character as a round token, a Cylon's ringed in red: the play page's games and a finished game's winners
export function CharacterToken({ character, cylon }: { character: string | null; cylon: boolean | null }) {
  const art = characterArt(character);
  return (
    <span className={`history-portrait${cylon ? ' cylon' : ''}`} aria-hidden="true">
      {art && <ArtImg art={art} preview={false} />}
    </span>
  );
}

// whether its place draws the image smaller than it is; not known before it has loaded
function isScaledDown(image: HTMLImageElement): boolean {
  return image.width < image.naturalWidth;
}

/**
 * An image with the preview on hover, unless what it is part of shows it (`preview={false}`), or only while it is drawn
 * smaller than it is (`'scaled-down'`). An image that goes away under the pointer, e.g. on the button just clicked,
 * takes its preview with it: no mouse leaves it.
 */
export function ArtImg({ art, className = '', preview = true, motion }: {
  art: ArtRef;
  className?: string;
  preview?: boolean | 'scaled-down';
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
  return (
    <img
      src={art.url}
      alt={art.label}
      loading="lazy"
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

// `full` is the card as large as its image, smaller only where its place is narrower
export type CardSize = 'xs' | 'sm' | 'md' | 'lg' | 'full';

/**
 * A card face up: its image, or its name where it has none. A face-up card is a `tile`, a face-down one a `tile back`.
 * A card at full size has a preview only while its place is too narrow for it, as it would show the same image again,
 * unless the preview shows more parts; a card whose pile shows it has none (`preview={false}`).
 */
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

/**
 * Cards face down: the back of their deck, or a back in their Skill Card color, with how many there are. The words
 * stay for a screen reader and where there is no image.
 */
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

/**
 * An image inside the board's SVG, with the same preview unless what it is part of shows more on hover, and what the
 * preview shows beside it. Its name is a tooltip, but inside a target, whose hint shows instead. It lies whole in its
 * box, or fills it from the top (`cover`), as a portrait in a circle does.
 */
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
  // its data-motion key (table/motion.ts)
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
