// The build a page runs, which the build stamps into index.html (vite.config.ts). The game socket names it: a server
// that serves another build closes the socket with 4002, and the page reloads to get it. A page without an open socket
// asks for the served one itself (newBuild.ts).

const RELOADED = 'frakkin:reloadedFrom';

// none from the dev server, which stamps nothing
export function pageBuild(page: Document = document): string | null {
  return page.querySelector<HTMLMetaElement>('meta[name="frakkin-build"]')?.content || null;
}

// The build a reload would bring now, by the index.html it would get: none while the server doesn't answer, e.g. as it
// restarts.
export async function servedBuild(): Promise<string | null> {
  try {
    const response = await fetch('/index.html', { cache: 'no-cache' });
    return response.ok ? pageBuild(new DOMParser().parseFromString(await response.text(), 'text/html')) : null;
  } catch {
    return null;
  }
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
