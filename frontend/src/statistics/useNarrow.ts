import { useMedia } from '../useMedia';

/** Whether the page is as narrow as a phone's, where the statistics show fewer of what they rank. */
export function useNarrow(): boolean {
  return useMedia('(max-width: 760px)');
}
