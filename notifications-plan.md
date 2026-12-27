# Rework notifications

**Phases 1 to 3 are built (2026-12-16). Left: phase 4, your setup; after it this file goes.**

**The chat's notifications are removed again (2026-12-17): only a move is told, by email and push. What the phases and
the decisions below say of the chat no longer holds.**

**The cards ahead are a notice of their own (2026-12-18), with a flag of its own (`notified_ahead`): who was told of them is
told of his move too. Where the rules and the decisions below count them as a your-move, that no longer holds.**

**A flag holds for the wait it told of (2026-12-27): it is cleared too once the game no longer waits for him, e.g. as
another player's interrupt card closed his question. Where the rules and the decisions below clear it only with his own
move, that no longer holds.**

## Context

Today only an open game tab notifies, and only from the browser:

- `table/sound.tsx`: "Sound" can be "Every decision", "Your turn" (the default) or "Off". It is kept per browser in
  `localStorage` (`frakkin:sound`) and plays whether the tab is in front or not.
- `table/notify.tsx`: "Browser notifications" is an in-page `new Notification(...)` while the tab is hidden, kept per
  browser (`frakkin:notify`). The tab's title also flashes and its favicon changes.
- The backend sends nothing. A player whose tab is closed, or was closed by the 30-minute idle close (`4009`), is never
  told the game waits for him. Roadmap I ("Your move by mail") and N ("Push notifications") describe the fix.

What changes:

- The notification settings become the user's, on the server (an `app_user` jsonb column):
  - Sound: On or Off.
  - Push notifications: On or Off.
  - Email notifications: On or Off.
- A new "Notifications" panel on the settings page, under the name and email, edits them. The table's settings no
  longer have any: the tips point to the page.
- The backend sends the push notifications (Web Push) and the emails. The browser only plays the sound while a game is
  open.
- Each player's last-seen time in a game is kept in memory, beside an online flag. A per-participant
  "notified to move" flag, which is stored, throttles.
- "Your move" means the game waits for the player's decision, or the player may choose cards ahead for the skill check
  under way.
- Push goes only to the app installed on a phone or tablet: the site becomes installable (a web app manifest). A
  computer gets none, and neither does a browser tab. The settings page leads the user there, and prompts the install
  where the browser allows it.
- A phone locked right after a move is notified too.

## Target design

### Rules (as built)

A notification is a push, an email or the sound. A push and an email go out together when both are on.

- **Your move** (rules 1, 2, 6)
  - A seat in `asked ∪ ahead` gets a check `delay` after the wait began (decision 6), and another `delay` after its
    holder's last socket to the game closes during the wait (decision 12).
  - The check sends when all of these hold:
    - the game is running, standard and not a practice game (decision 9);
    - the seat's holder is a person;
    - the holder has no socket open to that game (decision 1);
    - his last seen in the game (in memory, decision 5) is before the wait began;
    - `notified_to_move` is false.
  - When it sends:
    - a push goes to each installed app the user turned push on in, if push is on (decision 13);
    - an email goes out, if email is on and the account has an address;
    - either one sets the flag (decision 3). With neither to send, the flag stays false.
- **The mails** carry an unsubscribe link to `/settings#notifications` (rule 3).
- **Sound** (rule 4): played in the game's tab when Sound is on and a your-move starts, while the page isn't in front
  (`document.hidden || !document.hasFocus()`).

### Backend

- **`V38__notifications.sql`**
  - `app_user.notifications jsonb NOT NULL DEFAULT '{"sound": true, "push": false, "email": true}'` (decision 4: the
    users of before get it too).
  - `participant.notified_to_move boolean NOT NULL DEFAULT false`.
  - `push_subscription (endpoint text PRIMARY KEY, user_id uuid NOT NULL REFERENCES app_user (id), p256dh text NOT NULL,
    auth text NOT NULL, created_at timestamptz NOT NULL)`, indexed by `user_id`: a row per installed app.
- **Settings**
  - `notify/NotificationSettings(boolean sound, boolean push, boolean email)`, read and written by `Users`.
  - It gets its own column and endpoint, as the auto-pass defaults have (that plan's decision 9). `settings` stays
    the frontend's free-form blob, and `PUT /api/me` is unchanged.
  - `MeController`: `GET`/`PUT /api/me/notifications`. A `PUT` needs all three booleans and gets `400` otherwise. The
    `GET` also returns `pushApps`, how many installed apps receive the user's pushes.
  - `GET /api/notifications/channels` returns `{email, pushKey}`: whether this server mails (a `NotificationMail`
    exists), and the VAPID public key (null while push is off).
  - `POST /api/me/push-subscriptions {endpoint, keys: {p256dh, auth}}` upserts by endpoint, so an endpoint moves to the
    user who posts it. It allows at most 10 per user (the oldest goes) and only `https` endpoints at the browsers' push
    services (`frakkin.push.hosts`: FCM, Mozilla, Apple, and WNS in case Edge on Android uses it; against SSRF).
    `DELETE` with `{endpoint}` removes one. Only the installed app posts one; the server can't tell it from a tab
    (decision 13).
- **Last seen and online** (`lobby/Presence`, in memory, decision 5)
  - `GameSocketHandler.admit` and `afterConnectionClosed` stamp the user's last seen in that game, by the app's clock
    (as the waits and the chat's times are). It is the epoch while unknown: before his first socket since the start.
  - A close the page sent (a tab closed, a page left) stamps the close's time. Any other stamps the time the server
    last heard from the page, `now − connection.silence()`: the silent close after `frakkin.socket-silence`, a dropped
    connection, the server's own closes (decision 12).
  - A close that leaves the user no socket to the game publishes `Presence.Left(game, user)`.
  - `Presence` also marks that a chat notification went out to him in that game, and each stamp clears the mark
    (decision 2).
  - The online flag:
    - `ConnectionPool.online(userId)` is true while any of the user's sockets is open. It is kept as asked, though no
      rule reads it (decision 1).
    - Per game it is the existing `connected(game)`.
- **The notified flag** (`participant.notified_to_move`)
  - The notifier sets it when it sends a your-move.
  - An accepted `submit` (an answer or an anytime event), `choose` or `cardsAhead` of a seat's player clears it. It is
    one more statement in the move's own transaction (`GameSessions.run`), which writes nothing unless the flag is set.
  - `Participants.seat` clears it when the seat changes hands. New rows start false.
- **Your-move seats**: `GameAdvanced` gains `ahead`, the seats that may choose cards ahead now:
  - `engine.cardsAhead(seat)` is present;
  - the seat isn't asked;
  - its `CARDS_INTO_CHECK` toggle isn't "Pass once" (the engine's `queuedIntoCheck` doesn't look at the toggles).
  `GameSessions.publish` computes it under the lock. `BotDriver` ignores it.
- **`notify/Notifier`** (new package)
  - **`GameAdvanced`**: it runs under the lock, so the listener only queues. It tracks each waiting `(game, seat)` with
    the time its wait began, schedules one check for each new wait, and drops the seats that stopped waiting.
  - **Chat**: it listens to the new `Chat.Said` (which `GameSocketHandler.say` publishes after the broadcast) and to
    `Chat.Posted`'s admin lines. Seat lines don't notify.
  - **`Presence.Left`**: it schedules, `delay` after the close, the check of the user's seat if it waits in that game,
    and the chat check of the game's newest line by someone else since his last seen (decision 12).
  - **A check** reads the bundle, the participant joined with `app_user`, presence and the settings.
    - A check whose game no longer runs drops that game's waits.
    - A your-move check first claims the flag (`UPDATE … SET notified_to_move = true WHERE … AND NOT
      notified_to_move`), then sends. If every channel failed, it undoes the claim so the sweep tries again.
    - The chat check sends only while `Presence` has no chat mark for him in that game, then sets the mark: the first
      message since he was last seen.
  - **`sweep()`** runs every `frakkin.notifications.sweep` (5 min). Its first run is a period after the start, so the
    pages have reconnected by then.
    - It checks the asked seats (`waiting_for_player_numbers`) of running standard games, practice games aside, whose
      holder is offline and not notified.
    - It measures "seen since" from the start of a wait it tracks, and from `game_bundle.updated_at` for one it lost in
      a restart. After a restart the last seen starts at the epoch again (decision 10).
    - It covers the checks a restart lost, and a failed send. It is off in the tests (`frakkin.notifications.sweeping`),
      as the bots' sweep is.
  - It sends off the game's lock, on a scheduled executor. `idle()` is there for the tests.
- **Mail**: `notify/NotificationMail` (`send(to, subject, text)`).
  - `SmtpNotificationMail` is on with `spring.mail.host` and `frakkin.site-url`, and uses the same sender and
    `frakkin.mail-from`.
  - `DevNotificationMail` is the `dev` profile's: it logs the mail and keeps it for the tests, and refuses a mail host,
    like `DevLoginMail`.
  - The mails are plain text:
    - your move: "Your move in <game>", with the link `frakkin.site-url` + `/games/{id}`;
    - chat: "<writer> in <game>", with the text, and the site's name for an admin line;
    - both end with "Unsubscribe: <site-url>/settings#notifications".
- **Push**: `notify/WebPush`, built on the JDK alone (decision 7).
  - It encrypts with RFC 8291 `aes128gcm` and signs VAPID (RFC 8292) with ES256, through
    `SHA256withECDSAinP1363Format`. It sends with `java.net.http.HttpClient`, with `TTL` 1 day and `Urgency` high
    for a move, normal for chat.
  - The payload is `{title, body, url, tag}`, with the chat text cut to 200 characters.
    - The tag is `move-<id>` or `chat-<id>`, so a newer one replaces the one before on the device.
    - The body names the game and never a step or a card: the backend has no labels.
  - A `404` or `410` deletes the subscription. Any other failure is logged.
  - The keys are `frakkin.push.public-key` and `private-key` (base64url, raw) and `frakkin.push.subject` (the site URL by
    default).
    - Without keys, or without a subject, push is off. The `dev` profile makes a pair at start.
    - `./gradlew :backend:vapidKeys` prints a new pair, as the two lines to set.
  - `PushSender` is the seam: the tests replace `WebPushSender` with a recorder.
- **Config**
  - `frakkin.site-url` is the base of the mails' links. It has no default, so a deploy without it sends no notification
    mail rather than links to localhost. `application-dev.yaml` sets `http://localhost:8080`.
  - `frakkin.notifications.delay` (30 s; 0 in the tests) and `frakkin.push.*`.
  - `ci.yml` adds `FRAKKIN_SITEURL` and `FRAKKIN_PUSH_PUBLICKEY`/`PRIVATEKEY`/`SUBJECT` to its header and to the
    `app.env` it writes. Until you set them (phase 4) a deploy runs with mail and push off: only the sound works.

### Frontend

- **`api/queries.ts`**: `useNotificationSettings`, `useUpdateNotificationSettings` (optimistic; one cache,
  `['me', 'notifications']`, for the table's sound and the settings page), `useNotificationChannels`, and the
  subscription calls.
- **`src/notifications/`** (new): the settings page's switches, and the push code that `App` and the logout use too.
  - `NotificationSwitches`, on the settings page only (decision 11).
    - Sound: On and Off. Picking On plays it.
    - Push notifications, by where the page is open (decisions 13 and 14):
      - **In the app installed on a phone or tablet**: On and Off.
        - On asks for the permission on the tap, then `navigator.serviceWorker.register('/sw.js')`, then
          `pushManager.subscribe` with the server's key, then the POST, then `push: true`. A refusal leaves it Off.
        - With push on from another phone, it reads "This phone doesn't receive them yet", with "Receive here".
        - Once refused, it reads "Blocked", with where the phone's settings allow it again.
      - **In a phone's or tablet's browser**: three numbered steps.
        1. "Install the app": a button that opens the browser's own install dialog. Where the browser has none, the
           steps through its menu: "Share › Add to Home Screen" on an iPhone.
        2. "Open it from your home screen", and log in there if it asks.
        3. "Turn push notifications on in its Settings."
      - **On a computer**: "Push notifications come to the app on your phone or tablet. Open <this site's address> there
        and go to Settings." The site installed on a computer reads the same.
      - Outside the app, On and Off show too once an app receives pushes (`pushApps`), so they can be turned off from
        anywhere.
      - Off only sets `push: false`; the apps stay subscribed.
      - The row is hidden while the server offers no push.
    - Email notifications: On and Off. It reads "Your account has no email address" without one, and is hidden while
      the server doesn't mail.
  - `push.ts`:
    - `subscribe()` runs on the tap, in the installed app only.
    - `syncPush()` runs once logged in (`App`).
      - In the installed app, with push on and the permission granted, it posts the subscription again. It subscribes
        anew when there is none, or its key isn't the server's.
      - In Chrome on Android, whose tabs share the app's subscription, a tab drops it once
        `navigator.getInstalledRelatedApps()` no longer finds the app.
    - `dropPush()` runs at logout, before `/api/logout`: it does the `DELETE`, then unsubscribes. A browser holds one
      subscription, for the user who last used it.
  - `install.ts`: whether the page runs in the installed app, and the install.
    - Installed on a phone or tablet: `(display-mode: standalone)` matches or `navigator.standalone` is true, and
      `zoomDevice` calls the device neither a PC nor a Mac. That function moves from `ZoomHint` to a shared
      `src/device.ts`.
    - The button calls `navigator.install()` where the browser has it, else the `prompt()` of the `beforeinstallprompt`
      event. Without either, the steps show, worded per browser in `labels/install.ts` as `labels/zoom.ts` does.
    - `main.tsx` listens for `beforeinstallprompt` before React starts, as it can fire at the page's load, and keeps it
      from opening by itself. Its `prompt()` works once: after a dismissal the steps show until it fires again. Chrome
      fires it only after a tap and 30 s on the site, so the steps show until then too.
    - `appinstalled` ticks the first step off, and so does `getInstalledRelatedApps()` finding the app (Chrome on
      Android).
  - `public/sw.js`: `push` shows the notification (icon `/logo.png`, a PNG, safer on phones than the SVG favicon; the
    tag). `notificationclick` focuses the app at the game, or opens it there. It has no fetch handler.
- **`public/manifest.webmanifest`** (decision 14), linked from `index.html`: `name`, `id` and `scope` `/`, `start_url`
  `/play`, `display: standalone`, `index.html`'s theme color, and itself under `related_applications`, for
  `getInstalledRelatedApps`.
  - Its icons are `logo.png` (192 px) and a new `logo-512.png`: Chrome offers the install only with both sizes. The new
    one leaves room around the helmet for Android's round mask.
- **Table** (`TablePage`)
  - The sound plays on a your-move: a `Decide`/`Choose` input, or `game.cardsAhead` while not asked. It plays only while
    the page isn't in front. Never when the page opens, never in a sandbox.
  - `useYourMoveNotice` keeps the flashing title and the favicon, on a decision as today, and loses the `Notification`.
  - `SettingsDialog` loses its "Notifications" section, and its comments no longer name them. `SoundSwitch` and
    `NotifySwitch` go, and so do the `frakkin:sound` and `frakkin:notify` keys (not migrated). `layout.tsx`'s
    comment that likens its control to the sound's changes too.
- **Settings page**: the left column is the name and email panel, then a "Notifications" panel with
  `id="notifications"`, which the mail's link scrolls to as `AboutPage` does. The auto-pass defaults stay at the right.
- **Wording**:
  - `labels/tips.ts`, the tips the input panel shows while the game waits for someone else. The words are a proposal:
    - a new tip among the site's, after the auto-pass defaults': 'Sound, push and email notifications are set on the
      Settings page: the menu under your name, then "Settings".';
    - "Press S for the settings: the layout, the seats, the sound and the game clock." loses "the sound";
    - "Turn on the browser's notifications in the settings, and look away until it's your move." becomes "No need to
      keep the tab open: an email, or a push to the app on your phone, tells you when it's your move." Both only come
      while the game is open nowhere; with its tab open in the background the sound plays.
  - `AboutPage`'s privacy policy, with `UPDATED`:
    - it stores the notification settings and the push subscription of each installed app that turned push on;
    - the mails go through the mail provider;
    - pushes go through the browser's push service;
    - the sentence "Notifications of your move come from your own browser" goes.

## Decisions

1. **Online is per game** (you confirmed). A player is online in a game while one of his sockets to that game is open
   (the room's dot), so playing game A doesn't hold back game B's notifications.
   - The per-user online flag stays in memory (`ConnectionPool.online`). A stored flag would stay true after a crash or
     a deploy with nobody connected.
   - No rule reads that flag.
2. **One chat notification per absence** (you confirmed). Only the first message since he was last seen in the game
   notifies. The rest wait until he has opened it again. The mark is in memory, so after a deploy his next message may
   notify once more.
3. **Either channel sets the flag** (you confirmed). An email or a push of a your-move sets `notified_to_move`: one
   your-move per game until he takes a move. A chat notification never sets it, or he wouldn't hear of his next move.
4. **Defaults: sound on, push off, email on** (you confirmed), for the users of before and the new ones. Push needs the
   installed app and its permission anyway.
5. **The flag lives on `participant`; the last seen in memory.**
   - The flag's row answers the "better place?" question:
     - the row is per game and user;
     - every seat change goes through `Participants`;
     - a new holder starts clean;
     - bots and observers have rows but are never notified.
   - The flag is stored so that a deploy doesn't notify again whoever was told already. It is written only when a
     notification goes out, and cleared in the move's own transaction.
   - The per-game last seen is your "cached, Unix epoch initially": `Presence` stamps it in memory at each socket's
     open and close, never at a move. It costs no database call. A restart starts it at the epoch again (decision 10).
   - `app_user.last_seen_at` is dropped, since no rule reads it.
6. **A grace delay of 30 s before a check.** At the game's start (the `4001` reconnect) and after a network blip, a
   socket closes and reopens within seconds. The check finds the user back, or seen after the wait began, and sends
   nothing.
7. **Web Push on the JDK, no library.** About 150 lines, tested against RFC 8291's Appendix A vector. The known library
   (`nl.martijndwars:web-push`) pulls in BouncyCastle, Apache HttpClient and jose4j, and is no longer maintained.
8. **No in-page notification any more.** A tab that is connected but hidden counts as online. It gets the sound, when
   on, and the flashing title, not a system notification: the browser only plays the sound. The title and the favicon
   stay on a decision as today. The sound also covers the cards ahead.
   - So a computer loses the system notification it has today (decision 13). It keeps the sound and the title while the
     tab is open, and gets the email once it's closed.
9. **Running standard games only, and no practice games** (you asked).
   - A practice game's other seats are bots, so nobody waits for its player. It sends no push or email
     (`game_bundle.practice`; a rematch of one is one too).
   - Lobbies, finished games and sandboxes send none either, and observers and bots never get one.
   - The open tab's sound still plays in a practice game: it is the player's own cue while the bots play.
10. **After a deploy, the sweep notifies once each absent player a running game waits for who wasn't told yet.** The
    last seen starts at the epoch again, so this includes one who saw his move before the deploy and left without
    answering. The flag then holds it, so each wait gets at most one such notification. On the first deploy of this plan
    that is every absent player a game waits for: the flags start false, and email is on by default.
11. **The notification settings are on the settings page only** (you asked). The table's settings lose their
    "Notifications" section, and the tips point to the page. The table still reads Sound for its own tab.
12. **A phone that locks or switches apps is notified too, within about two minutes** (you agreed).
    - Its page stops without closing its socket. The server notices only when the pings (every 20 s) stop, and closes
      the socket after `frakkin.socket-silence` (60 s, looked at every 15 s). Until then he counts as online
      (decision 1). The check `delay` after the close sends the push 1 to 2 minutes after the phone locked.
    - Otherwise the commonest case on a phone would notify nobody: he moves, locks the phone, and the game comes back
      within that minute. The check finds him online, and the close then stamps a last seen after the wait began, so
      even the sweep takes him for having seen it.
    - So a close the page didn't send stamps the time the server last heard from it, and a close that leaves him no
      socket to the game runs the checks again (`Presence.Left`).
    - How long a phone keeps a page alive in the background varies: seconds on an iPhone, longer on Android.
13. **Push only to the app installed on a phone or tablet** (you asked).
    - A computer never gets one, not even with the site installed there as an app. A browser tab doesn't either, though
      Android's could.
    - Only the installed app subscribes. The server can't tell it from a tab, so the page decides (`install.ts`).
    - An iPhone or iPad needs the installed app anyway: iOS (16.4 and later) gives Web Push only to a site opened from the
      Home Screen.
    - An uninstalled app should get none. On an iPhone its subscription should go with it (a `410` then removes the row).
      On Android the browser may keep it, and pushes could go on: the next tab of the site drops it (`syncPush`), and
      turning Push off anywhere stops it. Phase 4 tries both on real phones.
14. **The settings page leads to the app, and prompts the install where it can** (you asked).
    - On Android, Chrome and the browsers built on it let a site open the install dialog. `navigator.install()` is the
      newer way, still experimental, and `beforeinstallprompt` the older one. The page takes whichever is there.
    - Safari on an iPhone or iPad has no such prompt: the user goes through the Share menu. There, and in Firefox on
      Android, the page shows the steps instead of the button.
    - The menus' names change between versions, so phase 4 checks the words on real phones.

## Phases

Phases 1 to 3 are code: each ends with `./gradlew build` green, and fixes the docs it makes stale. Phase 4 is yours:
the secrets and the checks outside the code.

**Phase 1: settings, last seen and flags (backend)**
- `V38` and `SchemaTest`.
- `NotificationSettings`, `Users`, `/api/me/notifications`.
- `Presence`'s last seen (open, close; a close the page didn't send stamps the time last heard), its chat marks and
  `Presence.Left`, and `ConnectionPool.online`.
- The flag: cleared by a move and by a seat change.
- `GameAdvanced.ahead`.
- Tests:
  - `NotificationSettingsTest` (new): the defaults, and a `PUT`'s validation.
  - `PresenceLiveTest`: an open and a close stamp the last seen, a silent close the time last heard; a stamp clears
    the chat mark; `Presence.Left` comes with the user's last socket to the game only.
  - `GameSessionsTest`: a move clears the flag, and so does a seat change; `ahead` is published during a skill check
    and leaves out a "Pass once".
- Docs: `agents/backend.md` (`user/`, `live/`, the migration list).

**Phase 2: mail, push and the notifier (backend)**
- `NotificationMail` (SMTP, dev); `WebPush`, `PushSender`, the subscriptions' endpoints and `pushApps`, `vapidKeys`, the
  dev keys.
- `Notifier` (events, `Presence.Left`, delay, sweep), `Chat.Said`, `/api/notifications/channels`.
- The config, the tests' `config/application.yaml` (no delay, no sweep), `ci.yml`.
- Tests:
  - `WebPushTest`: the RFC 8291 vector, and a JWT whose signature verifies against the public key, with its
    `aud`/`exp`/`sub`.
  - `PushSubscriptionsTest`: upsert, the move to another user, the host check, the cap, `DELETE`, and `pushApps`.
  - `NotifierTest`, through `GameSessions` and `TestClient` sockets:
    - an offline seat's your-move sends a mail and a push once, then the flag holds; with push on but no app and no
      email, nothing goes out and the flag stays false;
    - nothing for a player online, one seen after the wait began, settings off, a bot, a sandbox or a practice game;
    - the seats ahead are notified;
    - a move clears the flag, and the next wait notifies;
    - chat notifies the first message only, never the writer, nothing while the flag is set; an admin line yes, a seat
      line no;
    - a `410` deletes the subscription;
    - a socket that falls silent before the game asks its player (a locked phone): nothing while it stays open, then
      the notification once the server closes it; the same for a chat line;
    - after a "restart" (the tracked waits and `Presence` forgotten) the sweep sends once to an absent player not told
      yet, and never to one the flag holds.
  - `NotificationMailTest`: the texts, links and unsubscribe line.
- Docs:
  - `agents/backend.md` (a `notify/` section, the config, CI).
  - `architecture.md`'s backend diagram and `backend.drawio`: the notifier beside `BotDriver` (`GameAdvanced` and the
    chat in, mail and push out), and `push_subscription` among the tables.

**Phase 3: the frontend**
- The queries, `NotificationSwitches`, `push.ts`, `sw.js`, the settings page's panel and anchor, `dropPush` at logout,
  `syncPush` at login.
- The installable app: `manifest.webmanifest` and its link, `logo-512.png`, `install.ts` with the listener in `main.tsx`,
  `labels/install.ts`, and `zoomDevice` in `src/device.ts`.
- The Push row for the installed app, a phone's browser (the install and the steps) and a computer.
- The table's "Notifications" section removed.
- The sound by rule 4, with a your-move covering the cards ahead. `notify.tsx` trimmed, the old keys gone.
- The tips (one new, two updated) and `AboutPage`.
- Tests:
  - Vitest:
    - `sound.test.tsx`: the `SoundSwitch` tests go; it plays only hidden or unfocused; not when off; the cards ahead
      count; not at open.
    - `NotificationSwitches.test.tsx`: the `PUT`s, the email row's states, and the Push row by place:
      - the installed app: the path with a mocked `serviceWorker` and `PushManager` (permission on the tap, subscribe
        with the key, POST, then on), and a refusal;
      - a phone's browser: the button with `navigator.install()` and with `beforeinstallprompt`, the steps without
        either and after a dismissal, the tick after `appinstalled` or for an app already there, and no subscription;
      - a computer, also with the site installed on it: the pointer to the phone, and no subscription;
      - On and Off outside the app once `pushApps` isn't 0.
    - `push.test.ts`: `syncPush` subscribes only in the installed app, and drops an uninstalled one's subscription.
    - `SettingsPage.test.tsx`: the panel under the name, and the anchor.
    - `SettingsButton.test.tsx`: no "Notifications" section any more.
    - `Site.test.tsx`: logout drops the subscription first.
    - `notify.test.tsx`: the title only.
  - No new e2e: the table shows no notification settings, and Vitest and the backend tests cover the page and its
    endpoint.
- Docs:
  - `agents/frontend.md`: the Website, the source layout's `notifications/`, the installed app (the manifest, the service
    worker, the install).
  - `agents/frontend-table.md`: the settings' list (no "Notifications"), and "Catching up".
  - `roadmap.md`: I's "Your move by mail" is built, with the digest and per-game settings left. N's push is built for the
    move and the chat, to the installed app only, with votes and a game's start left. N's installable app is built, with
    the store app and offline replays left.
  - `RoadmapPage.tsx` in step.
  - `CLAUDE.md`'s Status line.

**Phase 4: your setup (outside the code)**

This can be done any time once phase 2 is on master. Each deploy before it runs with mail and push off, so nothing
goes out half-configured. Local dev needs none of it: the `dev` profile sets the site URL, makes its own VAPID pair
and logs the mails (`DevNotificationMail`).

1. **Push keys.** Run `./gradlew :backend:vapidKeys` once. It prints `FRAKKIN_PUSH_PUBLICKEY=…` and
   `FRAKKIN_PUSH_PRIVATEKEY=…`.
   - Keep the private key secret.
   - Don't change the pair later: a new pair voids every app's subscription. `syncPush` subscribes an app again when it
     is next opened with push on; until then it stays silent.
2. **GitHub secrets.** Under Settings > Secrets and variables > Actions, or the `production` environment's, add:
   - `FRAKKIN_SITEURL`: `https://frakkintoasters.com`, without a trailing slash. Without it no notification mail goes
     out.
   - `FRAKKIN_PUSH_PUBLICKEY` and `FRAKKIN_PUSH_PRIVATEKEY`: the pair from step 1. Without them push is off, and its
     row on the settings page is hidden.
   - `FRAKKIN_PUSH_SUBJECT` (optional): a `mailto:` address or an `https:` URL where the push services can reach you.
     The site URL by default.
3. **Mail (Amazon SES, already set up for the login codes).**
   - Check that the account is out of the SES sandbox, and that its daily quota covers the notifications: a mail per
     absent player and game until he moves.
   - The notifications come from `FRAKKIN_MAILFROM`, as the codes do, both under the name "Frakkin Toasters" whatever
     name the secret has. If that reads `login@…`, consider an address such as `notifications@…` at the same verified
     domain.
   - Check that DKIM and SPF are on for the domain (likely done for the codes), so the mails don't land in spam.
4. **The proxy (nginx on the VPS).** It already serves HTTPS, which push and the install need, so nothing is new. If it
   caches static files, it must not cache `/sw.js` and `/manifest.webmanifest` (the app sends them `no-cache`).
5. **Outbound traffic.** Only if the VPS filters it: allow HTTPS out to the push services (`fcm.googleapis.com`,
   `updates.push.services.mozilla.com`, `*.notify.windows.com`, `web.push.apple.com`).
6. **Deploy and check.** Push to master, or run the workflow again, so CI writes the new `app.env`. Then, logged in:
   - `/api/notifications/channels` shows `email: true` and a `pushKey`;
   - on a computer's `/settings`, the Push row points to the phone and has no switch;
   - a game that waits for a second account of yours with its tab closed mails it.
7. **Phones**, on the deployed site, as push and the install need HTTPS.
   - Android, in Chrome: at `/settings`, after a tap and half a minute on the site, "Install the app" opens the install
     dialog. Open the app from the home screen and turn Push on in its Settings.
   - iPhone (iOS 16.4 or later), in Safari: follow the steps at `/settings`, then open the app from the Home Screen. Log
     in there, as it doesn't share Safari's login. If the Google or Discord login doesn't come back into the app, use
     the email code. Turn Push on.
   - On both: move, lock the phone, and let the game come back to you. The push arrives within about two minutes of
     locking, or later if Android keeps the page alive. A tap on it opens the app at the game.
   - On both: uninstall the app and let the game ask you again. No push should come; on Android, open the site in Chrome
     once first if one does (decision 13).
   - Check that the menu names in the steps match the phone's.
   - Nothing to set up at Apple or Google: neither a developer account nor a store listing.

## Verification

- `./gradlew build` after each phase, with Docker running for the backend tests.
- In the app, with the `dev` profile and two users, run on separate ports per the local-dev notes. B logs in by email,
  so he has an address.
  - B's email is on by default. B opens the game, then closes the tab.
  - A plays until the game asks B. After about 30 s the log shows B's mail (`DevNotificationMail`), and its link opens
    the table.
  - `/settings` on the computer points to the phone for push. With the browser's phone emulation it shows the steps.
  - Nothing more comes for that game until B moves. After B's move, the next wait notifies again.
  - A writes in the chat while B is away: nothing.
  - With B's game tab open in the background: no mail, and the sound plays. None plays while the tab is in front.
  - The table's settings have no Notifications section, and the waiting tips name the Settings page.
  - A practice game sends nothing.
  - The install and real pushes: phase 4's step 7, on the deployed site.

## Open questions

1. **The sound in a practice game.** The plan keeps it (decision 9): a practice game sends no push or email, but its
   open tab still plays the sound when the bots hand the move back. Say so if it should be silent there too.

Settled: online per game, one chat notification per absence, either channel sets the flag, and the defaults.

## Not in this plan

- The daily digest, per-game mail settings, deadlines and reminders (roadmap I).
- Push for a vote, a game's start or a lobby's chat (roadmap N).
- Push to a computer or to a browser tab (decision 13).
- The rest of N's installable app: the store app, offline replays.
- One-click unsubscribe without logging in (RFC 8058). A logged-out click on the link lands on `/play` after the login.
- Settings per device; showing the last-seen time anywhere.
- Deleting a user's subscriptions with his account (F's account deletion will have to).
