# Auto-pass on the server

## Context

Today auto-pass lives only in the browser (`frontend/src/input/autoPass.ts`). The toggles are kept in `localStorage`
per game and user, `skippedPass` judges the projected input, and `TablePage` sends the pass as an ordinary
`submit`/`choose`. The server can't tell that pass from a click. That has three costs:

- **Undo gets stuck.** An auto-pass is a real input, so undo stops at a non-secret ability or Quorum offer the toggles
  passed. The tab then passes it again at once.
- **An absent player holds up the game.** Their toggles do nothing while their tab is closed (roadmap I, "Standing
  passes on the server").
- **The rules are judged in TypeScript.** The toggle catalog is copied by hand from core (`INTERRUPT_CARDS`,
  `BEFORE_CHECK_CARDS`).

The goal is that the engine passes on its own. The toggles become participant rows, defaulted from the user's
profile, and the frontend only shows and edits them.

## Target design

**Core (`engine/pass/`, new)**
- `PassMode { ASK, PASS_ONCE, PASS }`.
- `PassModes`: an immutable map from toggle to mode. A missing toggle asks.
- `PassToggles`: builds the toggle keys and owns the catalog.
  - The keys keep today's format: `SkillCardType:X`, `CharacterAbility:X`, `QuorumCard:X`, and narrower ones as
    `…|RollKind:Y`, `…|MISSED`.
  - The catalog covers the interrupt cards (the union of `InterruptWindow.cards()`), the before-check cards
    (`SkillCardType.BEFORE_SKILL_CHECK_CARDS`), the skippable abilities (`TRIGGER`, and not the `@Source` of a
    `CharacterActionEvent`/`CharacterMovementEvent` member), the Quorum Cards that ask (Arbitrator, Chief of Staff,
    Probation), and the roll contexts (today's `CONTEXTS`).
  - It also has `isKnown(key)`.
- `AutoPass`: a Java port of `passOf` plus `skippedPass`. It covers the interrupt pass, the before-check pass and the
  ability/Quorum offer, including the miracle-token and "queued by its use" exclusions.
  - It reads `EventSources`, `CharacterAbility.kind()/isMiracle()`, `TurnView.dieRoll()` (`kind`, `outcome`) and
    `GameEngine.pendingScope()` for the topic.
  - It takes the `LegalAnswers` it is given, so the projection reuses the ones it already built.
  - It returns the offers (each one's toggles, most specific first) and the pass: an answer `Event`, or a choice's
    option.
- **GameEngine**
  - Holds `PassModes` per seat:
    - `withPassModes(seat, modes)` sets them and never passes; it is used at start and restore.
    - `changePassModes(seat, modes)` sets them and passes the standing pause if they now skip it.
    - `passModes(seat)` reads them.
  - `runToNextInput` auto-passes after it checks for an only answer. It covers a `PlayerDecisionEvent`, each player's
    first decision in a `SimultaneousDecisionsEvent`, and a `OneOf` (the chooser's toggles). An auto-pass uses up the
    `PASS_ONCE` toggles that decided it.
  - A pass journals `JournalEntry.AutoPassed(scopeId)` before the answer's `ScopeOpened` or the `ChoiceMade`.
- **AgendaReplayer** generalizes its `onlyAnswer` flag. `AutoPassed` may precede a decision's scope or a choice, and
  neither counts as an input start. Undo therefore goes back past every auto-pass.
- **Projection**
  - `LiveUpdateProjector` skips `AutoPassed`. The pass logs as the player's own answer, with no mark for anyone
    (decision 12). `ScopeLog.automatic` stays the only-answer flag, and `ChoiceLog` is unchanged.
  - `Decide`/`Choose` gain `passToggles: List<List<String>>` (the offers' toggles), which feed the "Can be
    auto-passed" hint.

**Backend**
- **V18:** `app_user.auto_pass jsonb NOT NULL DEFAULT '{}'` (the profile defaults) and
  `participant.auto_pass jsonb NOT NULL DEFAULT '{}'`.
- `Participants.add` becomes `INSERT … SELECT auto_pass FROM app_user`. One place then copies the defaults for the
  host, a join, a rematch, a seat taken mid-game by someone new, and a sandbox.
- `Users` and `MeController`: `GET/PUT /api/me/auto-pass`, validated with `PassToggles.isKnown`. Changing the
  profile never touches participant rows.
- **GameSessions**
  - `start` and `session()` restore load the participants' modes into the engine with `withPassModes`. A sandbox
    gives its one user's modes to every seat.
  - `changePassModes(game, viewer, user, modes)` runs under the game's lock. It writes the row, then calls
    `engine.changePassModes` through `run(...)`, so a pass it triggers is journaled and published like an input.
  - After every engine call, the seats whose modes changed (a used `PASS_ONCE`) are written in the same transaction as
    the journal and pushed to that user.
  - `Lobby.takeSeat`/`vacate` in a running game call `sessions.seatChanged(game, seat)`: the new holder's modes, or
    none.
- **Socket**
  - A client message `autoPass { modes }`, with no token: it is a setting, not an answer.
  - A server message `autoPass { modes }`, sent at `admit` to a player or sandbox user, and to the user's connections
    after each change.
- `WireSchema` exports the toggle catalog, so the frontend stops copying it.

**Frontend**
- `autoPass.ts` keeps the types, keys and labels. Its store holds the modes from the server, and `set`/`setAll` send
  `autoPass` (optimistic).
- The following go away:
  - `localStorage`
  - `skippedPass`, `useSkippedPass`, `sent`/`passed`
  - `passOf` and the hand-copied lists
  - `TablePage`'s sender effect
  - `InputPanel`'s "Passing for you"
- `AnswerPanel`'s hint reads `input.passToggles`.
- The popover body becomes an `AutoPassToggles` component.
  - `AutoPassButton` uses it with the game's sections.
  - `ProfilePage` gains an "Auto-pass defaults" section with every section: all characters' abilities, grouped by
    character.
- The log is unchanged.
- The intent guard needs a new signal. `gameStore.answeredByTheServer` drops a waiting intent when the server answered
  for its player, and today it reads `ScopeLog.automatic`, which an auto-pass doesn't set. Instead it drops the
  intent on any `ScopeLog` of the intent's player that arrives before the intent is sent. Check against the intent
  flow: an option that asks a decision runs nothing before it.

## Decisions

1. **The judgment is ported to core, not kept in TypeScript.** "No rules outside core": the engine needs it, and the
   projection hands the frontend the result for the hint, so there is one implementation.
2. **An auto-pass isn't an input.** It is journaled as an `AutoPassed` marker, like `OnlyAnswerTaken`. Replay never
   needs the settings, and undo goes back past it. A pass triggered by a settings change, or by a seat changing hands,
   adds no input start either.
3. **Undo also passes over a pause that the current toggles pass,** as it already does for an only answer. Otherwise
   undo could land on a pause the engine would never stand at.
4. **A setting changed at the table passes the standing pause at once,** as the browser does today. Setting modes at
   start or restore never passes, so loading a session writes no journal.
5. **A used `PASS_ONCE` stays used after an undo** (you confirmed this). The settings aren't game state.
6. **`advance()` snapshots the seats' modes and restores them on rollback,** together with the journal.
7. **Settings are per participant row; the engine holds them per seat.** A sandbox has one row, which applies to every
   seat, as the `localStorage` key does today.
8. **The defaults are copied when the participant row is inserted**, which is when a lobby or seat is joined. This was
   the simpler of the two options you gave. An observer who later takes a seat keeps their join-time copy.
9. **The defaults get their own column (`app_user.auto_pass`), not a key in `settings`.** Its endpoint validates it,
   and the copy is a plain column copy. `settings` stays the frontend's free-form blob.
10. **The engine passes whether or not the user is connected.** This goes beyond roadmap I's "a seat whose user has no
    connection": the player chose these toggles. There is no timing leak: the pass happens inside the same call that
    reached the pause, just like an only answer.
11. **Existing games are migrated, not abandoned.**
    - `AutoPassed` is a new entry kind, so `FormatLockTest` still needs `FORMAT_VERSION` 54.
    - The change only adds a type, so every format-53 journal is a valid 54 journal. `RegressionJournalsTest` already
      shows such journals still load.
    - A Flyway migration, `V17__format_54.sql`, runs
      `UPDATE game_bundle SET format_version = 54 WHERE format_version = 53`. This covers running and finished games
      and sandboxes. Lobbies have no format, and older formats stay as they are.
    - Flyway runs before `Cleanup`'s start-up pass, so the deploy abandons nothing, and `openable()` passes.
    - A rolled-back deploy (53) can't open the migrated games, as with any game the new version started.
    - `backend.md` records the pattern: a format change that only adds types carries its games over with such a
      migration.
    - Existing `localStorage` toggles aren't migrated.
12. **An auto-pass is never shown in the log** (your call). The pass logs exactly as if the player had clicked it, for
    them and for everyone else, with no icon and no flag. `AutoPassed` lives only in the journal, for replay and undo.

## Phases (each ends with `./gradlew build` green)

**Phase 1: the engine passes (core)**
- `engine/pass/`: `PassMode`, `PassModes`, `PassToggles`, `AutoPass`.
- `GameEngine` API, run loop, rollback snapshot and undo stop; `AutoPassed`, `Journal.recordAutoPass`,
  `AgendaReplayer`.
- `LiveUpdateProjector` skips `AutoPassed`. `LiveUpdateProjectionTest` checks that an auto-passed answer logs like a
  click: `automatic` is false for the actor and for the others.
- `FORMAT_VERSION` 54, then run `-DupdateFormatLock=true`, `:backend:exportSchema` and `npm run gen`.
- `V17__format_54.sql` moves the stored games over (decision 11).
- New `FormatMigrationTest` (backend), the first test of a migration:
  - Flyway, on a scratch schema in the Testcontainer, migrates up to the version before.
  - It inserts a running format-53 game, a finished one, a lobby (`NULL`) and a format-52 game.
  - It migrates the rest of the way and checks each `format_version`.
  - With a regression journal's entries stored for the running game, that game restores.
- Fuzzer: `-PautoPass` gives every seat seeded random modes, so random games exercise passes, restore and undo.
- Tests:
  - `AutoPassTest`: the cases of `autoPass.test.ts` on real windows, in the style of `LegalAnswersEngineTest`.
  - `GameEngineTest`: pass a decision, a set member and a choice; `PASS_ONCE` is used up; restore keeps no input
    start; undo goes past an auto-pass and past a pause the toggles pass; a change at a pause passes it; rollback
    restores the modes.
  - `AgendaReplayerTest`: marker placement.
- Docs: `engine.md`, `journal.md`, `testing.md`, and `backend.md` (the format migration).

**Phase 2: the settings on the server (backend)**
- `V18__auto_pass.sql` and `SchemaTest`; `Participants`/`Users`; `/api/me/auto-pass`.
- `GameSessions`: load at start and restore, `changePassModes`, persist used ones, `seatChanged`.
- The socket messages; the catalog in `WireSchema`.
- Tests:
  - a lobby test: defaults copied on insert, and a profile change leaves the rows alone;
  - `GameSessionsTest`: cached at start and restore, a change passes and persists, `PASS_ONCE` persisted, a handover;
  - a `LiveTest`: the `autoPass` message at admit and after a change;
  - a `MeController` test: validation.
- Docs: `backend.md`.

**Phase 3: the frontend on the server's settings**
- Projection: `passToggles` on `Decide`/`Choose`, with a `GameProjector` test.
- The store fed by the socket; the sender and "Passing for you" removed; the hint from the projection.
- The intent guard by actor (`gameStore.test.ts`).
- `AutoPassToggles`; the profile page section.
- Tests:
  - Vitest: `autoPass.test.ts` rewritten around the store, labels and catalog; `InputPanel.test.tsx`; a
    `ProfilePage` test.
  - e2e: set a default on the profile, host a game, and see the toggle on at the table.
- Docs:
  - `frontend.md` ("Answers") and `frontend-table.md`;
  - the mentions in `interrupts.md` and `events.md`;
  - `roadmap.md`'s "Standing passes" item, plus `RoadmapPage.tsx` kept in sync;
  - a `CLAUDE.md` line if one goes stale.

## Verification

- `./gradlew :core:test`, `./gradlew :backend:test` (Docker running), and `npm test` plus `npx playwright test` in
  `frontend/`.
- `./gradlew :core:fuzz -Pgames=500 -Pplayers=3-7 -PautoPass`, also with `-Pobjective=EARTH`: games end and restore.
- In the app, on a separate port per the local-dev notes:
  - set "Pass" on a card in the profile, then start a sandbox; the toggle shows as on;
  - give the card through Setup and trigger its window; the game moves on, and the log shows a plain pass;
  - undo goes back past it.

## Open questions

None left: the "Pass once" after an undo (decision 5) and the log (decision 12) are settled.

## Not in this plan

- Bots, deadlines, and mail for absent players (roadmap I and J).
- Importing format-53 sandbox export files. `Sandboxes.importJournal` keeps its exact version check; only stored games
  are migrated.
- Migrating `localStorage` toggles.
- Any new kind of toggle.
