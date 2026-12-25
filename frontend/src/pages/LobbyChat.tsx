import { useState } from 'react';
import { Link } from 'react-router';
import { LOBBY_CHAT_MAX_LENGTH, useLobbyChat, useMe, useSayInLobby, type ListedUser, type LobbyLine } from '../api/queries';
import { useHoldReload } from '../live/newBuild';
import { useFollowBottom } from '../table/log/useFollowBottom';

export function LobbyChat({ online }: { online: ListedUser[] }) {
  const chat = useLobbyChat();
  const say = useSayInLobby();
  const me = useMe().data;
  const [draft, setDraft] = useState('');
  useHoldReload(draft !== '');
  const lines = chat.data ?? [];
  const { scrollRef, contentRef, onScroll } = useFollowBottom(lines);

  const submit = () => {
    const text = draft.trim();
    if (!text || say.isPending) {
      return;
    }
    say.mutate(text, { onSuccess: () => setDraft('') });
  };

  return (
    <section className="panel cf lobby-chat" aria-label="Chat">
      <div className="panel-head">
        <h2>Chat</h2>
        {online.length > 0 && <span className="online-count muted">{online.length} online</span>}
      </div>
      {online.length > 0 && (
        <ul className="online-users" aria-label="Online">
          {online.map((user) => (
            <li key={user.id}>
              <span className="presence online" aria-hidden="true" />
              <Link className={`online-name${user.id === me?.id ? ' me' : ''}`} to={`/users/${user.id}`}>
                {user.name}
              </Link>
            </li>
          ))}
        </ul>
      )}
      <div className="lobby-chat-body" ref={scrollRef} onScroll={onScroll}>
        <div ref={contentRef}>
          {lines.length === 0 ? (
            <p className="muted empty">{chat.isPending ? 'Loading…' : 'Nothing said yet.'}</p>
          ) : (
            <ol className="lobby-chat-lines">
              {lines.map((line) => (
                <Line key={line.id} line={line} mine={line.userId === me?.id} />
              ))}
            </ol>
          )}
        </div>
      </div>
      <form
        className="lobby-chat-compose"
        onSubmit={(event) => {
          event.preventDefault();
          submit();
        }}
      >
        <textarea
          value={draft}
          maxLength={LOBBY_CHAT_MAX_LENGTH}
          rows={1}
          aria-label="message"
          placeholder="Say something to everyone here"
          onChange={(event) => setDraft(event.target.value)}
          onKeyDown={(event) => {
            if (event.key === 'Enter' && !event.shiftKey) {
              event.preventDefault();
              submit();
            }
          }}
        />
      </form>
      {say.error && (
        <p className="error" role="alert">
          {say.error.message}
        </p>
      )}
    </section>
  );
}

function Line({ line, mine }: { line: LobbyLine; mine: boolean }) {
  const time = new Date(line.at).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
  return (
    <li className={line.admin ? 'admin' : mine ? 'mine' : undefined}>
      <span className="lobby-chat-token" aria-hidden="true">
        {line.admin ? <img src="/logo.svg" alt="" /> : line.name.trim().charAt(0).toUpperCase()}
      </span>
      <div className="lobby-chat-message">
        <span className="lobby-chat-head">
          {line.userId === null ? (
            <span className="lobby-chat-name">{line.name}</span>
          ) : (
            <Link className="lobby-chat-name" to={`/users/${line.userId}`}>
              {line.name}
            </Link>
          )}
          {line.admin && <span className="badge admin">admin</span>}
          <time className="muted" dateTime={line.at}>
            {time}
          </time>
        </span>
        <span className="lobby-chat-text">{line.text}</span>
      </div>
    </li>
  );
}
