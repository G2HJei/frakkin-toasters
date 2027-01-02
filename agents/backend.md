# Backend

`backend` (Spring Boot 4, Java 21, package `xyz.zlatanov.frakkintoasters.backend`) runs one `GameEngine` per game,
stores its journal in Postgres and pushes to every viewer what he may see. It adds no game rules.

- `journal/` - `JournalCodec` (a `JournalEntry` to JSON and back, `FORMAT_VERSION`), `ValueCodec` (records by their
  components; a value of an interface type carries its `kind`, from the closed `TypeRegistry`; a `List<?>` of cards, or an `Object` that is one card,
  takes its type from the `DeckId` or `PlayerPile` beside it, `cardType()`; a component at the empty value of its type,
  null, false, 0 of a primitive or an empty collection, is left out and a missing one reads as that value, so a null
  collection is written as `null`: the journal's rows and the socket's frames are smaller, and a row of before reads
  the same), `WireCodec` (the projections), and
  `TypeWalker` (every type and its components, for the format lock). `FormatLockTest` checks the format against
  `src/test/resources/journal-format.txt`: a change needs a new `FORMAT_VERSION`, then run it with
  `-DupdateFormatLock=true`. An event is named by its simple name, a fact with its area (`DeckFact.CardsDrawn`). It locks
  the stored statistics too (`statistics-format.txt`, see `statistics/`).
- `game/` - `GameSessions` runs the commands of a game one at a time (a lock per game): session from memory or
  restored from the rows (a running game stays in memory until a restart, its engine holding the cards chosen ahead;
  `release` drops an ended game and a sandbox once nobody has it open: the last connection's close
  asks, and `Cleanup`'s sweep for one that ended or was read meanwhile), the state token (`StateTokens`, the sequence hashed with `frakkin.token-secret`),
  the engine, the new entries and the `game_bundle` summary in one transaction (a failed write evicts the session),
  then the projections (with the engine's `pendingScope()`) to the `ProjectionSink`, under the lock. A viewer for whom
  nothing visible changed gets nothing, and keeps his token: `GameSession` records the game and sequence each viewer
  was last sent, and a token of that sequence stays good while the game he may see is the same (`seesTheSame`), so
  the players of a secret set of decisions answer with the token they were asked with, and a rejection never tells anyone
  that another player answered in secret. In an open set everyone sees each pick, so every pick makes a new token: one
  from any sequence since the set was asked (`GameSession.openSetSince`) stays good for a player it still asks
  (`asksHimStill`), as two who pick at the same moment cross. A restore forgets it, and that player's page gets the
  game again. The summary's `waiting_for_player_numbers` (`V8`) lists every asked player,
  a secret input's too: the lobby only tells a user whether the game waits for him. `waiting_in_secret` (`V45`, true
  for the running games from before it until their next move) says whether the input is secret: the games' list names
  whom a public one asks, and nobody while a secret one is asked, as the table's `Waiting`. Its `started_at` and `ended_at`
  (`V9`, the table's game clock): the first summary sets the start, the summary of the command that ends the game or
  `end` (a cancelled lobby, an abandoned game kept for a report) the ending. A finished game takes no command
  (`GameSessions.over`, `INVALID`): no answer, anytime event, `undo` or `inject`, so an ending is never
  undone. An abandon that comes after the game ended (the vote passes before the game's lock) leaves it as it ended,
  and `end` never rewrites a finished game.
  A live game (`game_bundle.pace`, `V57`) has a clock per seat, `SeatClock`, in its `GameSession`, stored with every
  command in `time_left` and `time_shown` (milliseconds by seat). A seat pays while the game waits for it and a person
  holds it, from the end of one command to the arrival of the next, whether he is online or not; a vacant seat, a bot's
  and an ended game cost nobody. The time is the seat's: whoever takes it goes on with what is left.
  - Secrecy: `left` is the truth, which only the seat's own player is told, and `shown` what everyone else sees
    (`seenBy`). A secret wait takes from everyone's `shown`, and each `TurnStarted` sets it to `left` rounded up to the
    minute, or the only time that fell in a turn with one secret wait would be the asked player's.
  - `ProjectionSink.clock` sends it with a new turn and with added time, never at another moment, which would tell of a
    secret wait; the page ticks it down in between. A new connection gets `shown` as it stands.
  - Out of time: `submit`, `choose` and the like are refused from the moment his time is up (`OUT_OF_TIME`), before the
    sweep comes. `TimeOuts` (`lobby/`; `frakkin.clock.sweep`, 1 min; `frakkin.clock.sweeping`, off in the tests) asks
    `GameSessions.outOfTime()` for those seats, and `Lobby.timeOut` vacates them.
  - Added time (`addTime`, 30 minutes for every seat, one at 0 too) is the engine's `TimeAdded` trace, and the clock
    takes it from the entries a command added. An undo gives no time back and takes none away.
  - A restart costs nobody: the wait under way is paid and stored as the context closes, without a change of
    `updated_at`, and every running live game is loaded as the application is ready, so its clock runs before anyone
    opens it. After a crash the wait since the last command is lost, in the player's favor.
  Every engine it starts or restores takes only answers while `frakkin.take-only-answers` is on (the default, see
  [Engine](engine.md#engine)), and gets the seats' auto-pass toggles (`PassSettings`, `V18`): each participant row's
  `auto_pass`, which `Participants.add` copies from the user's `app_user.auto_pass` defaults when the row is inserted
  (a lobby's join, a rematch, a seat taken by someone new, a sandbox), so a change of the defaults never reaches a game
  he is in. `V19` set every user's defaults then to `PassModes.RECOMMENDED`, leaving the participants' rows, and `Users`
  inserts each new user with them (the column's `{}` default is no user's). `V46` added the recommended toggles of the
  rolls with toggles of their own (`PassToggles.OWN_ROLLS`) to every user's defaults, the bots' included, and to the
  bots' seats, and `V47` to every seat of a lobby or a running game, a person's too (`AutoPassMigrationTest` runs both
  on a schema of its own, from `V45`). `V67` gave every user's defaults and every seat of every game the tiebreak policy
  "Keep first". The defaults have no "Pass once", which only `CARDS_INTO_CHECK` takes, for a check of a game: `V35`
  took out those the settings had saved. A row may still hold one another toggle took before: `PassModes` drops it as
  the row is read, so that toggle asks. `V36` gave the bot users and their seats the recommended toggles too (`BotSeatsTest` holds its JSON to them):
  a bot answered every decision itself before. A seat plays by its holder's, one waiting for a holder by none, and a sandbox's one row is every seat's
  (`GameSession.sharedPassModes`). Loading writes nothing (`withPassModes`). The engine passes for them whether the
  player is connected or not. `run` compares every seat's toggles before and after the engine call and stores the
  changed ones (a change, a "Pass once" used up) in the transaction of the journal's rows, then pushes them to
  their user (`ProjectionSink.passModes`): a restore never gives back a used "Pass once", nor does an undo. A sandbox's
  row loses the "Pass once" any seat used up, and every seat gets it again. `changePassModes` (a seat's player sets his, a
  sandbox's user every seat's; an observer has none) and `seatsChanged` (`Lobby.change`, after a commit that moved a
  seat of a running game) run through `run` too, so a pass they make is journaled and published as the engine's.
  `chooseCardsAhead` (a seat's player's cards ahead for a skill check, see [Engine](engine.md#engine)) runs through
  `run` as well: it journals nothing, publishes his projection again (`cardsAhead`) and stores a "Pass once" it
  dropped. A command that journals nothing, as this or a toggle that passes nothing, is no move and leaves
  `game_bundle.updated_at` (the game's "last active") alone. The cards live only in the engine, so a restore (a redeploy) loses them; `GameSession.cardsAheadBy` names
  who chose them, and `seatsChanged` drops a seat's once it changes hands. `JournalStore`, `GameBundles` (with `mode` and `seed`: a seeded game restores with its seed;
  `format_version`, none in the lobby (`V15`): `GameSessions.start` sets it with the journal's first entries, and
  `GameBundle.openable()` holds a started game to it).
  Each row keeps when it was stored (`journal_entry.recorded_at`, `V13`, to the second; none for the rows from before),
  and `GameSession.times()` beside the engine's journal (a start, a command, an undo: the entries it stored, all at
  once), for the times of the log's steps (`ScopeLog.at`). An imported sandbox's entries take the time of the import.
  `SeatResults` (`seat_result`, `V11`): each seat's character, written with the summary whenever one changes while the
  game runs (the session keeps the last written, so a move that changes none writes nothing; only the characters: a
  running game hides who is a Cylon; an eliminated player's row keeps his last character and says `eliminated`, which
  `V81` filled for the older games from their journals), and how each seat ended,
  written in the transaction of the command that ends it (from the `GameReport`: the character at the end, whether the
  seat won, whether it was a Cylon: an unrevealed one and a Cylon Leader too), so a history never replays a game. Nothing records them afterwards: a game from
  before `V11` has no character, and `V12` gave the seats of the games then running a row with nothing in it.
  `ResponseTimes` (`response_time`, `V59`): how often each person responded in a play-by-email game and how long it
  waited for him in all, written in the transaction of the command that ends it, for the average on his page: not for a
  live or practice game, nor for a bot. `V60__Response_times_of_ended_games`, a Java
  migration (a bean Spring hands to Flyway), filled it once for the games that ended before, those of a format this
  version reads, and skipped a journal it couldn't read; a wait since before the entries had times counts for nothing.
  `Response.of` reads
  them from the journal (`AgendaReplayer.pauses`, see [Engine](engine.md#engine)) and its entries' times: a response
  goes from when the game comes to a seat until it goes on without it, so the decisions a seat answers in a row are one,
  each player of a set has his own, and what the engine answers without a pause is none. An undo begins the wait anew.
  It counts for the seat's holder as he answers, from when he took the seat at the earliest (`SeatHoldings`: who held each
  seat, to the second, as the journal's times are).
  Every publish of a game that goes on also publishes the application event `GameAdvanced {sequence, asked, unasked,
  ahead}` (the asked players, those holding Motive Cards, who may reveal one unasked, and those who may choose their
  cards into the skill check ahead: not one without a card to put in, who chose them already, or who passes it with a
  "Pass once"), under the lock: its listener only queues. `MoveNotices`: the participants' `notified_to_move` (`V38`),
  that a push or an email told the seat's player the game waits for him, and `notified_ahead` (`V48`), that he may choose
  his cards ahead. Each holds for the wait it told of: a change of the game (`run`, in its transaction) keeps only those
  of the seats it waited for in the same way before it and still does, less the mover's (`keepOnly`). So whose question
  another player's interrupt card closed, or an undo took away, is told of his next move. `Participants.seat` clears
  both: a seat's next player was told nothing.
  `botView(id, viewer, from, lastLine)` is a bot's seat as its connection would see it (the token, which counts
  as published to it, the game, the log from `from`, a `GamePoint {sequence, epoch}`, and what the seats said since the
  chat's `lastLine`, each with its place in the seat's own log; both from the start when `from`'s epoch isn't the
  session's: `GameSession.epoch` changes at the restore and at an undo that replaced stored entries); none once the
  game ended. `said(id, say)` stores a line of the chat under the game's lock, so that it has its place in the log
  (`say` gets the `GamePoint`, `null` while no game runs), and `entriesBefore(id, sequences, viewer)` turns the places
  into the viewer's own.
- `user/` - logins through Google and Discord (`LoginProviders`, only those with a client id) and by email. The email
  is the account (`app_user.email`, lowercased, unique; none for the dev users): a provider's first login joins the user
  with its email, which the providers hand over only once verified (`verifiedEmail`; otherwise the login goes back to
  `/login?error=unverified-email`), and a later change of it at the provider leaves the account alone. A name is one
  user's whatever its case (a unique index on `lower(app_user.name)`): `PUT /api/me` refuses another user's with a
  `409`, and a new user whose default name is taken gets the first free one of `<name> 2`, `<name> 3`, ...
  (`Users.freeName`). `V21__unique_names.sql` deleted, once, every user whose name another one had too, in any case,
  with every game he hosted, joined or held a seat of, his rows in the games that stayed, his logins and his sessions.
  `app_user.created_at` is when the user was created (`V22`: the users from before have its deploy's time).
  `V23__bots.sql` made the bots users: six of each preset (`app_user.bot`, `STEADY`, `BOLD`, `WARY` or `ROOKIE`), named
  "Steady Bot 1" to "Rookie Bot 6", which nobody else may take (a person who had one is renamed to a free `<name> n`).
  They never log in, `/api/users` leaves them out, and a bot plays any number of games.
  - The email login (`EmailLogin`, on with a `LoginMail`: `SmtpLoginMail` once `spring.mail.host` is set, from
    `frakkin.mail-from`, as every mail under the name "Frakkin Toasters" (`mail/SiteSender`), or the `dev` profile's `DevLoginMail`, which logs the code and keeps it for the tests):
    `POST /api/login/email {email}` creates the user of a new address at once and mails a 6-digit code, the one live
    code of the user in `login_code` (HMAC-SHA256 with `frakkin.token-secret`, 10 minutes, 5 tries); `POST
    /api/login/email/verify {email, code}` logs in. A code per address every 60 s, 5 an hour per address and 10 per IP
    (in memory), a 429 beyond. A mail that can't be sent takes its code back (503).
  - `ProviderLogin` is what a provider's login does as it comes back: it logs its user in, or is linked to the one who
    asked (`POST /api/me/logins`: the next one of his HTTP session within 10 minutes, kept there because Spring's filter
    puts the provider's login in his place; `GET` lists the providers that log him in). A linked one logs him in whatever
    its email, verified or not (`Users.link`). One that logs in another user goes over only while that user never hosted
    a game nor had a seat (one a login with another email made by mistake, who keeps the login by his email); otherwise
    it stays his. Linking comes back to `/settings#logins`, with `?error=taken` or `failed`. Nothing unlinks one.
  - The `dev` profile's login by name (`POST /api/dev/login`, refused together with a real provider or SMTP).
  - `AppUserAuthentication` in the HTTP session, which Spring Session keeps in Postgres so a login survives a restart, and which lasts 30 days from the last visit on the device
  (Spring Session sends the cookie at the login alone, so `GET /api/me`, which every page asks as it opens, sends it again;
  `spring.session.timeout` and `server.servlet.session.cookie.max-age`; MockMvc's mock servlet context doesn't apply
  the cookie's settings, so `LoginCookieTest` checks them on a real server; a provider's login lands on `/play`),
  `GET`/`PUT /api/me`, `GET`/`POST /api/me/logins` (above), `GET`/`PUT /api/me/auto-pass` (the defaults of the games joined from then on, only toggles of
  `PassToggles`' catalog, each with a mode it takes, never `CARDS_INTO_CHECK` (`PassSettings.validatedDefaults`): `400` otherwise), `GET`/`PUT /api/me/notifications` (below). CSRF through the
  `XSRF-TOKEN` cookie and the `X-XSRF-TOKEN` header.
- `notify/` - `NotificationSettings {sound, push, email}`: what tells a user of his games, in `app_user.notifications`
  (`V38`, whose default, the sound and the email on and the push off, is every user's of before and a new one's), apart
  from the frontend's free-form `settings`. A `PUT /api/me/notifications` needs all three booleans (`400` otherwise),
  and the answer carries `pushApps`, how many apps receive his pushes. The sound is the open tab's; the rest is
  `Notifier`'s:
  - **Who is told** (`Recipients`): the people who hold the seats of a running standard game, never of a practice game
    (the other seats are bots), by a push to each app of his (with push on) and an email (with email on and an
    address). Each only while he has no connection to that game and wasn't seen in it since (`Presence`); another game
    he has open changes nothing.
  - **Your move**: the seats a `GameAdvanced` names as asked or `ahead` wait since then, and each new wait is checked
    after `frakkin.notifications.delay` (30 s), so a connection that closes and opens within seconds tells nobody. Who may
    choose his cards ahead is told just that (`Notification.cardsAhead`), and of his move too once the check comes to
    him: a new wait, whether he saw the first one or not. Who chose them hears nothing more, as the engine plays them. He is
    told once of each wait (`MoveNotices.claim`), whichever channel it went out on; with none, or with every one failed,
    he stays untold.
    The checks run one at a time; only the sending has threads of its own, so a slow mail server holds up nothing else.
    The chat tells nobody, nor does the site's warning in it that the game is deleted soon.
  - **Who leaves** (`Presence.Left`) while the game waits for him is checked once more after the delay. A phone that
    locks keeps its connection until `frakkin.socket-silence`, so what happened meanwhile found him online.
  - `sweep()` (`frakkin.notifications.sweep`, 5 min; `frakkin.notifications.sweeping`, off in the tests as the bots' is)
    looks at every asked seat that wasn't told: the checks a restart lost (the waits are in memory, so it measures from
    `game_bundle.updated_at`; when he was last seen is stored), and what didn't go out.
  - `NotificationMail`: `SmtpNotificationMail` with `spring.mail.host` and `frakkin.site-url`, the base of the links,
    from `frakkin.mail-from`; the `dev` profile's `DevNotificationMail` logs them and keeps them for the tests.
    `Notification` holds the texts of both channels: they name the game, never the step or a card, and every mail
    ends with the link to `/settings#notifications`.
  - `PushSender`: `WebPushSender` posts to the app's push service, encrypted by `WebPush` (RFC 8291, on the JDK alone)
    and signed by `VapidKeys` (RFC 8292). It is on with `frakkin.push.public-key` and `private-key` (a pair `./gradlew
    :backend:vapidKeys` prints; another pair voids every subscription) and `frakkin.push.subject`, the site's address by
    default; the `dev` profile makes a pair at each start. The payload `{title, body, url, tag}` is the service
    worker's. A `404` or `410` deletes the subscription.
  - `PushSubscriptions` (`push_subscription`, `V38`): `POST /api/me/push-subscriptions` saves an app's, which is its last
    user's, at most 10 a user (the oldest go), and only at a browser's push service (`frakkin.push.hosts`): the server
    posts to the address the client gives. `DELETE` removes the user's own. `GET /api/notifications/channels {email,
    pushKey}` tells the page what this server sends by.
- Dev simulation (`dev` profile only, refused with a real provider like the dev login): `DevTabLogin` makes a request
  with `X-Dev-User: <name>` (or `?devUser=<name>`, for the socket's handshake) that dev user's for itself alone,
  nothing in the HTTP session, so one browser plays several users side by side. It sits in the security chain after
  the session's context is loaded; its servlet registration is off. To play a game of several people locally: start
  the app with the `dev` profile, log in in one tab, and in each other tab open `/?as=<name>` (or "Another user in
  this tab" in the user menu, or "This tab only" on the login page); incognito windows and other browsers work with the
  plain dev login too (Chrome's incognito windows share one cookie jar between them).
- `lobby/` - `/api/games`: list (the games still to play: every open lobby, the newest first, every running one by
  its last move, the latest first, and everyone's sandboxes, the user's own in each too; and `mine`, the games he holds a seat of and
  his sandboxes, not one he only observes; the live games first in every list; the list's cut at 200 games takes one of
  his or a live one last; each with its objective, its type (`pace`), when it was created and its last move (`updatedAt`), the character the user's seat plays and whom a running standard game waits for (`waitingFor`, when it is one player:
  the seat, its holder, none while it is vacant, and its character; and `waitingForCount`, how many it waits for in the
  open, 0 in a secret wait; both characters from `seat_result`), its players of its seats (a lobby's 7 less the closed
  ones, a running game's its player count), its vacant ones, a lobby's too, and `newChat`: someone else, or the site,
  said something in its chat since the user, who holds a seat, last had it open, never while he has (`Presence`) nor for a bot's line; no finished game,
  but the site's last game played to its end, the same for everyone, `lastGame` from `history/`, and who is `online`,
  `OnlineUsers` below) and host;
  `POST /api/practice {name}` (`PracticeController`, `Lobby.practice`) hosts a lobby of the name the user
  gave it (taken as hosting takes it) with a "Steady", a "Bold" and a "Wary" bot in seats 2 to 4 and the options recommended for Kobol
  (`PracticeOptions`: no option on, no Cylon Leaders, more resources by the objective), which the host changes as he
  likes and starts, a game like any other but for `game_bundle.practice` (`V32`; a rematch of one is one too, and `V32` marked the standard games then whose name
  says "practice"), which each listed game carries for the play page's filter. Everything
  else goes over the game's socket from its lobby on (`live/` below), each a `Lobby` method: `join` as a player (the next
  open seat, 7 at most less the closed ones) or an observer, `leave` (a player leaves his seat and observes, an observer leaves the game; the
  host can't), and `start` by the host with 3 to 7 players, a person among them (the seats close up to 1..n). The
  host's tools: `addBot {preset, playerNumber}` (a free bot of the preset, the default one when none, `BotUsers.free`:
  in the lobby, in the open seat given or the next one, at most 6; in a running game, in a vacant seat) and `removeBot
  {playerNumber}` (in a running game the seat turns vacant, `REMOVED`), both only in a standard game; `kick`
  (`{userId, ban}`: out of the lobby, or out of a running game and its seat; a ban in `game_ban` keeps him out; never
  a bot, whom the host removes), `cancel` a lobby (`FINISHED`, `end_reason = 'CANCELLED'`), `objective` (`{objective}`: the Objective
  Card, `game_bundle.objective` (`V10`), only in the lobby; `start` passes it to `GameSessions.start`), `options`
  (`{options}`: the `GameOptions` whole, `game_bundle.options` (`V61`), passed on alike; refused when no game could start
  with them, while bans too many for the players who sit there only hold up the `start`, and `Room.optionsProblem` says
  why; `startAsCylon` only in a practice game, whose `start` is refused unless the host holds the first seat then, and
  `Room.options` leaves it out once the game started), `pace`
  (`{pace, minutesPerPlayer}`: the game type, `GameBundle.Pace`, `PBEM` by default or `LIVE`, with the 30, 60, 120 or
  180 minutes each player of a live game has for the whole of it, `V57`; only in the lobby, and a practice game and a
  sandbox are always `PBEM`; the `start` of a live game is refused, naming who is missing, while a person seated has no
  connection to the game), `closeSeats`
  (`{count}`: how many of the lobby's seats the host closes, to cap the game, `game_bundle.closed_seats` (`V33`), read
  with the row each change locks, so it needs no cache: the closed ones are the highest free seats, so the count says
  which, and a join or a bot takes the lowest open one; 3 seats at least, never fewer than it seats; only in the lobby,
  whose start makes the players the game's seats), `rematch` a finished game (a new lobby named "Rematch: …" with the
  final holders in the same seats, the same objective, options, game type and as many closed seats,
  `rematch_id` on the old one), and `undo` at the table
  (see `sandbox/` below). A refusal is a `ResponseStatusException`, whose reason the socket sends back. A finished
  game keeps who was in it (`requireNotOver`): `join`, `leave`, `kick`, `takeSeat`, `vote` and `withdrawVote` are
  refused (anyone watches it without joining), and only its chat, a problem report and the host's `rematch` go on.
  - `GameLimit`: a user plays at most 8 games at once (`MAX_GAMES`): a seat in a lobby or a running game, and a
    sandbox that isn't finished; watching doesn't count, and a bot has no limit. Hosting, joining as a player, `takeSeat` and a new or
    imported sandbox are refused beyond it (409), in the transaction that gives the game, which locks the user's
    `app_user` row first (`FOR NO KEY UPDATE`: rows that name him still go in, so a rematch and another game's start
    don't deadlock). A rematch leaves out a holder at the limit (the host then joins it as an observer).
  - Seats of a running game (`Seats`, `V4__seats.sql`): a seat is the `participant` row with its `player_number`, and
    `game_bundle.player_count` the seats; a seat nobody holds is vacant and the game waits there. `seat_holder` keeps
    who held each seat, since and until when, and why he left (`LEFT`, `VOTED_OUT`, `KICKED`, `BANNED`, `REMOVED`: the
    host took a bot out, `V23`; `TIMED_OUT`: his time in a live game ran out, `V57`). A player who `leave`s keeps watching as an observer, and with `{toBot, preset}` a bot
    takes his seat at once. Anyone not banned takes a vacant seat (`takeSeat {playerNumber}`), but a user who held a
    seat of the game may only take that one back, and a seat with no time left takes a bot alone until time is added
    (`Room.outOfTime`, vacant seats only: a 0 of one somebody holds would tell whom a secret pause asks). Once no person holds a seat (he left, handed it to a bot, was voted
    out, kicked, banned or timed out), the game is abandoned, which deletes it; one who is only disconnected still holds his.
  - Votes (`vote {kind, playerNumber}`, `withdrawVote`): `VACATE` a seat needs more than half of the
    other seated players, `ABANDON` more than half of all of them, as `EXTRA_TIME` does (a live game's added time); only seated people vote and count (never a bot, and
    no vote vacates a bot's seat), and the host's vote passes at once (his "host action"). The room lists the open
    votes with the seated voters and what they need. A vote for extra time that passes is cleared, so it can be held
    again, and an open one is counted again as a person leaves a seat, which may need fewer votes then.
  - A change commits first, then `GameSessions` acts: an abandon or added time (under the game's lock, which mustn't wait for the
    row the transaction locked), then `disconnect` closes the moved user's connections with why (`game/Disconnect`,
    mapped by `ConnectionPool`; `disconnectEveryone` all of the game's), then the room goes out, which his closing
    connections never send: `4001` (`SEAT_CHANGED`: he took, left or was voted out of a seat, joined a running game as
    an observer, or, for everyone, the start; `RoomBroadcast` closes so a connection with only the room once the game
    ended, which anyone watches), after which the client reconnects at once, getting the viewer of his seat and the
    room; `4003` (`LEFT`, an observer who left), `4004` (`REMOVED`) and `4005`
    (`BANNED`) by the host, `4006` (`CANCELLED`, everyone's, once the host cancelled the lobby) and `4007` (`DELETED`,
    everyone's, see `housekeeping/`), after which it stays
    closed and says why (a room without him would only tell the page he isn't in the game), as after `4010`
    (`ABANDONED`, everyone's: the game was abandoned, a sandbox its user deleted too). Leaving a lobby closes
    nothing: the connection stays, with the room.
  - `Presence`: who is there, in memory: a user with a connection to the game, in its lobby or at its table
    (`ProjectionSink.connected`). The room's `online` lists the participants among them. Also when each participant was
    last seen in the game (`participant.last_seen_at`, `V44`, from when he got into it on; none for a user who isn't in
    it), which the `Notifier`, the list's `newChat` and the chat's "new" mark read: `GameSocketHandler`
    stamps it as a connection opens and as it closes, with the close's time when the page closed it (1000, 1001, 1005)
    and otherwise with the time the server last heard from it, so a phone that locked was there until its page stopped.
    It never goes back. As the server stops (`ContextClosedEvent`, while the database is still there) it stamps every open
    connection with when it was last heard, and the closes that follow stamp nothing.
    It publishes `Presence.Left` once his last connection to the game closed.
  - `OnlineUsers`: who is on the site, the same for everyone, in the list's `online` (id and name, by name, never a
    bot): whoever asked for `GET /api/games` within the last minute, which the open play page does every 4 s, or has any
    game open (`Presence.online()`, `ConnectionPool.connected()`). In memory: no request, socket or row of its own, and
    one query of the names answers everyone who asks within 5 s, read anew for a user who just came. No rule reads it.
  - `GameSessions.abandon` deletes the game with everything of it (`GameBundles.delete`), after its statistics counted who
    left it before. Only one a problem was reported from (checked under the row's lock) stays, as the report needs its
    journal: `FINISHED` as `ABANDONED`, in no list, page or limit, open to whoever has its address. Its session is
    `closed()` (also once restored from the rows), so it refuses every command and projects no input and no `anytime`,
    and nothing is revealed. `V75` did the same with the games abandoned before.
- `live/` - `/ws/games/{id}`: two sockets per user at most (`ConnectionPool.CONNECTIONS_PER_USER`), from the game's
  lobby on: past them `ConnectionPool.add` closes his oldest with `4008` (`REPLACED`) once the new one is in, so opening
  the same game again never shows him away, and only his two game tabs opened last are connected. The handshake needs a logged-in user and
  an allowed `Origin`, and `GameHandshakeInterceptor` gives the connection its `Admission`, which says why the page
  can't open the game over the socket, as a failed handshake can't: `Refused` (no such game:
  `rejected` `UNAVAILABLE` with why, then 1008), `Shut` (a cancelled lobby, `4006`; a banned user, `4005`), `InLobby`
  (a game in its lobby, for anyone: the connection gets the room and the chat, and no viewer; `LiveConnection.lobby`),
  or `Admitted` with its `Viewer`: none for a user who isn't in a running standard game (the connection gets only the
  room, and may `join`), the seat's for a participant, an observer for anyone watching a finished standard game, and
  a `SandboxObserver` for anyone watching someone else's sandbox, who sees what its user sees, without joining it (the
  table's URL is a read-only link). A page that names another build of the frontend
  (`?build=`) than the one served (`wire/FrontendBuild`, read from `index.html`'s stamp at startup) is closed with
  `4002` (`GameSocketHandler.NEW_BUILD`) before it gets anything, and reloads; a page that names none (the dev
  server's) isn't checked. `ConnectionPool` is the `ProjectionSink`; each `LiveConnection` sends from its own queue,
  and one without a viewer gets none of the game's frames, and the chat only in a lobby. Client messages: `ping` (answered with `pong`;
  the client pings every 20 s, and `ConnectionPool.sweep` closes a connection silent for
  `frakkin.socket-silence`, 60 s, so its user shows as away, and with `4009` (`IDLE`) one whose user didn't touch the
  game for `frakkin.socket-idle`, 30 minutes: any message but a ping is his, and a ping with `active` (he used the page
  since the last one)); the room's commands (`join {as}`, `leave`, `start`,
  `kick`, `cancel`, `takeSeat`, `vote`, `withdrawVote`, `rematch`, `objective`, `options`, `pace`, `closeSeats`: a change reaches everyone as the room, a refusal
  only the connection, as `refused` with why); and at the table only (`rejected` `INVALID` without a viewer):
  `status`, `history`, `submit` (token, event: an answer to the pending decision, or an `AnytimeEvent`, which
  `GameSessions` runs ahead of it, with the player of the connection, the one it names in a sandbox), `choose` (token,
  option index), `say` (in a lobby too), `undo`, `revealWaitedFor`, `inject`, `reportProblem` (see `problem/`), `saveNotes` (see `notes/`), `autoPass {modes}` (every
  toggle of the player's, no token: a setting, not an answer; an unknown toggle, or a mode it doesn't take
  (`PassToggles.allows`), is `INVALID`), `cardsAhead {event}` (the `PlayCardsIntoSkillCheckEvent` the engine answers
  the player's queued decision with, none to take it back; no token, a seat's player only, `INVALID` when the engine
  judges it so). Server messages: `game` (token,
  projection), `update` (the new entries of the log, and `interim`, the games between its lines, see
  [projections.md](projections.md); if building them fails, the move goes out without them), `log` (the whole log, at a
  connection and after an undo, without them), `report` (the `GameReport` of an ended game: on a new connection after the log, and to
  everyone with the command whose entries hold `GameEnded`; `GameSession.report()` reads it once per sequence, so an
  undo takes it back), `clock {seats: [{playerNumber, left}]}` (a live game's, see `game/`), `rejected`, `pong`, `chat`, `chatLog`, `chatRejected`, `room` (the `Lobby.Room`, written by
  Spring's `JsonMapper`), `refused`, `problemReported`, `problemRefused`, `notes`, `notesRefused`, `autoPass {modes}` (a player's or a sandbox
  user's toggles in the game, to his connection, under the game's lock so they arrive in the order they changed). A new
  connection at the table gets `game`, then `log` (then `report`), then `autoPass` (a player or a sandbox's user), then
  `clock` (a live game's), then `notes` (a player), then `chatLog`, then `room`; in a lobby, the `room`, then `chatLog`. The socket is the only way
  the page hears of the room (a rename isn't pushed). `RoomBroadcast` sends `room` to every connection of the game on a `RoomChanged` event: `Lobby` publishes one
  after each change it commits, `GameSessions` when a command ends the game, and the handler when a user's first
  connection opens or his last closes (`ConnectionPool.add`/`remove` say so: who is online). It builds and queues a
  game's rooms one at a time (striped locks), so two changes at once never leave a table with the older one; a room
  that can't be built closes the connections it was for (1011, or `4007` when the game was deleted since), and none is
  pushed once the server stops. A closing
  connection's writer runs the handler's close in its own thread, so `LiveConnection.close` doesn't interrupt it there:
  the room's database calls would fail. After any other close (a lost network, a server that stopped) `GameSocket`
  tries again 3 times, then stays closed until its user reconnects. A game that can't be opened
  (e.g. saved by another `FORMAT_VERSION`) gets `rejected` (`UNAVAILABLE`, with the reason) and then the close 1008
  (`LiveConnection.closeAfterSending`), after which `GameSocket` doesn't reconnect; the page shows the reason, and a
  lobby's room its `unavailableReason`.
- `history/` - `PlayerHistory`: the running games a user holds a seat of (the one moved last first, each with its seat's
  character), and the finished games he played (held a seat of: the participant's seat at the end, or his last
  `seat_holder` row, so the games from before `V4` count too), never a sandbox, the last first, each
  with its seat's `seat_result` (none for a game of an older format) and whether he held the seat to the end.
  `GET /api/users/{id}` (`ProfileController`, anyone logged in): the user's name, when he was created, his running games, his last 200
  finished games, his `statistics`, his `achievements` (on his own page all of them, with what counts toward the next tier; on someone else's only the unlocked), what he chose for the page (see `profile/`) and `averagePbemResponseSeconds` (`response_time` over the responses of his last 10 play-by-email games
  played to their end, none before the first), never his email. `SiteHistory.lastGame`: the site's last game won by a side, each seat with its holder at the end and its
  `seat_result`.
- `statistics/` - What the games of a person add up to (`app_user.statistics`) and those of the site (`site_statistics`, one
  row), both `V73` and of one shape, `Statistics`: per objective the sandboxes created and, apart, the regular and the
  practice games (`GamesPlayed`: core's counts, [projections.md](projections.md), and the ones only the backend knows).
  `GameSessions` adds a game in the transaction of the command that ends it, from the tally of the walk that also makes its
  report (`GameSession.tally`), so no page reads a journal; a tally that fails is logged and never keeps a game from
  ending.
  - A won game counts for everyone who held a seat: what he did there while he held it (`SeatHoldings`), and its end only
    for who held the seat then. The others left the game. A person who took a seat over filled it. `playedIn` counts the
    game once for each of them: what a figure of their play per game is over.
  - A game that is abandoned, or deleted by the cleanup before it ended, counts only as left, for whoever left it before:
    not what was played in it, nor that anyone filled a seat, nor for who held one until then.
  - A bot has no statistics. A sandbox counts only as created, by its user.
  - The site counts each game once (its length and end, live or not, its bots) and the rest for each person. What the
    table did together (`GamesPlayed.site`: the fleet's losses, the Destiny deck, the suspicions, and what only one
    objective has) only the site counts: a person's is empty.
  - The rows are locked in the order of the ids and the site's last (`StatisticsStore.add`).
  `V74__Statistics_of_ended_games`, a Java migration like `V60`, counted once what was stored then: the won games of the
  format it read, who left the abandoned ones (before `V75` deleted those), and the sandboxes not yet deleted. A new count starts at 0 for the games
  that ended before it, and only needs the format lock's update. A count or a constant renamed or taken out needs a
  migration of both columns, or nobody's statistics can be read any more.
  `GET /api/statistics` (anyone logged in) is the site's, and a user's come with his page.
- `achievement/` - What a person earns by playing (`app_user.achievements`, `V76`, `Achievements`: each tier with its game
  and time, and what the statistics don't count, the resources that ran out in his wins as a Cylon). `Achievement` holds a
  rule per constant: a count of his `Career` (his statistics over the objectives) with the tiers it reaches, or what one
  game shows (`GameTable.Finished`: his play in it, its report, and core's `Feat`s).
  - `GameSessions` awards them right after the statistics, in the same transaction, to who held a seat as the game ended:
    who left it before earns nothing by it, though what he did there counts in his statistics. Achievements that can't be
    read or a rule that fails are logged and never keep a game from ending. Nothing undoes an ending, so nothing takes an
    award back.
  - The tiers of a count go by how much of it a game brings a player, measured over the arena's games (all objectives, 3 to
    7 players), so that gold takes dozens of games. A tier that takes more since stays with who has it.
  - A practice game counts as any other. A sandbox never does.
  - The games that ended before `V76` were not read again: what the statistics count of them unlocks with the next game he
    completes, and what a single game earns doesn't.
  - `Room.achievements` are the ones a finished game unlocked, by seat.
  - A constant renamed or taken out needs a migration of the column, as the statistics' do (the same format lock).
- `profile/` - What a user chose for his page (`app_user.profile_customization`, `V77`, `ProfileCustomization`): a portrait,
  achievements and statistics in the order he shows them, a time zone and a bio of 64 characters. `PUT /api/me/profile`
  replaces all of it, and refuses (400, with the reason) what he hasn't unlocked:
  - A portrait takes the character's achievement, whose first tier is one finished game with him.
  - `Unlocks`: a slot for an achievement opens every 10 achievements and the tenth with all of them, a slot for a
    statistic every 5 finished games, 3 at most. The time zone and the bio are always open. Only his own page tells him
    what opens the next (`Profile.unlocks`).
  - Only an achievement he has can be shown. Each comes with its tier of the moment, never stored here.
  - `GET /api/users?search=&page=` (anyone logged in, both optional) lists the people whose names have the search in them,
    whatever its case, by name, each with his rank, his portrait and the achievements he shows: `ListPage`, 24 to a page,
    with the `total` found and the number of `pages`. A page there isn't gives the nearest one.
  - `Room.files` is what a lobby shows of each person in it, seated or observing (`ProfileStore.FileSummary`): his rank (the
    tier of `CHAIN_OF_COMMAND`), his portrait, his bio and the achievements he shows. A bot has none, and a game past its
    lobby none of anyone.
  - A constant of `ProfileStatistic` renamed or taken out needs a migration of the column (the same format lock).
- `chat/` - `Chat`: the public chat of a standard game, in `chat_message` (`V5__chat.sql`), apart from the journal.
  One chat for everyone at the table: the players and observers write and read it, whoever watches a finished game
  without being in it only reads. It starts in the lobby, where anyone with it open reads and its players and
  observers write. A message carries the seat its writer held then (none for an observer); the start closes the seats
  up and gives the lobby's lines the seat each writer plays (none for an observer or a user who left), but not its seat
  lines. At most 500
  characters, 5 messages per 10 s per user and game (in memory). The socket's `say` (`text`) posts one, and every
  connection of the game that reads it gets `chat` (`GameSocketHandler.readsChat`); a
  refusal goes back as `chatRejected`. A new connection gets `chatLog` (the last 3000, and the bots' lines among them on
  top) after the log (in a lobby, after
  the room), read once it is in the pool, so a message written meanwhile comes twice and the client keeps it once.
  A line said while the game runs has its place: `chat_message.sequence` (`V82`), the journal's size then, which stays
  on the server, since it would tell a player how many entries he isn't shown. A viewer gets `after` instead, how many
  entries of his own log came before it (`Chat.seenBy`): none for a lobby's line, one from before `V82` and one an undo
  went back past, which loses its place in the undo's transaction (`ChatMessages.undone`; a seat line gets the last one
  left) and goes to every connection again. The bots say their lines here too (`Chat.say`, `bot` on the line), as the
  user of their seat, with no rate limit, and only while the game stands where they thought of them. A line is
  `understood` (`V83`) where a bot at the table took it for one of theirs as it was said (`GameSessions.understood`,
  their own always): it is stored, since whom a line names may have left the game since. Its
  `lastSeen` is when the user was last there before this connection, or until when the server heard another tab of his
  that has the game open; none for a user who isn't in the game. A
  line names its writer by `userId` only: `chatLog` (`Chat.ChatLog`) carries the name of each user who wrote one of its
  lines once (`names`), and a `chat`'s writer is in the game, which the room names. Both go through the wire codec. An
  `admin` line is the site's own, without a user or a seat (`V14__chat_admin.sql`; the warning that a lobby or a
  running game is deleted soon, see `housekeeping/`), which the page names "Frakkin Toasters" as the play page's are:
  `Chat.announce` posts it, and the `Chat.Posted` event has `GameSocketHandler`
  send it as a `chat`, as each connection's viewer sees it. A seat line (`seatChange`, `V25__chat_seat_change.sql`) is the site's too: who took a seat
  or left it, and how (`TOOK`, `LEFT`, `VOTED_OUT`, `KICKED`, `BANNED`, `REMOVED`, `TIMED_OUT`), a bot too, never an observer's
  coming and going. It has the running game's seat. A lobby's has none, before the start or after it: the start closes
  the seats up, so a lobby's seat is no seat of the game. `Lobby` writes it with each seat
  change (`Chat.seatChanged`, in the change's transaction) and publishes its `Chat.Posted` once committed, after the
  room. Its user is the one who moved, so `chatLog` names him, and its text is empty: the page words it. A sandbox
  has no chat. `LobbyChat`: the play page's chat, for everyone
  logged in, in memory only (the last 64 messages, gone with a restart): `GET /api/lobby/chat` lists them oldest first,
  `POST /api/lobby/chat {text}` posts one under the user's name, with the same length and rate limits. A start (so each
  deploy) opens it with the site's welcome, an `admin` line without a user ("Frakkin Toasters": "Welcome to the fleet.
  Good hunting."), which rolls out like any other. No socket: the page polls.
- `problem/` - `ProblemReports`: the socket's `reportProblem {text}` ("Report a problem" on the table) stores the
  text (1 to 1000 characters), the game, the user and the journal's last sequence in `problem_report`
  (`V6__problem_report.sql`), and answers `problemReported {id}` or `problemRefused` with why; whoever can open the
  table may report, 20 times per game at most.
- `notes/` - `PlayerNotes`: what a player writes down for himself in a game, one text per user and game in
  `player_notes` (`V43`), at most 5000 characters. They are the user's, not the seat's: whoever takes his seat after him
  doesn't get them, and they are there again once he has a seat anew. A seat's player gets `notes {text}` at the table's
  connection, after `autoPass` (empty when he wrote none), and in every tab he has the game open in after each
  `saveNotes {text}`, all of his notes in place of the saved ones; a refusal (too long, not a seat's player) goes back as
  `notesRefused`. Saving goes on in a finished game, and is no move.
- `sandbox/` - `POST /api/sandbox {playerCount, seed?, objective?, options?}` starts a sandbox (any objective;
  `game_bundle.mode = SANDBOX`, a seeded
  engine, the caller its only participant, with the `Sandbox` viewer, who answers for whoever is asked, a set's
  players in its order; anyone else watches it as a `SandboxObserver`, who sees every card as its user does but isn't
  a participant: no `join`, answer, `undo`, `inject` or export; `GameSessions` takes answers only from a seat's player
  and a sandbox's user). The socket
  takes `undo` in a sandbox and from the host of a standard game (`GameSessions.undo`, the connection's user against
  `game_bundle.host_user_id`; not once the game is over): the engine goes back as [Engine](engine.md#engine) says, past
  the answers of the seats bots hold (`GameBundles.botSeats`) to a person's, and leaves its `Undone` trace with the host's seat (none in a sandbox), the rows after the kept entries are deleted and the
  trace appended, and every connection gets `game` and `log` again. `revealWaitedFor {token}` is the host's of a standard
  game alone (`GameSessions.revealWaitedFor`): the engine leaves its `WaitRevealed` trace, without the bots where a
  person is awaited too, and every connection gets the log's line as an `update` with the game it had. `inject` (a `SandboxEvent`) only in a sandbox.
  So is `botAnswer {token}`, from its user alone: the default bot answers the asked seat once from that seat's own
  view, with the user's token (`BotDriver.answerOnce`), and the connection gets `botAnswered {policy, reason}`.
  `GET /api/games/{id}/journal` exports a sandbox (`formatVersion`, `seed`,
  `playerCount`, `entries`) and `POST /api/sandbox/import` stores one as a new sandbox once the engine restores it.
  `DELETE /api/sandbox/{id}` (`Sandboxes.delete`, its user alone, finished or not) abandons it, which deletes it or
  keeps it for a report (`GameSessions.abandon`).
- Regression journals: `src/test/resources/journals/*.json` are sandbox exports, and `RegressionJournalsTest` checks
  that each restores. A bug found in the sandbox becomes a test: export the journal, drop it there, load it with
  `RegressionJournals.engine(name)` and assert. A fuzzer finding becomes one with `./gradlew :backend:test --tests
  '*FuzzJournalExportTest' -DfuzzJournal=4:117` (`fuzz-4p-117.json`; an Earth or Ionian game adds its objective, `:EARTH`
  written to `fuzz-4p-117-earth.json`, `:IONIAN_NEBULA` to `fuzz-4p-117-ionian_nebula.json`; with the options the fuzzer drew for it): the journal at the pause before the finding, the `input` that failed there (`player`, an
  `option` and/or an `event`) and what it has to do once fixed (`expect`: `runs`, `answers` or `restores`, see `Repro`
  in `fuzz/`), which `RegressionJournalsTest` checks per file. A fuzz journal that a `FORMAT_VERSION` change makes
  unloadable is deleted; the core test of its fix stays. A change that only adds types leaves the journals' entries as
  they are: their `formatVersion` goes up with it, and `RegressionJournalsTest` shows they still load. Such a change
  also carries the stored games over with a migration that raises their `format_version` (`V17__format_54.sql`, from
  53; `V24__format_56.sql`, from 55: a die roll's `RollFor` names what rolls it, `source`; `V26__format_57.sql`, from 56: the
  Ionian Nebula Objective Card; `V27__format_58.sql`, from 57: its trauma tokens; `V28__format_59.sql`, from 58: its
  allies; `V29__format_60.sql`, from 59: its basestar damage tokens; `V30__format_61.sql`, from 60: its Crossroads
  phase, Trial and elimination; `V31__format_62.sql`, from 61: the sandbox's setup that adds a destination reached;
  `V34__format_63.sql`, from 62: the FAQ's rulings, and an execution's hand discarded before, which old journals leave
  out as false; `V37__format_64.sql`, from 63: "Ragnar Anchorage"'s choice, `RagnarAnchorageEvent` with its Admiral and
  counts, which old journals leave out as zeros; `V40__format_65.sql`, from 64: "Gas Giant"'s viper, the CAG who picks
  "Training a Rookie"'s, and `LaunchShipsEvent`; `V41__format_66.sql`, from 65: the 14th Motive Card and
  `PlayerFact.AbilityLost`; `V42__format_67.sql`, from 66: `OfferTraumaDiscardEvent`; `V49__format_68.sql`, from 67: the New Caprica Objective
  Card; `V50__format_69.sql`, from 68: New Caprica's phase, board and stacks, and the sandbox's
  `RelocateCivilianShipEvent`; `V51__format_70.sql`, from 69: the President's roll on New Caprica; `V52__format_71.sql`,
  from 70: the New Caprica board's actions, occupation forces and stacks; `V53__format_72.sql`, from 71: the New Caprica
  Crisis Cards, their deck and their events, for every game but a New Caprica one, which has no set-aside deck and is
  abandoned; `V54__format_73.sql`, from 72: Galactica's return and the Admiral's order to leave, and
  `ExecuteEvent.leftBehind`, which old journals leave out as false; `V56__format_75.sql`, from 74: the trace
  `WaitRevealed`; `V58__format_76.sql`, from 75: the trace `TimeAdded`; `V61__format_77.sql`, from 76: the game options in `GameStarted`, written into the old
  ones with the Personal Goals and the Final Five they were played with, which `OptionsMigrationTest` runs; `V62__format_78.sql`, from 77: who
  rolls a die, `roller`, which old journals leave out, and `DieRollerChanged`; `V63__format_79.sql`, from 78: how many characters
  each player bans, `bansPerPlayer` for `playersBanCharacters` (8 in a started game, which none ever got past, the most of
  5 in a lobby, whose resources it brings within 3 as well), which `OptionsMigrationTest` runs too;
  `V64__format_80.sql`, from 79: the window before a reroll and the events of the BoardGameGeek FAQ's rulings;
  `V65__format_81.sql`, from 80: the events of its unofficial answers; `V66__format_82.sql`, from 81: the draws picked at
  once; `V68__format_83.sql`, from 82, and `V69__format_84.sql`, from 83: the option `waitForInterrupts` (`V68` had it the
  other way round), off in the open lobbies and on in the started games; `V70__format_85.sql`, from 84: the abilities asked for after the
  cards, and that option off in the running games; `V71__format_86.sql`, from 85: the two together again, in a window that
  opens anew after a play; `OptionsMigrationTest` runs both; `V72__format_87.sql`, from 86: the ability among the answers
  to the question for the cards, which old answers leave out; `V79__format_88.sql`, from 87: the option `startingCylon`,
  which old games leave out; `V80__format_89.sql`, from 88: where "Headstrong" makes a discard random, which old games
  leave out, as they do every use of an ability that acts by itself; `V84__format_90.sql`, from 89: `startAsCylon` for
  `startingCylon` where that was the host in the first seat, which `OptionsMigrationTest` runs; `V85__format_91.sql`, from 90: the
  players' bans all at once and in secret, where a game in the middle of its bans in turn goes on with the ones made,
  which `OptionsMigrationTest` runs too), so the deploy abandons none of the other objectives' games. A change of a component whose stored JSON a migration can rewrite carries them over
  too, with the journals here rewritten alike (`V20__format_55.sql`: an interrupt card answer's `card` into `cards`;
  `V55__format_74.sql`, from 73: `AllyFact.AllyEncountered.placedBy`, taken from the encounter's ally's latest
  earlier `TokenPlacedOnAlly` in the same game, which `AllyPlacerMigrationTest` runs on a schema of its own from the
  version before). A rolled back deploy can't open them, as any game the new version started. A journal can't
  check a fix that changes what an earlier event queued (a decision offered without an answer, a stale queued event):
  the journal records the followup, so a restore queues it again whatever the fix. Such a fix has its core test only.
  `-DwriteExampleJournal` writes the example journals anew: `scripted-turns.json` (`ScriptedTurns`) and the sandbox
  games of `ExampleJournals`, each stopped inside what it keeps restorable through the codec, with an input that has to
  `restore`: a set of decisions partly answered in an interrupt window (`set-interrupt-window.json`) and before a skill
  check (`set-cards-before-check.json`), and "Political Prowess"' choice after its window
  (`window-political-prowess.json`).
- `bot/` - `BotDriver` plays the bot seats of the running games (see [Bots](bots.md#backend)): `GameAdvanced` queues a
  task for each bot seat it names, which looks through `GameSessions.botView`, folds the log and the chat into the seat's
  `BotMemory` (Caffeine, by game and seat), has the bots of the table say what they have to say, thinks off the lock and
  answers at once with its token through `submit` or `choose`. One task per seat, run again when the game
  advanced meanwhile, and one that only talks where the game asks no bot, as after a person's line (`Chat.Posted`).
  The bots of a table think one at a time. `frakkin.bots.talking` (on) keeps them all silent when off. A stale token drops the answer; any other refusal is logged and answered with the first listed
  answer. The sweep (`frakkin.bots.sweep`, 30 s, and at `ApplicationReadyEvent`; `frakkin.bots.sweeping`, off in the
  tests, whose contexts share one database) wakes the bot seats a running game waits for that have no task.
  `BotUsers.free` picks a bot of a preset that isn't in the game, one that never held a seat of it first, so the names
  don't wander between seats.
- `housekeeping/` - `Cleanup` (`frakkin.cleanup-cron`, every 5 minutes) deletes a lobby that didn't start within
  `frakkin.lobby-age` (48 h, from its creation; a cancelled one too; an open one's chat gets an `admin` line when it has
  less than 24 h left, "This lobby will be deleted in less than 23 hours if its game hasn't started by then.", and only
  one: the sweep skips a lobby whose chat has an admin line already), a running standard game that had no move for
  `frakkin.game-rest` (7 d, `updated_at`, which every move's summary sets, and a seat that changes hands, which
  gives its new player the time; a problem reported from it goes with it; its chat gets an `admin` line when it has
  less than 24 h left, "This game will be deleted in less than 23 hours if no move is made by then.", once per stretch
  without a move: a warning posted 6 d or more after its last move counts, so a move gets the next one, and the
  lobby's from before the start doesn't count) and a sandbox that is finished or had no move for
  `frakkin.sandbox-rest` (24 h, `updated_at`), the latter only while nobody has it open and never once a problem was
  reported from it (the report needs its journal). `GameSessions.delete` checks again and deletes under the game's
  lock (`GameBundles.delete`: every row of the game; a finished game whose rematch it was offers a new one), drops the
  session and closes the connections with `4007`. Each sweep also drops the ended games and sandboxes nobody has open
  from memory (`GameSessions.releaseAll`). Once the app has started (`ApplicationReadyEvent`, so after each
  deploy; `frakkin.cleanup-on-start`) it abandons the running games of an older `FORMAT_VERSION`, which this version
  can't play, and so deletes them (`GameSessions.abandon`). A lobby has no format until its start,
  so it outlives a deploy that raises it. Only older ones: a deploy that fails starts the previous version again
  (`deploy/deploy.sh`), which leaves the newer games alone.
  A failure there is logged and never stops the app. `ActivityLog` logs at INFO every 5 minutes (`frakkin.activity-log`)
  the games cached in `GameSessions`, the connections (`ConnectionPool.summary`) and the bots at work
  (`BotDriver.activity`: their seats and tasks, the answers dropped as stale and those the game refused).
- Flyway migrations in `src/main/resources/db/migration`. The finished games stay for good, so a query of `game_bundle`
  that isn't by id needs an index (`V39__game_bundle_indexes.sql`: the live games, the last one won, the rematches),
  never one on `updated_at`, which every move changes: each move would write every index of the table.
  The tests (`BackendTest`) run against a Testcontainers Postgres with the `dev` profile; `LiveGameTest` drives real web socket clients and restarts the server mid-game, and
  `SandboxLiveTest` plays, undoes, exports, imports and deletes a sandbox (`GameSessionsTest` the host's undo). `SeatsTest` covers the seats, votes and host tools, `BotSeatsTest` the bots' seats (added and removed by the host, a seat handed to a bot, the abandon once no person is seated, votes and the game limit without them, their names), `BotDriverTest` a person and three bots through `GameSessions` to the ending (an eviction, a restart's lost tasks woken by the sweep, a host's undo, one that goes back past the bots' answers to his own, a stale answer dropped, a policy that throws, the seats as the start closed them up), `BotLiveTest` bots beside a socket client, answering only when asked and after the pace, `PassSettingsTest` the auto-pass toggles (copied defaults, a pass, a stored "Pass once" of a toggle that no longer takes it, a change at a pause, a seat that changes hands, a sandbox's one row), `CardsAheadTest` the cards chosen ahead (put in as the engine reaches the player, only his projection showing them, judged, taken back, a "Pass once" stored used up, as it passes and as the cards drop it, in a sandbox too, a seat that changes hands), `AutoPassMigrationTest` V19's recommended defaults, `UniqueNameMigrationTest` what V21 deleted and V22's times, `GameLimitTest` the games per user, `ReleaseTest` which games stay in memory with nobody there (a running game; not an ended one, an abandoned one kept for a report, or a sandbox, each restored from its journal), `MemoryLiveTest` what closing the connections does to them, `CleanupTest` what the
  cleanup deletes and warns and what the start's cleanup retires and records, and `CleanupLiveTest` the warnings a
  lobby's and a running game's connections read and the connections it closes (the
  tests' `config/application.yaml` turns its schedule and the start's cleanup off: the contexts share the database, and
  each sees only its own connections), `ProfileControllerTest` a user's page, `ResponseTest` the
  responses of a journal and `ResponseTimesTest` whose they are and their average on the page,
  `ResponseTimesMigrationTest` `V60` on a schema of its own, `StatisticsTest` whom a game's end counts for (a seat that
  changed hands, a bot, an abandon, a sandbox, practice games apart) and `StatisticsMigrationTest` `V74` and `V75`, `EliminatedSeatsTest` the last character of an eliminated seat in the lists and `EliminatedSeatsMigrationTest` `V81`, `AchievementsTest` the rule of each
  achievement and `AchievementStoreTest` whom a game's end awards and who sees what, `ProfileCustomizationTest` what is
  unlocked when and `ProfileStoreTest` what is saved, refused and listed, `NotificationSettingsTest` the
  notification settings, `NotifierTest` who is told of a move and when, `LockedPhoneTest` who is told once
  a silent connection is given up, `WebPushTest` the encryption (the RFC's example) and the signature,
  `WebPushSenderTest`, `PushSubscriptionsTest` and `NotificationMailTest` the rest of `notify/`, `PresenceLiveTest` who is
  online, when he was last seen (also as the server stops), the silent and the idle close and the two connections per user, `NotesLiveTest` a player's notes (every tab of his, nobody else, their limit, a seat's next holder), `SeatsLiveTest` the reconnect on a seat change, the
  room pushes, the closes of a user out of the game, an outsider of a running game and the read-only link,
  `LobbyLiveTest` the lobby over the socket (joining, a refusal, the start's reconnect, the cancel, a ban, the
  rematch), `NewBuildLiveTest` the close of a page of another build. `TestClient.lobby` and `start` set a game up
  through the sockets. `LiveGameTest`, `SandboxLiveTest` and `GameSessionsTest` play `ScriptedTurns`
  beside an engine in memory, which asks for every answer, so they turn `frakkin.take-only-answers` off;
  `OnlyAnswersTest` plays with it on. A live game's clock: `SeatClockTest` its arithmetic, `LiveClockTest` through its own
  `GameSessions` and `Lobby` with a clock it moves (who pays, a restart, an undo, a timeout, the votes for more time),
  and `ClockLiveTest` who is sent it over the socket and when.
- CI and deploy (`.github/workflows/ci.yml`, its header lists the secrets): `build` runs `./gradlew build` and keeps
  the jar, `e2e` plays `npm run e2e` against that jar with the `dev` profile and a Postgres service on 5433, and on
  master `deploy` uploads the same jar with the `Dockerfile` (which packs a built jar, it doesn't build one) to the
  VPS over ssh and runs `deploy/deploy.sh` there: it builds the image, runs it on the host's network (the VPS's
  Postgres is at localhost) with `~/frakkin-toasters/app.env.next`, waits for `/api/login/providers`, and keeps the
  settings as `app.env` once the app answers; otherwise it starts the previous image with the previous `app.env` and
  fails. The wrapper (`gradlew`, `gradle/wrapper/`) is in git for the runners.
