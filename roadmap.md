# Roadmap

What is left after the Kobol, the Earth, the Ionian Nebula and the New Caprica game, in order: first what a public launch still needs (milestones E and F), then the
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
  on every move of the slider. The table already plays a move line by line and replays its last 400 lines (the
  player in `table/player.ts` and the interim games, see [frontend-table.md](agents/frontend-table.md#playback)): a
  viewer steps through the same beats.
- **Export a game's journal** from the table, with its format version, for a bug report. Only a sandbox exports today
  (`SandboxController`).
- **Report a problem at this point**: "Report a problem" (D) stores the text with the journal's last sequence. Still
  missing: the viewer's last rejection attached to it, and a way to turn a report into a regression journal.

*Exit:* a bug report from a player can be turned into a `RegressionJournals` test by pasting it.

### F. Ship it (ops and compliance)

Done already: the CI (`.github/workflows/ci.yml`: build, e2e against the built jar, deploy of master to the VPS with a
rollback, `deploy/deploy.sh`), the socket heartbeat, the email login, the Terms of Service and the Privacy Policy on
`/about`, the host's remove and ban, two sockets per user that close after 30 minutes without him, at most 8 games per
user (sandboxes included, `GameLimit`), the deletion of lobbies that don't start within a day and of sandboxes that are
finished or had no move for a day (`housekeeping/Cleanup`), and a summary of the cached games and the connections in
the log every 5 minutes (`ActivityLog`). Left:

- **Nightly fuzzer**: a scheduled workflow that runs `./gradlew :core:fuzz` in batches and keeps `fuzzer-report.md`.
  A finding other than the valid "Brig" stall fails the run.
- **Environments**: there is only production, the CI's `production` environment. Missing: a staging environment, and
  HTTPS and the reverse proxy in the repository (`deploy/` runs the app on a plain port). The proxy has to pass web
  sockets with idle timeouts above the heartbeat (the client pings every 20 s, the server sweeps every 15 s). One node is
  enough, because the `GameSessions` lock is per node. Scaling out needs sticky routing by game id or the lock in
  Postgres (see P).
- **Limits**: per-user rate limits on the lobby and sandbox endpoints (only the chats, the problem reports, the email
  login codes and the number of games a user plays at once are limited today).
- **Data and backups**: Postgres backups with a restore test. A **journal-format migration story**: `JournalCodec`'s
  `FORMAT_VERSION` (77 now) refuses to open games saved by another version (`UNAVAILABLE`), and each start of a new
  version abandons the running games of an older one (`Cleanup`; a lobby has no format until it starts). That is acceptable in
  development but not for real games. Freeze the format at launch, as late as possible. After that, only additions
  (new facts and events), and no game is ever refused.
- **Observability**: structured logs with the game id, a metric for rejected inputs and for rollbacks (a rollback is a
  bug: alert on it), and the `FrakCallTheAdmiralException` stack kept with the journal position.
- **Privacy and legal**:
  - Account deletion that keeps other players' finished games intact: the projections name the user "deleted player".
    The user's push subscriptions (`push_subscription`) go with the account.
  - A copy of a user's data on request.
  - The Privacy Policy doesn't say yet how long games are kept: a lobby that doesn't start is deleted after two days,
    a running game without a move after seven, a sandbox that is done with after a day (`Cleanup`), every finished game
    is kept.
  - The final wording and the lawful basis need review by whoever acts as DPO or legal counsel.
- **Moderation**: report a user, and an admin's tools to remove content (a chat message, a bio), games or accounts, which
  the terms reserve but nothing implements.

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

High level only. Each is a separate project, and a ✓ marks the done ones: the lobby options (G, 2026-12-22), and play by
email (I) and the mobile app (N), which count as done as they are (2026-12-21). The four objectives are done too (New
Caprica on 2026-12-21). E's replays are next. What each one needs is in "Order and dependencies" at the end.

### G. Lobby options ✓

Done (2026-12-22, [turn-loop.md](agents/turn-loop.md#game-options)). The host chooses them before the start: bans by the
host and by the players, starting resources, the truly blind jump, the solo Cylon handicap, balanced Motives, and the
Personal Goals and the Final Five in or out. The variants (H) and the fan-made content (Q) build on them.

### H. Official variants

The host chooses them before the start, like the lobby options (G). Nothing is uploaded: every variant is built into
`core` and covered like the base game. A variant is one more component of the options' record (`GameOptions`, beside the
objective in `GameStarted`), which the setup, the deck builders and the processors it changes read, and one more draw of
the fuzzer's `MixedOptions`. The format freeze (F) makes a later one an addition: an unknown option can't appear in an
old journal.

- **Free character selection** (variant A4.2): choose without rule A3.7.2's most plentiful type.
- **Expansions' components**: base only, Pegasus, Exodus and Daybreak, added one by one. Today every component of the
  in-scope set is in. Each brings its rules: the Crisis deck's composition (141 cards today), which characters are
  picked from, Pegasus in play or not.
- **Official variants** from the Appendix's section A4, each a set of setup and rules changes:
  - *Cylon Attack Cards* (A4.1): play without the Cylon Fleet board. The "CAG Chooses" Crisis and Super Crisis Cards
    come out, and 19 Cylon attack cards go into the Crisis deck and 2 into the Super Crisis deck. The CAG's Title
    Card and Exodus' alternate Admiral Title Card come out, as do the vipers Mk VII. There are 8 vipers and 16 raiders,
    no pursuit track, and civilian ships can't be escorted. A nuke aims at a basestar, with a new row in the Attack
    Table. The combined rulebook removed these cards (A2.7.2), so their constants, their followups and their images
    are all new: `assets/` holds 136 Crisis and 11 Super Crisis Cards, none of them attack cards. The
    base game's Admiral Title Card the variant plays with is `materials/images/Galactica Title - Admiral.png` in the
    history (before `2feb6f22`): `assets/` holds Exodus'.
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
    combined rulebook marks that isn't in yet. Allies for All Seasons (A4.5), on the Ionian Nebula's allies (done).

After H: the **BSG Campaign** (Appendix A5), which plays the four objectives one after the other with the changes
between them (Earth at 13 distance).

### I. Play by email ✓

Done as it is (2026-12-21), and reached on the site's roadmap: the "your move" mail below. The rest of this section is
left for later if wanted, and the site's roadmap doesn't show it.

A game that runs over days or weeks: nobody has to be at the table at the same time, each player answers when they
can, and a mail tells them when the game waits for them. The site already sends mail for the email login
(`SmtpLoginMail`).

- **The pace belongs to the session, not to the rules.** The host picks the game type in the lobby (built 2026-12-22):
  by email, as every game before it, or live, with a clock per player; the play page marks each and lists the live ones
  first. Left: a deadline per move (in days) for a game by email. `core` doesn't know the difference: a game by
  email has the same journal. An idle game isn't free: `GameSessions` keeps a running game in memory until a restart
  (about 0.4 MB, 0.7 MB for a 40-round game), for the cards chosen ahead for a skill check, and drops only the ended
  games and sandboxes nobody has open. Games that last weeks may want an idle running game dropped again and restored
  from its journal on the next request, which loses only those cards.
- **"Your move" by mail**: built (2026-12-16, [backend.md](agents/backend.md), `notify/`). Who has no connection to a
  game that waits for them is mailed a link to the table, once per game until they take a move; on or off for all games on
  the settings page, which every mail links to. Left: a daily digest of every game that waits for them instead, and the
  setting per game. The answer is given at the table, like any other (Principles).
- **Deadlines and silent seats**: a reminder before a move's deadline. Once it passes, the room puts the vote to vacate
  the seat (`VACATE`, D's seats) to the other players, or a bot takes the seat (as the host's `addBot` seats one in a
  vacant seat today) instead of the game waiting for a new player. A deadline never answers for the player: an answer in their place would be a new
  rule. A live game's clock doesn't either: it takes the seat of whoever runs out of time.
- **Coming back to a game**: the lobby's "my games" lists the games that wait for the player first, with since when.
  The cap of 8 games per user (`GameLimit`) has to allow for players who keep several games by email going.

### J. Bot players

Built (2026-12-10, [bots.md](agents/bots.md)): bots hold seats in lobbies and running games, fill the seats of a
practice game, and answer from their seat's projection only what the engine lists, through the same path as a player.
Since 2026-12-30 they plan aloud in the chat, in short lines that people can say to them too: who passes a skill check,
who adds what, whom an "Executive Order" would serve, whose Loyalty Card was a Cylon's.
The arena (`./gradlew :core:arena`) plays them against each other and writes `bot-report.md`. Left:

- **Playing well**: the bots look one move ahead, with heuristics and no search, and the human side falls short. Between
  "Steady" bots the humans win about 21% of the Kobol games and 14% over the four objectives (2026-12-30; 29% and 24%
  with the options recommended for a practice game). No weight of the arena's coordinate search moves that past the
  noise, and the fixes that did (a lead into a skill check no longer counts the followers' cards against itself,
  "Strategic Planning" and "Calculations" on "FTL Control"'s roll; every action used, the vipers escorting the civilian
  ships in danger, "Launch Scout" for the distance, the weapons that clear many raiders when the battle goes badly; the
  cards played before a skill check) gained half a point to a point each, the centurions attacked (the "Armory" had
  counted as a loss) with the actions moved for and no trip to the "Brig" by the bot's own choice 1.7 points together,
  the hidden Cylons revealing only once found out or for a power that hurts badly 1.4 points (the Cylons' loss), the
  humans' "Captain's Cabin" colours, moves apart and Crisis Card looks 0.8, the rules of 2026-12-15 and 16 (the
  recommended auto-pass toggles, no fighter flown straight back, a crisis's check left for a mild other section,
  escorts before launches, Piloting cards before the plain attack, a human's Treachery discarded first and the
  discards' card values) 2.0 together (the discard values about 0.7 of it; limits on unmanned launches cost 0.9 and
  were taken out),
  and the Personal Goals revealed, the pilots
  kept in their fighters, a hidden Cylon's help for cover, the civilian ships placed furthest from the raiders, the
  interrupt cards on a die roll weighed by what each of its outcomes does (the effect table's `ROLL` rows) and the
  pilots' launches (next to a heavy raider, nearer the civilian ships, one pilot in space at a time, the type each launch takes) none past the
  noise; the "Engine Room" kept for a threat, the cards of strength 0 put into checks for their abilities, the Destiny
  cards at 6 for a check of four colours, the Cylons kept out of hopeless checks and Cally's "Quick Fix" 1.4 points at
  Kobol (0.7 over the four objectives); the policies' scores pooled and the first
  round of play rules 3.2 points at Kobol (1.6 over the four); the fifth round's "The Search for Home" 4 points at
  Earth, its planned flights and its orders out of "Sickbay" about a point each over the four, which the hidden Cylons'
  cards against the checks take back; and the talk 1.5 points with a practice game's options (1 with the defaults), most
  of it from the cards promised for a check and the "Executive Orders" asked for: the losses come from everywhere at
  once (raiders reaching the civilian ships, skill checks the humans hold the cards for and hold back from, Mutiny Cards
  sending humans to the "Brig", Personal Goals that never become revealable).
  Next: search with determinization over the hidden cards (rollouts of a turn and its checks), measured in the arena
  until both sides win often.
- Bots in ranked games and tournaments are an open question.

### K. Player statistics ✓

What a player has done over his games, per objective and with the practice games apart, before any of it counts for a
rating (L). It is counted from the game when it ends (`GameTally`), kept with the user (`app_user.statistics`) and for the
whole site (`site_statistics`), and served with his page and at `GET /api/statistics`
([backend.md](agents/backend.md), `statistics/`). The games that ended before are counted too, and the results show the
same counts for one game. His page compares them with the site's average, and the site's own page (`StatisticsPage`)
the objectives with each other ([frontend.md](agents/frontend.md#website)). An abandoned game counts only for who left it
before, as it is deleted.

### L. Ranked games, history and tournaments

These need E's replays, a launched site (F) and the statistics (K).

- **A player's record**: a user's page lists the games he plays and his finished games, each with his character, and
  for a finished one his side and outcome (`seat_result`, the characters written as they change, the rest when a game
  ends). Left: links to the replays (E); his record per side is K's.
- **Ratings**: hidden teams make this harder than a duel. The rating is per side (human or Cylon), and a player's side
  is known only at the end (a Sleeper Agent changes it mid-game). Decide which games count: finished, never a sandbox,
  and what an abandoned one, which is deleted, costs whom. Decide too what a seat that changed hands counts for (an open question). A ranked game fixes its
  options (G) and stays unseeded (D: the room would tell the decks).
- **Spectators with a delay**: an observer is sent every update at once, so in a ranked game or a tournament an
  observer could pass hidden moves to a player. Delay the observers' stream (in `ConnectionPool`).
- **Tournaments and private groups**: invites, groups, scheduled rounds of many tables at once, and the standings.
  Their **clock** can be the live games' (30 minutes to 3 hours per player for the whole game): whoever runs out of
  time loses his seat, which the host gives to a bot. Without a host at the table, that needs a rule.

### M. Player achievements ✓

Milestones a player reaches over his games, practice games too: 96 achievements, some with tiers, awarded and stored as a
game ends ([backend.md](agents/backend.md), `achievement/`), shown on his page and in the results of the game that unlocked
them ([frontend.md](agents/frontend.md#website)). The games that ended before were not read again: what the statistics
count of them unlocks with the next game he completes.

- **Not a rating**: an achievement says what a player did, the rating (L) how well he plays. Neither changes the other.

### N. Mobile app and push notifications ✓

Done as it is (2026-12-21), and reached on the site's roadmap: the installable app and the push for the move. What is
left below is for later if wanted, and the site's roadmap doesn't show it.

- **Push notifications**: built for the move (2026-12-16, [frontend.md](agents/frontend.md#notifications)),
  beside the mail and by the same rules, to the app installed on a phone or tablet only: not to a computer or a
  browser's tab. Left: a vote on their table, and a game they joined starting.
- **An installable app**: the site installs as one (a web app manifest and a service worker, a PWA), and its settings
  page leads a phone there. Left: a store app through a wrapper, if the stores are wanted.
- **Finished replays offline**: the service worker caches a replay's journal.

### Q. Fan-made characters, allies and more

Content the game's fans made (characters, allies, other cards), picked by us and built into `core` like H's variants:
nothing is uploaded (see "Not in this roadmap"). Each piece is a setup option on G's groundwork, so a game without
them stays the official game, and each needs its rules, its tests and its fuzzer runs like the base game's.

- **Characters**: new characters with their sheets and abilities, in the pools `SelectCharacterEvent` picks from.
- **Allies**: more allies for the Ionian Nebula's ally deck.
- **And more**: other fan-made cards, one by one, the same way.
- **The art and the rights**: each piece's images go into the assets repository ([assets.md](agents/assets.md)), and
  only with its maker's permission, credited on `/about`.

### R. Player profile customization ✓

What a player chooses for his page, unlocked by playing: the portrait of a character he finished a game with, up to 10
achievements and 3 statistics, beside his rank, a bio and his time zone ([backend.md](agents/backend.md), `profile/`;
[frontend.md](agents/frontend.md#website)). The users page shows the portrait, the rank and the achievements too. A bio is
text other users read, so it needs the moderation of F.

### O. Learning and the table's comfort

- **A tutorial and challenge scenarios**: a guided first game (a fixed seed, a scripted setup, a tip at each step) is
  the biggest help for new players. It is built on the sandbox's setup events and the engine's answers, with bots in
  the other seats.
- **Table settings**: ordering is by numbered clicks (drag and drop was left out in C), and the table's own settings
  (layout, playback speed, chat) are kept in the browser: they could live in the user's `settings`, as the Spotify
  player does.
- **Sound and music**: sounds per event, muted by default. The music is there: a Spotify player in the table's settings,
  off until the user turns it on.
- **Localization**: all wording is in `src/labels/` and never carries a card's printed text. That makes other
  languages cheap for the UI and hard for the cards, which need their printed text first.

### P. Platform

- **Public API for other clients**: the wire schema is already published at `GET /api/schema`.
- **Horizontal scale**: Postgres advisory locks per game instead of the in-process lock, and the sockets' fan-out
  through Postgres `LISTEN/NOTIFY` or Redis, so more than one node serves a game.
- **Analytics and balance**: from E's data, which characters, cards, options and objectives decide games. The bots'
  games say nothing about balance yet: the Cylons win nearly all of them, in the arena and in the fuzzer, while the
  bots only look one move ahead (J). Bots that search would give the first useful numbers before enough humans have
  played.

### Order and dependencies

```text
G lobby options ✓ ──┬──► H variants ──► BSG Campaign
                    └──► Q fan-made characters, allies and more
J bots that search ──► P balance numbers
E replays + F launch ──► K statistics ✓ ──► L ranked, history, tournaments ──► M achievements ✓ ──► R profiles ✓
```

I (play by email) and N (the mobile app) are done as they are; what they list as left is for later.

---

## Decisions that stand

- **The artwork and the rulebook** (2026-11-22): `assets/` holds card images and the rulebook PDFs that are
  not ours. They are fine for private play, which is the intent of the whole project. The app loads the images and
  the PDFs from the assets repository on GitHub Pages (2026-12-14, `agents/assets.md`).
- **Format migration** (2026-11-22): freeze `FORMAT_VERSION` at launch, as late as possible. After that, only
  additions (new facts and events), and a game is never refused.
- **Defaults** (2026-11-22): the engine answers for a player only when the answer is the only option, and visible to
  all players, e.g. drawing Skill Cards from a fixed skill set (`takeOnlyAnswers`). A live game's clock (2026-12-22)
  answers for nobody: a player out of time loses the seat, and the game waits there for a bot.
- **Chat** (2026-11-22): only public chat. One chat for players and observers (2026-11-25). The bots talk in it like
  everyone else (2026-12-30), so the table hears all they say to each other; each player can hide their lines for
  himself. They answer what people ask them (2026-12-31), and a player's cards for a skill check are said as he confirms
  them, unless he unchecks it.
- **Hosting** (2026-11-22): self-hosted on a single small VPS, free to sign up.
- **Bots** (2026-12-03): in, as seats and as practice opponents. This reverses "out of scope" from 2026-11-22. Built
  2026-12-10, with heuristics; playing well is left (J).
- **Play by email** (2026-12-03): in (I), right after the last objective (New Caprica, done 2026-12-21). Done as it
  is, with the mobile app (N), on 2026-12-21.
- **Lobby options** (2026-12-21): in (G), before E's replays. Built 2026-12-22. The Personal Goals and the Final Five are
  options that are off by default.
- **Fan-made content** (2026-12-21): in (Q), built in and chosen at the lobby, never uploaded.

## Open questions

1. **Ratings and seats that change hands** (L): who a game counts for when a seat was handed over, and whether an
   abandoned game counts at all.
2. **The clock** (L): whether ranked games are live ones only, and who seats a bot in a tournament when a seat's time
   runs out.
3. **Bots in ranked games and tournaments** (L): never, or only to finish a seat whose player left.
4. **A store app** (N): a PWA only, or a wrapper in the app stores as well.
5. **Deadlines by email** (I): the deadline a lobby offers by default, and whether a passed deadline only opens the
   vote or hands the seat to a bot at once.

## Not in this roadmap

- Any rule change to Kobol play beyond what the fuzzer finds; the choices in `choices.md` stand until a playtest
  contradicts one.
- Private channels between hidden Cylons: the rules ban communication away from the table (see "Chat" above).
- Content that users provide: a file format for scenarios, decks or house rules. The options (G), the
  variants (H) and the fan-made content (Q) are built in.
- Real-money features, ads, or a marketplace.
- Rewriting the engine's architecture (events, processors, ops, journal): it is the reason the rest is cheap.
