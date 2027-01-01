# Turn loop

The setup and the turns are ordinary events in `event/turn/`, so the engine knows nothing about steps. Each is a plain
`Event` about the current player.

`Turn` (`GameView.turn()`, `TurnView`) holds the turn number (player turns, not rounds), the `GameStep`, the current
and acting player, the turn's Crisis Cards and whether it returns to the Crisis step, the `DieRoll`, the open interrupt
window and its cards, the Skill Cards played for their abilities, the "Preventative Policy" loss reductions, the
"Negotiation" hold, whether the "Bridge" skipped the Crisis Card (`crisisDrawSkipped()`), whether the "Engine Room" waits
for the next Crisis Card (`engineRoomActivated()`) and the card it gave its icon to (`jumpIconGiven()`), the `TurnLimit`s each player used (what is limited to once a turn, e.g. the CAG's pilot action,
`TurnView.hasUsed(n, limit)`) and the character abilities each used (`TurnView.hasUsed(n, ability)`).

- The objective is a start parameter (`GameEngine.start(playerCount, seed, objective)`, Kobol without one), which
  `GameStarted` journals, and so are the game options (`GameOptions`, see [Game options](#game-options)).
  `StartGameEvent` follows rule A3.1: `ops.startGame()`, `ops.galactica().setUp()`, for Earth
  `ops.setUpEarth()` (the Mission deck shuffled, A3.6.3; Kobol draws nothing for it), for the Ionian Nebula
  `ops.setUpIonianNebula()` (A3.6.2, [ionian-nebula.md](ionian-nebula.md)), for New Caprica `ops.setUpNewCaprica()`
  (its Crisis deck shuffled and set aside, A3.6.1, [crisis-cards.md](crisis-cards.md#new-caprica-crisis-cards)), a random
  first player (`GameOps.chooseFirstPlayer`), then queues `CreateDestinyDeckEvent`, the players' bans if the
  options ask for them (`OpenBansEvent`), the `SelectCharacterEvent`
  decisions clockwise from the first player, the three `DetermineNext...` events, `CreateLoyaltyDeckEvent`,
  `ReceiveStartingSkillsEvent` (everyone but the first player), for the Ionian Nebula `SetUpTraumaAndAlliesEvent`
  (A3.10: each player draws his 3 trauma tokens, from the first player, then the first three allies are dealt), and
  the first `StartTurnEvent`. A 7 player game needs
  one Cylon Leader, a 3 player game none (rule A3.7.2.2): the last seat to choose must take the Leader if nobody has.
  Boomer and Athena may both play (rule 6.2.4); the alternate versions are Lee, Tom Zarek, Helo and Baltar.
- `StartTurnEvent` records the turn (`GameOps.startTurn()` counts it for the game and the current player) and queues
  one event per step, then `EndTurnEvent`: `ReceiveSkillsStepEvent` (at "Hub Destroyed" it discards the Super Crisis
  Cards and draws nothing; under the Ionian Nebula, in "Sickbay" or the "Brig" he first takes its trauma token,
  `TakeLocationTraumaEvent`, and draws his Skill Cards after it, `ReceiveSkillCardsEvent`, which a disaster's
  execution skips), `MovementStepEvent` (under the Ionian Nebula it ends with `EndOfMovementStepEvent`, which
  offers the encounter with an ally, [ionian-nebula.md](ionian-nebula.md#allies)), `ActionStepEvent`,
  `CrisisStepEvent`, `ActivateCylonShipsStepEvent`, `PrepareForJumpStepEvent`, `DiscardStepEvent`.
- Each step records `StepChanged` and applies its own exceptions. A step a player doesn't have records nothing: revealed
  Cylons (and Cylon Leaders who aren't Infiltrating, see `isHuman()`) have no Crisis and no Activate Cylon Ships step,
  unless "Breeder's Canyon"'s Cylon Action drew the turn's Crisis Card (`GameFact.CardActivationAdded`), and
  characters in the "Brig" no Crisis step. A turn in which the "Bridge" was activated has its Crisis step but draws
  no card (`GameFact.CrisisDrawSkipped`, rule 9.9.1), so the steps after it find none either. Movement and Action are a
  `OneOf` with a `NoOpEvent`. The Action step
  offers what `Actions.offerAction` finds (see [Actions and Skill Cards](actions.md)): an `ActionEvent` decision when the player can
  take his location's action or another one (`Actions.canTakeOtherAction`: an "Action:" Skill Card, a Quorum Card, a
  Mutiny Card, a Title Card's action, the Cylon reveal, a Personal Goal's reveal, an Infiltrating Cylon Leader's
  return, an "Action:" of his character sheet), and for a pilot an
  `ActivateViperEvent` decision too. A
  character with neither (e.g. in "Sickbay" without a card, see `LocationEvent.canAct`) gets no Action choice. The
  Movement step offers what `Actions.offerMovement` finds: a `MoveEvent` decision when he can move (not from the
  "Brig" or "Detention"; `CharacterMoves.mayEnter` says where: a location in play on his side, the Rebel Basestar's while its marker
  shows his side, New Caprica's for either side, and only those while Galactica is away, see
  [new-caprica.md](new-caprica.md#the-phase-and-its-board)), and a `MovementAbilityEvent` decision when he can play a "Movement:" card or use a "Movement:" ability of
  his sheet, in the "Brig" too (rule 10.4.1). The Movement and Action steps queue `EndOfMovementStepEvent` and
  `EndOfActionStepEvent` after the player's choice, only when he has an ability that acts then (see [Character
  Abilities](character-abilities.md)).
- `DiscardStepEvent` asks every player over the hand limit with `DISCARD_DOWN_TO_HAND_LIMIT`: Skill Cards over
  `handLimit()`, which several players pick at once, in the open (`SimultaneousDiscards.pick`, see
  [Crisis Cards](crisis-cards.md#crisis-cards)), then the President's Quorum Cards over `TitleOps.QUORUM_HAND_LIMIT` (10
  for every character, rule 4.4.1.1).
- The Crisis step draws a card, keeps it with the turn and queues `ResolveCrisisCardEvent` through `CrisisCardReveals`
  (see [Crisis Cards](crisis-cards.md#crisis-cards)); Laura Roslin draws 2 and picks one (`ReligiousVisionsEvent`, the other to the bottom). The
  Crisis Cards of a turn stay with it, in `TurnView.crisisCards()` (`GameOps.playCrisisCard`), for the icons the later
  steps read. `EndTurnEvent` discards them (rule 8.8), except the ones kept in play.
- The Activate Cylon Ships step activates the icon of the card drawn last (rule 8.6), then, when that card has the
  occupation forces icon, the occupation forces (`ActivateOccupationForcesEvent`, rule 8.6.1.2). "Fulfiller of Prophecy" sets
  `TurnView.returnsToCrisisStep()`: the step then also queues `CrisisStepEvent(again = true)`, which draws and resolves a
  new card and queues the Activate Cylon Ships step of that card. A Crisis step that is skipped queues none.
- `PrepareForJumpStepEvent` happens only when a Crisis Card of the turn has the "prepare for jump" icon ("Caprica"'s
  card resolved its own right after its effects, [crisis-cards.md](crisis-cards.md#crisis-cards)), because with the Kobol objective the icon is all the step does, and not at all in a turn whose Crisis Card "Breeder's Canyon"
  drew (`GameFact.PrepareForJumpSkipped`, [new-caprica.md](new-caprica.md#the-boards-actions)) or whose "Establish
  Sanitation" skipped it (`SkipPrepareForJumpStepEvent`, the same fact). The "Engine Room"
  (`BoardFact.EngineRoomActivated`) gives the icon to the next card `GameOps.playCrisisCard` brings into the turn
  (`GameFact.JumpIconGiven`), which uses the activation up; `TurnStarted` clears both, and the two facts of "Breeder's
  Canyon". It queues an `IncreaseJumpPreparationEvent` per icon, and the Mutineer draws a Mutiny Card (rule 8.7.1).
  `IncreaseJumpPreparationEvent` queues `JumpingTheFleetEvent` when the token moves past `MINUS_1`: the track has no
  "Auto Jump" space, the token goes back to `START`. While Galactica is in orbit around New Caprica the jump icons do
  nothing and the step happens for an evacuation icon instead, an `OfferEvacuationEvent` per icon and no Mutiny Card
  ([new-caprica.md](new-caprica.md#galacticas-return)).
- `EndTurnEvent` is the only resource check (rule 16.1). It queues `CylonsWinEvent` at 0, otherwise it passes the
  current player token to the left, past the players eliminated in the Ionian Nebula's Trial, and queues the next
  `StartTurnEvent`.
- `GameOps.endTurnEarly()` (`TurnEndedEarly`) ends a turn before its steps do, e.g. when the current player is
  executed. The Movement, Action, Crisis, Activate Cylon Ships and Prepare for Jump steps that are left then do nothing,
  the Discard step and `EndTurnEvent` still happen. `TurnStarted` clears `TurnView.endedEarly()`.
- A Stranded Karl "Helo" Agathon is off the board until `StartTurnEvent` puts him on the Hangar Deck ("Resistance HQ" while Galactica is away) at his player's
  2nd turn (`PlayerView.turns()`, which an execution starts again for the new character). Until then the Movement and
  Action steps skip him, and `SendToBrigEvent` and `SendToSickbayEvent` leave him alone.

## Game options

`GameOptions` (`state/`) is what the host changes of the rules, beside the objective: `GameEngine.start(playerCount, seed,
objective, options)`, `GameOptions.DEFAULT` without them (nothing changed, and neither the Personal Goals nor the Final
Five in the Loyalty deck, and no wait for every player's interrupt cards). `GameStarted` journals them, `GameView.options()` reads them, and every viewer sees them
(`GameProjection.options`) but `startAsCylon`. `GameOptions.problem(playerCount)` says why a game can't start with them, and the engine
refuses to; the lobby asks the same.

- Bans: `CharacterPool` holds the characters left and how many players find one: the Cylon Leaders count as one, and so
  do both versions of a character. At least one military leader, political leader and pilot has to stay, and a Leader
  in a 7 player game. `SelectCharacterEventProcessor.canBeSelected` leaves the host's bans (`bannedCharacters`) and the
  players' (`GameView.playerBans()`) out for the whole game, until an execution finds nobody else left to choose: then
  the banned ones may be chosen, and the humans lose (rule 7.2) only once they are used up too. At the setup the banned
  characters still count for the most plentiful type (rule A3.7.2); a type with nobody left to choose is passed over.
- `bansPerPlayer` (0 to 5, 0 without them): `OpenBansEvent` asks every player for that many `BanCharacterEvent`s at once
  and in secret, or for fewer where the host's bans leave fewer characters to spare (`BanCharacterEventProcessor.bansEach`).
  A ban is judged by the host's and the player's own alone, so several players may ban the same character and no
  rejection tells of another's. `GameFact.BanPicked` keeps them (`GameView.banPicks`) until `RevealBansEvent` turns
  them all up: a `CharacterBanned` per player and character, or a `BanDropped` for one that would leave somebody without
  a character to choose (first bans before second ones, clockwise from the first player).
- `resources` (`ResourceModifiers`): from -3 to +3 each, which is all population's dial has room for (it ends at 15).
  `BoardFact.StartingResourcesSet` holds the levels, only in a game that changes them.
- `trulyBlindJump`: `DrawDestinationCardsEventProcessor` puts the top 2 Destination Cards at the bottom before a "Blind
  Jump" draws.
- `cylonHandicap`: `WinChecks.humansFallShort` ([the end of the game](jump-and-endgame.md#end-of-game-and-titles)).
- `balancedMotives`: a Cylon Leader's first two Motive Cards are one of each allegiance
  (`PlayerOps.drawBalancedMotiveCards`); the one of the Sleeper Agent phase is any.
- `personalGoals`, `finalFive`: whether these cards are shuffled among the "You Are Not a Cylon" cards the Loyalty deck
  is built from (`CreateLoyaltyDeckEventProcessor`).
- `waitForInterrupts`: an interrupt window waits for everyone who can play a card or an ability for it (rule 13.3);
  without it the first one played closes the window. Either way it opens again for what is still possible once that has
  resolved ([interrupts.md](interrupts.md)).
- `startAsCylon`: "Start Cylon" of a practice game's lobby, for the host, who is player 1. A "You Are a Cylon" card lies
  on top of the Loyalty deck (`LoyaltyDeckOps.create`), whose first card is dealt to player 1; the deck is the one the
  rules give, and another Cylon card in it lies anywhere under it. He is the first player (`GameOps.chooseFirstPlayer`)
  and chooses no Cylon Leader (`SelectCharacterEventProcessor`): choosing before the others, he always finds a human.
