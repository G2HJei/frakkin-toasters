import { useEffect, useId, useRef, type MouseEvent } from 'react';
import { Glyph } from '../art/Glyph';
import { thisDevice } from '../device';
import { installSteps } from '../labels/install';
import { placeTip } from '../pages/InfoTip';
import { install, lookForApp, opensInstall, place, useInstall } from './install';
import { InstallParts } from './MenuPath';

/**
 * Opens the browser's own install dialog on a phone or tablet, or tells the way through its menus where it has none. On
 * a computer it points to the phone. Not in the app, nor in a phone's browser that knows the app is there.
 */
export function InstallButton() {
  const state = useInstall();
  const where = place();
  const id = useId();
  const button = useRef<HTMLButtonElement>(null);
  const way = useRef<HTMLDivElement>(null);
  useEffect(() => {
    if (where === 'PHONE') {
      void lookForApp().catch(() => {});
    }
  }, [where]);
  if (where === 'APP' || (where === 'PHONE' && state.installed)) {
    return null;
  }
  const open = async (event: MouseEvent) => {
    // a dialog that fails at once makes this a button of the popover before its click is over, which would close it again
    event.preventDefault();
    await install();
    const after = useInstall.getState();
    if (after.failed && !opensInstall(after)) {
      way.current?.showPopover();
    }
  };
  const opensDialog = where === 'PHONE' && opensInstall(state);
  return (
    <>
      <button ref={button} type="button" className="primary" {...(opensDialog ? { onClick: (event: MouseEvent) => void open(event) } : { popoverTarget: id })}>
        <Glyph name="INSTALL" />
        Install the mobile app
      </button>
      <div ref={way} id={id} popover="auto" className="info-tip-pop cf" onBeforeToggle={(event) => placeTip(event, button.current, 'right')}>
        {where === 'PHONE' ? (
          <>
            To install it: <InstallParts parts={installSteps(thisDevice())} />. Then open it from your home screen, and log in there if it asks.
          </>
        ) : (
          <>
            Open <strong>{window.location.host}/play</strong> on your phone or tablet, and tap <strong>Install the mobile app</strong> there.
          </>
        )}
      </div>
    </>
  );
}
