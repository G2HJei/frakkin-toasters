import { ArtImg } from '../../art/Art';
import { characterArt } from '../../art/images';

export function Portrait({ character, cylon, eliminated = false }: { character: string | null; cylon: boolean; eliminated?: boolean }) {
  const art = characterArt(character);
  return <span className={['results-portrait', cylon ? 'cylon' : '', eliminated ? 'crossed-out' : ''].filter(Boolean).join(' ')}>{art ? <ArtImg art={art} /> : null}</span>;
}
