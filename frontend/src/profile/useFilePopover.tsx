import { useEffect, useRef, useState, type FocusEvent, type MouseEvent, type PointerEvent, type RefObject } from 'react';
import { useProfile } from '../api/queries';
import { closesOnClick, isTap } from '../art/closeOnClick';
import { usePlaceNear, type Point } from '../art/nearPointer';
import { PersonnelFile } from './PersonnelFile';

interface Open {
  userId: string;
  element: Element;
  pointer: Point;
}

// long enough for the pointer to cross from the name to the file, whose achievements and figures explain themselves on hover
const CLOSING_MS = 150;

/**
 * A user's personnel file beside his name, for a page that has more to do than to open his. On a touch screen the first tap
 * on a link to his page shows the file and the second one follows the link, as does his name in the file, which can cover it.
 */
export function useFilePopover() {
  const [open, setOpen] = useState<Open | null>(null);
  const showing = useRef<Element | null>(null);
  const pop = useRef<HTMLDivElement>(null);
  const closing = useRef<ReturnType<typeof setTimeout>>(undefined);
  const tapShowed = useRef(false);
  showing.current = open?.element ?? null;

  const keep = () => clearTimeout(closing.current);
  const show = (next: Open | null) => {
    keep();
    setOpen(next);
  };
  const hideSoon = () => {
    keep();
    closing.current = setTimeout(() => setOpen(null), CLOSING_MS);
  };
  useEffect(() => closesOnClick({ shown: () => pop.current, showing: () => showing.current, close: () => setOpen(null) }), []);
  useEffect(() => () => clearTimeout(closing.current), []);
  useEffect(() => {
    // whoever left took his name away under the pointer, which then never leaves it
    if (open && !open.element.isConnected) {
      show(null);
    }
  });

  return {
    opens: (userId: string) => ({
      onPointerEnter: (event: PointerEvent) => {
        if (!isTap(event)) {
          show({ userId, element: event.currentTarget, pointer: { x: event.clientX, y: event.clientY } });
        }
      },
      onPointerLeave: (event: PointerEvent) => {
        if (!isTap(event)) {
          hideSoon();
        }
      },
      onPointerUp: (event: PointerEvent) => {
        tapShowed.current = isTap(event) && showing.current !== event.currentTarget;
        if (tapShowed.current) {
          show({ userId, element: event.currentTarget, pointer: { x: event.clientX, y: event.clientY } });
        }
      },
      onClickCapture: (event: MouseEvent) => {
        if (tapShowed.current) {
          event.preventDefault();
        }
        tapShowed.current = false;
      },
      onFocus: (event: FocusEvent) => {
        if (event.target.matches(':focus-visible')) {
          const { right, top } = event.currentTarget.getBoundingClientRect();
          show({ userId, element: event.currentTarget, pointer: { x: right, y: top } });
        }
      },
      onBlur: hideSoon,
    }),
    popover: open && (
      <FilePopover key={open.userId} userId={open.userId} pointer={open.pointer} pop={pop} onEnter={keep} onLeave={() => show(null)} />
    ),
  };
}

interface Props {
  userId: string;
  pointer: Point;
  pop: RefObject<HTMLDivElement | null>;
  onEnter(): void;
  onLeave(): void;
}

function FilePopover({ userId, pointer, pop, onEnter, onLeave }: Props) {
  const { data: profile, error } = useProfile(userId);
  usePlaceNear(pop, profile || error ? pointer : null);
  if (!profile && !error) {
    return null;
  }
  return (
    <div ref={pop} className="file-pop" role="tooltip" onPointerEnter={(event) => !isTap(event) && onEnter()} onPointerLeave={(event) => !isTap(event) && onLeave()}>
      {profile ? <PersonnelFile profile={profile} chosen={profile.customization} linked /> : <p className="file error">{error?.message}</p>}
    </div>
  );
}
