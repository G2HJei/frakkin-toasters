# Roadmap

What is left after the Kobol and the Earth game, in order: first what a public launch still needs (milestones E and F), then the
long term (G onwards). What is done is in `CLAUDE.md` ("Status") and the `agents/` topic files, and the finished
milestones A to D are in this file's history. Rewritten 2026-12-03 against `master` (`47e2968`), with the done parts
of E and F taken out.

This is a roadmap, not a work order: each milestone gets its own `<topic>-plan.md` (context, decisions, phases that
end green) before it is built, and the file is deleted once the plan is executed: what it decided lives on in
`CLAUDE.md` and its `agents/` topic files. When a milestone is done, remove it from here and fix `CLAUDE.md`'s "Status"
section in the same change.

The site's `/roadmap` page (`frontend/src/pages/RoadmapPage.tsx`, its `WAYPOINTS`) is the players' version of Part 2.
It is shorter and has no technical detail. When a plan is added, dropped or changed in one, change the other too.

## Principles

- **Legal moves come from the engine.** The browser holds no rules (`CLAUDE.md`, "Architecture"). Whatever needs "what
  can this player do now" asks `core` (`LegalAnswers`): the table, the fuzzer, and later the bots and the push
  notifications.
- **Every input sends one of the engine's answers** as it was listed (`input/answers.ts`), and the engine judges it
  again. A bot is one more client of that path, not a way around it.
- **Options and variants are setup, judged by `core`.** The lobby only collects them. The game's start records them
  in the journal, the processors read them, and the projections show them. An option that could leave a decision
  without a legal answer is refused when the game starts, not discovered mid-game.
- **Each milestone ends green** (`./gradlew build`, e2e where it touches the table, the fuzzer where it touches the
  rules) and updates `CLAUDE.md` and the `agents/` topic files.

---

## Part 1: to a public launch

The rules, the table and the sessions are done. What stands between them and "anyone can sign up and play a whole game"
is looking back on a game (E) and a place that runs it for real players (F).

### E. Replays, review and bug reports

- **Replay viewer**: any finished game, stepped through scope by scope with a slider and the log beside the board,
  from any viewer's projection (each seat, an observer), and with every card revealed once the game has ended. Today the
  read-only link shows a finished game's end and its log. Replay only applies facts and never re-runs processors (the
  journal's rule), so a viewer is a restore to scope N plus `LiveUpdateProjection` per step. A long game has thousands
  of facts, so scrubbing needs keyframes (states kept every N scopes) or a forward cache, not a replay from the start
  on every move of the slider.
- **Export a game's journal** from the table, with its format version, for a bug report. Only a sandbox exports today
  (`SandboxController`).
- **Report a problem at this point**: "Report a problem" (D) stores the text with the journal's last sequence. Still
  missing: the viewer's last rejection attached to it, and a way to turn a report into a regression journal.

*Exit:* a bug report from a player can be turned into a `RegressionJournals` test by pasting it.

### F. Ship it (ops and compliance)

Done already: the CI (`.github/workflows/ci.yml`: build, e2e against the built jar, deploy of master to the VPS with a
rollback, `deploy/deploy.sh`), the socket heartbeat, the email login, the Terms of Service and the Privacy Policy on
`/about`, the host's remove and ban, one socket per user that closes after 30 minutes without him, at most 8 games per
user (sandboxes included, `GameLimit`), the deletion of lobbies that don't start within a day and of sandboxes that are
finished or had no move for a day (`housekeeping/Cleanup`), and a summary of the cached games and the connections in
the log every 5 minutes (`ActivityLog`). Left:

- **Nightly fuzzer**: a scheduled workflow that runs `./gradlew :core:fuzz` in batches and keeps `fuzzer-report.md`.
  A finding other than the valid "Brig" stall fails the run.
- **Environments**: there is only production, the CI's `production` environment. Missing: a staging environment, and
  HTTPS and the reverse proxy in the repository (`deploy/` runs the app on a plain port). The proxy has to pass web
  sockets with idle timeouts above the heartbeat (the client pings every 20 s, the server sweeps every 15 s). One node is
  enough, because the `GameSessions` lock is per node. Scaling out needs sticky routing by game id or the lock in
  Postgres (see N).
- **Limits**: per-user rate limits on the lobby and sandbox endpoints (only the chats, the problem reports, the email
  login codes and the number of games a user plays at once are limited today).
- **Data and backups**: Postgres backups with a restore test. A **journal-format migration story**: `JournalCodec`'s
  `FORMAT_VERSION` (52 now) refuses to open games saved by another version (`UNAVAILABLE`), and each start of a new
  version abandons the running games of an older one (`Cleanup`; a lobby has no format until it starts). That is acceptable in
  development but not for real games. Freeze the format at launch, as late as possible. After that, only additions
  (new facts and events), and no game is ever refused.
- **Observability**: structured logs with the game id, a metric for rejected inputs and for rollbacks (a rollback is a
  bug: alert on it), and the `FrakCallTheAdmiralException` stack kept with the journal position.
- **Privacy and legal**:
  - Account deletion that keeps other players' finished games intact: the projections name the user "deleted player".
  - A copy of a user's data on request.
  - The Privacy Policy doesn't say yet how long games are kept: a lobby that doesn't start and a sandbox that is done
    with are deleted after a day (`Cleanup`), every other game is kept.
  - The final wording and the lawful basis need review by whoever acts as DPO or legal counsel.
- **Moderation**: report a user, and an admin's tools to remove content, games or accounts, which the terms reserve but
  nothing implements.

*Exit:* a public staging environment where an invited group plays a full game, and a rollback or an error pages the
author.

### Order

```text
E replays ───────────────────────► launch
F CI ✓ ── staging, limits, backups, format freeze ──┘
```

E and F are independent. F's staging gates inviting players, and the format freeze is the last step before launch.

---

## Part 2: long term

High level only. Each is a separate project. They are in the order they are planned: the other objectives, then play
by email with the bots right behind it. What each one needs is in "Order and dependencies" at the end.

### G. Lobby options and official variants

The host chooses them before the start. Nothing is uploaded: every option and variant is built into `core` and covered
like the base game. All of them need the same groundwork first:

- **Game options as a setup parameter**: a record carried by `StartGameEvent` (in its fact, so a restore and a replay
  know it), read by the setup (`StartGameEventProcessor`), the deck builders and the processors a variant changes. The
  lobby stores it, the room and the table show it, and the labels word it. The objective is the first such parameter
  already, on its own (`GameStarted` holds it, the room's pick sets it): the record takes it over.
- **The fuzzer and the regression journals per option and variant**, because each one is a different game that has to
  end. The format freeze (F) makes a later option an addition: an unknown option can't appear in an old journal.

On that groundwork:

- **Character bans**: characters the table leaves out of the pool before the first pick. `SelectCharacterEvent`'s
  pools (military leader, political leader, pilot, support, Cylon Leader) shrink. Rule A3.7.2 (Choose and Place
  Characters) makes a player pick from the type that is most plentiful among the characters left (support characters
  and Cylon Leaders aside), so the start refuses a ban list that could leave a seat with no legal pick. Variant A4.2 (Character Selection: choose freely, without A3.7.2) can be a separate option.
- **Extra starting resources**: a starting value per resource (fuel, food, morale, population) above the rulebook's,
  within the dials' 15. Choose it for new players or as a handicap. The start's facts already set the resources, so only
  the values change.
- **Expansions' components**: base only, Pegasus, Exodus and Daybreak, added one by one. Today every component of the
  in-scope set is in. Each brings its rules: the Crisis deck's composition (141 cards today), which characters are
  picked from, Pegasus in play or not.
- **Official variants** from the Appendix's section A4, each a set of setup and rules changes:
  - *Cylon Attack Cards* (A4.1): play without the Cylon Fleet board. The "CAG Chooses" Crisis and Super Crisis Cards
    come out, and 19 Cylon attack cards go into the Crisis deck and 2 into the Super Crisis deck. The CAG's Title
    Card and Exodus' alternate Admiral Title Card come out, as do the vipers Mk VII. There are 8 vipers and 16 raiders,
    no pursuit track, and civilian ships can't be escorted. A nuke aims at a basestar, with a new row in the Attack
    Table. The combined rulebook removed these cards (A2.7.2), so their constants, their followups and their images
    are all new: `materials-sorted/` holds 136 Crisis and 11 Super Crisis Cards, none of them attack cards.
  - *Fully cooperative* (A4.6): no Loyalty deck and no Cylon player. Five Quorum Cards are removed ("Encourage Mutiny",
    "Release Cylon Mugshots", "Assign Arbitrator", both "Arrest Order"). The fleet starts with 8 fuel, 7 food, 9 morale
    and 10 population, and the Admiral with one nuke. Each player draws one Skill Card fewer and chooses which. A player
    in the "Brig" still draws a Crisis Card.
  - *Two players* (A4.7): one character each, and no "Sharon 'Boomer' Valerii". No Loyalty Card is dealt at setup. At
    the Sleeper Agent phase, a deck of one "You Are a Cylon", two "You Are Not a Cylon" and one more "Not" for each
    resource in the red is dealt one card each.
  - *One player* (A4.8): a main character who holds both the Admiral and the President, and an assist character who
    is never on the board. The assist character lends his once-per-game ability and a Skill Card draw, and holds
    Loyalty Cards that may be revealed after a heavy raider activation. Negative abilities are ignored.
  - Variants for one and two players need the lobby to start below `Lobby.MIN_PLAYERS` (3) when one is chosen.
  - Candidates, if wanted: the unofficial Research Lab (A4.3) and Pegasus (A4.4) variants, and any optional rule the
    combined rulebook marks that isn't in yet. Allies for All Seasons (A4.5) waits for the Ionian Nebula's allies (H).

### H. The other objectives

Both are out of scope today (`CLAUDE.md` "Scope"); Earth is done (2026-12-05). Each objective is a bundle of rules,
components and setup. The engine has the seams Earth used: the objective as a start parameter (`ObjectiveCard`, the
lobby's pick), setup by objective (`StartGameEventProcessor`), `Location`'s areas, the boards in `BoardsHolder`, and the
table's layout per objective (`layoutFor`). Earth's way is the model: list what the objective touches, show after each
phase that a Kobol game's journal doesn't change by a byte (the fuzzer's digests per seed), and open it in the lobby
last.

1. **New Caprica**: the New Caprica board and its locations (Detention, Resistance HQ, ...), its Crisis Cards and the
   occupation forces. A new board, new locations, new damage and loss rules: the largest change to `Location` and to
   the board's layout.
2. **Ionian Nebula**: trauma tokens, allies, Crossroads Cards and the alternate basestar damage tokens. New state per
   player (trauma), new decks, an "ally" component and new kinds of decision. It touches the projections: a player's
   trauma is hidden.

The rules the code notes as "out of scope" come back with their rulebook sections, the ones with blue and green
backgrounds. After both: the **BSG Campaign** (Appendix A5), which plays the objectives one after the other with the
changes between them (Earth at 13 distance).

### I. Play by email

A game that runs over days or weeks: nobody has to be at the table at the same time, each player answers when they
can, and a mail tells them when the game waits for them. It needs a launched site (F). The site already sends mail
for the email login (`SmtpLoginMail`).

- **The pace belongs to the session, not to the rules.** The host opens a lobby "by email" with a deadline per move
  (in days), and the lobby lists those games apart from the live ones. `core` doesn't know the difference: a game by
  email has the same journal. An idle game isn't free: `GameSessions` keeps a running game in memory until a restart
  (about 0.4 MB, 0.7 MB for a 40-round game), for the cards chosen ahead for a skill check, and drops only the ended
  games and sandboxes nobody has open. Games that last weeks may want an idle running game dropped again and restored
  from its journal on the next request, which loses only those cards.
- **"Your move" by mail**: when the game asks a seat whose user has no connection (`Presence`), the backend mails them
  a link to the table. One mail per game until they answer, never one per interrupt window, and as an option a daily
  digest of every game that waits for them. The mail names the game and the step it waits at, never a hidden card.
  The answer is given at the table, like any other (Principles). Today the only "your move" is the browser's
  notification while the tab is open and connected (`table/notify.tsx`), set per browser: a tab whose user doesn't use
  it for 30 minutes loses its connection, and with it the notification. The mail settings are the user's, on the
  server (`users.settings`): on or off, per game or for all, the digest, and an unsubscribe link in every mail.
- **Deadlines and silent seats**: a reminder before a move's deadline. Once it passes, the room puts the vote to vacate
  the seat (`VACATE`, D's seats) to the other players, and with the bots (J) a bot can take the seat instead of the
  game waiting for a new player. A deadline never answers for the player: an answer in their place would be a new
  rule, like the clock (K).
- **Coming back to a game**: the log marks the first entry since the player's last visit, and the chat they missed.
  The lobby's "my games" lists the games that wait for the player first, with since when. The cap of 8 games per
  user (`GameLimit`) has to allow for players who keep several games by email going.

*Exit:* a game played to its end over several days by players who were never at the table at the same time, with the
mails as their only prompt.

### J. Bot players

Out of scope until 2026-12-03 (the old open question 7). They are now on the public roadmap.

Done already: the bot's frame in `core` (`bot/`, [bots.md](agents/bots.md)): a bot answers from its seat's projection
and its memory of the seat's log, only what the engine lists, and never throws; `ArchitectureTest` holds it to what
its player sees, and the projection's skill check no longer gives away a "Jury Rigged" played before it. The arena
(`./gradlew :core:arena`) plays bots against bots through the fuzzer's playout and writes `bot-report.md`; bots of the
default policy play every game to an ending. In the backend the bots are users who hold seats like anyone (`V23`):
the host seats them in his lobby or a vacant seat and removes them, a player may leave his seat to one, and a game
needs a person (at its start, and it is abandoned once none holds a seat). `BotDriver` plays them after each update
that asks them, off the game's lock and after a pace, with the seat's token, so a stale answer is dropped; their
choices are inputs like any other, and their randomness is their own. The lobby and the table have the tools for
them (a "bot" chip, the waiting line naming the bot, the last person's warning), "Practice against bots" starts a
game of the user and bots, and the sandbox's "Let the bot answer" shows why a bot answers as it does. The bots have
their estimates: a table of what each outcome of a card does, measured through the processors and held in step with
the cards by a test, a value of the humans' position that makes the same loss weigh more when a resource is low, the
odds of a skill check, and each player's suspicion with the bot's own exposure; the arena reports the stakes of the
checks and how suspect the true Cylons look against the humans. The bots play the skill checks and the crises: a
human weighs each set of his cards by the odds and what each result leaves the humans, a hidden Cylon sabotages
where the stakes pay for the exposure, and the section, card and "Declare Emergency" choices go by the same values;
the arena reports the checks the hidden Cylons flipped. The Cylons play their side: a hidden Cylon reveals when his
power and the rounds in the open do more than he does hidden, or at once where it wins, he is exposed or an
accusation sent him to the "Brig"; a revealed Cylon goes where his action hurts most; a Cylon Leader plays the team
his Motive Cards favour and reveals them as soon as he may. Humans accuse and send to the "Brig" the players they
suspect, every target of an effect (the "Brig", an execution, a title, a look at a Loyalty Card) goes by the same
suspicion, and the arena reports why and when the Cylons reveal and how many the humans brig first. The bots play the
rest of the game: the move by the action it is for, each action by the threats on the board ("FTL Control" by the
crises a jump skips), combat, the nuke and the vipers, the destinations and the looks at a deck, draws and discards,
every interrupt window and roll ability, character selection, and the abilities with a choice, a once-per-game one
kept before the Sleeper Agent phase; the default policy answers under 1% of the arena's decisions, the rare kinds the
report lists. Left:

- **A seat a bot holds**: a bot for a seat whose player went silent in a game by email (I); practice games meet G's
  one-player variant.
- **Playing well**: the presets tuned in the arena, bot against bot, until both sides win often with "Steady" in every
  seat (the humans win 3% now); then search with determinization over the hidden cards.
- Bots in ranked games and tournaments are an open question.

### K. Ranked games, history and tournaments

These need E's replays and a launched site (F).

- **A player's record**: a user's page lists the games he plays and his finished games, each with his character, and
  for a finished one his side and outcome (`seat_result`, the characters written as they change, the rest when a game
  ends). Left: links to the replays (E), and his record per side (how often he won
  as a human and as a Cylon).
- **Ratings**: hidden teams make this harder than a duel. The rating is per side (human or Cylon), and a player's side
  is known only at the end (a Sleeper Agent changes it mid-game). Decide which games count: finished, not abandoned,
  never a sandbox. Decide too what a seat that changed hands counts for (an open question). A ranked game fixes its
  options (G) and stays unseeded (D: the room would tell the decks).
- **Spectators with a delay**: an observer is sent every update at once, so in a ranked game or a tournament an
  observer could pass hidden moves to a player. Delay the observers' stream (in `ConnectionPool`).
- **Tournaments and private groups**: invites, groups, scheduled rounds of many tables at once, and the standings.
  Tournaments need a **clock**, which D left out on purpose. A seat whose time runs out needs a rule: a vote as today,
  or a bot (J).

### L. Mobile app and push notifications

- **Push notifications**: today the "your move" notification is the browser's own, and only while the tab is open,
  hidden and still connected (`table/notify.tsx`); play by email (I) adds the mail. Web Push (a service worker and
  VAPID keys) reaches a closed tab or an installed app at once. It is one more channel for I's prompt, sent when the game asks someone with
  no live socket and set in the same settings, and it adds a vote on their table and a game they joined starting. A
  subscription is stored per user and device. On iOS, Web Push needs the site installed on the home screen.
- **An installable app**: a web app manifest and a service worker first (a PWA). A store app through a wrapper later,
  if the stores are wanted.
- **Finished replays offline**: the service worker caches a replay's journal.

### M. Learning and the table's comfort

- **A tutorial and challenge scenarios**: a guided first game (a fixed seed, a scripted setup, a tip at each step) is
  the biggest help for new players. It is built on the sandbox's setup events and the engine's answers, and later with
  bots in the other seats (J).
- **Table settings**: the animations always play (no setting yet), and ordering is by numbered clicks (drag and drop
  was left out in C). Settings live in the user's `settings` like the rest.
- **Sound and music**: an optional soundscape (the table is silent), sounds per event, muted by default.
- **Localization**: all wording is in `src/labels/` and never carries a card's printed text. That makes other
  languages cheap for the UI and hard for the cards, which need their printed text first.

### N. Platform

- **Public API for other clients**: the wire schema is already published at `GET /api/schema`.
- **Horizontal scale**: Postgres advisory locks per game instead of the in-process lock, and the sockets' fan-out
  through Postgres `LISTEN/NOTIFY` or Redis, so more than one node serves a game.
- **Analytics and balance**: from E's data, which characters, cards, options and objectives decide games. Random play
  says nothing about balance: the fuzzer's Cylons win nearly every game. Bots (J) give the first useful numbers before
  enough humans have played.

### Order and dependencies

```text
G options and variants ──► H objectives ──► BSG Campaign
F launch ──► I play by email ──► L push (the same prompt on another channel)
J bots ──► I (a silent seat), K (the clock's fallback), M tutorial with bots, N balance numbers
E replays + F launch ──► K ranked, history, tournaments
                    └──► L mobile and push
```

---

## Decisions that stand

- **The artwork and the rulebook** (2026-11-22): `materials-sorted/` holds card images and the rulebook PDFs that are
  not ours. They are fine for private play, which is the intent of the whole project. The PDFs ship with the app.
- **Format migration** (2026-11-22): freeze `FORMAT_VERSION` at launch, as late as possible. After that, only
  additions (new facts and events), and a game is never refused.
- **Defaults** (2026-11-22): the engine answers for a player only when the answer is the only option, and visible to
  all players, e.g. drawing Skill Cards from a fixed skill set (`takeOnlyAnswers`). A clock (K) would need a new rule.
- **Chat** (2026-11-22): only public chat. One chat for players and observers (2026-11-25).
- **Hosting** (2026-11-22): self-hosted on a single small VPS, free to sign up.
- **Bots** (2026-12-03): in, as seats and as practice opponents (J). This reverses "out of scope" from 2026-11-22.
- **Play by email** (2026-12-03): in (I), right after the other objectives, with the bots (J) right behind it.

## Open questions

1. **Ratings and seats that change hands** (K): who a game counts for when a seat was handed over, and whether an
   abandoned game counts at all.
2. **The clock** (K): only in tournaments, or in ranked games too, and what happens when a seat's time runs out (a
   vote, a pass, or a bot).
3. **Bots in ranked games and tournaments** (J, K): never, or only to finish a seat whose player left.
4. **A store app** (L): a PWA only, or a wrapper in the app stores as well.
5. **Deadlines by email** (I): the deadline a lobby offers by default, and whether a passed deadline only opens the
   vote or, once there are bots, hands the seat to one at once.

## Not in this roadmap

- Any rule change to Kobol play beyond what the fuzzer finds; the choices in `choices.md` stand until a playtest
  contradicts one.
- Private channels between hidden Cylons: the rules ban communication away from the table (see "Chat" above).
- Content that users provide: a file format for scenarios, decks or house rules. The options and variants are built in
  (G).
- Real-money features, ads, or a marketplace.
- Rewriting the engine's architecture (events, processors, ops, journal): it is the reason the rest is cheap.
