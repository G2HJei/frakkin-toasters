# Live games and play by email

## Context

Every standard game is played at any pace today: nothing says whether its players mean to sit down for an evening or
to answer over a week, and nobody loses anything by being slow. The host now picks the game type in the lobby:

- **Play by email (PBEM)**: the game as it is today, without a clock. Practice games are always this.
- **Live**: everyone seated has to be there for the start, and each player has 30 minutes, 1, 2 or 3 hours for the
  whole game. He loses time only while the game waits for him. Out of time, he loses his seat.

The type and the clock belong to the session, not to the rules, so no processor changes. The journal gains one entry,
the trace of added time (`FORMAT_VERSION` 76), and the stored games move over to it, so none is abandoned. This
settles, for live games, what `roadmap.md` left open about a clock (L, open question 2).

What exists already and is reused: a vacant seat the game waits at, `takeSeat`, bots in vacant seats, votes, seat
lines in the chat, `Presence` (who has the game open), `useInfoTip` (the popovers), `labels/clock.ts` (`gameTime`).

## Target design

### The game type (backend)

- `V57__live_games.sql` (the format's own migration comes with the clock):
  - `game_bundle.pace` (`PBEM` by default, or `LIVE`) and `minutes_per_player` (60 by default; 30, 60, 120 or 180),
    with a check that a practice game is never `LIVE`. Every stored game becomes `PBEM`.
  - `game_bundle.time_left` and `time_shown`, `bigint[]` of milliseconds by seat, none before the start or in a PBEM
    game (see the clock).
  - `EXTRA_TIME` in `vote`'s kinds; `TIMED_OUT` in `seat_holder`'s reasons and in `chat_message`'s seat changes.
- `GameBundle.Pace {PBEM, LIVE}`. Not "game type" in the code: `GameMode` is there already (standard or sandbox).
- The socket's `pace {pace, minutesPerPlayer}`, the host's, only in the lobby, refused for a practice game
  (`Lobby.pace`, as `objective` is). A rematch copies both.
- `Lobby.Room` gains `pace`, `minutesPerPlayer`, `practice` (it doesn't carry it today) and `outOfTime` (the seats with
  no time left). `GameSummary` gains `pace`.
- `Lobby.start` of a live game refuses while a seated person has no connection to the game (`Presence.online`), and
  names who is missing. A bot is always there; free seats don't count, as the start closes them up.
- `Lobby.games`: the running games are sorted live first, then by their last move, the latest first (`updatedAt`, the
  "last active" of their row; by their start today). The query orders the running live games before the rest too, so its
  cut at 200 never takes one.

### The clock (backend)

- `game/SeatClock`: an immutable value with the time left and the time shown per seat, the seats it runs for, whether
  the input is secret, and since when. Its methods are pure: the state at an instant, a new wait, a changed holder, extra
  time, a new turn. `GameSession` holds it, so it changes only under the game's lock.
- **What it charges.** The seats of `PendingInput.players()` that a person holds, from the publish that asked them to
  the command that answers. A set of secret decisions charges each player until his own answer. A vacant seat and a
  bot's lose nothing. What the engine answers itself (an only answer, a pass, cards ahead) costs nothing.
- **Two numbers per seat.** `left` is the truth. `shown` is what everyone else may know: a public wait takes from the
  asked seat, a secret one from every person's seat, and each new turn sets it to `left`, rounded up to a whole minute
  (decision 2). A player is sent `left` for his own seat and `shown` for the others, an observer `shown` for all.
- **Stored** in `updateSummary`, in the transaction of the journal's rows. A graceful stop stores what the running
  waits cost so far (`ContextClosedEvent`), without touching `updated_at`, which is the last move. After a restart the
  clock runs on from the stored time, so nobody pays for a deploy; a crash also gives back the wait it interrupted.
- **At the start of the app** the running live games are loaded (`ApplicationReadyEvent`), or a game nobody opens
  would stand still.
- **Sent** as the socket's `clock {seats: [{playerNumber, left}]}`, in milliseconds: to a new connection at the table,
  and to everyone with a command whose entries hold a `TurnStarted` or a `TimeAdded`. Never at another moment, and a
  new connection gets `shown` as it stands, so reloading the page tells nobody whom a secret pause asks.
- **Out of time.**
  - `command` refuses an answer from a seat at 0 ("Your time has run out"), whether the sweep came by or not.
  - A sweep (`frakkin.clock.sweep`, 1 min, off in the tests) looks at the loaded live games and stores a seat at 0 so,
    under the game's lock. A player at 0 keeps his seat for up to a minute until it comes, and extra time added
    meanwhile saves it.
  - Then `Lobby.timeOut(game, seat)` locks the row, checks again that a person holds the seat with nothing left,
    and vacates it as a vote does: `TIMED_OUT`, close `4001`, he watches on as an observer, a seat line in the chat. If
    no person is left in a seat, the game is abandoned, as today.
  - The locks keep their order: never the game's lock while holding the row's.
- `takeSeat` refuses a seat with nothing left: "That seat has no time left. The host can give it to a bot." A seat left
  with time keeps it for whoever takes it next.
- A bot takes over a person's seat in two steps, as today: the host hands the seat over, then gives the vacant seat to a
  bot. `addBot` doesn't change, and takes a seat without time too.
- `kick` and a ban in a running game go through `GameSessions.seatsChanged`, which they skip today: the clock of the
  removed player has to stop. It also takes his auto-pass toggles off the vacant seat, which now stay on until someone
  sits down.

### Extra time (core and backend)

- `VoteKind.EXTRA_TIME` (seat 0, as `ABANDON`), in a live running game only. More than half of the seated people pass it,
  and the host's passes at once, as his other votes do: he can add time whenever he wants, also while he only watches.
  Either way every seat gets 30 minutes, the ones at 0 too, in `left` and in `shown`. The open vote is cleared, so it can
  be held again at any time. A seat that empties counts the open vote again, since fewer votes are needed then.
- **In the journal**: `JournalEntry.TimeAdded(playerNumber, voted, minutes)`, a trace beside `Undone` and `WaitRevealed`:
  neither a fact nor an input, and a seeded game draws the same with it (`Journal.playedSize`). `playerNumber` is the
  host's seat, none without one or for a vote. `GameEngine.addTime` leaves it at any pause, a secret one too, until
  the game is over.
- `GameSessions.addTime` runs through `run`, so the trace's row and the seats' new times are stored in one transaction,
  and everyone gets the log's line, then the `clock`.
- **An undo keeps it.** An undo takes the traces after its pause with it today, but the time stays added, so the log
  would lose the line that explains it. `GameEngine.undo` leaves the `TimeAdded` entries it goes back past again, before
  its `Undone`, and says how many entries it kept, which `GameSessions.undo` takes for the sequence less one today.
- `LiveUpdateProjection.TimeAddedLog` for every viewer. `BotMemory` skips it.
- `V58__format_76.sql` raises the stored games from 75, as `V56` did for `WaitRevealed`; the regression journals'
  `formatVersion` and the format lock go up with it.

### The page

- **Play page**: a `pbem` chip like the `practice` one, and a `live` chip with the green `.presence.online` dot inside,
  beside a standard game's name in every list, lobbies too. A practice game keeps its one chip.
- **Lobby** (`RoomPage`): a "Game type" panel by the objective's pattern: the host picks between two tiles, and under
  "Live" the time per player. The others see the pick alone. A practice game shows "Play by email" with a line that
  practice games always are. "Start" of a live game is disabled while someone seated is away, and names them.
- **The mat's timer**: at the end of every player's mat, `mat-foot` holds the timer, left of "Notes" on the viewer's own
  mat (`table/players/SeatTimer.tsx`, `role="timer"`, `gameTime`'s words). Red below 5 minutes. None for a bot's seat or
  an eliminated player's; a vacant seat's stands still, "out of time" at 0.
- **What ticks** (`live/clockStore.ts`), from the live game's input, not the one the playback shows:

  | The input the viewer has | Ticks |
  |---|---|
  | asked in public (`Decide`, `Choose`) | his own |
  | asked in secret (`Decide` of a `SecretEvent`) | his own and all others |
  | `WaitingFor` a player | that player's |
  | `Waiting` (secret, not him) | all others, not his own |
  | none, or an outcome | none |

  Only seats a person holds tick, and nothing goes below 0. So a player's own timer is always right, and the others'
  never show more than they have, but for the rounding. The page can't tell a secret `Decide` today: `WireSchema` marks
  the events that are a `SecretEvent`, as it does their `source`.
- **The popover**: an info button beside the timer of every other player (`useInfoTip`, by hover, focus and tap): "About
  this much. While the game waits for someone in secret, everyone's time runs here, so that nobody can tell who is
  asked. It is set right at the start of each turn." It doesn't pick the mat under it.
- **Settings** (`SessionPanel`), live games only: "Vote for 30 more minutes" with its tally beside the abandon, for the
  host "Add 30 minutes", after the browser's `confirm` as his other actions. The gear already counts open votes. A
  vacant seat without time has no "Take this seat" but says "out of time".
- **The log**: a line led by a red timer, a new `TIMER` glyph where the host's undo and reveal have theirs
  (`HOST_GLYPHS`): "Host added 30 minutes to everyone's time." or "The players voted to add 30 minutes to everyone's
  time." The line comes alone, without a move, so it answers nothing the page waits for (`gameStore`'s `onlyReveals`
  takes it too).

## Decisions

1. **The time is the seat's, not the player's**, since a seat without time can't be filled by a human. A new player goes
   on with what is left, and a bot's stay costs the seat nothing.
2. **The others' times are rounded up to the minute at each turn's start** (you confirmed this). Sent exact, they would
   tell who held the interrupt card: the only player whose time fell in a turn with one secret window. Rounded, a short
   secret answer usually shows nothing. It can still tip over a minute, so the leak is small, not zero. A player's own
   time is exact.
3. **A timeout in a secret window does show who was asked.** The seat empties, so nothing can hide it.
4. **After a timeout the game waits at the vacant seat**, as after any leave. The host gives it to a bot, or extra time
   opens it to a human again, the one who lost it too. The host doesn't have to sit, so he can still do both after his
   own timeout.
5. **The host can always add time** (your call), and it shows: each time is a line in everyone's log, kept in the
   journal. The players' vote is for when he is away or doesn't want to.
6. **An undo gives no time back and takes none away.** The clock isn't the game's state, as a used "Pass once" isn't.
7. **The clock runs from the server's publish**, also while the player's table still plays the moves before it. He sees
   it tick, and "Jump to live" goes there.
8. **Being offline doesn't stop the clock**, or leaving would be the way to win time. Live games send the same
   notifications as today: a player who is away is told that the game waits for him.
9. **The type is fixed at the start**, and a new lobby is PBEM with 1 hour preselected for live.
10. **The page derives what ticks** and the server doesn't push it: the server would have to push at moments that are
    secret.
11. **A bot still takes over a person's seat in two steps** (your call): no new tool.

## Phases (each ends with `./gradlew build` green)

No live game can be hosted from the page before phase 4, so every phase can be deployed.

**Phase 1: the game type**
- `V57`, `Pace`, `Lobby.pace`, the room's and the summary's fields, the start's check, the rematch, the order of the
  running games, the wire messages (`WireMessages`, `:backend:exportSchema`, `npm run gen`).
- The play page's chips.
- `GameSummary.startedAt` goes, as only the old order read it.
- Tests: `LobbyTest` (only the host, only in the lobby, never a practice game, the rematch, the order by type and last
  move, the cut at 200), `LobbyLiveTest` (a start refused while a seated player is away, bots never away), `SchemaTest`,
  `PlayPage.test.tsx`.
- Docs: `backend.md` (`lobby/`), `frontend.md` (Website).

**Phase 2: the clock on the server**
- `SeatClock`, `GameSession`, the storing, the stop and the start of the app, `clock` messages, the sweep,
  `Lobby.timeOut`, `takeSeat`, the kick through `seatsChanged`.
- Extra time: the vote, `TimeAdded` with its log entry, the undo that keeps it, `FORMAT_VERSION` 76 with `V58`, the
  format lock (`-DupdateFormatLock=true`) and the regression journals.
- The log's line with its `TIMER` glyph and `onlyReveals`, in this phase as `tsc` needs the new log entry handled. Tests:
  `story.test.ts` and `LogPanel.test.tsx` (by the host with and without a seat, and by a vote), `gameStore.test.ts` (a
  line alone keeps the intent).
- An injected `java.time.Clock` in `GameSessions`, as `Chat` has, so the tests move the time.
- Tests:
  - `SeatClockTest`, without a database: public and secret waits, a set answered one by one, the rounding, extra time,
    no time below 0.
  - `LiveClockTest` through `GameSessions` and `Lobby`: charges, a restart that costs nobody and leaves `updated_at`, an
    undo, a late answer refused before the sweep, extra time before the sweep that saves the seat, a timeout with its
    chat line and the abandon of the last person, a seat without time refused to a human and given to a bot, a kick that
    stops the clock.
  - Extra time there too: the players' vote, the host's at once (seated or not), a seat at 0 that opens again, a vote
    counted again as a seat empties, a restart that keeps the line and the time, an undo past it that keeps both.
  - `GameEngineTest` and `AgendaReplayerTest`: the trace at a public and a secret pause, over a restore, a seeded game
    that draws the same with it, an undo past one and past several. `LiveUpdateProjectionTest`: its line for everyone.
  - `ClockLiveTest` with sockets: who is sent what and when, and that two connections of an observer during a secret
    window read the same for the seat that is asked and one that isn't.
  - A PBEM game has no clock and sends none.
- Docs: `backend.md`, `engine.md`, `journal.md`, `projections.md`, `testing.md`, and `roadmap.md` (F's format number, I,
  L, "Defaults", open question 2).

**Phase 3: the clock on the table**
- `clockStore`, `SeatTimer`, `mat-foot` (`NotesDrawer.test.tsx` expects the notes last in `.mat-body`), the popover,
  the settings' vote and the host's "Add 30 minutes", the words of `TIMED_OUT`, `WireSchema`'s mark of the secret
  events.
- Tests: `clockStore.test.ts` (the table above with fake timers, a new `clock` over a ticking one),
  `PlayersPanel.test.tsx`, `SessionPanel.test.tsx`, `WireSchemaTest`.
- Docs: `frontend-table.md`, `frontend.md` (Wire schema, `src/live/`).

**Phase 4: the lobby's pick**
- The "Game type" panel, the start button, the styles by the cut-corner borders.
- `RoomPage.test.tsx`, and e2e `live.spec.ts`: three users host a live game, the start waits for the one who is away,
  the timer of the asked player ticks and the others' stand, the host's 30 minutes show on every mat and in the log, and
  the play page lists the game first with its chip.
- Docs: `frontend.md`, `CLAUDE.md` ("Status": the session around a game), and this file deleted.

## Verification

- `./gradlew build`, then `npm run e2e` against the app with the `dev` profile. The fuzzer isn't needed: no rule changes.
- By hand, on another port than your own server, with a few tabs by `/?as=<name>`: host a live game of 30 minutes, set a
  seat's `time_left` low in the database while the app is stopped, let it run out (the seat empties within
  a minute), seat a bot, remove it, add time as the host, take the seat back, undo a move from before the added time.
- On a phone: the popover opens on a tap and closes on the next.

## Open questions

None left: the rounding (decision 2), the host's extra time (decision 5) and the bot's two steps (decision 11) are
settled.

## Not in this plan

- A pause of the clock, time added per move, or other lengths than the four.
- Deadlines per move for PBEM games (`roadmap.md`, I).
- The timer outside the mats: on a phone it shows only on the players' panel.
- A clock in sandboxes, ranked games and tournaments (L).
