# New Caprica

The New Caprica Objective Card and the rules that come with it, the rulebook's blue background, being built by the
phases of `new-caprica-plan.md`. The plan holds the design, the rules it covers and the decisions; this file says what
is in so far. Each decision goes to `choices.md` ("New Caprica") in the phase that makes it. The BSG Campaign (A5)
stays out.

## The objective

- `ObjectiveCard.NEW_CAPRICA(4, 8, null, 7)`: the Sleeper Agent phase at 4 distance, and the New Caprica phase at 7
  (`newCapricaDistance()`, null for the other three; rules A2.3.1, 12.4.3). Until the plan's phase 7 its final jump
  distance is Kobol's 8, so a New Caprica game plays Kobol's rules and ends at the jump after 8 distance. Phase 7 makes
  it null: the Admiral's order to leave ends that game.
- `StartGameEventProcessor` calls `ops.setUpNewCaprica()` (rule A3.6.1), empty until phase 6 shuffles the New Caprica
  Crisis deck there: the same seed deals what a Kobol game deals, after `GameStarted` (`NewCapricaObjectiveTest`).
- A sandbox starts one (`NewSandboxPage` lists every constant). The lobby doesn't offer it until phase 10: `RoomPage`
  keeps its tile disabled (`NOT_OPEN`) and `Lobby.objective` refuses it.
- The journal's format 68 (`V49__format_68.sql`) added the constant.
- The fuzzer's `Endings` has `NEW_CAPRICA_HUMANS` and `NEW_CAPRICA_CYLONS`. Its `-Pobjective` and the arena's take
  New Caprica from phase 8.

## Kobol, Earth and the Ionian Nebula stay the same

- No part of New Caprica changes their games: no deck, randomness, offer or fact. The fuzzer's digests per seed
  (`-Pdigests`, [testing.md](testing.md#random-playouts)) of 1,000 seeds per player count and objective were taken on
  `master` before phase 1 (`c1eb423b`), and are compared after every phase.
