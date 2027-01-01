// The words of New Caprica's end: what the Admiral's order leaves behind (rule 14.6), on its answer and in the results.

export interface LeftOnNewCaprica {
  // the civilian ships in the Locked and Prepared stacks, which are destroyed
  ships: number;
  // the human players on New Caprica's locations, who are executed
  humans: number;
}

const counted = (count: number, one: string, many: string) => `${count} ${count === 1 ? one : many}`;

/** "leaves 3 ships and 2 humans on New Caprica", or "leaves no one on New Caprica". */
export function leftBehindText({ ships, humans }: LeftOnNewCaprica): string {
  const parts = [...(ships > 0 ? [counted(ships, 'ship', 'ships')] : []), ...(humans > 0 ? [counted(humans, 'human', 'humans')] : [])];
  return parts.length === 0 ? 'leaves no one on New Caprica' : `leaves ${parts.join(' and ')} on New Caprica`;
}
