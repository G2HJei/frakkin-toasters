// What the achievements are called and how they are earned, by the achievement: a character's is under his name.
import { achievementTiers } from '../wire/schema';
import type { Achievement, Character } from '../wire/types';
import { constantLabel } from './describe';

export const RANKS = ['Ensign', 'Lieutenant', 'Captain', 'Major', 'Lieutenant Colonel', 'Colonel', 'Commander', 'Rear Admiral', 'Admiral'] as const;

export type Rank = (typeof RANKS)[number];

export const TIERS = ['copper', 'silver', 'gold'] as const;

/** The achievements that are neither the ranks nor a character's. */
export type Deed = Exclude<Achievement, Character | 'CHAIN_OF_COMMAND'>;

interface DeedLabel {
  name: string;
  how: string;
  // what a tier counts, for the ones that have tiers
  unit?: string;
}

type DeedLabels = Partial<Record<Deed, DeedLabel>>;

const CHARACTERS: Record<Character, string> = {
  WILLIAM_ADAMA: 'Model Ship, Slightly Broken',
  LAURA_ROSLIN: 'Class Is in Session',
  KARA_STARBUCK_THRACE: 'Frak the Flight Plan',
  LEE_APOLLO_ADAMA: 'Not Because of My Father',
  LEE_ADAMA: 'Traded Wings for a Tie',
  SAUL_TIGH: 'Another Round',
  ELLEN_TIGH: 'The Power Behind the Eyepatch',
  GAIUS_BALTAR: 'Not Talking to Anyone',
  GAIUS_BALTAR_ALT: 'Cult Following',
  SHARON_BOOMER_VALERII: 'Where Was I Last Night?',
  SHARON_ATHENA_AGATHON: "Trust Me, I'm an Eight",
  KARL_HELO_AGATHON: 'Gave Up My Seat',
  KARL_HELO_AGATHON_ALT: 'Room for One More',
  CHIEF_GALEN_TYROL: 'Union Dues',
  CALLANDRA_CALLY_TYROL: 'Bites Back',
  ANASTASIA_DEE_DUALLA: 'Patch Me Through',
  FELIX_GAETA: 'Course Correction',
  TOM_ZAREK: 'Freedom Fighter, Allegedly',
  TOM_ZAREK_ALT: 'Vice Is in the Title',
  HELENA_CAIN: 'Raising Cain',
  LOUANNE_KAT_KATRAINE: 'Nine Lives',
  BRENDAN_HOTDOG_COSTANZA: 'Extra Mustard',
  SAMUEL_T_ANDERS: 'Home Court Advantage',
  TORY_FOSTER: 'Spin Doctor',
  ROMO_LAMPKIN: 'Billable Hours',
  SHERMAN_DOC_COTTLE: 'Smoking in Sickbay',
  LOUIS_HOSHI: 'Admiral by Default',
  CAPRICA_SIX: 'Only in Your Head',
  CAVIL: 'Unholy Orders',
  DANNA_BIERS: 'Film at Eleven',
  LEOBEN_CONOY: 'The Stream Told Me',
  SIMON_ONEIL: 'The Doctor Will Keep You Now',
  AARON_DORAL: 'No Comment',
};

const CAREER = {
  SO_SAY_WE_ALL: { name: 'So Say We All', how: 'Win as a human.', unit: 'win' },
  FRAKKIN_TOASTER: { name: "Frakkin' Toaster", how: 'Win as a Cylon.', unit: 'win' },
  TALLIES_ON_THE_FUSELAGE: { name: 'Tallies on the Fuselage', how: 'Destroy raiders.', unit: 'raider' },
  RETURN_TO_SENDER: { name: 'Return to Sender', how: 'Destroy heavy raiders.', unit: 'heavy raider' },
  FALLING_STARS: { name: 'Falling Stars', how: 'Destroy basestars.', unit: 'basestar' },
  CAN_OPENER: { name: 'Can Opener', how: 'Destroy centurions.', unit: 'centurion' },
  SPACE_SHEPHERD: { name: 'Space Shepherd', how: 'Escort civilian ships.', unit: 'ship' },
  PERCUSSIVE_MAINTENANCE: { name: 'Percussive Maintenance', how: 'Play "Repair" cards.', unit: 'card' },
  DELEGATION_IS_A_SKILL: { name: 'Delegation Is a Skill', how: 'Play "Executive Order" cards.', unit: 'card' },
  SCOUTS_HONOR: { name: "Scout's Honor", how: 'Play "Launch Scout" cards.', unit: 'card' },
  MY_OFFICE_NOW: { name: 'My Office. Now.', how: `Pass "Admiral's Quarters" skill checks you called.`, unit: 'check' },
  SHOVEL_MORE_TYLIUM: { name: 'Shovel More Tylium', how: 'Activate the "Engine Room".', unit: 'activation' },
  STARS_ON_THE_COLLAR: { name: 'Stars on the Collar', how: 'Hold the Admiral title as a turn begins.', unit: 'turn' },
  FORTY_THIRD_IN_LINE: { name: '43rd in Line', how: 'Hold the President title as a turn begins.', unit: 'turn' },
  FIRST_OUT_OF_THE_TUBE: { name: 'First out of the Tube', how: 'Hold the CAG title as a turn begins.', unit: 'turn' },
  BAD_INFLUENCE: { name: 'Bad Influence', how: 'Play Mutiny Cards.', unit: 'card' },
  JUST_ANOTHER_TUESDAY: { name: 'Just Another Tuesday', how: 'Draw Crisis Cards on your turns.', unit: 'card' },
} satisfies DeedLabels;

const MILESTONES = {
  FRESH_NUGGET: { name: 'Fresh Nugget', how: 'Finish a practice game.' },
  BACK_TO_THE_CRADLE: { name: 'Back to the Cradle', how: 'Win Kobol as a human.' },
  PUT_DOWN_ROOTS: { name: 'Put Down Roots', how: 'Win Earth as a human.' },
  ALL_ALONG_THE_NEBULA: { name: 'All Along the Nebula', how: 'Win the Ionian Nebula as a human.' },
  NEVER_UNPACK: { name: 'Never Unpack', how: 'Win New Caprica as a human.' },
  THE_GRAND_TOUR: { name: 'The Grand Tour', how: 'Win all four objectives as a human.' },
  LOYALTY_IS_FLEXIBLE: { name: 'Loyalty Is Flexible', how: 'Win as a human, as a Cylon and as a Cylon Leader.' },
  THERE_ARE_MANY_COPIES: { name: 'There Are Many Copies', how: 'Win with all seven Cylon Leaders.' },
  ROLL_CALL: { name: 'Roll Call', how: 'Play every character.' },
  SOMEONE_HAD_TO_FLY_IT: { name: 'Someone Had to Fly It', how: 'Take over a vacant seat and win.' },
} satisfies DeedLabels;

const CYLON = {
  PASSED_EVERY_TEST: { name: 'Passed Every Test', how: 'Win as a Cylon who was never revealed.' },
  ARMY_OF_ONE: { name: 'Army of One', how: 'Win as the only Cylon, with the second "You Are a Cylon" card never dealt.' },
  LATE_BOOMER: { name: 'Late Boomer', how: 'Become a Cylon in the Sleeper Agent phase and win.' },
  TOASTER_IN_CHIEF: { name: 'Toaster in Chief', how: 'Win as a hidden Cylon who is President.' },
  NOT_MY_SOLDERING: { name: 'Not My Soldering', how: 'Take 20 strength from skill checks in one game and win unrevealed.' },
  BARS_DONT_STOP_A_DOWNLOAD: { name: "Bars Don't Stop a Download", how: 'Reveal yourself while in the "Brig" and win.' },
  KNOCK_KNOCK: { name: 'Knock Knock', how: 'Win as a Cylon by boarding Galactica.' },
  DECOMMISSIONED: { name: 'Decommissioned', how: 'Win as a Cylon by destroying Galactica.' },
  THE_FOUR_HORSEMEN: { name: 'The Four Horsemen', how: 'Win as a Cylon through each of the four resources.' },
  OBJECTION_SUSTAINED: { name: 'Objection Sustained', how: 'Survive the Trial as a hidden Cylon.' },
} satisfies DeedLabels;

const HUMAN_WINS = {
  RUNNING_ON_FUMES: { name: 'Running on Fumes', how: 'Win as a human after a resource hit 0.' },
  HELD_TOGETHER_WITH_DUCT_TAPE: { name: 'Held Together with Duct Tape', how: 'Win as a human with all four resources in the red.' },
  THE_WHOLE_FLEET_FITS_IN_ONE_ROOM: { name: 'The Whole Fleet Fits in One Room', how: 'Win as a human with 2 population or less.' },
  WORTH_EVERY_BOLT: { name: 'Worth Every Bolt', how: 'Win as a human after losing Pegasus.' },
  SKELETON_CREW: { name: 'Skeleton Crew', how: 'Win a 3-player game as a human.' },
  CARRIED_THE_FLEET: { name: 'Carried the Fleet', how: 'Add 50 strength to skill checks in one game and win as a human.' },
} satisfies DeedLabels;

const GREAT_MOMENTS = {
  BIG_RED_BUTTON: { name: 'Big Red Button', how: 'Launch your first nuke.' },
  EVERYTHING_IN_THAT_DIRECTION: { name: 'Everything in That Direction', how: 'Roll an 8 with your nuke and take your own ships too.' },
  GRINNING_LIKE_A_MANIAC: { name: 'Grinning Like a Maniac', how: 'Destroy 5 raiders in one attack.' },
  VACUUM_SEALED: { name: 'Vacuum Sealed', how: 'Execute a hidden Cylon with your "Airlock" skill check.' },
  FULL_SET_OF_MUGSHOTS: { name: 'Full Set of Mugshots', how: 'Win as a human after jailing or executing both Cylons before they revealed themselves.' },
  ONE_PERSON_GOVERNMENT: { name: 'One-Person Government', how: 'Be Admiral and President at once.' },
  NOTHING_PERSONAL_ADMIRAL: { name: 'Nothing Personal, Admiral', how: 'Win as a human who was the Mutineer.' },
  FOR_PURELY_SELFISH_REASONS: { name: 'For Purely Selfish Reasons', how: 'Reveal a Personal Goal and win.' },
  X_MARKS_THE_SPOT: { name: 'X Marks the Spot', how: 'Win as a human after a "Legendary Discovery".' },
  MIRACLE_ON_DEMAND: { name: 'Miracle on Demand', how: 'Use a miracle ability.' },
  SOME_OF_MY_BEST_FRIENDS_ARE_TOASTERS: { name: 'Some of My Best Friends Are Toasters', how: 'Bring the Rebel Basestar to the human side and win.' },
  THE_OLD_GIRLS_BELLY_FLOP: { name: "The Old Girl's Belly Flop", how: 'Order Galactica off New Caprica with no ship left behind.' },
} satisfies DeedLabels;

const BAD_DAYS = {
  THEY_NAMED_A_HALLWAY_AFTER_YOU: { name: 'They Named a Hallway After You', how: 'Get executed as a human, and still win.' },
  INNOCENT_UNTIL_AIRLOCKED: { name: 'Innocent Until Airlocked', how: 'Execute a human with your "Airlock" skill check.' },
  CURIOSITY_KILLED_THE_COLONEL: { name: 'Curiosity Killed the Colonel', how: 'Die from looking at a Final Five card.' },
  EJECT_EJECT_EJECT: { name: 'Eject, Eject, Eject', how: 'Get shot down 3 times in one game.' },
  LONG_TERM_TENANT: { name: 'Long-Term Tenant', how: 'Start 5 turns in the "Brig" in one game.' },
  THE_GODS_WERENT_LISTENING: { name: "The Gods Weren't Listening", how: 'Roll four 1s in one game.' },
  HELL_OF_A_WEEK: { name: 'Hell of a Week', how: 'Visit the "Brig" and "Sickbay" and get executed, all in one game.' },
} satisfies DeedLabels;

const DEEDS: Record<Deed, DeedLabel> = { ...CAREER, ...MILESTONES, ...CYLON, ...HUMAN_WINS, ...GREAT_MOMENTS, ...BAD_DAYS };

export interface AchievementGroup {
  name: string;
  // what every one of them asks for, where they don't each tell
  how?: string;
  achievements: Achievement[];
}

const group = (name: string, labels: object, how?: string): AchievementGroup => ({ name, how, achievements: Object.keys(labels) as Achievement[] });

/** Every achievement but the ranks. */
export const ACHIEVEMENT_GROUPS: AchievementGroup[] = [
  group('Crew', CHARACTERS, 'Finish a game with a character to unlock their copper portrait. Silver takes 5 games, gold 10.'),
  group('Career', CAREER, 'Each comes in copper, silver and gold: the rarer the deed, the fewer it takes.'),
  group('Milestones', MILESTONES),
  group('Cylon', CYLON),
  group('Human wins', HUMAN_WINS),
  group('Great moments', GREAT_MOMENTS),
  group('Bad days', BAD_DAYS),
];

export function isCharacterAchievement(achievement: Achievement): achievement is Character {
  return achievement in CHARACTERS;
}

export function achievementName(achievement: Achievement): string {
  if (achievement === 'CHAIN_OF_COMMAND') {
    return 'Chain of Command';
  }
  return isCharacterAchievement(achievement) ? CHARACTERS[achievement] : DEEDS[achievement].name;
}

export function achievementHow(achievement: Achievement): string {
  if (achievement === 'CHAIN_OF_COMMAND') {
    return 'Finish games to climb the military ladder.';
  }
  return isCharacterAchievement(achievement) ? `Finish games with ${constantLabel('Character', achievement)}.` : DEEDS[achievement].how;
}

/** The tier with what it needs, none where there is only one. */
export function tierLabel(achievement: Achievement, tier: number): string | null {
  const needed = achievementTiers(achievement)[tier - 1] ?? 1;
  if (achievement === 'CHAIN_OF_COMMAND') {
    return `${RANKS[tier - 1]}: ${counted(needed, 'game')}`;
  }
  const unit = isCharacterAchievement(achievement) ? 'game' : DEEDS[achievement].unit;
  return unit ? `${tierName(tier)}: ${counted(needed, unit)}` : null;
}

/** How far it is to the next tier: "3 of 5 for silver". */
export function progressLabel(count: number, needed: number, tier: number, tiers: number): string {
  return `${count} of ${needed}${tiers > 1 ? ` for ${TIERS[tier]}` : ''}`;
}

export function nextRank(rank: string): string {
  return `${achievementHow('CHAIN_OF_COMMAND')} Next rank: ${rank}.`;
}

export const dateLabel = (at: string): string => new Date(at).toLocaleDateString();

function tierName(tier: number): string {
  const name = TIERS[tier - 1] ?? '';
  return name.slice(0, 1).toUpperCase() + name.slice(1);
}

function counted(count: number, unit: string): string {
  return `${count} ${unit}${count === 1 ? '' : 's'}`;
}
