import { useQueryClient } from '@tanstack/react-query';
import { useEffect } from 'react';
import { Navigate, Outlet, Route, Routes } from 'react-router';
import { NOTIFICATIONS, useMe } from './api/queries';
import { syncPush } from './notifications/push';
import { AboutPage } from './pages/AboutPage';
import { ServerLost } from './pages/ConnectionLost';
import { HomePage } from './pages/HomePage';
import { LoginPage } from './pages/LoginPage';
import { NewSandboxPage } from './pages/NewSandboxPage';
import { PlayerPage } from './pages/PlayerPage';
import { PlayPage } from './pages/PlayPage';
import { RoadmapPage } from './pages/RoadmapPage';
import { SettingsPage } from './pages/SettingsPage';
import { Site } from './pages/Site';
import { StatisticsPage } from './pages/StatisticsPage';
import { TablePage } from './pages/TablePage';
import { UsersPage } from './pages/UsersPage';

export function App() {
  useSyncPush();
  return (
    <Routes>
      <Route element={<Site />}>
        {/* anyone may read these */}
        <Route path="/" element={<HomePage />} />
        <Route path="/roadmap" element={<RoadmapPage />} />
        <Route path="/about" element={<AboutPage />} />
        <Route path="/login" element={<LoginPage />} />
        <Route element={<LoggedIn />}>
          <Route path="/play" element={<PlayPage />} />
          <Route path="/users" element={<UsersPage />} />
          <Route path="/users/:id" element={<PlayerPage />} />
          <Route path="/statistics" element={<StatisticsPage />} />
          <Route path="/settings" element={<SettingsPage />} />
          <Route path="/sandbox/new" element={<NewSandboxPage />} />
        </Route>
      </Route>
      {/* a game's own tab: its room shows the site's header and footer, the table doesn't */}
      <Route element={<LoggedIn />}>
        <Route path="/games/:id" element={<TablePage />} />
      </Route>
      <Route path="/games" element={<Navigate to="/play" replace />} />
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}

function useSyncPush() {
  const me = useMe();
  const id = me.data?.id;
  const client = useQueryClient();
  useEffect(() => {
    if (id) {
      void syncPush()
        .then((changed) => (changed ? client.invalidateQueries({ queryKey: NOTIFICATIONS }) : undefined))
        .catch(() => {}); // the next start tries again
    }
  }, [id, client]);
}

function LoggedIn() {
  const me = useMe();
  if (me.isPending) {
    return <p className="muted page">{me.failureCount > 0 ? 'Reconnecting…' : 'Loading…'}</p>;
  }
  if (me.isLoadingError) {
    return <ServerLost onReconnect={() => void me.refetch()} />;
  }
  if (!me.data) {
    return <Navigate to="/login" replace />;
  }
  return <Outlet />;
}
