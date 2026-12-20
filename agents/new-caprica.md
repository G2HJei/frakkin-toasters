# New Caprica

The New Caprica Objective Card and the rules that come with it, the rulebook's blue background, being built by the
phases of `new-caprica-plan.md`. The plan holds the design, the rules it covers and the decisions; this file says what
is in so far. Each decision goes to `choices.md` ("New Caprica") in the phase that makes it. The BSG Campaign (A5)
stays out.

## The objective

- `ObjectiveCard.NEW_CAPRICA(4, 8, null, 7)`: the Sleeper Agent phase at 4 distance, and the New Caprica phase at 7
  (`newCapricaDistance()`, null for the other three; rules A2.3.1, 12.4.3). Until the plan's phase 7 its final jump
  distance is Kobol's 8, so a New Caprica game ends at the jump after 8 distance, as Kobol's does. Phase 7 makes
  it null: the Admiral's order to leave ends that game.
- `StartGameEventProcessor` calls `ops.setUpNewCaprica()` (rule A3.6.1), empty until phase 6 shuffles the New Caprica
  Crisis deck there: the same seed deals what a Kobol game deals, after `GameStarted` (`NewCapricaObjectiveTest`).
- A sandbox starts one (`NewSandboxPage` lists every constant). The lobby doesn't offer it until phase 10: `RoomPage`
  keeps its tile disabled (`NOT_OPEN`) and `Lobby.objective` refuses it.
- The journal's format 68 (`V49__format_68.sql`) added the constant.
- The fuzzer's `Endings` has `NEW_CAPRICA_HUMANS` and `NEW_CAPRICA_CYLONS`. Its `-Pobjective` and the arena's take
  New Caprica from phase 8.

## The phase and its board

- The board (rule 9.8): `LocationsArea.NEW_CAPRICA` holds its six `Location`s ("Medical Center", "Resistance HQ",
  "Detention", "Occupation Authority", "Breeder's Canyon", "Shipyard"), the last constants of the enum, so the
  legal answers of the other objectives keep their order. "Medical Center" and "Detention" are hazardous
  (`HAZARDOUS_LOCATIONS`, rule 8.3.1). `NewCapricaBoard` (`state/board/`, `NewCapricaBoardView`) holds its characters,
  the step and the two stacks; `GameView.inPlay` has its locations from the phase on.
- `NewCapricaStep`: null until the phase, then `OCCUPIED` (Galactica away, rule 14.4), `GALACTICA_IN_ORBIT` (after
  the return, 14.5, phase 7) and `LEFT` (after the order, 14.6). `GameView.galacticaAway()` is `OCCUPIED`.
- The Locked and the Prepared Civilian Ships are `ShipZone`s (`LOCKED_CIVILIAN_SHIPS`, `PREPARED_CIVILIAN_SHIPS`): a
  ship goes onto the top of its stack through `ShipMoved` and `ShipZones`, as into the other zones.
- `GameView.colonialOneDestroyed()` is "Bomb on Colonial 1" in play or the phase begun (rule 14.2 step 3), the one
  place the moves and the table ask. Its locations leave play through `inPlay`, so nobody moves there.
- The trigger: `ObjectiveInstructionsEventProcessor.newCapricaBegins`, when the distance first reaches 7, at a jump,
  through "Legendary Discovery" or the sandbox's `AddReachedDestinationEvent` (choices.md). It queues
  `NewCapricaPhaseEvent` (`event/newcaprica/`) after the Sleeper Agent phase, as the Crossroads phase is queued.
  `phaseResetsJumpTrack` makes `ResolveDestinationCardEventProcessor` leave out the jump's Reset step, which setup
  step 7 replaces; "Lion's Head Nebula"'s +2 comes after it (rule A2.3.14.2).
- The setup (rule 14.2), `NewCapricaPhaseEventProcessor`, once per game: `NewCapricaFact.PhaseStarted` (steps 1 and
  3: the board, Galactica away, Colonial One destroyed); every `isHuman()` player to "Resistance HQ" from wherever he
  is, a pilot's viper to the Reserves; assault raptors to the Reserves; everyone else to "Occupation Authority"; the
  Locked stack (`NewCapricaOps.lockCivilianShips`, `ShipsLocked`: every ship of the pile and of space in a random
  order, its ids dealt anew, and who looked at one forgets it); the jump track reset. Step 2 changes nothing: what lies
  in space stays, unmanned vipers too. Step 6, the Crisis deck, comes with phase 6. The whole "Brig" leaves at once,
  so `BrigTitles.afterLeaving` finds nobody left and the titles stand. A "Stranded" Helo stays off the board until
  phase 4.
- The moves (`CharacterMoves.mayEnter`): New Caprica's locations are open to both sides (rule 9.8), the hazardous two
  only through effects (`MoveEventProcessor`). While Galactica is away only they are open (rules 14.4.3, 14.5.3); as
  one area, a move among them needs no discard. After the return the general rule holds again.
- Their actions come with phase 5: `LocationEvent` has none for them yet, nor the bots' `ActionValues` (phase 8).

## Galactica away

- Until the return the ships in Galactica's space areas, the centurions on the Boarding Party track and Galactica's and
  Pegasus' locations stay as they are (rule 14.4). Every processor that would change one asks `galacticaAway()`:
  [Combat](combat.md) says how the effects skip it, [Actions](actions.md) which offers are withdrawn. An effect that is
  only what is ignored isn't offered, a larger one goes on without that part (choices.md).
- The reveal powers "damage Galactica" and "place a centurion" are left out of the reveal (`CylonRevealPowers`), Simon's
  "Modifications" isn't asked, "Protect the Fleet" in a skill check neither. "Basestar Bridge" keeps only its jump or
  pursuit roll, whose pursuit half does nothing.
- Lee "Apollo" Adama, chosen meanwhile, can't launch and starts on the "Hangar Deck"; phase 4 makes it "Resistance HQ".
- The effects of allies, Mission Cards and the Rebel Basestar don't ask: no New Caprica game has them. Nor do the
  sandbox's tools, which are setups.
- Until phase 4 an effect still sends a character of New Caprica to the "Brig" or "Sickbay". From there he may go only
  to New Caprica (rule 14.4.3): the "Brig"'s "move to any location on Galactica" has no answer, and a move takes a Skill
  Card he may not have.

## What each viewer sees

- `GameProjection.newCaprica` (null in the other objectives): the step, the locations with their characters, and the
  two stacks as `CivilianShipStack`s, their sizes for everyone and their ships top first only for a viewer who
  `seesEverything()` (choices.md). In the live log `ShipsLocked` is hidden but its count; `PhaseStarted` is public.
- `GalacticaProjection.colonialOneDestroyed` reads `GameView.colonialOneDestroyed()`.
- The table doesn't draw the board yet (phase 9): the labels name the locations and the facts, and a ship that goes
  to a stack is worded in `describe.ts`.

## The sandbox

- `RelocateCivilianShipEvent` moves a civilian ship between the pile, space and the two stacks (onto the top), one
  `ShipMoved`; the stacks only once the board is in play. `SetupForm` offers it from the schema, as every tool.

## Kobol, Earth and the Ionian Nebula stay the same

- No part of New Caprica changes their games: no deck, randomness, offer or fact. The fuzzer's digests per seed
  (`-Pdigests`, [testing.md](testing.md#random-playouts)) of 1,000 seeds per player count and objective were taken on
  `master` before phase 1 (`c1eb423b`), and are compared after every phase.
