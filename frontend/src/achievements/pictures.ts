import {
  cardArt,
  characterArt,
  damageArt,
  deckBackArt,
  dieArt,
  locationArt,
  militaryPinArt,
  mutineerIconArt,
  shipArt,
  skillCardArt,
  titleIconArt,
  tokenArt,
  type ArtRef,
} from '../art/images';
import { isCharacterAchievement, RANKS, type Deed } from '../labels/achievements';
import { cut, type Cut, type Picture } from '../statistics/pictures';
import type { Achievement } from '../wire/types';

const QUORUM = cut(0.06, 0.14, 0.88);
const SKILL = cut(0.1, 0.165, 0.8);
const OBJECTIVE = cut(0.09, 0.16, 0.82);
const LOCATION = cut(0.08, 0.06, 0.84);
const HAZARD = cut(0.13, 0.085, 0.74);
const CARD = cut(0.07, 0.125, 0.86);
// a Crisis Card with a skill check, which prints its difficulty beside the picture
const CHECK = cut(0.205, 0.125, 0.72);
const GOAL = cut(0.13, 0.135, 0.73);
const MOTIVE = cut(0.06, 0.13, 0.88);

const RATIO = 1.6;

interface Shapes {
  square: Picture;
  // `RATIO` as wide as high
  wide: Picture;
}

const whole = (art: ArtRef | null): Shapes => ({ square: { url: art?.url }, wide: { url: art?.url } });

/** A card's picture, and the square of it from its left (0) to its right (1). */
function framed(art: ArtRef | null, wide: Cut, from: number): Shapes {
  const { x, y, width } = wide;
  return { square: { url: art?.url, cut: cut(x + from * (width - width / RATIO), y, width / RATIO) }, wide: { url: art?.url, cut: wide } };
}

const PICTURES: Record<Deed, Shapes> = {
  SO_SAY_WE_ALL: framed(cardArt('QuorumCard', 'INSPIRATIONAL_SPEECH'), QUORUM, 0.4),
  FRAKKIN_TOASTER: whole(tokenArt('OCCUPATION_FORCE')),
  TALLIES_ON_THE_FUSELAGE: whole(shipArt('RAIDER')),
  RETURN_TO_SENDER: whole(shipArt('HEAVY_RAIDER')),
  FALLING_STARS: whole(shipArt('BASESTAR')),
  CAN_OPENER: whole(tokenArt('CENTURION')),
  SPACE_SHEPHERD: whole(shipArt('CIVILIAN')),
  PERCUSSIVE_MAINTENANCE: framed(skillCardArt({ type: 'REPAIR', value: 1 }), SKILL, 0.5),
  DELEGATION_IS_A_SKILL: framed(skillCardArt({ type: 'EXECUTIVE_ORDER', value: 1 }), SKILL, 0.3),
  SCOUTS_HONOR: framed(skillCardArt({ type: 'LAUNCH_SCOUT', value: 1 }), SKILL, 0.7),
  MY_OFFICE_NOW: framed(locationArt('ADMIRALS_QUARTERS'), LOCATION, 0.6),
  SHOVEL_MORE_TYLIUM: framed(damageArt('PegasusDamage', 'ENGINE_ROOM'), cut(0.16, 0.24, 0.68), 0.5),
  STARS_ON_THE_COLLAR: whole(titleIconArt('ADMIRAL')),
  FORTY_THIRD_IN_LINE: whole(titleIconArt('PRESIDENT')),
  FIRST_OUT_OF_THE_TUBE: whole(titleIconArt('CAG')),
  BAD_INFLUENCE: whole(mutineerIconArt()),
  JUST_ANOTHER_TUESDAY: framed(deckBackArt('CRISIS'), cut(0.14, 0.38, 0.74), 0.5),
  FRESH_NUGGET: framed(cardArt('CrisisCard', 'TRAINING_A_ROOKIE'), CARD, 0.7),
  BACK_TO_THE_CRADLE: framed(cardArt('ObjectiveCard', 'KOBOL'), OBJECTIVE, 0.5),
  PUT_DOWN_ROOTS: framed(cardArt('ObjectiveCard', 'EARTH'), OBJECTIVE, 0.4),
  ALL_ALONG_THE_NEBULA: framed(cardArt('ObjectiveCard', 'IONIAN_NEBULA'), OBJECTIVE, 0.5),
  NEVER_UNPACK: framed(cardArt('ObjectiveCard', 'NEW_CAPRICA'), OBJECTIVE, 0.4),
  THE_GRAND_TOUR: framed(deckBackArt('DESTINATION'), cut(0.1, 0.1, 0.8), 0.5),
  LOYALTY_IS_FLEXIBLE: framed(deckBackArt('LOYALTY'), cut(0.1, 0.3, 0.8), 0.5),
  THERE_ARE_MANY_COPIES: framed(cardArt('MotiveCard', 'FIGHT_WITH_HONOR'), MOTIVE, 0.7),
  ROLL_CALL: framed(deckBackArt('ALLY'), cut(0.08, 0.1, 0.84), 0.5),
  SOMEONE_HAD_TO_FLY_IT: framed(cardArt('CrisisCard', 'RETURN_TO_DUTY'), CARD, 0.5),
  PASSED_EVERY_TEST: framed(cardArt('LoyaltyCard', 'NOT_CYLON'), CARD, 0.3),
  ARMY_OF_ONE: framed(cardArt('LoyaltyCard', 'CYLON_CAN_PLACE_CENTURION'), CARD, 0.6),
  LATE_BOOMER: framed(cardArt('LoyaltyCard', 'CYLON_SEND_TO_SICKBAY'), CARD, 0.7),
  TOASTER_IN_CHIEF: framed(cardArt('QuorumCard', 'ASSIGN_VICE_PRESIDENT'), QUORUM, 0.5),
  NOT_MY_SOLDERING: framed(cardArt('CrisisCard', 'SABOTAGE_INVESTIGATED'), CHECK, 0.5),
  BARS_DONT_STOP_A_DOWNLOAD: framed(locationArt('RESURRECTION_SHIP'), HAZARD, 0.5),
  KNOCK_KNOCK: framed(cardArt('SuperCrisisCard', 'CYLON_INTRUDERS'), CHECK, 0.5),
  DECOMMISSIONED: framed(deckBackArt('GALACTICA_DAMAGE'), cut(0.1, 0.25, 0.8), 0.5),
  THE_FOUR_HORSEMEN: framed(cardArt('MotiveCard', 'HARVEST_THEIR_RESOURCES'), MOTIVE, 0.5),
  OBJECTION_SUSTAINED: framed(cardArt('CrossroadsCard', 'TESTIMONY'), MOTIVE, 0.5),
  RUNNING_ON_FUMES: framed(damageArt('GalacticaDamage', 'FUEL'), cut(0.12, 0.26, 0.76), 0.5),
  HELD_TOGETHER_WITH_DUCT_TAPE: framed(cardArt('CrisisCard', 'GALACTICA_FALLING_APART'), CHECK, 0.5),
  THE_WHOLE_FLEET_FITS_IN_ONE_ROOM: framed(skillCardArt({ type: 'ALL_HANDS_ON_DECK', value: 0 }), SKILL, 0.5),
  WORTH_EVERY_BOLT: framed(cardArt('CrisisCard', 'STANDOFF_WITH_PEGASUS'), CHECK, 0.2),
  SKELETON_CREW: framed(cardArt('CrisisCard', 'ABANDON_GALACTICA'), CARD, 0.5),
  CARRIED_THE_FLEET: framed(skillCardArt({ type: 'IRON_WILL', value: 0 }), SKILL, 0.6),
  BIG_RED_BUTTON: whole(tokenArt('NUKE')),
  EVERYTHING_IN_THAT_DIRECTION: framed(cardArt('CrisisCard', 'CIVILIAN_SHIP_NUKED'), CARD, 0.55),
  GRINNING_LIKE_A_MANIAC: framed(skillCardArt({ type: 'BEST_OF_THE_BEST', value: 6 }), SKILL, 0.65),
  VACUUM_SEALED: framed(locationArt('AIRLOCK'), LOCATION, 0.4),
  FULL_SET_OF_MUGSHOTS: framed(cardArt('QuorumCard', 'RELEASE_CYLON_MUGSHOTS'), QUORUM, 0.5),
  ONE_PERSON_GOVERNMENT: framed(cardArt('LoyaltyCard', 'NOT_CYLON_ACQUIRE_POWER'), GOAL, 0.3),
  NOTHING_PERSONAL_ADMIRAL: framed(cardArt('LoyaltyCard', 'MUTINEER'), cut(0.12, 0.14, 0.74), 0.7),
  FOR_PURELY_SELFISH_REASONS: framed(cardArt('LoyaltyCard', 'NOT_CYLON_SELFISH'), GOAL, 0.3),
  X_MARKS_THE_SPOT: framed(cardArt('CrisisCard', 'LEGENDARY_DISCOVERY'), CHECK, 0.5),
  MIRACLE_ON_DEMAND: whole(tokenArt('MIRACLE')),
  SOME_OF_MY_BEST_FRIENDS_ARE_TOASTERS: framed(tokenArt('REBEL_BASESTAR_HUMAN'), cut(0.08, 0.3, 0.84), 0.5),
  THE_OLD_GIRLS_BELLY_FLOP: framed(cardArt('CrisisCard', 'INTRA_ATMOS_ENTRY'), CHECK, 0.5),
  THEY_NAMED_A_HALLWAY_AFTER_YOU: framed(cardArt('QuorumCard', 'EULOGY'), QUORUM, 0.5),
  INNOCENT_UNTIL_AIRLOCKED: framed(damageArt('PegasusDamage', 'AIRLOCK'), cut(0.16, 0.36, 0.68), 0.5),
  CURIOSITY_KILLED_THE_COLONEL: framed(cardArt('LoyaltyCard', 'FINAL_FIVE_THEY_ARE_EXECUTED'), cut(0.12, 0.13, 0.76), 0.3),
  EJECT_EJECT_EJECT: framed(cardArt('CrisisCard', 'CRASH_LANDING'), CHECK, 0.6),
  LONG_TERM_TENANT: framed(locationArt('BRIG'), HAZARD, 0.4),
  THE_GODS_WERENT_LISTENING: whole(dieArt(1)),
  HELL_OF_A_WEEK: framed(cardArt('CrisisCard', 'GIVE_IN_TO_DESPAIR'), CHECK, 0.4),
};

/**
 * @param tier the last one earned, which tells the rank
 * @param shape a character's portrait is a square in both
 */
export function achievementPicture(achievement: Achievement, tier: number, shape: keyof Shapes): Picture {
  if (achievement === 'CHAIN_OF_COMMAND') {
    return whole(militaryPinArt(RANKS[Math.max(0, tier - 1)]))[shape];
  }
  return isCharacterAchievement(achievement) ? { url: characterArt(achievement)?.url, cut: cut(0, 0, 1) } : PICTURES[achievement][shape];
}
