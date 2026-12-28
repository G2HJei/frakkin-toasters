# Crisis Cards

## Crisis Cards

`ResolveCrisisCardEvent(card)` resolves a Crisis Card. The Crisis step queues it for the card it draws, and so does
`ResolveCapricaCrisisCardEvent` for the one a Cylon chooses at "Caprica", both through `CrisisCardReveals`: "Secret Destiny"
first (when she keeps the card of a player with "Delusional Intuition", the option is `LetCrisisCardStandEvent`), then
"Delusional Intuition" for the player who drew it, once, whichever card resolves (the BoardGameGeek FAQ's sequence).
`EndCapricaCrisisEvent` then resolves the "prepare for jump" icon of "Caprica"'s card at once and discards the card, so no
Activate Cylon Ships step finds it in the turn (Zach Tewalthomas in the BoardGameGeek FAQ). The deck has
141 cards (the Cylon attack cards are left out, rule A2.7.2): the 136 different ones and the base game's extra copies of
"Food Shortage" and "Water Shortage" (`DecksHolder`). Every one resolves: the Cylon Fleet crises, the base game,
Pegasus, Exodus and Daybreak. The 30 New Caprica Crisis Cards replace them in the New Caprica phase
([below](#new-caprica-crisis-cards)).

A `CrisisCard` constant lists what is printed on the card: its `SkillCheckType` (`null` for an event crisis), its
`CrisisChooser`, its `CylonActivation` icon, whether it has the "prepare for jump" icon, and a New Caprica card's
other icons (`NewCapricaIcon`: the occupation forces and the evacuation icon). The images in
`assets/CrisisCard` are the source. An event crisis always has a chooser, and a skill check crisis has one
(`CURRENT_PLAYER`, `PRESIDENT`, `ADMIRAL` or `CAG`) when it gives an alternate instruction to carry out instead of the
skill check (rule 8.5.1.1). A skill check crisis without a chooser starts its check straight away.

`CrisisCardFollowups` (in `event/crisis`) holds the effects, grouped like `SkillCheckResultFollowups`. A card has two
sections, `TOP` and `BOTTOM`. On a skill check crisis the top is the skill check and the bottom the alternate
instruction.

- `choice(card)` gives a `OneOf` of two `ChooseCrisisSectionEvent`s, one per section. They are `PlayerEvent`s that name
  the chooser, because the engine derives who answers a `OneOf` from its options (see [Engine](engine.md#engine)) and
  most sections name no player. Don't put the effects of a section directly into the `one(...)`. A section a card
  forbids isn't offered: the "nuke token" sections of "Abandon Galactica" and "Build Cylon Detector" need a nuke token.
- `ChooseCrisisSectionEventProcessor.resolve` starts the skill check on the top of a skill check crisis, and otherwise
  asks `followup(card, section)` for the effects of the section. When "Moral Compass" can change the choice, the
  processor offers `one(MoralCompassEvent, ResolveCrisisSectionEvent)` first, which resolve through the same method.
- `choice(card)` applies "Amoral" (only the first section for Tory Foster as current player; the section's event
  records it as used, which the log names beside her choice) and adds "Choose a Different Path"
  (`ChooseADifferentPathEvent`, then `differentPath()`) for a chooser who can use it. Each builder
  serves one card, and gets Romo Lampkin's discards from `DeceitfulDiscards` ("Deceitful": his first is 1 card
  smaller, a `DeceitfulEvent`), as `SkillCheckResultFollowups` does for a Crisis Card's check. Every discard it gives
  is a forced one, which "For Love" may make smaller (`ForcedDiscards`, see [Character Abilities](character-abilities.md)).
- Discards that several players choose, with no draw after each ("Cylon Screenings", "Raiders Inbound", "Consult the
  Prisoner", "Religious Turmoil", a Final Five card an execution reveals), are simultaneous (BoardGameGeek FAQ):
  `SimultaneousDiscards.of` gives each a discard of `DiscardKind.AT_ONCE`, which only notes how many cards he owes
  (`OweDiscardEvent`, `TurnView.owedDiscards()`) once "Deceitful" and "For Love" are settled. Then
  `PickOwedDiscardsEvent` asks everyone at once for a `PickDiscardEvent`, an open answer that leaves the cards in his hand
  (`TurnView.pickedDiscards()`), and `DiscardPickedCardsEvent` discards them from the current player on.
  "Headstrong"'s random discard comes last, and one player alone gets the plain `DiscardSkillCardsEvent`. With a Treachery
  draw, or a "then" on the card, they go one after the other.
- Draws of several players who choose the colors ("Dissent Among Cylons", "Attack on the Power Plant", "Medical
  Breakthrough") are picked at once in the open too (`SimultaneousDraws`, see [Events](events.md)).
- A discard of the current player goes through `currentPlayerDiscards`, and "each player"'s through `eachPlayer` with
  `FollowupUtils.discardUnlessCylon`: a revealed Cylon (at "Caprica", or any of "each player") ignores it without a
  question (rule 6.1.2.1, choices.md), and always draws the Treachery Cards that come with it. What else would hit the
  current player goes through `onCurrentPlayer`, which he ignores too. "Each human player" is `eachHuman`.
- "Roll a die. On a 4 or lower, ..." queues `rollDie(new ResolveCrisisRollEvent(card, section))`, and `rollResult` holds
  the number and the effect, so the card text stays in one place.
- Where a title holder picks a player (`ChooseCrisisTargetEvent`: a miracle token, a Mutiny Card, Interrogation, "The
  Circle", "Requested Resignation"), `ChooseCrisisTargetEventProcessor.legalTargets` lists the answers, `null` being the
  card's other instruction ("Requested Resignation" sends the President to the "Brig" also when he is there already).
  Nobody is asked when there is no legal answer. The answer names its card, which has to be
  the one being resolved: the last one played into the turn.
- "Keep this card in play" (`KeepCrisisCardInPlayEvent`) records the skill check in `GameView.crisisCardsInPlay()`, and
  `EndTurnEvent` leaves that card out of the discard pile. "Detector Sabotage" stops the looks at Loyalty Cards in
  `LookAtLoyaltyCardEventProcessor`, and "Legendary Discovery" counts as 1 distance (see [Jump and Kobol](jump-and-endgame.md#jump-and-kobol)).
- "Fulfiller of Prophecy" returns to the Crisis step after the Activate Cylon Ships step (see [Turn Loop](turn-loop.md)),
  but not when it was resolved at "Caprica", which has neither step.
- The Activate Cylon Ships step activates the icon of the card drawn last. The Cylon ships go through the same events
  as the skill check crises, e.g. `ActivateRaidersEvent`, in `CrisisCardFollowups.activation`.

## New Caprica Crisis Cards

The 30 cards of rule A2.3.11 are the last `CrisisCard` constants (`CrisisCard.NEW_CAPRICA`), left out of
`AllCardsProvider.crisisCards()`, so the other objectives' deck doesn't change. Their checks and icons were read off the
scans in `assets/CrisisCard`, cropped and enlarged where small.

- The deck: `GameOps.setUpNewCaprica()` shuffles them into `DeckId.NEW_CAPRICA_CRISIS`, set aside (rule A3.6.1). Setup
  step 6 of the phase (rule 14.2, `NewCapricaOps.replaceCrisisDeck`, `NewCapricaFact.CrisisDeckReplaced`) takes the
  Crisis deck's draw and discard piles out of the game and makes the set-aside deck its draw pile, in its order. Every
  effect on the Crisis deck then reaches theirs, its reshuffle too; a card of the old deck in play stays, and leaves the
  game when it is discarded (`GameOps.discardToCrisisDeck`).
- `GameView.crisisDeckToLookAt()` is the set-aside deck at the jump that reaches 7 distance, the phase not yet begun,
  and the Crisis deck otherwise: `GasCloudEvent` (rule A2.3.14.1), `LookAtTopCardEvent` and `RaptorPilotEvent` look at
  it and put the cards back on it.
- The icons: `occupationForces()` makes the Activate Cylon Ships step activate the occupation forces after the card's
  ships ([Turn Loop](turn-loop.md)). `evacuation()` is printed with the jump icon on 23 cards, and
  evacuates a ship after Galactica's return, when the jump icon does nothing
  ([new-caprica.md](new-caprica.md#galacticas-return)).
- The effects are in `CrisisCardFollowups` and `SkillCheckResultFollowups` with the others', through these events
  (`event/newcaprica/` unless named):
  - `SendHumanOnNewCapricaEvent(player, target, location)`: "a human player on New Caprica" to "Detention" or the
    "Medical Center", an `isHuman()` player on a New Caprica location who isn't imprisoned or there already. Nobody
    is asked when there is none (`offer`).
  - `OfferPrepareOrEvacuateEvent`: "prepare or evacuate" offers what can happen, `PrepareCivilianShipEvent` or an
    `EvacuateCivilianShipEvent` per viper launch area, nothing when neither can, and one without asking.
  - `OfferOccupationForceDestructionEvent`: `DestroyOccupationForceEvent` on each location of the track with a token,
    nothing when the board has none.
  - `SkipPrepareForJumpStepEvent` ("Establish Sanitation"): `GameFact.PrepareForJumpSkipped`, as "Breeder's
    Canyon"'s Cylon draw does.
  - `ResistanceBombingsPassEvent(player, target)` (`event/skillcheck/result/`): the Admiral pays 1 morale for the
    execution of a revealed Cylon (`ExecuteEvent.cylonToo`; any player who isn't `isHuman()`, Cylon Leaders included,
    rule 6.2), or with `target` null for 2 occupation forces destroyed, the second picked after the first; or he passes.
- "If the current player is on New Caprica" reads his location as the effect resolves, through `onCurrentPlayer`, so
  a revealed Cylon ignores it. "A Cylon Ally"'s first section isn't offered while he isn't there (`canChoose`). "Intra-Atmos
  Entry"'s "if it is in orbit" damages Galactica only when it isn't away.
- The rolls of "A Cylon Ally", "Execution List" and "Rescue Detainees" are `RollSource`s with their card.
- `NewCapricaCrisisCardsTest` covers the cards and the icon, `NewCapricaCrisisDeckTest` the deck and "Gas Cloud";
  `CrisisCardResolutionTest` resolves every section of the 30 in the phase, with Galactica away.

## Super Crisis Cards

A revealed Cylon draws one when he reveals (not on an execution) and with the "Resurrection Ship"'s action (no limit)
or "Hub Destroyed"'s (`HubDestroyedEvent`: 3 Skill Cards discarded, then `HubDestroyedDrawEvent` draws one and moves
him to the "Cylon Fleet"),
and plays one with the first option of "Caprica" (`CapricaPlaySuperCrisisCardEvent`, `event/location/cylon/`).

- `SuperCrisisCard` lists what is printed: its `SkillCheckType`, or for "Fighting Blind", "Psychological Warfare" and
  "Demand Peace Manifesto" the title holder who chooses (`CrisisChooser`). None has an activation or jump icon, and
  there is no Activate Cylon Ships step after it.
- The play takes the card out of the hand (`PlayerOps.playSuperCrisisCard`) and queues
  `ResolveSuperCrisisCardEvent(playerNumber, card)`, then `DiscardSuperCrisisCardEvent`, which leaves a card kept in
  play out of the discard pile. The resolve starts the skill check with `SkillCheckOps.startSuperCrisis`, which records
  who played it (`SkillCheckFact.PlayedBy`, `SkillCheckView.playedBy()`), or offers the chooser
  `ChooseSuperCrisisSectionEvent`s, whose effects are in `SuperCrisisCardFollowups`. The skill check results are in
  `SkillCheckResultFollowups`, with the Crisis Cards'.
- `SkillCheckType.isSuperCrisis()`: the character abilities that affect Crisis Cards or skill checks can't touch these
  (rule 6.1.2.5).
- "Human Prisoner"'s fail lets the Cylon who played it pick a human (`HumanPrisonerTakeHandEvent`), who gives him his
  Skill Cards and goes to "Sickbay". "Psychological Warfare" rebuilds the Destiny deck from 6 Treachery cards
  (`ReplaceDestinyDeckEvent`, as many as are left).
- "Bomb on Colonial One" kept in play destroys Colonial One (rule 9.4, `GameView.colonialOneDestroyed()`,
  `isDestroyed(location)`): nobody moves there, its locations have no action, and a new character whose start is
  there starts in "Sickbay" (rule 7.4, `PlaceInSetupLocationEventProcessor.startLocations`). "The Farm" kept in play blocks the humans' miracle
  abilities (`CharacterAbilities.canUseMiracle`).
