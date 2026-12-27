/** How the page writes its figures: added up over all the games, or per game. */
export interface Numbers {
  perGame: boolean;
  /** What was counted in the games: added up, or how much of it a game has. */
  count(n: number, games?: number): string;
  /** A number of games, or of anything else that is part of a whole: itself, or its percentage. */
  share(n: number, of: number): string;
}

/**
 * @param games what a count is over, where it doesn't say otherwise
 */
export function numbers(perGame: boolean, games: number): Numbers {
  return {
    perGame,
    count: (n, over = games) => (perGame ? average(n, over) : whole(n)),
    share: (n, of) => (perGame ? percent(n, of) : whole(n)),
  };
}

export function whole(n: number): string {
  return Math.round(n).toLocaleString('en-US');
}

export function average(n: number, games: number): string {
  const each = games > 0 ? n / games : 0;
  if (each === 0) {
    return '0';
  }
  return each >= 9.95 ? whole(each) : each >= 0.995 ? each.toFixed(1) : each >= 0.01 ? each.toFixed(2) : '<0.01';
}

export function percent(n: number, of: number): string {
  const share = of > 0 ? (100 * n) / of : 0;
  return share > 0 && share < 0.5 ? '<1%' : `${Math.round(share)}%`;
}
