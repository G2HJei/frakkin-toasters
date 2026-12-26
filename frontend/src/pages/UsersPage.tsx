import { Link } from 'react-router';
import { useMe, useUsers } from '../api/queries';
import { usePageTitle } from './pageTitle';

export function UsersPage() {
  usePageTitle('Users');
  const users = useUsers();
  const me = useMe();
  const list = users.data ?? [];

  return (
    <main className="page wide">
      <header className="page-head">
        <h1 className="label">Users</h1>
        {users.data && <p className="flavor">{`${list.length} survivors in search of a home.`}</p>}
      </header>
      {users.isPending && <p className="muted">Loading…</p>}
      {users.error && <p className="error">{users.error.message}</p>}
      <ul className="user-list" aria-label="users">
        {list.map((user) => (
          <li key={user.id} className={user.id === me.data?.id ? 'cf me' : 'cf'}>
            <span className="monogram" aria-hidden="true">
              {user.name.trim().charAt(0).toUpperCase()}
            </span>
            <Link className="user-name" to={`/users/${user.id}`}>
              {user.name}
            </Link>
            {user.id === me.data?.id && <span className="badge">you</span>}
          </li>
        ))}
      </ul>
    </main>
  );
}
