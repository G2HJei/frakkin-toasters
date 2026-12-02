import { useMemo } from 'react';
import { partArt, partIcon } from '../../art/Words';
import type { FactContext } from '../../labels/facts';
import type { LogEntry } from '../../wire/types';
import { useTable } from '../tableContext';
import { logStory, type TurnStory } from './story';

/** The log as a story, named and pictured as the table shows the game now. */
export function useLogStory(log: LogEntry[]): TurnStory[] {
  const table = useTable();
  const players = table.game?.players;
  const titles = table.game?.titles;
  // a player named in a line shows his portrait and his sheet on hover, and so does a title's holder (the story knows
  // the characters and the holders then; these are the holders now, for the lines before the first title changes)
  const words: FactContext = useMemo(() => {
    const playerOf = (character: string | null | undefined) => players?.find((player) => player.character === character)?.number ?? null;
    const holders: Record<string, string | null | undefined> = { PRESIDENT: titles?.president, ADMIRAL: titles?.admiral, CAG: titles?.cag };
    return {
      ...table,
      artOf: partArt,
      iconOf: partIcon,
      titleHolder: (title: string) => (holders[title] ? playerOf(holders[title]) : null),
    };
  }, [table, players, titles]);
  return useMemo(() => logStory(log, words), [log, words]);
}
