# Rework notifications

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
- The table's settings and a new "Notifications" panel on the settings page (under the name and email) edit the same
  values.
- The backend sends the push notifications (Web Push) and the emails. The browser only plays the sound while a game is
  open.
- There are new last-seen times (per user and per game seat), an online flag, and a per-participant
  "notified to move" flag that throttles.
- "Your move" means the game waits for the player's decision, or the player may choose cards ahead for the skill check
  under way.

## Target design

### Rules (as built)

A notification is a push, an email or the sound. A push and an email go out together when both are on.

- **Your move** (rules 1, 2, 6)
  - A seat in `asked ∪ ahead` gets one check per wait, `delay` after the wait began (decision 6).
  - The check sends when all of these hold:
    - the game is running and standard;
    - the seat's holder is a person;
    - the holder has no socket open to that game (decision 1);
    - `participant.last_seen_at` is before the wait began;
    - `notified_to_move` is false.
  - When it sends:
    - a push goes to each of the user's devices, if push is on;
    - an email goes out, if email is on and the account has an address;
    - either one sets the flag (decision 3).
- **Chat** (rules 1, 2, 5)
  - It is checked `delay` after a person's message, or a site warning, for each seated person but the writer.
  - The conditions are the same: offline in the game, not seen since the message, flag false.
  - Only the first message since he was last seen notifies (decision 2), and it never sets the flag.
- **The mails** carry an unsubscribe link to `/settings#notifications` (rule 3), the chat's too.
- **Sound** (rule 4): played in the game's tab when Sound is on and a your-move starts, while the page isn't in front
  (`document.hidden || !document.hasFocus()`).

### Backend

- **`V38__notifications.sql`**
  - `app_user.notifications jsonb NOT NULL DEFAULT '{"sound": true, "push": false, "email": true}'` (decision 4: the
    users of before get it too).
  - `app_user.last_seen_at timestamptz NOT NULL DEFAULT 'epoch'`.
  - `participant.last_seen_at timestamptz NOT NULL DEFAULT 'epoch'`.
  - `participant.notified_to_move boolean NOT NULL DEFAULT false`.
  - `push_subscription (endpoint text PRIMARY KEY, user_id uuid NOT NULL REFERENCES app_user (id), p256dh text NOT NULL,
    auth text NOT NULL, created_at timestamptz NOT NULL)`, indexed by `user_id`.
- **Settings**
  - `notify/NotificationSettings(boolean sound, boolean push, boolean email)`, read and written by `Users`.
  - It gets its own column and endpoint, as the auto-pass defaults have (that plan's decision 9). `settings` stays
    the frontend's free-form blob, and `PUT /api/me` is unchanged.
  - `MeController`: `GET`/`PUT /api/me/notifications`. A `PUT` needs all three booleans and gets `400` otherwise.
  - `GET /api/notifications/channels` returns `{email, pushKey}`: whether this server mails (a `NotificationMail`
    exists), and the VAPID public key (null while push is off).
  - `POST /api/me/push-subscriptions {endpoint, keys: {p256dh, auth}}` upserts by endpoint, so an endpoint moves to the
    user who posts it. It allows at most 10 per user (the oldest goes) and only `https` endpoints at the browsers' push
    services (`frakkin.push.hosts`: FCM, Mozilla, WNS and Apple by default, against SSRF). `DELETE` with `{endpoint}`
    removes one.
- **Last seen and online** (`lobby/Presence`)
  - `GameSocketHandler.admit` and `afterConnectionClosed` stamp `app_user.last_seen_at` and that game's
    `participant.last_seen_at`. The stamps use the app's clock, as the waits and the chat's times do.
  - At `ContextClosedEvent` the handler stamps every open connection in one batch, then stops writing: the closes after
    that may find the database gone, as `RoomBroadcast` notes. So a deploy doesn't look as if everyone left before the
    game asked them.
  - The online flag lives in memory:
    - `ConnectionPool.online(userId)` is true while any of the user's sockets is open. It is kept as asked, though no
      rule reads it (decision 1).
    - Per game it is the existing `connected(game)`.
- **The notified flag** (`participant.notified_to_move`)
  - The notifier sets it when it sends a your-move.
  - An accepted `submit` (an answer or an anytime event), `choose` or `cardsAhead` of a seat's player clears it, through
    `Participants.moved(game, seat)` in `GameSessions`.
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
  - **A check** reads the bundle, the participant joined with `app_user`, presence and the settings.
    - A check whose game no longer runs drops that game's waits.
    - A your-move check first claims the flag (`UPDATE … SET notified_to_move = true WHERE … AND NOT
      notified_to_move`), then sends. If every channel failed, it undoes the claim so the sweep tries again.
    - The chat check's "first since last seen": no earlier line by someone else, a seat line aside, was written after
      his `last_seen_at`.
  - **`sweep()`** runs every `frakkin.notifications.sweep` (5 min). Its first run is a period after the start, so the
    pages have reconnected by then.
    - It checks the asked seats of running standard games (`waiting_for_player_numbers`) whose holder is offline and not
      notified.
    - It measures "seen since" from the start of a wait it tracks, and from `game_bundle.updated_at` for one it lost in
      a restart.
    - It covers the checks a restart lost, and a failed send. It is off in the tests (`frakkin.notifications.sweeping`),
      as the bots' sweep is.
  - It sends off the game's lock, on a scheduled executor. `idle()` is there for the tests.
- **Mail**: `notify/NotificationMail` (`send(to, subject, text)`).
  - `SmtpNotificationMail` is on with `spring.mail.host`, and uses the same sender and `frakkin.mail-from`.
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
    - Without keys push is off, except in the `dev` profile, which makes a pair at start.
    - `./gradlew :backend:vapidKeys` prints a new pair.
  - `PushSender` is the seam: the tests replace `WebPushSender` with a recorder.
- **Config**
  - `frakkin.site-url` (`http://localhost:8080` by default), `frakkin.notifications.delay` (30 s; 0 in the tests) and
    `frakkin.push.*`.
  - `ci.yml` adds `FRAKKIN_SITEURL` and `FRAKKIN_PUSH_PUBLICKEY`/`PRIVATEKEY`/`SUBJECT` to its header and to the
    `app.env` it writes.

### Frontend

- **`api/queries.ts`**: `useNotificationSettings`, `useUpdateNotificationSettings` (optimistic; one cache,
  `['me', 'notifications']`, for the table and the settings page), `useNotificationChannels`, and the subscription
  calls.
- **`src/notifications/`** (new; the site and the table both use it)
  - `NotificationSwitches` is one component, in the table's settings and on the settings page.
    - Sound: On and Off. Picking On plays it, which also unlocks the sound in the browser.
    - Push notifications:
      - On and Off for the user.
      - A line about this browser: "receives them", "doesn't yet" with "Receive here", "Blocked by the browser", or
        "can't receive them".
      - On asks the browser on the click: permission, then `navigator.serviceWorker.register('/sw.js')`, then
        `pushManager.subscribe` with the server's key, then the POST, then `push: true`. A refusal leaves it Off.
      - Off only sets `push: false`; the devices stay subscribed.
      - The row is hidden while the server offers no push.
    - Email notifications: On and Off. It reads "Your account has no email address" without one, and is hidden while
      the server doesn't mail.
  - `push.ts`:
    - `subscribe()` runs on the click.
    - `syncPush()` runs once logged in (`App`): with push on and the permission granted, it posts the subscription
      again. It subscribes anew when there is none, or its key isn't the server's.
    - `dropPush()` runs at logout, before `/api/logout`: it does the `DELETE`, then unsubscribes. A browser holds one
      subscription, for the user who last used it.
  - `public/sw.js`: `push` shows the notification (icon `/favicon-move.svg`, the tag). `notificationclick` focuses the
    game's tab or opens it. It has no fetch handler.
- **Table** (`TablePage`)
  - The sound plays on a your-move: a `Decide`/`Choose` input, or `game.cardsAhead` while not asked. It plays only while
    the page isn't in front. Never when the page opens, never in a sandbox.
  - `useYourMoveNotice` keeps the flashing title and the favicon, on a decision as today, and loses the `Notification`.
  - `NotifySwitch` goes, and so do the `frakkin:notify` and `frakkin:sound` keys (not migrated).
  - `SettingsDialog`'s "Notifications" section holds `NotificationSwitches` (still not in a sandbox).
- **Settings page**: the left column is the name and email panel, then a "Notifications" panel with
  `id="notifications"`, which the mail's link scrolls to as `AboutPage` does. The auto-pass defaults stay at the right.
- **Wording**:
  - The `tips.ts` line about the browser's notifications.
  - `AboutPage`'s privacy policy, with `UPDATED`:
    - it stores the notification settings, when you last opened each game, and each browser's push subscription;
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
   notifies. The rest wait until he has opened it again.
3. **Either channel sets the flag** (you confirmed). An email or a push of a your-move sets `notified_to_move`: one
   your-move per game until he takes a move. A chat notification never sets it, or he wouldn't hear of his next move.
4. **Defaults: sound on, push off, email on** (you confirmed), for the users of before and the new ones. Push needs each
   browser's permission anyway.
5. **The flag and the per-game last seen live on `participant`**: that answers the "better place?" question.
   - The row is per game and user.
   - Every seat change goes through `Participants`.
   - A new holder starts clean.
   - Bots and observers have rows but are never notified.
   - Both are columns, not memory: a deploy would otherwise reset every time to the epoch.
   - `app_user.last_seen_at` is stored as asked. No rule reads it yet.
6. **A grace delay of 30 s before a check.** At the game's start (the `4001` reconnect) and after a network blip, a
   socket closes and reopens within seconds. The check finds the user back, or seen after the wait began, and sends
   nothing.
7. **Web Push on the JDK, no library.** About 150 lines, tested against RFC 8291's Appendix A vector. The known library
   (`nl.martijndwars:web-push`) pulls in BouncyCastle, Apache HttpClient and jose4j, and is no longer maintained.
8. **No in-page notification any more.** A tab that is connected but hidden counts as online. It gets the sound, when
   on, and the flashing title, not a system notification: the browser only plays the sound. The title and the favicon
   stay on a decision as today. The sound also covers the cards ahead.
9. **Running standard games only.** Practice games count. No notifications from lobbies, finished games or sandboxes,
   and none to observers or bots.
10. **The first sweep after the deploy notifies the absent players a running game waits for, once.** Every row starts
    at the epoch with the flag false, and email is on by default. Whoever was connected at the deploy is stamped then
    and isn't notified.

## Phases (each ends with `./gradlew build` green, and the docs it makes stale fixed in it)

**Phase 1: settings, last seen and flags (backend)**
- `V38` and `SchemaTest`.
- `NotificationSettings`, `Users`, `/api/me/notifications`.
- The last-seen stamps (open, close, shutdown) and `ConnectionPool.online`.
- The flag: cleared by a move and by a seat change.
- `GameAdvanced.ahead`.
- Tests:
  - `NotificationSettingsTest` (new): the defaults, and a `PUT`'s validation.
  - `PresenceLiveTest`: an open and a close stamp both rows.
  - `GameSessionsTest`: a move clears the flag, and so does a seat change; `ahead` is published during a skill check
    and leaves out a "Pass once".
- Docs: `agents/backend.md` (`user/`, `live/`, the migration list).

**Phase 2: mail, push and the notifier (backend)**
- `NotificationMail` (SMTP, dev); `WebPush`, `PushSender`, the subscriptions' endpoints, `vapidKeys`, the dev keys.
- `Notifier` (events, delay, sweep), `Chat.Said`, `/api/notifications/channels`.
- The config, the tests' `config/application.yaml` (no delay, no sweep), `ci.yml`.
- Tests:
  - `WebPushTest`: the RFC 8291 vector, and a JWT whose signature verifies against the public key, with its
    `aud`/`exp`/`sub`.
  - `PushSubscriptionsTest`: upsert, the move to another user, the host check, the cap, `DELETE`.
  - `NotifierTest`, through `GameSessions` and `TestClient` sockets:
    - an offline seat's your-move sends a mail and a push once, then the flag holds;
    - nothing for a player online, one seen after the wait began, settings off, a bot or a sandbox;
    - the seats ahead are notified;
    - a move clears the flag, and the next wait notifies;
    - chat notifies the first message only, never the writer, nothing while the flag is set; an admin line yes, a seat
      line no;
    - a `410` deletes the subscription;
    - after a "restart" (the tracked waits forgotten) the sweep sends, but not to one stamped at the shutdown.
  - `NotificationMailTest`: the texts, links and unsubscribe line.
- Docs: `agents/backend.md` (a `notify/` section, the config, CI).

**Phase 3: the frontend**
- The queries, `NotificationSwitches`, `push.ts`, `sw.js`, the table's section, the settings page's panel and anchor,
  `dropPush` at logout, `syncPush` at login.
- The sound by rule 4, with a your-move covering the cards ahead. `notify.tsx` trimmed, the old keys gone.
- `tips.ts` and `AboutPage`.
- Tests:
  - Vitest:
    - `sound.test.tsx`: plays only hidden or unfocused; not when off; the cards ahead count; not at open.
    - `NotificationSwitches.test.tsx`: the `PUT`s; the push path with a mocked `serviceWorker` and `PushManager`
      (permission on the click, subscribe with the key, POST, then on); denied; unsupported; the email row's states.
    - `SettingsPage.test.tsx`: the panel under the name, and the anchor.
    - `SettingsButton.test.tsx`: the section's three rows.
    - `Site.test.tsx`: logout drops the subscription first.
    - `notify.test.tsx`: the title only.
  - e2e: `sessions.spec.ts` turns Sound off in the table's settings, and the settings page shows it off after a
    reload.
- Docs:
  - `agents/frontend.md`: the Website, the source layout's `notifications/`, the service worker.
  - `agents/frontend-table.md`: "Catching up".
  - `roadmap.md`: I's "Your move by mail" is built, with the digest and per-game settings left. N's push is built for the
    move and the chat, with votes, a game's start and the installable app left.
  - `RoadmapPage.tsx` in step.
  - `CLAUDE.md`'s Status line.

## Verification

- `./gradlew build` after each phase, with Docker running for the backend tests.
- In the app, with the `dev` profile and two users, run on separate ports per the local-dev notes. B logs in by email,
  so he has an address.
  - B turns Push and Email on in `/settings`; the browser asks once. B opens the game, then closes the tab.
  - A plays until the game asks B. After about 30 s the log shows B's mail (`DevNotificationMail`), and B's browser
    shows the push. A click opens the table. Push needs a secure context, which localhost is, and the network for the
    push service.
  - Nothing more comes for that game until B moves. After B's move, the next wait notifies again.
  - A writes twice in the chat while B is away: one notification.
  - With B's game tab open in the background: no push, and the sound plays. None plays while the tab is in front.
  - The table's settings and `/settings` show the same values.

## Open questions

None left: online per game, one chat notification per absence, either channel sets the flag, and the defaults are
settled.

## Not in this plan

- The daily digest, per-game mail settings, deadlines and reminders (roadmap I).
- Push for a vote, a game's start or a lobby's chat, and the installable app (roadmap N). iOS gets Web Push only from
  an app on the home screen.
- One-click unsubscribe without logging in (RFC 8058). A logged-out click on the link lands on `/play` after the login.
- Settings per device; showing the last-seen time anywhere.
- Deleting a user's subscriptions with his account (F's account deletion will have to).
