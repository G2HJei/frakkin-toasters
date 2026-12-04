// The settings' hint under the layouts: the browser's own zoom makes the table's text larger. On a computer it is the
// keys, since the table sizes its text in pixels, which a browser's font size setting leaves alone; on a phone or a
// tablet, where the browser keeps its zoom or text size.

/** The browser the hint is worded for (`table/settings/ZoomHint`'s `zoomDevice`). */
export type ZoomDevice =
  | 'PC'
  | 'MAC'
  | 'SAFARI_IOS'
  // before iOS 18, which moved the apps' settings under "Apps"
  | 'SAFARI_OLD_IOS'
  | 'CHROME_IOS'
  | 'FIREFOX_IOS'
  | 'CHROME_ANDROID'
  | 'FIREFOX_ANDROID'
  | 'SAMSUNG_INTERNET'
  | 'OTHER_MOBILE';

/** Words, the keys pressed together, or the steps through the browser's menus and settings. */
export type ZoomPart = string | { keys: string[] } | { path: string[] };

function keys(modifier: string): ZoomPart[] {
  return [{ keys: [modifier, '+/−'] }, ' to zoom in/out'];
}

function menu(...path: string[]): ZoomPart[] {
  return [{ path }];
}

export function zoomHint(device: ZoomDevice): ZoomPart[] {
  switch (device) {
    case 'PC':
      return keys('Ctrl');
    case 'MAC':
      return keys('⌘');
    case 'SAFARI_IOS':
      return menu('Settings', 'Apps', 'Safari', 'Page Zoom');
    case 'SAFARI_OLD_IOS':
      return menu('Settings', 'Safari', 'Page Zoom');
    case 'CHROME_IOS':
      return menu('⋯', 'Zoom text');
    case 'FIREFOX_IOS':
      return menu('☰', 'Zoom');
    // its menu's own "Zoom" shows only once these settings turn it on
    case 'CHROME_ANDROID':
      return menu('⋮', 'Settings', 'Accessibility', 'Default zoom');
    // its slider works once "Automatic font sizing" above it is off
    case 'FIREFOX_ANDROID':
      return menu('⋮', 'Settings', 'Accessibility', 'Font size');
    case 'SAMSUNG_INTERNET':
      return menu('☰', 'Settings', 'Appearance', 'Webpage text size');
    case 'OTHER_MOBILE':
      return ['In your browser’s menu or Accessibility settings'];
  }
}
