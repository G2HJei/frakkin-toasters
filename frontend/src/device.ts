import type { ZoomDevice } from './labels/zoom';

// browsers on a phone whose own tokens say they are neither Chrome nor Safari, and in-app web views (Android's "; wv)")
const OTHER_ANDROID = /; wv\)|EdgA\/|OPR\/|OPT\/|YaBrowser\/|UCBrowser\/|MiuiBrowser\/|HuaweiBrowser\//;
const OTHER_IOS = /EdgiOS\/|OPiOS\/|OPT\/|YaBrowser\//;

// an iPad asks for websites as a Mac, which has no touch screen
export function isIos(userAgent: string, maxTouchPoints: number): boolean {
  return /iPhone|iPad|iPod/.test(userAgent) || (/Macintosh/.test(userAgent) && maxTouchPoints > 1);
}

/** The browser by its user agent: the zoom hint and the install's steps are worded for it. */
export function zoomDevice(userAgent: string, maxTouchPoints: number): ZoomDevice {
  if (isIos(userAgent, maxTouchPoints)) {
    if (/CriOS\//.test(userAgent)) {
      return 'CHROME_IOS';
    }
    if (/FxiOS\//.test(userAgent)) {
      return 'FIREFOX_IOS';
    }
    // an app's own web view names no Safari, nor does a site installed on the home screen
    if (OTHER_IOS.test(userAgent) || !/Safari\//.test(userAgent)) {
      return 'OTHER_MOBILE';
    }
    // the iPad's Mac agent names no iOS version: a recent one
    const version = /OS (\d+)_\d+(?:_\d+)? like Mac OS X/.exec(userAgent);
    return version && Number(version[1]) < 18 ? 'SAFARI_OLD_IOS' : 'SAFARI_IOS';
  }
  if (/Android/.test(userAgent)) {
    if (/SamsungBrowser\//.test(userAgent)) {
      return 'SAMSUNG_INTERNET';
    }
    if (/Firefox\//.test(userAgent)) {
      return 'FIREFOX_ANDROID';
    }
    return /Chrome\//.test(userAgent) && !OTHER_ANDROID.test(userAgent) ? 'CHROME_ANDROID' : 'OTHER_MOBILE';
  }
  return /Macintosh|Mac OS X/.test(userAgent) ? 'MAC' : 'PC';
}

export function thisDevice(): ZoomDevice {
  return zoomDevice(navigator.userAgent, navigator.maxTouchPoints ?? 0);
}
