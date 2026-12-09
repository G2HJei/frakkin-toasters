const ADJECTIVES = [
  'Frakkin', 'Chrome', 'Resurrected', 'Sleeper', 'Jumping', 'Burning', 'Rogue', 'Hotshot',
  'Drunken', 'Grizzled', 'Dying', 'Prophetic', 'Lost', 'Hidden', 'Final', 'Silent',
  'Swarming', 'Nuked', 'Ragtag', 'Unruly', 'Refined', 'Rationed', 'Bootleg', 'Bluffing',
  'Muddy', 'Locked', 'Airlocked', 'Treacherous', 'Mutinous', 'Paranoid', 'Cocky', 'Greasy',
  'Blind', 'Spun-Up', 'Flickering', 'Hostile', 'Lucky', 'Ancient', 'Forgotten', 'Stoned',
  'Ominous', 'Sacred', 'Crumbling', 'Occupied', 'Underground', 'Masked', 'Secret', 'Wayward',
  'Decommissioned', 'Luxurious', 'Presidential', 'Overcrowded', 'Leaking', 'Precious', 'Last', 'Civilian',
  'Damaged', 'Hard', 'Suicide', 'Wild', 'Loose', 'Infected', 'Downloaded', 'Shattered',
];

const NOUNS = [
  'Toaster', 'Centurion', 'Skinjob', 'Agent', 'Battlestar', 'Caprica', 'Raptor', 'Viper',
  'Colonel', 'Admiral', 'President', 'Pythia', 'Tribe', 'Earth', 'Five', 'Hybrid',
  'Raider', 'Colony', 'Fleet', 'Quorum', 'Tylium', 'Algae', 'Ambrosia', 'Triad',
  'Pyramid', 'Brig', 'Traitor', 'Scientist', 'Marine', 'XO', 'Nugget', 'Knuckledragger',
  'Jump', 'Drive', 'Dradis', 'Contact', 'Wingman', 'Kobol', 'Lords', 'Oracle',
  'Prophecy', 'Arrow', 'Temple', 'Settlement', 'Insurgent', 'Collaborator', 'Tribunal', 'Pegasus',
  'Galactica', 'Liner', 'Shuttle', 'Barge', 'Tanker', 'Water', 'Ration', 'Freighter',
  'Hangar', 'Landing', 'Run', 'Furball', 'Nuke', 'Network', 'Copy', 'Hub',
];

function pick(words: string[], random: () => number): string {
  return words[Math.floor(random() * words.length)];
}

// "Boyan's Greasy Toaster": the name the frontend gives a sandbox it starts, restarts or imports.
export function sandboxName(userName: string, random: () => number = Math.random): string {
  return `${userName}'s ${pick(ADJECTIVES, random)} ${pick(NOUNS, random)}`;
}
