import { Fragment } from 'react';
import { thisDevice } from '../../device';
import { zoomHint } from '../../labels/zoom';
import { Setting } from './Setting';

/** The settings' "Zoom", under the layouts: how to make the text larger with the browser's own zoom, for the browser in use. */
export function ZoomHint() {
  const parts = zoomHint(thisDevice());
  return (
    <Setting
      name="Zoom"
      note={parts.map((part, index) =>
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
    />
  );
}
