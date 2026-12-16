// How to put the site on a phone's or tablet's home screen, where its browser lets no page ask for it, and where the
// phone allows an app's notifications again. The menus' names change between the browsers' versions.

import type { ZoomDevice } from './zoom';

/** Words, or the steps through the browser's menus. */
export type InstallPart = string | string[];

export const APP_NAME = 'Frakkin Toasters';

export function installSteps(device: ZoomDevice): InstallPart[] {
  switch (device) {
    case 'SAFARI_IOS':
    case 'SAFARI_OLD_IOS':
    case 'CHROME_IOS':
      return [['Share', 'Add to Home Screen']];
    case 'FIREFOX_IOS':
      return [['☰', 'Share', 'Add to Home Screen']];
    case 'CHROME_ANDROID':
      return [['⋮', 'Add to Home screen', 'Install']];
    case 'FIREFOX_ANDROID':
      return [['⋮', 'Add to Home screen']];
    case 'SAMSUNG_INTERNET':
      return [['☰', 'Add page to', 'Home screen']];
    default:
      return ['“Add to Home Screen” or “Install app” in your browser’s menu'];
  }
}

export function allowSteps(ios: boolean): string[] {
  return ios ? ['Settings', 'Notifications', APP_NAME] : ['Settings', 'Apps', APP_NAME, 'Notifications'];
}
