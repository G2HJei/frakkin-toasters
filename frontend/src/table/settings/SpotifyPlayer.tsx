import { useEffect, useRef, useState } from 'react';
import { useMe, useUpdateMe } from '../../api/queries';
import { Segmented } from './Setting';

type OnOff = 'ON' | 'OFF';

const OPTIONS: OnOff[] = ['ON', 'OFF'];
const LABELS: Record<OnOff, string> = { ON: 'On', OFF: 'Off' };

const SPOTIFY = 'https://open.spotify.com';
const PLAYLIST_URL = `${SPOTIFY}/embed/playlist/7yAtGQ2dnicIJIDaC8CY2X?utm_source=generator&theme=0&si=6ba6a9d71ee74c94`;

/** The settings' "Music": Spotify's player, off until the user turns it on, for every browser he logs in with. */
export function SpotifySetting() {
  const me = useMe();
  const update = useUpdateMe();
  // only the click that turns it on plays it: a table opened later has the player, silent until the user plays it
  const [plays, setPlays] = useState(false);
  if (!me.data) {
    return null;
  }
  const saved = update.isPending ? update.variables.settings : me.data.settings;
  const on = saved?.spotify === true;

  return (
    <section aria-label="music">
      <h3 className="settings-head">Music</h3>
      <Segmented
        name="Spotify player"
        options={OPTIONS}
        labels={LABELS}
        value={on ? 'ON' : 'OFF'}
        onChange={(option) => {
          setPlays(option === 'ON');
          update.mutate({ settings: { spotify: option === 'ON' } });
        }}
      />
      {on && <SpotifyPlayer plays={plays} />}
      {update.error && <p className="error">{update.error.message}</p>}
    </section>
  );
}

function SpotifyPlayer({ plays }: { plays: boolean }) {
  const frame = useRef<HTMLIFrameElement>(null);

  // The embed's address has no autoplay. It takes the messages Spotify's iFrame API sends, once it says it is ready:
  // sent from here, Spotify's script stays out of the page.
  useEffect(() => {
    if (!plays) {
      return;
    }
    const onMessage = (event: MessageEvent) => {
      const player = frame.current?.contentWindow;
      if (player && event.source === player && event.origin === SPOTIFY && event.data?.type === 'ready') {
        player.postMessage({ command: 'play' }, SPOTIFY);
      }
    };
    window.addEventListener('message', onMessage);
    return () => window.removeEventListener('message', onMessage);
  }, [plays]);

  return (
    <iframe
      ref={frame}
      className="spotify-player"
      src={PLAYLIST_URL}
      title="Spotify player"
      width="100%"
      height="152"
      allow="autoplay; clipboard-write; encrypted-media; fullscreen; picture-in-picture"
      allowFullScreen
      // a lazy one waits until it is in sight: to play at once it may not, below a phone's fold or the settings closed
      loading={plays ? 'eager' : 'lazy'}
    />
  );
}
