# Cylons, loyalty and execution

## Cylons and Loyalty Cards

The Loyalty Cards' actions and effects, in `event/loyalty/`, and the Cylon Leaders.

- The voluntary reveal (rule 6.1) is an action: `RevealCylonEvent(n, card)`, for a hidden Cylon who isn't a Cylon
  Leader. It records `LoyaltyCardRevealed`, then follows rule 6.1.1 in this order: step 1 (all Mutiny Cards, the miracle
  token, the Quorum Cards given to him, "Accept Prophecy" if he is President, and down to 3 Skill Cards through a
  `DISCARD_DOWN_TO_3` decision, `ForcedDiscards.downTo`), the card's
  power (none in the "Brig" or "Detention"), then `FinishCylonRevealEvent(n, true)`: the titles first (`GiveTitlesToNextInLineEvent`),
  the "Resurrection Ship" (`GameView.resurrectionLocation()`, which is "Hub Destroyed" once the overlay is flipped, and the
  "Medical Center" while Galactica is away; `PlayerOps.resurrect`; a piloted viper goes back to the "Reserves"), a Super Crisis Card, the other Loyalty Cards
  to a human (not from 7 distance on), the Mutineer card to a human, and the end of his turn if it is his. "Draw
  Treachery Cards" says its player discards down to 3 before he draws, hence the order.
- A Cylon Leader never receives a Loyalty Card, also while Infiltrating as a human (rules 6.2.1.3, 6.2.2):
  `DealLoyaltyCardsEvent` is invalid for him, and whoever picks a human for one (the cards a Cylon hands on, the
  Mutineer card, the additional card of rule 5.5.2.3) asks `DealLoyaltyCardsEventProcessor.isHumanWithLoyalty`, not
  `isHuman()`. With no such human left the cards stay where they are.
- `CylonRevealPowers.power` gives each card's power as concrete `CylonPower...Event`s that name the revealer, in a
  `one(..., NoOpEvent)` for the "may" ones (all but "Draw Treachery Cards"). "Send to Brig" and "Send to Sickbay" target a
  character on a Galactica or a New Caprica location (`CylonRevealPowers.isWithinReach`, choices.md). "Damage Galactica" draws up to 5 tokens and
  offers every pair as a `ChooseGalacticaDamageTokensEvent` (resolved, returned). While Pegasus is in play the current
  player first picks how many come from Pegasus' pile (`CylonPowerDamagePilesEvent`, FAQ), and a pair holding a
  Pegasus token is a `ChooseBattlestarDamageTokensEvent`, which destroys a wrecked Pegasus.
- Every look at another player's Loyalty Cards goes through `LookAtLoyaltyCardEvent` (1 random card) or
  `LookAtAllLoyaltyCardsEvent` (all of them, e.g. "Cylon Detector"), whose processors call `PlayerOps.lookAtLoyaltyCard`
  and `lookAtAllLoyaltyCards` (they return what was seen, `LoyaltyCardSeen` each) and stop while "Detector Sabotage" is
  in play. Only another human's cards are examined (`LookAtLoyaltyCardEventProcessor.canExamine`, `anyoneToExamine`):
  a player sees his own and a revealed Cylon's, which no look offers, as only an examination resolves a Final Five card.
- `FinalFiveCards.seen(looker, holder, cards)` turns the Final Five cards seen by another player (rule 5.4.1.1) into
  `ResolveFinalFiveCardEvent(holder, card, looker)`, several in the order the current player picks
  (`ResolveFinalFiveCardsEvent`: plain events, so he chooses). The holder shows the card to everyone
  (`PlayerFact.FinalFiveCardShown`, which puts it once in every other player's `seenLoyaltyCards`) and keeps it. The effects skip revealed Cylons: the Cylon
  ships activate by the card's icons (raiders, basestars, heavy raiders), Galactica is damaged twice, the looker is
  executed or sent to the "Brig", or the holder is executed (the card leaves the game with him, unresolved by that
  execution) and every other human discards 2 random Skill Cards. An execution resolves the Final Five cards it
  reveals (see "Execution").
- A player reveals a Personal Goal with `RevealPersonalGoalEvent(playerNumber, card, discards)`, an `ActionEvent`
  offered while its condition holds (`RevealPersonalGoalEventProcessor.canReveal`, rule 5.3.1; `discards` only for
  "Selfish", 20 strength). At 6 distance or less a "You Are Not a Cylon" card goes into the Loyalty deck and he is dealt
  a new card, as after an execution (`LoyaltyDeckOps.addNotACylon`, which adds nothing once that deck is empty). A
  revealed card leaves `loyaltyCards().cards()` for `revealedCards()`, so the end game charges only the unrevealed ones,
  and an execution discards the revealed ones too (`Deck.remove` takes revealed cards).
- `PlayerOps.endInfiltration()` ends a Cylon Leader's Infiltration for any reason (rule 6.2.3.5): `InfiltrationEnded`,
  back to the "Resurrection Ship" (or "Hub Destroyed", or the "Medical Center"), the Quorum Cards given to him and his Mutiny Cards discarded.
  He keeps his miracle
  token (rule 4.3.2). `ReturnToResurrectionShipEvent` (`event/player/`) is the Infiltration Card's action, which
  `Actions.canTakeOtherAction` offers; from the "Brig" or "Detention" it then asks for a discard down to 3 Skill Cards
  (`DISCARD_DOWN_TO_3`, `ReturnToResurrectionShipEventProcessor.returnAsAction`, "Meticulous" too). An end that isn't
  this action ("Visions", "Hub Destroyed") discards none. A Cylon Leader who starts on a location of the humans starts
  Infiltrating there (`PlaceInSetupLocationEventProcessor.startAt`): Sharon "Athena" Agathon, and D'Anna Biers at the
  "Press Room". Such a Leader draws 3 starting Skill Cards, any other 2 (`ReceiveStartingSkillsEventProcessor`).
- During the game a Cylon Leader reveals a Motive Card with `RevealMotiveCardEvent(playerNumber, card)`, an
  `AnytimeEvent` (see [Engine](engine.md#engine)), while its requirement is met (`MotiveCards.canReveal`: the cards that say "if the game
  is over" wait for the end, rule 6.2.2.1). A revealed card stays revealed, and `EndGame.end` reveals at the end what
  is left (see [Jump and Kobol](jump-and-endgame.md#jump-and-kobol)).

## Execution

`ExecuteEvent(playerNumber)` follows rule 7.1. Its player carries out the steps, so he is the player of the event.
`ExecuteEventProcessor.canBeExecuted` allows humans only: a revealed Cylon ignores it (rule 6.1.2.1), unless the effect
names a Cylon player too (`ExecuteEvent.cylonToo`, New Caprica's, see
[new-caprica.md](new-caprica.md#detention-the-medical-center-and-the-executions)).

- The player discards his Skill and Mutiny Cards, his miracle tokens, and the Quorum Cards given to him
  (`TitleOps.discardQuorumCardsGivenTo`, also for an Infiltrating Cylon Leader, rule 6.2.3.5); a Cylon revealed
  as President also discards "Accept Prophecy" (`RevealCylonEventProcessor.discardKeptQuorumCards`). Under the Ionian Nebula a
  proven human discards his trauma tokens with his Loyalty Cards, a Cylon keeps them, and the new character draws 3
  right after he is chosen (`FinishExecutionEvent` queues `DrawStartingTraumaEvent`, rule 7.6); then his ally, if one
  is on the board, leaves and is replaced (`RemoveChosenAllyEvent`, rule 7.5).
- A human reveals his face down Loyalty Cards first (a `LoyaltyCardRevealed` each; the Mutineer card lies face up), then:
  lose 1 morale (`MoraleLostToExecution` when the loss happens, `GameView.moraleLostToExecution()`, which
  "Eulogy" asks for), the character leaves the game (`CharacterRemoved`, into `GameView.removedComponents()`), the
  Loyalty Cards are discarded but the Mutineer card stays, and the player chooses a new character. Each Final Five card
  among them makes every other human with Skill Cards discard 2 (rule 5.4.1.2), then leaves the game
  (`CardsRemovedFromGame(LOYALTY)`). Once the game is
  under way, `SelectCharacterEventProcessor.canBeSelected` allows any type but a Cylon Leader, and never an executed
  character or its other version, nor one the host banned; the ones the players banned at the setup are free again
  ([Game options](turn-loop.md#game-options)). `FinishExecutionEvent` then adds a "You Are Not a Cylon" card to the Loyalty deck and
  deals one (`DealLoyaltyCardsEvent`, with extra cards for Boomer and Baltar before the Sleeper Agent phase), and hands on
  the titles the executed character held. A Baltar chosen after that phase loses "Cylon Detector" (`AbilityLost`, which
  `PlayerView.hasAbility` reads) but not his miracle token (rule A2.1.1.6). No character left to choose: `CylonsWinEvent`.
- A hidden Cylon reveals a "You Are a Cylon" card through `RevealCylonOnExecutionEvent`, his choice when he holds two
  different ones, without its power, then follows `FinishCylonRevealEvent(n, false)`: no Super Crisis Card. An
  Infiltrating Cylon Leader's Infiltration ends (`PlayerOps.endInfiltration`). See "Cylons and Loyalty Cards".
- The executed current player's turn ends early (see [Turn Loop](turn-loop.md)).
- Until he has chosen his new character the player plays none: `isHuman()` is false, so no effect on the humans
  reaches him, e.g. the discards of a Final Five card that another execution reveals in between.
