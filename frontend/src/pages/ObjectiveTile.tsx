import { ArtImg } from '../art/Art';
import { cardArt, type Cut } from '../art/images';
import type { ObjectiveCard } from '../wire/types';

const PICTURE: Cut = { x: 0.105, y: 0.166, width: 0.79 };
const EARTH_HILLS: Cut = { x: 0.105, y: 0.245, width: 0.43 };

/** Hidden from a screen reader: the row names the objective. */
export function ObjectiveTile({ objective }: { objective: ObjectiveCard }) {
  const art = cardArt('ObjectiveCard', objective);
  return (
    <span className="objective-tile" aria-hidden="true">
      {art && <ArtImg art={{ ...art, cut: objective === 'EARTH' ? EARTH_HILLS : PICTURE }} preview={false} />}
    </span>
  );
}
