import { useEffect, useId, useState, type ReactNode } from 'react';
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
          <Row name="Sound">
            <OnOff
              label="Sound"
              on={settings.data.sound}
              onChange={(sound) => {
                update.mutate({ sound });
                if (sound) {
                  playYourMove(); // and a browser that waits for a click lets it sound from here on
                }
              }}
            />
            <Note>In a game's tab, when it's your move and you're looking elsewhere.</Note>
          </Row>
          {channels.data?.pushKey && (
            <Row name="Push notifications">
              <Push on={settings.data.push} apps={settings.data.pushApps} pushKey={channels.data.pushKey} onChange={(push) => update.mutate({ push })} />
            </Row>
          )}
          {channels.data?.email && (
            <Row name="Email notifications">
              {me.data?.email ? (
                <>
                  <OnOff label="Email notifications" on={settings.data.email} onChange={(email) => update.mutate({ email })} />
                  <Note>Your move, and the first chat message you missed, when you don't have the game open.</Note>
                </>
              ) : (
                <Note>Your account has no email address.</Note>
              )}
            </Row>
          )}
        </>
      )}
      {error && <p className="error">{error.message}</p>}
    </>
  );
}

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
    <>
      {/* from anywhere, once an app receives them */}
      {props.apps > 0 && <OnOff label="Push notifications" on={props.on} onChange={props.onChange} />}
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
    </>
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
    return <Note>This phone can't receive them: its system is too old (an iPhone or iPad needs iOS 16.4 or later).</Note>;
  }
  if (blocked) {
    return (
      <>
        <span className="notification-state">Blocked</span>
        <Note>
          Allow them again in the phone's <Path steps={allowSteps(isIos(navigator.userAgent, navigator.maxTouchPoints ?? 0))} />, then open the app anew.
        </Note>
      </>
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
    <>
      <OnOff label="Push notifications" on={on} disabled={busy} onChange={(next) => (next ? void receive() : onChange(false))} />
      {on && here === false && (
        <Info>
          {apps > 0 && `On for ${otherDevices(apps)}. `}This phone doesn't receive them yet.{' '}
          <button type="button" className="link" disabled={busy} onClick={() => void receive()}>
            Receive here
          </button>
        </Info>
      )}
      {!on && <Note>Your move, and the first chat message you missed, when you don't have the game open.</Note>}
      {failed && <p className="error small">This phone couldn't be set up for them: {failed}</p>}
    </>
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

function Row({ name, children }: { name: string; children: ReactNode }) {
  return (
    <div className="notification-row" role="group" aria-label={name}>
      <span className="notification-name">{name}</span>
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

function OnOff({ label, on, disabled, onChange }: { label: string; on: boolean; disabled?: boolean; onChange(on: boolean): void }) {
  const name = useId();
  return (
    <div className="pass-modes" role="radiogroup" aria-label={label}>
      {[true, false].map((option) => (
        <label key={String(option)} className={option === on ? 'on' : undefined}>
          <input type="radio" name={name} value={option ? 'ON' : 'OFF'} checked={option === on} disabled={disabled} onChange={() => onChange(option)} />
          {option ? 'On' : 'Off'}
        </label>
      ))}
    </div>
  );
}
