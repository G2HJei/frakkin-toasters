const CHARACTERS = [
  'Caprica Six', 'Starbuck', 'Apollo', 'Helo', 'Athena', 'Boomer', 'Chief Tyrol', 'Cally',
  'Admiral Adama', 'Colonel Tigh', 'Ellen Tigh', 'President Roslin', 'Gaius Baltar', 'Tom Zarek', 'Billy Keikeya', 'Dualla',
  'Gaeta', 'Racetrack', 'Kat', 'Hot Dog', 'Skulls', 'Hotshot', 'Narcho', 'Seelix',
  'Anders', 'Tory Foster', 'Cavil', 'Leoben', 'D\'Anna Biers', 'Simon', 'Doral',
  'Admiral Cain', 'Kendra Shaw', 'Fisk', 'Romo Lampkin', 'Doc Cottle', 'Ishay', 'Jammer',
  'Hoshi', 'Gina Inviere', 'Shelly Godfrey', 'Sarah Porter', 'Meier', 'Elosha', 'Zak Adama',
];

// a game's name, as the lobby takes it
const MAX_NAME = 60;

// "Boyan's practice with Caprica Six": the name the frontend gives a practice game.
export function practiceName(userName: string, random: () => number = Math.random): string {
  const character = CHARACTERS[Math.floor(random() * CHARACTERS.length)];
  return `${userName}'s practice with ${character}`.slice(0, MAX_NAME);
}
