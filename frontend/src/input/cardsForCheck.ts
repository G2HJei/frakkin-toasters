// The cards the viewer has picked so far to put into the skill check, on his turn or ahead of it: the chat's helper
// counts them for what he promises.
import { useEffect } from 'react';
import { create } from 'zustand';
import type { SkillCard } from '../wire/types';

const NONE: SkillCard[] = [];

export const useCardsForCheck = create<{ cards: SkillCard[] }>(() => ({ cards: NONE }));

/** @param cards what the picker holds, null for one that asks for anything else */
export function useTellCardsForCheck(cards: SkillCard[] | null): void {
  const key = JSON.stringify(cards);
  useEffect(() => {
    if (cards === null) {
      return;
    }
    useCardsForCheck.setState({ cards });
    return () => useCardsForCheck.setState({ cards: NONE });
    // the picker makes the list anew each time it renders
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [key]);
}
