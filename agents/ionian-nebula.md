# The Ionian Nebula

The Ionian Nebula Objective Card and the rules that come with it, the rulebook's green background. The host picks it
in the lobby, as a sandbox does. The choices made where its rules are silent are in `choices.md` ("The Ionian
Nebula").

## The objective

- `ObjectiveCard.IONIAN_NEBULA(4, 8, 8)`: the Sleeper Agent phase at 4 distance, the final jump distance 8, and the
  Crossroads phase at 8 (`crossroadsDistance()`, null for Kobol and Earth). The phase always comes before the jump at
  8 or more, so that jump is "the next jump after the phase" (rule 15.4.2), and `JumpingTheFleetEventProcessor` and
  the fuzzer's `Endings` judge it by `finalJumpDistance()` as for Kobol.
- `StartGameEventProcessor` calls `ops.setUpIonianNebula()` (rule A3.6.2: the trauma pool, the location tokens, the
  Ally deck's shuffle, the six basestar damage tokens and the Crossroads deck's shuffle), and queues
  `SetUpTraumaAndAlliesEvent` before the first turn (A3.10).
- A Kobol or Earth game doesn't change by a byte for the Ionian Nebula: the fuzzer's digests per seed
  (`-Pdigests`, [testing.md](testing.md#random-playouts)) of 1,000 seeds per player count and objective are compared
  after every phase of the plan.

## Trauma

- `TraumaToken` (benevolent, antagonistic, disaster, with `inBox`: 18, 18 and 2) and `Trauma` (`Game.trauma`,
  `TraumaView`): the pool as counts, a bag nobody sees into, and the token on "Sickbay" and the "Brig". A player's
  tokens are `Player.trauma`. `TraumaOps` draws a random token by the counts, and `TraumaFact` names it
  (`PoolFilled`, `TokenDrawn` with the location it came from or none for the pool, `TokenRevealed`,
  `TokensDiscarded`, `TokenPlacedOnLocation`, `LocationTokenDiscarded`).
- Setup: the pool filled, a token on "Sickbay" and one on the "Brig" (A3.6.4), then `SetUpTraumaAndAlliesEvent`: each
  player from the first draws 3 (`DrawStartingTraumaEvent`: a disaster is shown, set aside and drawn again, then
  goes back).
- `DrawTraumaEvent(n, count)` draws one by one; an empty pool ends it. A disaster is shown at once and resolves
  (`TraumaDisasterEvent`, rule 4.5.3): a human (`isHuman()`, so an unrevealed Cylon and an Infiltrating Leader
  too) puts it back and is executed, and the draw stops; a Cylon draws the rest plus 2, the disaster kept aside until
  the draw is over. `DrawTraumaEventProcessor.hasTrauma` says who has trauma at all: an Ionian game, a player with a
  character.
- The turn start (rule 8.2.1): in "Sickbay" or the "Brig" `ReceiveSkillsStepEvent` queues `TakeLocationTraumaEvent`
  (the token taken, an unseen pool token placed on the same location, the token resolved as drawn) before
  `ReceiveSkillCardsEvent`, so an execution skips the draw.
- An execution (rule 7.6): a proven human discards his tokens, a Cylon keeps them, and `FinishExecutionEvent` has
  the new character draw 3.
- `DiscardTraumaEvent` (a choice of tokens, `discardExactly(n)`, offered by `DiscardTraumaEventProcessor.offer`)
  and `DiscardRandomTraumaEvent` are there for the cards that discard trauma. "Strange Music" discards after a look whose
  Final Five cards may take the last token, so it is offered as it comes (`OfferTraumaDiscardEvent`).
- Who sees what: the owner his tokens, the others their count (`PlayerProjection.trauma`); the pool's size and the
  locations holding a token to everyone, their kind to nobody (`GameProjection.ionianNebula`). In the log a draw is
  `Hidden` with the count and the location it came from, a discard too unless it is a disaster; how the log tells
  them is in [frontend-table.md](frontend-table.md#the-log).
- The sandbox gives a player a token from the pool (`GiveTraumaTokenEvent`, never a disaster), takes one back
  (`TakeTraumaTokenEvent`) and sets the token on "Sickbay" or the "Brig" (`SetLocationTraumaEvent`).

## Allies

- `AllyCard` (35, `state/ally/`): its location and the characters it stands for, every version of one
  (`GAIUS_BALTAR` and `GAIUS_BALTAR_ALT`), none for the seven who aren't characters. `DeckId.ALLY` is shuffled at
  setup and never refilled: an ally leaves the game into `removedComponents`. `Allies` (`Game.allies`,
  `AlliesView`) holds the allies in play as `AllyInPlay`: the card, who drew it, its trauma token and who placed it
  (none for a pool token). `AllyOps` records `AllyFact` (`AllyPlaced`, `AllySkipped` with its `AllySkip`,
  `AllyEncountered` with the token and who placed it, `AllyRemoved` with its `AllyRemoval`); `TraumaOps.placeOnAlly` records
  `TraumaFact.TokenPlacedOnAlly`.
- A draw (`DrawAllyEventProcessor.drawFitting`) skips a card whose character a player has, or who was executed, or
  whose location is out of play or destroyed (nothing in scope destroys "Colonial One" yet, so that skip waits for a
  card that does); an empty deck draws nothing. `DrawAllyEvent(n, ownToken)` places the ally, then the drawer puts one
  of his tokens on it (`PlaceTraumaOnAllyEvent`, a decision) or, with none, `ownToken` false or no character (one
  executed while another execution goes on), an unseen pool token goes on it; none when the pool is empty.
- Setup: after the trauma draws, `DealStartingAlliesEvent` places 3 allies with pool tokens (A3.10).
- The encounter (rule 8.3.6): `EndOfMovementStepEventProcessor` ends every Ionian Movement step (`actsThen`) and
  queues `OfferAllyEncounterEvent`; when Ellen's or Romo's ability (`EndOfMovementAbilitiesEvent`) acts there too, he
  chooses the order, since each may change what the other finds. It offers `EncounterAllyEventProcessor.offer` as it runs: nothing unless a human (`isHuman()`)
  stands with an ally, the ally there, or his pick among several (a decision). No other move encounters (8.3.6.2), and the step
  comes once per turn. The token is revealed and back in the pool, the ally leaves (`ENCOUNTERED`), then its result:
  the upper for a benevolent token, the lower for an antagonistic one, none for a disaster or no token. Then he draws
  the next ally with his own token.
- Replacements (rule 7.5.1): `ReplaceAllyEvent` has the Cylon (`!isHuman()`) with the most trauma draw with his own
  token, the current player choosing among tied ones (`ChooseAllyDrawerEvent`); with none, the current player draws
  with a pool token. `RemoveAlliesEventProcessor.afterDamage` follows each processor that damages a Galactica location
  (`DamageGalacticaEvent`, the two damage-token choices, the sandbox's `DamageLocationEvent`) with a
  `RemoveAlliesEvent` per newly damaged location that holds allies: they leave (`LOCATION_DAMAGED`), then one
  replacement each. Under the other objectives it returns their followup unchanged. `FinishExecutionEvent` queues
  `RemoveChosenAllyEvent` after the new character's trauma: his ally leaves (`CHARACTER_CHOSEN`) and is replaced
  (rule 7.5).
- `AllyCardFollowups` builds the 70 results, each paraphrased in a comment ("you" is the player who encounters).
  Most are events the engine had; the new ones are in `event/ally/`: `ResolveAllyRollEvent` (a `RollSource` per
  rolling ally, so the roll interrupts apply), `AllyTargetEvent` (Helena Cain's execution, Saul Tigh's "Brig", Gaius
  Baltar's look), `DestroyShipsInAreaEvent`, `UnmannedVipersStrikeEvent`, `PushCenturionsBackEvent`
  (`BoardFact.BoardingPartyPushedBack`), `TakeDestinyCardsEvent`, `ArrangeCivilianShipsEvent` (every ship looked at,
  then "Communications"' `MoveCivilianShipEvent` once per ship), `ReturnCivilianShipEvent` (an escort's return),
  `MoveAnywhereEvent` (offered as it comes, `OfferMoveAnywhereEvent`: a trauma draw before it may have executed or
  revealed him; a pilot lands his ship there, `PlayerOps.sendTo`), `RepairLocationsEvent`, `RepairDamagedVipersEvent`, `ShuffleNotACylonInEvent`, and Aaron
  Doral's `ConsiderQuorumCardsEvent` and `TakeQuorumCardEvent` (the kept card held and played through its event,
  as after "Popular Influence"). Anders' lower result damages `DamageVipersEvent.Area.UNMANNED_SPACE`.
- Who sees what: the allies, their locations, whether a token lies on each and who placed it, to everyone; the token's
  kind to its placer only (`GameProjection.ionianNebula().allies()`); the allies out of the game to everyone, face up
  (`alliesOut`). The Ally deck is listed only in an Ionian game. The turn keeps its encounter for the turn panel
  (`Turn.allyEncounter`, set as `AllyEncountered` applies).
  In the log a token placed on an ally is `Hidden` to all but its placer, with the ally's location.
- The sandbox stacks the Ally deck (`PutAllyCardOnTopEvent`) and places an ally from it with a pool token, fitting or
  not (`PlaceAllyEvent`).

## Basestar damage

- The alternate tokens (rule A2.5.10) are the core four with `COLLATERAL_DAMAGE` and `DAMAGE_TO_PERSONNEL`.
  `DecksHolder` starts the deck with `BasestarDamage.CORE`, the four in their old order, so Kobol and Earth shuffle
  the same deck as before; `setUpIonianNebula()` shuffles all six in its place.
- Each counts as one damage. `DamageBasestarEventProcessor` resolves the new two as they are attached, and a third
  damage then destroys the basestar through `DestroyBasestarEvent` (a core token still destroys it at once).
- "Collateral Damage": the attacking player, `actingPlayer()`, picks how many raiders of the basestar's area go, 0 to
  3, from the `CollateralDamageEvent` options (raiders are alike); none to pick without raiders there.
- "Damage to Personnel": a `DrawTraumaEvent(2)` for each revealed Cylon player (`!isHuman()`), from the current player
  on.

## The Crossroads phase

- The trigger: `ObjectiveInstructionsEventProcessor.crossroadsBegins(game, distanceBefore)`, once, when the distance
  first reaches `crossroadsDistance()`: at a jump's destination or through "Legendary Discovery". At a jump,
  `ResolveDestinationCardEventProcessor` leaves out `ResetJumpPreparationEvent`, as the battle resets the track
  (rule 15.2), and "Lion's Head Nebula"'s `afterReset` still comes after the phase (A2.3.14.2). Kobol's and Earth's
  followups are the same objects as before.
- `CrossroadsPhaseEventProcessor` records `CrossroadsFact.PhaseStarted`: the Cylon Leaders judged as humans (those
  Infiltrating) and as Cylons (rule 15.3.2). It queues, in order: `SetUpIonianBattleEvent` (a basestar and 4 raiders
  in `GALACTICA_SPACE_5_6` and `GALACTICA_SPACE_3` through the ops, which handle a short supply as rule 11.4.2 does;
  4 vipers from the Reserves alternating between the launch areas; `PlaceBattleShipsEvent` options for each kind of ship
  too few are left of, rule 13.4; then `OfferAlertViperPilotEvent` for them in a game
  with Lee "Apollo" Adama, whose action comes at once; then the reset), `DealCrossroadsCardsEvent`, a
  `RevealCrossroadsCardEvent` per player from the current one, `TrialEvent` and `EndCrossroadsPhaseEvent`.
- The deal takes the top card for each player from the current one (the deck was shuffled at setup), then asks each
  player with trauma for a `PlayCrossroadsTokenEvent` through one `SimultaneousDecisionsEvent` (a `SecretEvent`
  each). A player without trauma picks his result at his reveal (`ChooseCrossroadsResultEvent`, a `OneOf`).
- The reveal resolves `CrossroadsCardFollowups.result(card, token)`: the 14 results, each paraphrased in a comment.
  The results that name a player go through `CrossroadsTargetEvent` (`isTarget` holds who may be named), "Scanned"'s
  four raiders through `ScanRaidersEvent` (an area at a time), "Miraculous Return"'s basestar through
  `DamageChosenBasestarEvent`, and its viper through `ReturnDestroyedViperEvent`. An executed player keeps his card
  and token, and his new character resolves them (rule 15.3.5).
- `CrossroadsSides.onHumanSide(game, player)`: a Cylon Leader's side from `PhaseStarted` until the phase ends,
  `isHuman()` for everyone else, so an unrevealed Cylon is a human and one revealed during the phase a Cylon.
- The phase interrupts the turn (rule 15.1): `GameView.turnInterrupted()` from `PhaseStarted` until `PhaseEnded`.
  `GameView.isTurnOf(n)` is then false for everyone ("ECO Officer", "Longshot", "Hotshot", "Quick Fix", "Dutiful",
  "Maintenance Engineer"), and so is `CharacterAbilities.canUseOncePerTurn` ("Memento", which isn't even triggered,
  and "For Love"). "Preventative Policy" (`AbstractOps.loseResource`, and the turn panel's `lossReductions`) and
  "Negotiation" (`GameView.cylonShipsHeld()`) wait for the turn to resume.
- The reveal makes its player the acting one, and `CrossroadsView.resolving()` names him until the Trial, which gives
  the acting back to the current player: `GameView.decidingPlayerNumber()` is the resolving player then, otherwise the
  current one. The engine's chooser of a `OneOf` of plain events and the ally replacement (`ReplaceAllyEvent`,
  `ChooseAllyDrawerEvent`) ask it, so the order of the raiders' areas is his choice; what reads `actingPlayer()` (the
  vipers to damage, "Collateral Damage") is his too. The turn's end on an execution still reads the current player.
- `Crossroads` (`state/crossroads/`, `GameView.crossroads()`) is null until the phase begins and stays after it with
  the step (`CrossroadsStep`), each player's card, token, result, reveal, and the Trial's shown and discarded tokens.
  The facts are `CrossroadsFact`, the ops `CrossroadsOps`. `PutCrossroadsCardOnTopEvent` stacks the deck in a
  sandbox, and `AddReachedDestinationEvent` brings one to the phase without a jump. The table plays the phase on a board
  of its own ([frontend-table.md](frontend-table.md#the-crossroads)).

## The Trial

- `TrialEvent` runs rule 15.4.1's steps from the current player on. Step 1 is `TrialCleared`: the played tokens and
  those on the allies and the locations go back to the pool, and the allies and the dealt cards leave the game. Step 2:
  `TrialTokensShown` for each player with tokens, then the humans discard their benevolent tokens and the Cylons their
  antagonistic ones (`TrialTokensDiscarded`). Step 3: a player with 2 or fewer left discards them.
- Steps 4 and 5, `TrialEventProcessor.eliminations`: the players with the most tokens left are tied. Every tied Cylon
  goes, and one tied human; among several, the President picks (`ChooseTrialEliminationEvent`), himself too, or the
  current player without a President. Nobody goes when nobody holds a token. The eliminations run in turn order.
- `FinishTrialEvent` boxes the tokens (`TokensBoxed`: the pool and every player's trauma emptied); with no human left
  the Cylons win (`CylonsWinEvent`).

## Elimination

- `EliminatePlayerEvent(eliminatedPlayerNumber)` runs the execution's steps without a new character (rule 15.4.1.1):
  his Skill, Mutiny, Quorum and Super Crisis Cards, miracle tokens, the Quorum Cards given to him and his trauma are
  discarded. An unrevealed Cylon reveals his first "You Are a Cylon" card; a human reveals his Loyalty Cards, costs 1
  morale and resolves a Final Five card as an executed one (`ExecuteEventProcessor.finalFiveRevealed`). Then his
  character leaves (`removeCharacter`), `PlayerFact.Eliminated`, his turn ends if it was his, and his titles pass on
  while a human is left to take them.
- `GameView.players()` leaves the eliminated players out, `allPlayers()` keeps every seat (the seats of the
  projections, the setup, the player count). `FollowupUtils.playersFrom` goes round the seats and skips them, the turn
  passes over them (`EndTurnEventProcessor`), `EventProcessor.isPlayer` refuses them as a target, and an event of an
  eliminated player fails its check. A jump in the middle of an effect (an action, a Crisis, a Crossroads result) can
  begin the phase there, so the rest of that effect may hold events of a player the Trial eliminated: queued, they do
  nothing (`EventProcessor.prepareQueued`), and his decisions are skipped ([engine.md](engine.md)), e.g. the one a
  sandbox's `AddReachedDestinationEvent` began the phase ahead of. `AbilityTriggers` offers no ability of his, e.g.
  Dee's "Emotionally Fragile" for the morale her own elimination cost. `PlayerProjection.eliminated` marks his seat, and
  `Player.eliminatedCharacter()` keeps the character he left with, only to show him by. He has no `character()`, so `EndGame.winners()` leaves him out: he has lost (16.4).
