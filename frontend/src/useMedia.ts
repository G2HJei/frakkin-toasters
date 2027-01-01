import { useEffect, useState } from 'react';

export function useMedia(media: string): boolean {
  const [matches, setMatches] = useState(() => window.matchMedia?.(media).matches ?? false);
  useEffect(() => {
    const query = window.matchMedia?.(media);
    const changed = () => setMatches(query.matches);
    query?.addEventListener('change', changed);
    return () => query?.removeEventListener('change', changed);
  }, [media]);
  return matches;
}
