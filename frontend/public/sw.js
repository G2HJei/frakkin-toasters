// The installed app's service worker: it shows the server's push notifications (the backend's Notification.push()) while
// the app is closed. It has no fetch handler: the app needs its server anyway.

self.addEventListener('push', (event) => {
  const { title, body, url, tag } = event.data.json();
  event.waitUntil(
    // a newer one takes the place of the one with its tag, and sounds again
    self.registration.showNotification(title, { body, tag, renotify: true, icon: '/logo.png', data: { url } }),
  );
});

self.addEventListener('notificationclick', (event) => {
  event.notification.close();
  event.waitUntil(openGame(event.notification.data.url));
});

async function openGame(path) {
  const windows = await self.clients.matchAll({ type: 'window', includeUncontrolled: true });
  const atTheGame = windows.find((client) => new URL(client.url).pathname === path);
  return atTheGame ? atTheGame.focus() : self.clients.openWindow(path);
}
