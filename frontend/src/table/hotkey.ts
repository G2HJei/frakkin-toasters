import { useEffect } from 'react';

/**
 * Runs `action` on the table's hotkey `letter`: R the reference, S the settings, L the live game, P a pause. A key with Ctrl,
 * Alt or Meta is the browser's, and a letter typed into a field is text.
 */
export function useHotkey(letter: string, action: () => void) {
  useEffect(() => {
    const onKey = (event: KeyboardEvent) => {
      if (event.defaultPrevented || event.isComposing || event.ctrlKey || event.altKey || event.metaKey || !isKey(event, letter) || isTextField(event.target)) {
        return;
      }
      action();
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [letter, action]);
}

// the letter's key, also on a layout without Latin letters, e.g. Cyrillic
function isKey(event: KeyboardEvent, letter: string): boolean {
  return event.key.toLowerCase() === letter || (event.code === `Key${letter.toUpperCase()}` && !/^[a-z]$/i.test(event.key));
}

export function isTextField(target: EventTarget | null): boolean {
  return target instanceof HTMLElement && (target.isContentEditable || ['INPUT', 'TEXTAREA', 'SELECT'].includes(target.tagName));
}
