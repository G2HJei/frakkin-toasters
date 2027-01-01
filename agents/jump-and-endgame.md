# Jump, Kobol and the end of the game

## Jump and Kobol

The jump is a chain of events, one per step of rule 12.1.1. `JumpingTheFleetEvent` comes from the "FTL Control" action
and from `IncreaseJumpPreparationEvent` (the track has no "Auto Jump" space, the token goes back to `START`). Under New
Caprica, "Auto Jump" brings Galactica back instead while it is away, and the track isn't used once it is in orbit
([new-caprica.md](new-caprica.md#galacticas-return)).

- `JumpingTheFleetEventProcessor` queues a decision per assault raptor in space (`one(ReturnAssaultRaptorEvent,
  NoOpEvent)`: its pilot, or the current player when unmanned, may keep it there), `ReturnVipersToReservesEvent(true)`,
  `MoveCylonShipsToFleetBoardEvent`, `RemoveMissionCardEvent` while a Mission Card is on "Active Mission" (step 3, see
  [Demetrius and the missions](#demetrius-and-the-missions)) and `DrawDestinationCardsEvent`. At the objective's
  `finalJumpDistance()` (8 for Kobol, 10 for Earth) it queues `EndGameEvent` instead. New Caprica has none (null): the
  Admiral's order to leave ends its game ([new-caprica.md](new-caprica.md#the-order-to-leave-and-the-end)).
- The Admiral, or the Mission Specialist with 3 cards instead of 2 (his card then leaves play), picks a
  `ChooseDestinationEvent`, which names the chosen card and the others, which go to the bottom. `ResolveDestinationCardEvent`
  records `DestinationReached` (`GameView.destinations()` and `distanceTraveled()`), queues the card's effects
  (`DestinationCardFollowups`, the card text in its comments), `ObjectiveInstructionsEvent(distanceBefore)` and
  `ResetJumpPreparationEvent`. "Lion's Head Nebula" advances the track after the reset, "Misjump" draws its new card at
  once. A jump that begins the Ionian Nebula's Crossroads phase leaves the reset to the phase's battle
  ([ionian-nebula.md](ionian-nebula.md#the-crossroads-phase)), and one that begins the New Caprica phase to its setup's
  step 7 ([new-caprica.md](new-caprica.md#the-phase-and-its-board)): `phaseResetsJumpTrack`. "Lion's Head Nebula"'s
  +2 comes after either. `DestinationCard` has the printed distance and how many copies the deck holds, and "Mining Asteroid" is left out because the Crisis deck has no
  "Scar". "Legendary Discovery" counts as 1 distance too, through `crisisCardsInPlay()`, and so do the Mission Cards
  through `MissionsView.distance()`.
- The cards that ask the Admiral: `RiskShipsEvent` (with `RiskResultEvent` after the roll, only when enough ships are in
  the "Reserves"), `GasGiantEvent` (an option per kind of viper, assault raptors among them), the "Civilian Convoy"
  trade and the "Gas Cloud" (`GasCloudEvent`: the top 3 Crisis Cards, then a choice of every placement of them,
  `PutBack`). "Ragnar Anchorage" repairs as
  many ships as the Admiral chooses, up to 3 vipers and 1 raptor, or none (`RagnarAnchorageEventProcessor.offer`: each
  count, then a `NoOpEvent`); which ones of a kind is the best for the fleet, Mark VIIs first.
- `ObjectiveInstructionsEvent` queues `SleeperAgentPhaseEvent` when the distance reaches the objective's
  `sleeperAgentDistance()` (4 for all three) for the first time, and then, under the Ionian Nebula, `CrossroadsPhaseEvent`
  when it reaches `crossroadsDistance()` (8), or under New Caprica `NewCapricaPhaseEvent` when it reaches
  `newCapricaDistance()` (7). After the Crossroads phase, the next jump ends the game as Kobol's final jump does; a
  Trial that leaves no human ends it at once, the Cylons winning.
  It deals a card per player with `DealLoyaltyCardsEvent` (Motive Cards to a Cylon Leader), two to Boomer, whose "Sleeper
  Agent" then sends her to the "Brig" (`SleeperAgentEvent`) unless she is a revealed Cylon; Baltar's "Coward" card
  comes at the start of the game only. Then `FinishSleeperAgentPhaseEvent` has the revealed Cylons pass on the Mutineer card and hand their
  cards to a human, and the current player choose who draws an extra card when nobody got the Mutineer card. From 7
  distance on no Loyalty Cards are handed off (`FinishSleeperAgentPhaseEventProcessor.canHandOffLoyaltyCards`).
- `RevealMutineerEvent(playerNumber, drawsLoyaltyCard)`: the card stays among the Loyalty Cards and everybody knows it
  (the projections show it faceup). The player loses the titles, draws a Mutiny Card and, when dealt it facedown, another
  Loyalty Card.
- `EndGameEvent` follows rules 16.1 and 16.2: each unrevealed Personal Goal of a human reduces its resource by 1
  (`EndGame.takePersonalGoals`, `LoyaltyCard.personalGoalResource`), and the Cylons win if a resource is 0, or by the handicap of a game with
  `GameOptions.cylonHandicap` (`WinChecks.humansFallShort`): a "You Are a Cylon" card is still in the Loyalty deck, and
  a resource is at 1, 5 Galactica locations are damaged or a centurion is one space from the end. It changes no level,
  so the Motive Cards read them as they are, and only the winning team. Every ending goes through
  `EndGame.end(game, ops, team)`: the Cylon Leaders reveal the Motive Cards they can (`MotiveCards`, the requirements as
  printed, `MotiveCard.allegiance`), and `GameEnded` carries the winning players (`GameView.winners()`), the Leaders with
  at least two revealed cards of the winning allegiance and at most one unrevealed included (rule 16.3.2). A player
  without a character is among them only after Galactica left New Caprica, which executed him without a new one. The Motive
  Cards and Personal Goals revealed during the game are under [Cylons and Loyalty Cards](cylons-and-loyalty.md#cylons-and-loyalty-cards).

## Demetrius and the missions

Earth only (rule 9.9). Demetrius is `DemetriusBoard` (`BoardsHolder.demetrius`), in play while the objective is Earth
(`GameView.inPlay`, so no fact puts it there), and a ship of its own: `LocationsArea.DEMETRIUS`, so moving there from
another ship takes the discard. Its locations (`location/demetrius/`) are never damaged.

- The "Bridge" (`BridgeEvent`, offered while no card is on "Active Mission" and the Mission deck or its discards hold
  one) records `GameFact.CrisisDrawSkipped` (`TurnView.crisisDrawSkipped()`: that turn's Crisis step draws nothing, so
  its Activate Cylon Ships and Prepare for Jump steps have no card either), draws the top Mission Card onto "Active
  Mission" (`MissionOps.activate`, `MissionFact.Activated`) and starts its check. An empty Mission deck reshuffles its
  discards on the draw (rule A2.3.12).
- "Tactical Plot" looks at the top Mission Card (`LookAtTopCardEvent(MISSION)`), then puts it back on top or at the
  bottom (`PlaceMissionCardsEvent`), which hides the card from the others like the Destination one. "Captain's Cabin"
  (`CaptainsCabinEvent(color)`) has every player, from the current one, draw a card of the colour while that deck has
  one; Treachery may be named.
- `Missions` (`GameView.missions()`, `MissionsView`) holds the card on "Active Mission", whether it lies face down,
  its `MissionOutcome` (null while its check runs) and the cards reached. `distance()` is the reached cards plus a face
  up active card that passed (rule 9.9.3.3), so a passed distance counts at once and `MissionResolvedEvent` queues
  `ObjectiveInstructionsEvent` like "Legendary Discovery"; the final jump still waits for a jump.
- `RemoveMissionCardEvent` at the jump's step 3 (rule 12.1.1): a face down card is shuffled into the draw pile alone
  (`MissionFact.ShuffledBack`, its order hidden in the live log, `Deck.replaceDrawPile` keeps the discards), a passed
  distance card goes next to the Objective Card (`MissionFact.Reached`), any other onto the discard pile
  (`MissionFact.Discarded`).
- The results are in [Skill Check Results](skill-checks.md#skill-check-results): "Attack on the Colony" and "The Red
  Stripes" clear only the main board (the errata of A2.3.12), back to the supply, before taking ships out of the game
  from the supply (`GalacticaOps.removeFromGame`, `ShipMoved` to `REMOVED`).

## End of Game and Titles

- `WinChecks` (`event/endgame/`) holds the Cylon wins that happen at once (rule 16.1): a centurion at the end of the
  Boarding Party track, and 6 damaged Galactica locations. The engine asks after every event, and `ScopeClosed` records
  the result with the event's followup, so restore never runs the checks. The resource check stays in `EndTurnEvent`.
- `CylonsWinEvent` ends the game for the Cylons: the unrevealed Personal Goals take their resources as at the final
  jump, which a Cylon Leader's Motive Cards wait for (rule 16.3.1, choices.md), and then `EndGame.end` (the
  `GameEnded` fact). What the goals empty then isn't what lost the game (`GameStory.depletedBefore`).
  `GameView.outcome()` gives the winning `Team`, which `Finished(winner)` reports, and `GameView.winners()` the players
  who won. A test script that plays to the end has to end the game, e.g. with a `CylonsWinEvent`.
- Titles in the "Brig" (rules 4.4.2.3 and 4.4.3.2; "Detention" takes none, rule 9.8.2): `DetermineNextAdmiralEvent` and `DetermineNextCagEvent` pick the
  highest in line outside the "Brig", and when every human is in it, the highest in line there.
  `LineOfSuccessionSelector.nextInLine` skips revealed Cylons, and `calcNextInLine` leaves a title given away with the
  last human who holds it: it is vacant only with nobody left who can hold it. Each processor's `LINE_OF_SUCCESSION` is the line,
  highest first, which the wire schema exports for the reference's Titles tab. Leaving the "Brig" (`LeaveBrigEvent`,
  `MoveFromBrigEvent`) queues them again while the Admiral or the CAG is still inside (`BrigTitles.afterLeaving`), so
  the one who left takes the title.
- The Admiral's and the CAG's Title Card actions are under [Combat](combat.md), the President's under [Quorum Cards](quorum-and-mutiny-cards.md#quorum-cards).
