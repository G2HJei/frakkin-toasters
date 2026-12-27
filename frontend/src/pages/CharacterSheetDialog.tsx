import { useEffect, useRef } from 'react';
import { characterSheetArt } from '../art/images';
import { constantLabel } from '../labels/describe';
import type { Character } from '../wire/types';

interface CharacterSheetDialogProps {
  character: Character;
  banned: boolean;
  // none for whoever only reads the bans
  onBan?: () => void;
  onClose: () => void;
}

/** The sheet of a character tapped among the bans, where a mouse hovers for it, with the button that bans him. */
export function CharacterSheetDialog({ character, banned, onBan, onClose }: CharacterSheetDialogProps) {
  const ref = useRef<HTMLDialogElement>(null);
  const name = constantLabel('Character', character);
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
    dialog.focus();
  }, []);
  const close = () => {
    ref.current?.close?.();
    onClose();
  };
  return (
    <dialog ref={ref} className="sheet-dialog" tabIndex={-1} aria-label={name} onClose={onClose} onClick={close}>
      <img src={characterSheetArt(character)?.url} alt={`${name}'s character sheet`} />
      {onBan && (
        <button type="button" className={banned ? undefined : 'danger'} onClick={onBan}>
          {banned ? 'Unban' : 'Ban'} {name}
        </button>
      )}
    </dialog>
  );
}
