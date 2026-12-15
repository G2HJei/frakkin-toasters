import { useMemo } from 'react';
import { partArt, partIcon } from '../../art/Words';
import type { FactContext } from '../../labels/facts';
import type { LogEntry } from '../../wire/types';
import { useTable } from '../tableContext';
import { logStory, type TurnStory } from './story';

/** The log as a story, named and pictured as the table shows the game now. */
export function useLogStory(log: LogEntry[]): TurnStory[] {
  const table = useTable();
  // a player named in a line shows his portrait and his sheet on hover (the story knows the characters then)
  const words: FactContext = useMemo(() => ({ ...table, artOf: partArt, iconOf: partIcon }), [table]);
  return useMemo(() => logStory(log, words), [log, words]);
}
