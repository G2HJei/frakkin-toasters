import { useEffect, useState } from 'react';

const NARROW = '(max-width: 760px)';

/** Whether the page is as narrow as a phone's, where the statistics show fewer of what they rank. */
export function useNarrow(): boolean {
  const [narrow, setNarrow] = useState(() => window.matchMedia?.(NARROW).matches ?? false);
  useEffect(() => {
    const query = window.matchMedia?.(NARROW);
    const changed = () => setNarrow(query.matches);
    query?.addEventListener('change', changed);
    return () => query?.removeEventListener('change', changed);
  }, []);
  return narrow;
}
