import { useState } from 'react';
import { Link, useNavigate } from 'react-router';
import { useHostGame, useMe, usePractice } from '../api/queries';
import { GameNameDialog } from './GameNameDialog';
import { useInfoTip } from './InfoTip';

export function HostButton() {
  const navigate = useNavigate();
  const host = useHostGame();
  const [open, setOpen] = useState(false);
  return (
    <>
      <button
        type="button"
        className="primary"
        onClick={() => {
          host.reset();
          setOpen(true);
        }}
      >
        Host a game
      </button>
      {open && (
        <GameNameDialog
          title="Host a game"
          action="Host"
          pending={host.isPending}
          error={host.error}
          onSubmit={(name) => host.mutate({ name }, { onSuccess: (room) => navigate(`/games/${room.id}`) })}
          onClose={() => setOpen(false)}
        />
      )}
    </>
  );
}

// a lobby of the user and three bots, of the name he gives it: the host adds or removes bots and picks the objective there
export function PracticeButton({ primary = true }: { primary?: boolean }) {
  const navigate = useNavigate();
  const practice = usePractice();
  const [open, setOpen] = useState(false);
  const { anchor, tip } = useInfoTip<HTMLButtonElement>(
    <>
      A lobby of yours with three bots: add or remove bots, pick the objective there, and start it. It is a game like
      any other, so leaving your seat abandons and deletes it.
    </>,
  );
  return (
    <>
      <button
        type="button"
        className={primary ? 'primary' : undefined}
        {...anchor}
        onClick={() => {
          practice.reset();
          setOpen(true);
        }}
      >
        Practice vs bots
      </button>
      {tip}
      {open && (
        <GameNameDialog
          title="Practice vs bots"
          action="Practice"
          pending={practice.isPending}
          error={practice.error}
          onSubmit={(name) => practice.mutate({ name }, { onSuccess: (room) => navigate(`/games/${room.id}`) })}
          onClose={() => setOpen(false)}
        />
      )}
    </>
  );
}

/** For a page anyone reads: a visitor logs in first, and finds the button on the Play page. */
export function HostLink() {
  const me = useMe();
  return me.data ? (
    <HostButton />
  ) : (
    <Link className="button primary" to="/login">
      Host a game
    </Link>
  );
}

export function PracticeLink() {
  const me = useMe();
  return me.data ? (
    <PracticeButton primary={false} />
  ) : (
    <Link className="button" to="/login">
      Practice vs bots
    </Link>
  );
}
