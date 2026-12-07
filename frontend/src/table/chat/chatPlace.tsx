import { useId } from 'react';
import { create } from 'zustand';

/**
 * The settings' "Chat": "Apart" in a panel of its own (in the log's place behind the "Chat" switch, or beside it on a
 * wide screen), or "In the log", each message among its lines, after the ones recorded before it.
 */
export type ChatPlace = 'APART' | 'IN_LOG';

const PLACES: ChatPlace[] = ['APART', 'IN_LOG'];
const PLACE_LABELS: Record<ChatPlace, string> = { APART: 'Apart', IN_LOG: 'In the log' };
const PLACE_TITLES: Record<ChatPlace, string> = {
  APART: 'The chat in a panel of its own',
  IN_LOG: 'Each message in the log, after the lines that came before it',
};
const KEY = 'frakkin:chat';

// kept in this browser for every game; storage can be off or full (a private window), and the table then forgets
function readPlace(): ChatPlace {
  try {
    const value = window.localStorage.getItem(KEY);
    return PLACES.find((place) => place === value) ?? 'APART';
  } catch {
    return 'APART';
  }
}

interface ChatPlaceState {
  place: ChatPlace;
  set(place: ChatPlace): void;
}

export const useChatPlace = create<ChatPlaceState>((set) => ({
  place: readPlace(),
  set: (place) => {
    try {
      window.localStorage.setItem(KEY, place);
    } catch {
      // forgotten, see above
    }
    set({ place });
  },
}));

/** Apart, In the log as one control, like the layout's. */
export function ChatPlaceSwitch() {
  const place = useChatPlace((state) => state.place);
  const name = useId();
  return (
    <div className="settings-row">
      <span>Chat</span>
      <div className="pass-modes" role="radiogroup" aria-label="Chat">
        {PLACES.map((option) => (
          <label key={option} className={option === place ? 'on' : undefined} title={PLACE_TITLES[option]}>
            <input type="radio" name={name} value={option} checked={option === place} onChange={() => useChatPlace.getState().set(option)} />
            {PLACE_LABELS[option]}
          </label>
        ))}
      </div>
    </div>
  );
}
