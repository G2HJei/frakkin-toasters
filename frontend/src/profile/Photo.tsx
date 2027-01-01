import { characterArt } from '../art/images';
import { Cutting, cut } from '../statistics/pictures';
import type { Character } from '../wire/types';
import { SheetPortrait } from './SheetPortrait';

const TOKEN = cut(0.1, 0.05, 0.8);

interface Props {
  name: string;
  // his initial while none
  portrait: Character | null;
  size?: 'large' | 'small';
}

export function Photo({ name, portrait, size = 'small' }: Props) {
  return (
    <span className={`photo ${size}`} aria-hidden>
      {!portrait ? (
        <span className="photo-initial">{name.trim().charAt(0).toUpperCase()}</span>
      ) : size === 'large' ? (
        <SheetPortrait character={portrait} />
      ) : (
        <Face portrait={portrait} />
      )}
    </span>
  );
}

/** The small picture alone, for where a photo doesn't fit. */
export function Face({ portrait }: { portrait: Character }) {
  return <Cutting picture={{ url: characterArt(portrait)?.url, cut: TOKEN }} />;
}
