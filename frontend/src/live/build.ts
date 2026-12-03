// The build a page runs, which the build stamps into index.html (vite.config.ts) and the game socket names: a server
// that serves another build closes the socket with 4002, and the page reloads to get it.

const RELOADED = 'frakkin:reloadedFrom';

// none from the dev server, which stamps nothing
export function pageBuild(): string | null {
  return document.querySelector<HTMLMetaElement>('meta[name="frakkin-build"]')?.content || null;
}

// Once per tab and build: a reload that brought the same build again (a cache between the browser and the server)
// doesn't reload over and over. Without storage there is no telling, so the page doesn't reload.
export function mayReloadFrom(build: string): boolean {
  try {
    if (window.sessionStorage.getItem(RELOADED) === build) {
      return false;
    }
    window.sessionStorage.setItem(RELOADED, build);
    return true;
  } catch {
    return false;
  }
}
