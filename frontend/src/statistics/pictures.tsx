import {
  cardArt,
  deckBackArt,
  dieArt,
  locationArt,
  MUTINEER_ICON,
  shipArt,
  skillTypeArt,
  titleIcon,
  tokenArt,
  traumaArt,
  type ArtRef,
} from '../art/images';
import type { OfficeFigure, ResultFigure, SpaceFigure, TokenRow, TroubleFigure } from '../labels/statistics';
import type { Location, ObjectiveCard } from '../wire/types';

/** What of an image shows, in fractions of it: from `x` and `y` on, as wide as `width`. */
interface Cut {
  x: number;
  y: number;
  width: number;
}

export interface Picture {
  url: string | undefined;
  cut?: Cut;
}

const cut = (x: number, y: number, width: number): Cut => ({ x, y, width });
const of = (art: ArtRef | null, part?: Cut): Picture => ({ url: art?.url, cut: part });

const LOCATION = cut(0.08, 0.06, 0.84);
const HAZARD = cut(0.13, 0.085, 0.74);
const HAZARDOUS: Location[] = ['BRIG', 'SICKBAY', 'DETENTION', 'MEDICAL_CENTER', 'HUB_DESTROYED', 'RESURRECTION_SHIP'];

export function locationPicture(location: Location): Picture {
  return of(locationArt(location), HAZARDOUS.includes(location) ? HAZARD : LOCATION);
}

export function skillCardPicture(type: string): Picture {
  return of(skillTypeArt(type), cut(0.1, 0.165, 0.8));
}

export function objectivePicture(objective: ObjectiveCard): Picture {
  return of(cardArt('ObjectiveCard', objective), cut(0.09, 0.16, 0.82));
}

export const RESULT_PICTURES: Record<ResultFigure, Picture> = {
  LONE_CYLON: of(cardArt('LoyaltyCard', 'CYLON_REDUCE_MORALE'), cut(0.09, 0.15, 0.82)),
  WON_UNREVEALED: of(cardArt('LoyaltyCard', 'CYLON_SEND_TO_BRIG'), cut(0.08, 0.16, 0.84)),
  WON_FROM_ZERO: of(cardArt('CrisisCard', 'WATER_SHORTAGE_RAIDERS'), cut(0.1, 0.13, 0.66)),
  LOST_ON_GOALS: of(cardArt('LoyaltyCard', 'NOT_CYLON_SELFISH'), cut(0.137, 0.13, 0.662)),
};

export const SPACE_PICTURES: Record<SpaceFigure, Picture> = {
  RAIDER: of(shipArt('RAIDER')),
  HEAVY_RAIDER: of(shipArt('HEAVY_RAIDER')),
  BASESTAR: of(shipArt('BASESTAR')),
  CENTURION: of(tokenArt('CENTURION')),
  CIVILIAN: of(shipArt('CIVILIAN')),
  RAPTOR: of(shipArt('RAPTOR')),
  POPULATION: locationPicture('FTL_CONTROL'),
  DIE: of(dieArt(8)),
};

export const TROUBLE_PICTURES: Record<TroubleFigure, Picture> = {
  BECAME_CYLON: of(cardArt('LoyaltyCard', 'CYLON_CAN_PLACE_CENTURION'), cut(0.07, 0.17, 0.86)),
  REVEALED: of(deckBackArt('SUPER_CRISIS'), cut(0.15, 0.24, 0.7)),
  BRIG: locationPicture('BRIG'),
  SICKBAY: locationPicture('SICKBAY'),
  EXECUTED: locationPicture('AIRLOCK'),
  ELIMINATED: of(deckBackArt('CROSSROADS'), cut(0.1, 0.2, 0.8)),
  CRISIS_CARDS: of(deckBackArt('CRISIS'), cut(0.14, 0.38, 0.74)),
};

export const OFFICE_PICTURES: Record<OfficeFigure, Picture> = {
  PRESIDENT: { url: titleIcon('PRESIDENT') },
  ADMIRAL: { url: titleIcon('ADMIRAL') },
  CAG: { url: titleIcon('CAG') },
  QUORUM_CARDS: of(cardArt('QuorumCard', 'PRESIDENTIAL_ORDER'), cut(0.06, 0.14, 0.88)),
  MUTINY_CARDS: of(cardArt('MutinyCard', 'VIOLENT_PROTEST'), cut(0.06, 0.12, 0.88)),
  MUTINEER: { url: MUTINEER_ICON },
  EXECUTIVE_ORDERS: skillCardPicture('EXECUTIVE_ORDER'),
};

export const TOKEN_PICTURES: Record<TokenRow['key'], Picture> = {
  TRAUMA: of(traumaArt(null)),
  ALLIES: of(deckBackArt('ALLY'), cut(0.1, 0.11, 0.8)),
};

const share = (part: number) => `${(100 * part).toFixed(1)}%`;

export function Cutting({ picture: { url, cut: part } }: { picture: Picture }) {
  return (
    <span className={part ? 'stats-picture' : 'stats-picture whole'} aria-hidden>
      {url && <img src={url} alt="" loading="lazy" style={part && { width: share(1 / part.width), translate: `${share(-part.x)} ${share(-part.y)}` }} />}
    </span>
  );
}
