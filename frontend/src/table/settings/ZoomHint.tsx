import { Fragment } from 'react';
import { zoomHint, type ZoomDevice } from '../../labels/zoom';

// browsers on a phone whose own tokens say they are neither Chrome nor Safari, and in-app web views (Android's "; wv)")
const OTHER_ANDROID = /; wv\)|EdgA\/|OPR\/|OPT\/|YaBrowser\/|UCBrowser\/|MiuiBrowser\/|HuaweiBrowser\//;
const OTHER_IOS = /EdgiOS\/|OPiOS\/|OPT\/|YaBrowser\//;

/** The browser by its user agent, for the hint's words. */
export function zoomDevice(userAgent: string, maxTouchPoints: number): ZoomDevice {
  // an iPad asks for websites as a Mac, which has no touch screen
  if (/iPhone|iPad|iPod/.test(userAgent) || (/Macintosh/.test(userAgent) && maxTouchPoints > 1)) {
    if (/CriOS\//.test(userAgent)) {
      return 'CHROME_IOS';
    }
    if (/FxiOS\//.test(userAgent)) {
      return 'FIREFOX_IOS';
    }
    // an app's own web view names no Safari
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

/** The settings' "Zoom", under the layouts: how to make the text larger with the browser's own zoom, for the browser in use. */
export function ZoomHint() {
  const parts = zoomHint(zoomDevice(navigator.userAgent, navigator.maxTouchPoints ?? 0));
  return (
    <div className="settings-row">
      <span>Zoom</span>
      <p className="settings-note">
        {parts.map((part, index) =>
          typeof part === 'string' ? (
            <Fragment key={index}>{part}</Fragment>
          ) : 'keys' in part ? (
            <span key={index} className="keys">
              {part.keys.map((key) => (
                <kbd key={key}>{key}</kbd>
              ))}
            </span>
          ) : (
            <span key={index} className="path">
              {part.path.join(' › ')}
            </span>
          ),
        )}
      </p>
    </div>
  );
}
