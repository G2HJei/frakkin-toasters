import { characterArt, characterSheetArt } from '../art/images';
import { Cutting, cut, type Picture } from '../statistics/pictures';
import type { Character } from '../wire/types';

const SHEET = cut(0.1311, 0.202, 0.2422);
// the ones whose sheets print a skill over the wider square
const TIGHT = cut(0.1333, 0.191, 0.2222);
const TIGHTER: Character[] = ['BRENDAN_HOTDOG_COSTANZA', 'CALLANDRA_CALLY_TYROL'];
const TOKEN = cut(0.05, 0.02, 0.9);

const large = (character: Character): Picture => ({ url: characterSheetArt(character)?.url, cut: TIGHTER.includes(character) ? TIGHT : SHEET });
const small = (character: Character): Picture => ({ url: characterArt(character)?.url, cut: TOKEN });

interface Props {
  name: string;
  // his initial while none
  portrait: Character | null;
  size?: 'large' | 'small';
}

export function Photo({ name, portrait, size = 'small' }: Props) {
  return (
    <span className={`photo ${size}`} aria-hidden>
      {portrait ? <Cutting picture={(size === 'large' ? large : small)(portrait)} lazy={size === 'small'} /> : <span className="photo-initial">{name.trim().charAt(0).toUpperCase()}</span>}
    </span>
  );
}
