import { Fragment } from 'react';
import { thisDevice } from '../../device';
import { zoomHint } from '../../labels/zoom';

/** The settings' "Zoom", under the layouts: how to make the text larger with the browser's own zoom, for the browser in use. */
export function ZoomHint() {
  const parts = zoomHint(thisDevice());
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
