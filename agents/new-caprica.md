# New Caprica

The New Caprica Objective Card and the rules that come with it, the rulebook's blue background. The choices where the
cards and rules are silent are in `choices.md` ("New Caprica"). The BSG Campaign (A5) stays out, its New Caprica notes
(A5.4) too.

## The objective

- `ObjectiveCard.NEW_CAPRICA(4, null, null, 7)`: the Sleeper Agent phase at 4 distance, and the New Caprica phase at 7
  (`newCapricaDistance()`, null for the other three; rules A2.3.1, 12.4.3). Its `finalJumpDistance()` is null: no
  jump ends its game, the Admiral's order to leave does (rule 14.6). Its readers ask: `JumpingTheFleetEventProcessor`
  ends the game only at a final jump distance, the fuzzer's `Endings` takes the step `LEFT` for the objective
  reached, and the bots aim for the phase's 7 (`PositionValue.goalDistance`), then the return, then the ships and the
  humans off the planet ([bots.md](bots.md#new-caprica)).
- `StartGameEventProcessor` calls `ops.setUpNewCaprica()` (rule A3.6.1), which shuffles the 30 New Caprica Crisis Cards
  and sets them aside ([crisis-cards.md](crisis-cards.md#new-caprica-crisis-cards)): up to that shuffle the same seed
  deals what a Kobol game deals, after `GameStarted` (`NewCapricaObjectiveTest`).
- The lobby's host picks it as any objective (`RoomPage`, `Lobby.objective`), and a sandbox starts one
  (`NewSandboxPage` lists every constant).
- The journal's format 68 (`V49__format_68.sql`) added the constant, 69 the phase and its board, 70 the President's roll
  and the components of `SendToBrigEvent`, `ExecuteEvent` and `FinishExecutionEvent`, 71 the board's actions, the
  occupation forces and the stacks' events, 72 the New Caprica Crisis Cards, their deck and their events, 73 the return,
  the order to leave and `ExecuteEvent.leftBehind`. Each migration moves the stored games over, but
  `V53__format_72.sql` leaves a New Caprica game behind: one of 71 has no set-aside deck (choices.md). One of 72 plays on
  under the new rules (`V54__format_73.sql`).
- The fuzzer's `Endings` has `NEW_CAPRICA_HUMANS` and `NEW_CAPRICA_CYLONS`. Its `-Pobjective=NEW_CAPRICA` and the
  arena's play New Caprica games, and `all` plays the four objectives by turns ([testing.md](testing.md#random-playouts)).

## The phase and its board

- The board (rule 9.8): `LocationsArea.NEW_CAPRICA` holds its six `Location`s ("Medical Center", "Resistance HQ",
  "Detention", "Occupation Authority", "Breeder's Canyon", "Shipyard"), the last constants of the enum, so the
  legal answers of the other objectives keep their order. "Medical Center" and "Detention" are hazardous
  (`HAZARDOUS_LOCATIONS`, rule 8.3.1). `NewCapricaBoard` (`state/board/`, `NewCapricaBoardView`) holds its characters,
  the step and the two stacks; `GameView.inPlay` has its locations from the phase on.
- `NewCapricaStep`: null until the phase, then `OCCUPIED` (Galactica away, rule 14.4), `GALACTICA_IN_ORBIT` (after
  the return, 14.5) and `LEFT` (after the order, 14.6). `GameView.galacticaAway()` is `OCCUPIED`.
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
  in space stays, unmanned vipers too. Step 6 makes the set-aside New Caprica deck the Crisis deck
  (`NewCapricaOps.replaceCrisisDeck`, [crisis-cards.md](crisis-cards.md#new-caprica-crisis-cards)). The whole "Brig" leaves at once,
  so `BrigTitles.afterLeaving` finds nobody left and the titles stand. A "Stranded" Helo stays off the board, and
  `StartTurnEventProcessor` brings him to "Resistance HQ".
- The moves (`CharacterMoves.mayEnter`): New Caprica's locations are open to both sides (rule 9.8), the hazardous two
  only through effects (`MoveEventProcessor`). While Galactica is away only they are open (rules 14.4.3, 14.5.3); as
  one area, a move among them needs no discard. After the return the general rule holds again. With Galactica away
  Leoben's "Clouded" can leave him nowhere to go, others at the four open locations: the Movement step offers a move
  only to a player with a destination (`MoveEventProcessor.hasDestination`), and "Detention"'s pass leaves him there
  without one (`MoveFromDetentionEventProcessor.hasDestination`).

## The board's actions

- The six locations' events are in `event/location/newcaprica/`, each a `LocationEvent` with `LocationActionProcessor`,
  and `LocationEvent.canAct` has their cases. A "Human Action" is a human player's, an Infiltrating Leader's too, and a
  "Cylon Action" a Cylon player's (rule 9.8.1, `ActionSide`). "Resolute" takes either (FAQ): `RemoteActions` passes
  `canAct` its `eitherSide` with the Cylon locations, so "Organized" takes only the human ones.
- "Resistance HQ" (`ResistanceHqEvent`): `SkillCheckType.RESISTANCE_HQ` (7: Leadership, Tactics, Treachery) on another
  character on New Caprica, "Detention" included; the pass is `ExecuteEvent` with `cylonToo`.
- "Detention" (`DetentionEvent`): `SkillCheckType.DETENTION` (9: Politics, Tactics) on whoever takes it; the pass asks
  him for `MoveFromDetentionEvent`, a New Caprica location that isn't hazardous, unless someone freed him meanwhile.
  "Friends in Low Places" changes it in place of the "Brig"'s check while Zarek is on New Caprica (rule A2.1.1.17).
  Both checks are triggered by a location (`LOCATION_SKILL_CHECKS`): the window before them opens, "Political Prowess"
  plays on them.
- "Occupation Authority": the President draws a Quorum Card, while any are left, then may play one
  (`OccupationAuthorityEvent`, the "Quorum Chamber"'s pattern); the Cylon Action activates one occupation force, as
  the board says, its player's pick (`ActivateOccupationForceEvent`), then places one there
  (`OccupationAuthorityCylonEvent`).
- "Breeder's Canyon": the highest resource −1, the current player picking among tied ones, then the jump track
  advances, only while Galactica is away (`BreedersCanyonEvent`). The Cylon Action draws a Crisis Card that resolves as
  "Caprica"'s does and is the turn's Crisis Card (`BreedersCanyonCylonEvent`): `GameFact.PrepareForJumpSkipped` leaves
  out that turn's Prepare for Jump step, and in a Cylon player's turn `GameFact.CardActivationAdded` gives it the
  Activate Cylon Ships step for the card's icon (choices.md). `Turn` holds both until the next turn.
- "Shipyard": `ShipyardEvent(launchArea)` prepares a ship (`launchArea` null) or evacuates the top Prepared one to a
  viper launch area, then offers `MoveToGalacticaEvent` (a Galactica location that isn't hazardous, without a
  discard) to who stands on New Caprica as a human. The evacuation needs Galactica in orbit. `ShipyardCylonEvent` shows him the top Locked ship (`LockedShipSeen`) and asks
  `PlaceLockedShipEvent(top, bottom)`, the ship in one of the two.
- The "Medical Center" has none.
- On every location with a token (rules 8.4.2, 14.4.6), offered through `Actions.canTakeOtherAction`: a human's
  `AttackOccupationForcesEvent` rolls (`RollSource.OCCUPATION_FORCES_ATTACK`), 5 or more destroys one; a Cylon player's
  `DetainHumanEvent(target)` on a human there rolls (`DETAIN_HUMAN`): 1 to 3 "Detention", 4 to 7 the "Medical Center",
  8 nothing (FAQ errata). The table pictures the Objective Card for both rolls (`RollSource.source()`).
- The attack's roll opens `InterruptWindow.AfterOccupationForcesAttacked` after it, where the attacker may play
  "Maximum Firepower" as an interrupt card ([Interrupts](interrupts.md)); its close rerolls with the cards on the roll
  kept, and opens the window again. No auto-pass toggle passes it.
- The bots value the board's actions (`ActionValues`, [bots.md](bots.md#new-caprica)); the effect table measures the two
  checks and the two rolls, and the 30 Crisis Cards' sections, checks and rolls, in a phase `EffectTableGenerator` sets
  up for them.

## Occupation forces and the stacks

- `NewCapricaBoard` holds the tokens on the track ("Occupation Authority", "Breeder's Canyon", "Shipyard":
  `NewCapricaBoardView.OCCUPATION_TRACK`), the 4 of them the limit; the rest are in the supply.
- `ActivateOccupationForcesEvent` (rule 8.6.1.2): on a board without a token when it begins it places one on
  "Occupation Authority" and nothing moves; otherwise `advanceOccupationForces` moves each token a step, those on the
  "Shipyard" leaving first (`OccupationForceLeft`), and each that left queues `DestroyStackedShipEvent`. A Crisis Card's
  occupation forces icon activates them in the Activate Cylon Ships step, after the ships, also after the return
  (choices.md).
- `PlaceOccupationForceEvent(location)` takes one from the supply, nothing when it is empty;
  `DestroyOccupationForceEvent(player, location)` destroys one (`OccupationForceDestroyed`). The Crisis Cards
  queue them, a destruction through `OfferOccupationForceDestructionEvent`, whose player picks the location.
- `DestroyStackedShipEvent` destroys the top Locked ship, else the top Prepared one, else nothing
  (`NewCapricaBoardView.nextShipLost`, `ShipOps.destroyFromStack`): a `ShipMoved` to `REMOVED` and its resources.
- `PrepareCivilianShipEvent` moves the top Locked ship to the bottom of the Prepared stack (`ShipPrepared`);
  `EvacuateCivilianShipEvent(area)` the top Prepared one into space (`ShipMoved`), from Galactica's return on. A Crisis
  Card's "prepare or evacuate" is `OfferPrepareOrEvacuateEvent`, which offers the ones that can happen.

## Galactica away

- Until the return the ships in Galactica's space areas, the centurions on the Boarding Party track and Galactica's and
  Pegasus' locations stay as they are (rule 14.4). Every processor that would change one asks `galacticaAway()`:
  [Combat](combat.md) says how the effects skip it, [Actions](actions.md) which offers are withdrawn. An effect that is
  only what is ignored isn't offered, a larger one goes on without that part (choices.md).
- The reveal powers "damage Galactica" and "place a centurion" are left out of the reveal (`CylonRevealPowers`), Simon's
  "Modifications" isn't asked, "Protect the Fleet" in a skill check neither. "Basestar Bridge" keeps only its jump or
  pursuit roll, whose pursuit half does nothing.
- Galactica's, Pegasus' and the Cylon locations have no action meanwhile, from afar either (`LocationEvent.canAct`, FAQ).
- The effects of allies, Mission Cards and the Rebel Basestar don't ask: no New Caprica game has them. Nor do the
  sandbox's tools, which are setups.

## Galactica's return

- The fleet marker's step past −1 is "Auto Jump": while Galactica is away `IncreaseJumpPreparationEventProcessor`
  queues `GalacticaReturnsEvent` (`event/newcaprica/`) instead of the jump, and the marker goes back to the start as
  after any "Auto Jump". No Destination Card is drawn and the distance stays. `GalacticaReturned` turns the step to
  `GALACTICA_IN_ORBIT` (`GameView.galacticaInOrbit()`), then the battle of rule 14.5 comes from the Ionian
  Nebula's code (`PlaceBattleShipsEventProcessor.placeBattle`, as rule 14.5's placing is rule 15.2's first two steps): a basestar and 4 raiders in each area
  above Galactica, 2 vipers into each launch area, the current player's choice where too few are left
  (`PlaceBattleShipsEvent` options, rule 13.4), the pilots offered to alert, without the Ionian Nebula's track reset.
- From then on what stood still while Galactica was away works again: [Combat](combat.md), the locations' actions, the
  reveal powers. The moves follow the general rule (`CharacterMoves.mayEnter`): between New Caprica and Galactica or
  Pegasus for a human, the Cylon locations for a Cylon, a Skill Card each way; Colonial One stays destroyed (rule 14.5.3).
- The jump track isn't used any more (rule 8.7.2, choices.md): `IncreaseJumpPreparationEvent` and
  `DecreaseJumpPreparationEvent` do nothing, "FTL Control" has no action, and the jump icon of a Crisis Card neither.
  The Prepare for Jump step runs for an evacuation icon alone (rule 14.5.2, choices.md): each one queues
  `OfferEvacuationEvent`, which offers the current player `EvacuateCivilianShipEvent` to each viper launch area that
  can take the top Prepared ship, built when it runs, nothing with an empty stack. The Mutineer draws a Mutiny Card
  only for the jump icons (rule 8.7.1), so none in orbit. While Galactica is away the evacuation icon is ignored.
- The Pursuit track places no civilian ship in orbit (rule 14.5.4, `AdvancePursuitTrackEventProcessor`); its "Auto
  Attack" space works as always.
- `GalacticaReturnTest` covers the return and the track, `NewCapricaEndTest` the return and the moves through an
  engine.

## The order to leave and the end

- The Admiral's Title Card has an action after the return (rule 14.6): `OrderGalacticaToLeaveEvent`
  (`event/action/title/`, in `TitleActions.canAct`), from anywhere, "Detention" too (choices.md). It queues
  `LeaveNewCapricaEvent`: `GalacticaLeft` turns the step to `LEFT`; every ship of the stacks is destroyed with its
  resources, the Locked ones from the top, then the Prepared ones (rule 11.7.1.3); every human player on a New Caprica
  location is executed, clockwise from the current player; then `EndGameEvent`, its Personal Goals, its resource check
  and its Motive Cards (rule 16).
- `ExecuteEvent.leftBehind` is such an execution: as any it costs a morale, discards and reveals a hidden Cylon, but
  the player chooses no new character, and rule 7.2's check is left out (choices.md). An Infiltrating Leader's
  Infiltration ends there too; a revealed Cylon stays where he is, and one revealed since the executions were queued
  (Dee, whom the lost ships' morale executed first) isn't executed again.
- `EndGame.winners` counts a player without a character once the step is `LEFT`: he was left behind, and wins with his
  side (choices.md). The Personal Goal of an executed human went with his Loyalty Cards.
- The results tell the leaving: `GameStory` keeps who ordered it and, through `LeaveNewCapricaEvent`'s scope, the
  ships of the stacks it destroys and what they cost, as `MomentKind.LEFT_NEW_CAPRICA`; the executions after it are
  `EXECUTED` moments of their own.
- `LeaveNewCapricaTest` covers the order and the losses, `NewCapricaEndTest` the order through an engine and the
  results' moment.

## Detention, the Medical Center and the executions

- `GameView` says where a character is sent: `brigFor(player)` is "Detention" for a character on New Caprica (rule
  9.8.2), `sickbayFor(player)` the "Medical Center" (FAQ errata), `resurrectionLocation()` the "Medical Center" for
  everyone while Galactica is away (rule 9.8.3). `SendToBrigEvent` and `SendToSickbayEvent` ask as they run, so the
  effects that queue them name no place. `SendToBrigEvent.location` is null then; a Quorum Card, the President's roll
  and a new Boomer name one.
- `GameView.imprisoned(player)` is the "Brig" or "Detention". It is asked where both bind: no move, no second send, no
  way out through "Sickbay", no reveal power (rule 9.8.2.2), no "Assume Command", the discard down to 3 of a returning
  Leader, the Mutiny Cards over the limit, "Impulsive" and "Calculating", "Stim Junkie", and the goals and
  Motive Cards that name the "Brig".
- What stays the "Brig"'s alone: the titles (`BrigTitles`, the lines of succession, `MakeAdmiral`: rule 9.8.2 keeps them
  in "Detention"), the skipped Crisis step, the "Airlock"'s −4 and the "Brig"'s own action. `PlayCardsIntoSkillCheckEvent`
  takes 2 cards in "Detention" (rule 10.3.1), 1 in the "Brig".
- `MoveFromBrigEvent` frees a prisoner of either to a location of the same board (`isOnItsBoard`, `isValidDestination`
  without the hazardous ones): "Presidential Pardon", "Make a Deal", "Attorney".
- The Quorum Cards that name the "Brig"'s prisoners ("Execute Prisoner", "Presidential Pardon") ask
  `GameView.quorumBrig()`: "Detention" while the President is on New Caprica (rule 9.8.2.1), and always while Galactica is
  away. "Arrest Order" sends its target to the prison of the board the target is on (`brigFor`).
- The President's Title Card: `QuorumCardEventProcessor.process()` queues `PresidentDetentionRollEvent` after a Quorum
  Card the President plays from a New Caprica location, and 3 or less sends to "Detention". It doesn't roll for
  one who can't go there any more (in it already, or executed or revealed by the card).
- The "Medical Center": the Receive Skills step draws 1 card there, for everyone (rule 9.8.3). A hidden Cylon who
  reveals, an executed one and a returning Infiltrating Leader go there (`PlayerOps.resurrect`, which moves nobody who
  stands there already).
- `ExecuteEvent.cylonToo` executes a Cylon player too, whom every other execution passes over (rule 6.1.2.1): he
  discards his hand and miracle tokens, `resurrect()`s, keeps his Super Crisis Cards (FAQ), costs no morale, and his
  turn ends if it is his. "Resistance HQ" and "Resistance Bombings"' pass set it.
- A character chosen while Galactica is away starts at "Resistance HQ" (rule 14.4.7), Apollo without a viper. Boomer
  goes on to "Detention" when the one she replaces was executed on New Caprica (`FinishExecutionEvent.onNewCaprica`,
  rule A2.1.1.15).
- The abilities: "Coup" from "Detention", "Attorney" and "Meticulous" on New Caprica ([Character
  Abilities](character-abilities.md)). "Friends in Low Places" changes "Detention"'s check instead of the "Brig"'s while
  Zarek is on New Caprica.
- The bots weigh "Detention" as the "Brig" and the "Medical Center" as "Sickbay" (`TargetPolicy`).
- The log tells a send by its `CharacterMoved`, so the place is right there. The words of an option that sends someone
  name "Detention" or the "Medical Center" for a target on New Caprica (`labels/newCaprica.ts`, `sentTo`); those of a
  reveal or a Leader's return still say the "Resurrection Ship", as they do on "Hub Destroyed".

## What each viewer sees

- `GameProjection.newCaprica` (null in the other objectives): the step, the locations with their characters, the tokens
  on each location of the track (`OccupationForces`) and in the supply, and the two stacks as `CivilianShipStack`s:
  their sizes for everyone, their ships top first only for a viewer who `seesEverything()`, and the ships the viewer
  looked at (`known`, from his `revealedCivilianShipIds`) by id, not by place, as another Cylon may have moved one
  since (choices.md). In the live log `ShipsLocked` is hidden but its count, `LockedShipSeen` and `LockedShipPutBack`
  but to their player, and `PlaceLockedShipEvent`'s ship is private (`Disclosure`); the tokens' facts are public. The set-aside deck
  (`NEW_CAPRICA_CRISIS`) is among `GameProjection.decks` in a New Caprica game alone, its size for everyone, and
  `CrisisDeckReplaced` is hidden but its count.
- `GalacticaProjection.colonialOneDestroyed` reads `GameView.colonialOneDestroyed()`.
- The table draws the board in Colonial One's place once the phase begins, with the occupation forces, the two stacks
  and Galactica away ([frontend-table.md](frontend-table.md#the-board)); a ship that goes to a stack is worded in
  `describe.ts`. The 30 Crisis Cards, the Objective Card and the deck's back have their images in `assets/`.

## The sandbox

- `RelocateCivilianShipEvent` moves a civilian ship between the pile, space and the two stacks (onto the top), one
  `ShipMoved`; the stacks only once the board is in play. `SetOccupationForcesEvent(location, count)` sets the tokens on
  a location of the track, within the supply. `BringGalacticaBackEvent` brings Galactica back at once, while it is away,
  with the return's battle. `SetupForm` offers them from the schema, as every tool.

## Kobol, Earth and the Ionian Nebula stay the same

- No part of New Caprica changes their games: no deck, randomness, offer or fact. The fuzzer's digests per seed
  (`-Pdigests`, [testing.md](testing.md#random-playouts)) of 1,000 seeds per player count and objective, taken on
  `master` at `c1eb423b` before New Caprica's first change, stayed the same through all of it. A change to New
  Caprica compares them again.
