import { useEffect, useState, type ReactNode } from 'react';
import { useMe, useNotificationChannels, useNotificationSettings, useUpdateNotificationSettings } from '../api/queries';
import { isIos, thisDevice } from '../device';
import { allowSteps, installSteps, type InstallPart } from '../labels/install';
import { playYourMove } from '../table/sound';
import { install, lookForApp, opensInstall, place, useInstall } from './install';
import { lookHere, pushSupported, subscribe, usePushHere } from './push';

/**
 * What tells the user of his games, saved at once. The sound is the open game's, in every browser; the rest is the
 * server's, while he has the game open nowhere. A channel the server doesn't have has no row.
 */
export function NotificationSwitches() {
  const me = useMe();
  const settings = useNotificationSettings();
  const channels = useNotificationChannels();
  const update = useUpdateNotificationSettings();
  const error = settings.error ?? update.error;

  return (
    <>
      {settings.data && (
        <>
          <Row
            name="Sound"
            on={settings.data.sound}
            onChange={(sound) => {
              update.mutate({ sound });
              if (sound) {
                playYourMove(); // and a browser that waits for a click lets it sound from here on
              }
            }}
          />
          {channels.data?.email &&
            (me.data?.email ? (
              <Row name="Email notifications" on={settings.data.email} onChange={(email) => update.mutate({ email })} />
            ) : (
              <Row name="Email notifications">
                <Note>Your account has no email address.</Note>
              </Row>
            ))}
          {channels.data?.pushKey && (
            <Push on={settings.data.push} apps={settings.data.pushApps} pushKey={channels.data.pushKey} onChange={(push) => update.mutate({ push })} />
          )}
        </>
      )}
      {error && <p className="error">{error.message}</p>}
    </>
  );
}

const PUSH = 'Push notifications';

interface PushProps {
  on: boolean;
  // how many apps receive the user's pushes
  apps: number;
  pushKey: string;
  onChange(on: boolean): void;
}

function Push(props: PushProps) {
  const where = place();
  if (where === 'APP') {
    return <PushInTheApp {...props} />;
  }
  const elsewhere = props.on && props.apps > 0;
  return (
    // switched from anywhere, once an app receives them
    <Row name={PUSH} on={props.on} onChange={props.apps > 0 ? props.onChange : undefined}>
      {where === 'PHONE' ? (
        <>
          {/* the app may be this phone's own: a browser doesn't always tell */}
          {elsewhere && (
            <Info>
              On for the app on {props.apps === 1 ? '1 device' : `${props.apps} devices`}. This browser doesn't receive them.
            </Info>
          )}
          <InstallSteps />
        </>
      ) : elsewhere ? (
        <Info>On for {otherDevices(props.apps)}. This computer doesn't receive them.</Info>
      ) : (
        <Note>
          Push notifications come to the app on your phone or tablet. Open <strong>{window.location.host}</strong> there and go to Settings.
        </Note>
      )}
    </Row>
  );
}

function otherDevices(apps: number): string {
  return apps === 1 ? 'another device' : `${apps} other devices`;
}

function PushInTheApp({ on, apps, pushKey, onChange }: PushProps) {
  const here = usePushHere((state) => state.here);
  const [blocked, setBlocked] = useState(() => pushSupported() && Notification.permission === 'denied');
  const [failed, setFailed] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  useEffect(() => void lookHere(), []);

  if (!pushSupported()) {
    return (
      <Row name={PUSH}>
        <Note>This phone can't receive them: its system is too old (an iPhone or iPad needs iOS 16.4 or later).</Note>
      </Row>
    );
  }
  if (blocked) {
    return (
      <Row name={PUSH}>
        <span className="notification-state">Blocked</span>
        <Note>
          Allow them again in the phone's <Path steps={allowSteps(isIos(navigator.userAgent, navigator.maxTouchPoints ?? 0))} />, then open the app anew.
        </Note>
      </Row>
    );
  }
  const receive = async () => {
    setFailed(null);
    setBusy(true);
    try {
      if (await subscribe(pushKey)) {
        onChange(true);
      } else {
        setBlocked(Notification.permission === 'denied');
      }
    } catch (error) {
      setFailed(error instanceof Error ? error.message : String(error));
    } finally {
      setBusy(false);
    }
  };
  return (
    <Row name={PUSH} on={on} disabled={busy} onChange={(next) => (next ? void receive() : onChange(false))}>
      {on && here === false && (
        <Info>
          {apps > 0 && `On for ${otherDevices(apps)}. `}This phone doesn't receive them yet.{' '}
          <button type="button" className="link" disabled={busy} onClick={() => void receive()}>
            Receive here
          </button>
        </Info>
      )}
      {failed && <p className="error small">This phone couldn't be set up for them: {failed}</p>}
    </Row>
  );
}

function InstallSteps() {
  const state = useInstall();
  useEffect(() => void lookForApp().catch(() => {}), []);
  return (
    <>
      <Note>They come to the app, not to the browser:</Note>
      <ol className="install-steps">
        <li className={state.installed ? 'done' : undefined}>
          Install the app{state.installed && <span className="install-done"> ✓</span>}
          {!state.installed &&
            (opensInstall(state) ? (
              <button type="button" className="primary" onClick={() => void install()}>
                Install
              </button>
            ) : (
              <>
                {': '}
                <Parts parts={installSteps(thisDevice())} />
              </>
            ))}
        </li>
        <li>Open it from your home screen, and log in there if it asks.</li>
        <li>Turn push notifications on in its Settings.</li>
      </ol>
    </>
  );
}

function Parts({ parts }: { parts: InstallPart[] }) {
  return parts.map((part, index) => (typeof part === 'string' ? <span key={index}>{part}</span> : <Path key={index} steps={part} />));
}

// a way through menus, as one name
function Path({ steps }: { steps: string[] }) {
  return <strong className="menu-path">{steps.join(' › ')}</strong>;
}

interface RowProps {
  name: string;
  on?: boolean;
  disabled?: boolean;
  // none where there is nothing to switch
  onChange?: (on: boolean) => void;
  children?: ReactNode;
}

// a channel: its name with the lobby's switch, a click on either switches it, and what there is to say under them
function Row({ name, on = false, disabled, onChange, children }: RowProps) {
  return (
    <div className="notification-row" role="group" aria-label={name}>
      {onChange ? (
        <label className={on ? 'notification-switch on' : 'notification-switch'}>
          <input type="checkbox" checked={on} disabled={disabled} onChange={() => onChange(!on)} />
          <span className="notification-name">{name}</span>
          <span className="option-switch" aria-hidden />
        </label>
      ) : (
        <span className="notification-name">{name}</span>
      )}
      {children}
    </div>
  );
}

function Note({ children }: { children: ReactNode }) {
  return <p className="notification-note muted small">{children}</p>;
}

// what the switch beside it doesn't say
function Info({ children }: { children: ReactNode }) {
  return (
    <p className="notification-note notification-info small" role="note">
      {children}
    </p>
  );
}
