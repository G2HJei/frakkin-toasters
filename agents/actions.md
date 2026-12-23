# Actions and Skill Cards

`event/action/` knows what a player can do now, for the Action step and everything else that gives an action. Every
"Action:" and "Movement:" Skill Card is built, "Popular Influence" with the Quorum Cards
(see [Quorum Cards](quorum-and-mutiny-cards.md#quorum-cards)): its player gives one drawn Quorum Card to the President and holds the other
(`PlayerPile.QUORUM`) to play it, through a decision on that card's event, or discard it.

- `Actions.canTakeAction` is "his location's action (`LocationEvent.canAct`) or another one" (`canTakeOtherAction`:
  a playable "Action:" Skill Card, a Quorum Card, a Mutiny Card, a Title Card's action through `TitleActions.canAct`,
  the Cylon reveal through `RevealCylonEventProcessor.canReveal`, a Personal Goal through
  `RevealPersonalGoalEventProcessor.canReveal`, the Infiltration Card's return through
  `ReturnToResurrectionShipEventProcessor.canReturn`, the attack on the occupation forces or the detention of a human
  on New Caprica (`AttackOccupationForcesEventProcessor.canAttack`, `DetainHumanEventProcessor.canDetain`, rule 8.4.2),
  an "Action:" of the character sheet through
  `CharacterActions.canUseAny`),
  and
  `offerAction(game, n)` builds the choice: `one(decision<ActionEvent>, NoOpEvent)`, for a pilot
  `one(decision<ActivateViperEvent>, decision<ActionEvent> when he has another action, NoOpEvent)` (rule 11.2.1). A location
  event fails for a pilot, who is in space. `ActivateViperEvent` isn't an `ActionEvent`, because a non-pilot's one
  activates an unmanned viper.
- A Skill Card played for its ability is a `SkillCardEvent` (`playerNumber`, `card`), one record per card in
  `action/skillcard/`, which implements the interface of its timing: `ActionEvent` for "Action:",
  `MovementAbilityEvent` for "Movement:" (used instead of moving, once a turn, rule 8.3.5). The engine's
  `isInstance` check then accepts it only where that timing is asked. `SkillCardType.isAction()` and
  `isMovementAbility()` list the cards, and `SkillCardEventsTest` checks that each has one event.
- Its processor extends `SkillCardEventProcessor`, whose final `isValid()` checks the card's `type()`, the hand and
  `isHuman()` (revealed Cylons and Cylon Leaders who aren't Infiltrating can't, rules 6.1.2.3, 6.2.1), then
  `isValidPlay()`, and "Specialized" and "Reluctant" (`CharacterBans`, `ActionCosts`). Its final `process()` plays the
  card (`PlayerOps.play`: `CardsLost`, `SkillCardPlayed`, which `TurnView.playedSkillCards()` keeps for the cards
  limited per turn, and the discard) before `resolve()`.
- A card is offered and accepted only when its effect can happen, as a location's action is. `SkillCardPlays.canPlay`
  is an exhaustive switch over `SkillCardType` that asks each card processor's static `canPlay`, so a new type doesn't
  compile until it's mapped.
- "Critical Situation" offers `Actions.offerAction` after the card left the hand. An Infiltrating Cylon Leader who
  returns with it takes no action in his Action step (FFG in the BoardGameGeek FAQ, `ActionStepEventProcessor`). It
  and "Executive Order" share a limit of 1 a turn, read from `playedSkillCards()`
  (`CriticalSituationEventProcessor.criticalSituationOrExecutiveOrderPlayed`).
- "Preventative Policy" records `LossReductionAdded`. Every loss goes through `AbstractOps.loseResource` (the
  `GalacticaOps` losses, the FUEL and FOOD damage tokens, destroyed civilian ships), which uses the reduction up on the
  next loss of that resource (`LossReduced`), but not in the Crossroads phase, which interrupts the turn
  (`GameView.turnInterrupted()`). The sandbox's `ChangeResourceEvent` uses `SandboxOps.decreaseResource`, which isn't a
  loss.
- `GrantEvent(playerNumber, grant, grantedBy)` lets a player act later: `ACTION`, `MOVE` (a plain `MoveEvent`, no
  Movement abilities outside your own Movement step, rule 8.3.5) or `MOVE_OR_ACTION`. It is queued, never submitted,
  makes the player the acting player when it runs (so grants nest), and offers through `Actions`. `grantedBy` brings
  its card's rules: an "Executive Order" grant does nothing for a Cylon player (A2.3.8.4), a "State of Emergency"
  one always resolves. Both go on once the turn ended early, e.g. when the player of the card is executed (A2.3.8.6, and
  the BoardGameGeek FAQ by extension). `ResetActingPlayerEvent` ends the card.
- "Executive Order" targets another human who can move or act, his own "Executive Order" aside, as a turn takes one
  (`Actions.hasAnActionBesides`; two prisoners who each hold one would ask each other without end), and queues `one(all(MOVE, ACTION), all(ACTION,
  ACTION))` (the first only when he can move), which he chooses because the grants name him. "State of Emergency"
  loses 1 food, then grants `MOVE_OR_ACTION` to every player clockwise from its player, Cylons included.
- The "Hangar Deck"'s "1 more action" is an `ACTION` grant, offered once the pilot is in space.
- Repeated viper activations ("Maximum Firepower", "Full Throttle"'s attack, "Combat Veteran", "Launch Reserves") go
  through `ViperActivationRoundEvent(playerNumber, viperId, activationsLeft, attacksOnly)`, queued with the viper the
  card decided. It offers `ActivateViperEventProcessor.activations` of that viper as concrete
  `GrantedViperActivationEvent` options, each followed by the next round, and a `NoOpEvent` to stop, so a client
  answering by index can't switch vipers or add an activation. A `GrantedViperActivationEvent` is never a decision's
  answer, and takes the player's own viper or an unmanned one (rule 11.1). After a launch from the "Reserves" the
  viper is the one `GalacticaOps.launchHumanFighter` takes: the lowest id of its type.
- "Launch Scout" and "Scout for Fuel" need a raptor in the "Reserves" (rule 13.5) and roll through
  `FollowupUtils.rollDie` with a result event in `action/skillcard/`. A scout looks at a card through
  `LookAtTopCardEvent(playerNumber, deck)` (`event/deck/`, `CardsSeen`, then top or bottom). Cards a player looked at
  go back as one choice of every placement (`PutBack.options`: each card on top or at the bottom, in every order, a
  `Place{Crisis,Destination,Mission}CardsEvent(top, bottom)` each, the first of a list highest), also after "Gas Cloud"
  and "Raptor Pilot". "Test the Limits" plays
  only before the blue spaces of the jump track (`MINUS_3`, `MINUS_1`, as printed) and damages Galactica like every
  other effect (see [Combat](combat.md)).
- "Raptor Specialist" builds an assault raptor from `GalacticaBoardView.supply()` (ship zone `HUMAN_SUPPLY`: ids 22 to
  24, 4 assault raptors in all, A2.4.4) for a raptor from the "Reserves", or returns a destroyed raptor.
- "Repair" repairs the player's damaged location, or at the "Hangar Deck" up to 2 damaged vipers (`ShipOps.repair`, to
  the "Reserves"). `BattlestarOps.repairLocation` records `LocationRepaired` and puts the location's damage token back
  on its pile, shuffled (rule 11.7.2.2). Not every location has a token (`DamageTokens.of`), and the sandbox's
  `DamageLocationEvent` pulls the token out of its pile (`CardsPulled`), as a draw would, so a repair returns one copy.
  `RepairEventProcessor.isDamaged`, `isAnyLocationDamaged`, `areDamagedVipers` and `repairLocation` are shared with
  "Resources for Galactica" and "Needs of the People".
- "Unorthodox Plan" takes the action of "Command", "Armory", "Weapons Control" or "Communications" from anywhere, even
  damaged. It queues the location's decision with `ANYWHERE_EVEN_IF_DAMAGED`. Those four events are
  `AnywhereLocationEvent`s with an `anywhere` component, which only that constraint sets: the engine replaces a
  submitted event's constraints with the decision's, so the Action step's own decision clears it.
  `LocationActionProcessor` then checks `LocationEvent.canActIgnoringDamage` (the location's own rules) instead of the
  location and the damage.
- The Rebel Basestar's locations (`location/rebelbasestar/`, rule 9.10) act only for the side its marker shows
  (`CharacterMoves.onTheBasestarsSide` in `LocationEvent.canActIgnoringDamage`), each for a miracle token or a Super
  Crisis Card (`RebelBasestarCost`; the event's `superCrisisCard`, `null` for the token). "The Farm" doesn't stop the
  token: it isn't a miracle ability (A2.3.10.1). "Hybrid Tank" shows the top 5 Crisis Cards, and
  `ReorderTopCrisisCardsEvent` puts them back in the player's order. "Datastream" names a colour, and a
  `DatastreamPickEvent` (bound by `PICK_FROM_*`) takes 3 cards from its draw and discard piles
  (`PlayerOps.takeFromSkillDeck`: `CardsPulled`, `DiscardsPulled`), then the discards are shuffled in. "Raider Bay"
  places 2 raiders in a Galactica space area that activate (`ActivateRaiderAreasEvent`), or 4 unmanned vipers, plain
  ones before Mark VIIs and assault raptors, that activate once each (`ViperActivationRoundEvent`).
- Demetrius' locations (`location/demetrius/`, rule 9.9, Earth only) cost nothing and are never damaged: the "Bridge"
  starts a Mission Card, "Tactical Plot" looks at the top one, "Captain's Cabin" deals a card of a colour to everyone
  (see [Demetrius and the missions](jump-and-endgame.md#demetrius-and-the-missions)).
- "Negotiation" places a basestar (`PlaceShipsEvent`: placing isn't launching), draws a Politics card and records
  `CylonShipsHeld` (`TurnView.cylonShipsHeld()`, until the next `TurnStarted`; `GameView.cylonShipsHeld()` leaves out
  the Crossroads phase, which interrupts the turn). Every processor that launches or
  activates Cylon ships (`ActivateRaidersEvent`, `ActivateRaiderEvent`, `LaunchRaidersEvent`,
  `ActivateHeavyRaidersAndCenturionsEvent`, `ActivateCylonBasestarsEvent`, `ActivateCylonBasestarEvent`) does nothing
  while they are held, so a Crisis Card's activation stops too, and the "Cylon Fleet" location has no action then.
  `GameView.cylonShipsHeld()` also holds while Galactica is away (rule 14.4.1).
- While Galactica is away (rule 14.4, see [Combat](combat.md)) an action that does only what is ignored isn't offered:
  every location off New Caprica, from afar too ("Organized", "Resolute", "Unorthodox Plan", FAQ), "Combat Veteran", the nuke, the CAG's title, "Panic", "Scavenging for Parts", "Send a Message", "Unauthorized
  Usage", "Authorization of Brutal Force", "Civilian Self Defense" (the two Quorum Cards only as plays without a target), "Primacy" and "Quarantine". "Repair" and "Resources
  for Galactica" repair only vipers. A card with another effect keeps it: "Necessary Risk" gains its food, and its `area`
  is null then. The cards that risk a raptor stay (rule 14.4.5).
