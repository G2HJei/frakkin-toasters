import { useEffect } from 'react';

/** The browser tab's title on every page: the site, then the page's or the game's name. */
export function pageTitle(name: string): string {
  return `Frakkin Toasters - ${name}`;
}

export function usePageTitle(name: string) {
  useEffect(() => {
    document.title = pageTitle(name);
  }, [name]);
}
