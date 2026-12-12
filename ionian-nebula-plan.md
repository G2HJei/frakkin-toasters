# Ionian Nebula objective plan (roadmap H.2)

Status (2026-12-12): planned, nothing executed. This plan brings the Ionian Nebula Objective Card into scope: the
trauma tokens, the Ally Cards and their tokens, the Crossroads phase with its Crossroads Cards and "The Trial",
eliminated players, and the alternate basestar damage tokens. The Crossroads phase gets a modal of its own over the
table, with its own board, on which the phase's plays happen. New Caprica and the BSG Campaign (Appendix A5) stay out
of scope.

## Context

- `ObjectiveCard` is `{KOBOL(4, 8), EARTH(4, 10)}` (the Sleeper Agent distance, the final jump distance). Earth built the
  seams this plan uses: the objective as a start parameter (`GameEngine.start(playerCount, seed, objective)`, journalled
  by `GameFact.GameStarted`), setup by objective (`StartGameEventProcessor`, `ops.setUpEarth()`), `GameView.inPlay`,
  projections with parts per objective, the table's `layoutFor(objective)`, the fuzzer's and the arena's `-Pobjective`,
  the fuzzer's `-Pdigests`, and the lobby's picker. The picker lists `IONIAN_NEBULA` but keeps it disabled
  (`RoomPage.tsx`, `pickable`).
- The code says the Ionian Nebula is out: the javadoc of `ObjectiveCard` and `SkillCheckType`, and
  `StartGameEventProcessor`'s comment ("without Trauma and Allies (A3.10)"). `CLAUDE.md` "Scope" lists trauma tokens,
  allies, Crossroads Cards and the alternate basestar damage tokens as out of scope and asks to remove them from the
  code. The memory note on the scope says the same.
- The basestar damage deck is `genericDeck(BasestarDamage.class, false)`, so it holds every constant of the enum. A new
  constant would change the Kobol deck, so the deck is built per objective (decision 19).
- Players never leave a game today. A human who is executed picks a new character, and a revealed Cylon stays.
  `FollowupUtils.playersFrom` goes round every player, `EndTurnEventProcessor` passes the turn to the next one, and
  every "each player" effect counts everyone. `EndGame.winners()` already skips a player with no character.
- `SimultaneousDecisionsEvent` asks several players secret decisions at once (`SecretEvent`s, answered in any order,
  each changing only what is its own player's). The Crossroads token pick is exactly that.
- `TableDialog` is the table's modal (the settings, the auto-pass toggles). Escape, a click outside and its ✕ close it,
  it stays in the page while closed, and the results or a drawer opening close it.
- The art is in `materials-unsorted/`: the Objective Card; the 7 Crossroads Cards and their back; 59 Ally Cards with
  their back (the rulebook's 35 at 432×275, and 24 of another print set); 59 ally tokens; the trauma tokens
  (benevolent, antagonistic, disaster, back) and the trauma spot; the 6 Exodus basestar damage tokens and their back;
  5 ally outlines; the "random ally" player token.
- Roadmap H.2 names this work. G's "Allies for All Seasons" (A4.5) waits for it.

### How the green rules were found

The green background is the fill `(0, 0.56, 0)` in the PDFs' drawings. The legend on the rulebook's page 6 shows it
beside New Caprica's blue and Earth's orange. A walk of each page's content stream listed the text drawn over a green
rectangle. It found green text on the rulebook's pages 8, 11, 12, 15, 16, 17, 18, 19, 22, 31, 32, 36, 37 and 38, and on
the Appendix's pages 9, 12, 13, 14, 15, 17 and 18. A text search for "trauma", "ally", "Crossroads", "Ionian" and
"eliminat" then found the rules printed without the colour (second table below). The extraction of the green boxes
sometimes drops a word: it lost the "not" in 8.3.6.1's note. So every rule below was checked again against the
rulebook's running text.

## What the Ionian Nebula adds

### The green rules

| Rule | What it says | Where it lands |
|---|---|---|
| A2.3.1, 12.4.4, 16.1 (the Ionian bullet) | The Objective Card: the Sleeper Agent phase at 4 distance, and the Crossroads phase at 8 or more. The first jump after the phase draws no Destination Card, and the End Game decides who won. | `ObjectiveCard.IONIAN_NEBULA`, `ObjectiveInstructionsEventProcessor`, `JumpingTheFleetEventProcessor` |
| A3.1 step 9, A3.6.2 | Setup: the alternate basestar damage tokens replace the core ones. The trauma pool is mixed, and one unseen token goes on "Sickbay" and one on the "Brig". The Crossroads deck is shuffled and set aside. | `StartGameEventProcessor`, `ops.setUpIonianNebula()` |
| A3.10 | After the characters and the starting skills: each player draws 3 trauma tokens (a disaster is set aside and redrawn, and goes back into the pool afterwards). The Ally deck is shuffled and 3 allies are dealt face up. One whose character a player chose goes back to the box and is replaced. Each ally gets an unseen pool token, and its ally token goes on its location. | `SetUpTraumaAndAlliesEvent` |
| 3.2.7 | Secrecy: nobody may name the symbol on an unrevealed trauma token. A player may advise to encounter an ally or not. | the projections; the reference |
| 4.5, 4.5.1, 4.5.2 | Trauma tokens come in three kinds: benevolent, antagonistic and disaster. A discarded token is mixed back into the pool. | `TraumaToken`, the trauma pool |
| 4.5.3 | Drawing a token from the pool or a location: a benevolent or antagonistic token is kept hidden with the player's others. A disaster is shown at once. A human is then executed. A Cylon draws two more, and draws again if the other disaster comes up. Disasters go back face down into the pool. | `DrawTraumaEvent` |
| 6.2.1.4 | An Infiltrating Cylon Leader encounters allies like a human. | the encounter's check |
| 7.1 (page 16), 7.6 | A player proven human by an execution discards his trauma with his Loyalty Cards. Right after choosing a new character he draws 3, a disaster replaced as at setup. A player proven to be a Cylon keeps his. | `ExecuteEventProcessor`, `FinishExecutionEventProcessor` |
| 7.5, 7.5.1 | A new character whose ally is on the board removes that ally: its token is discarded and its card leaves the game. The Cylon player with the most trauma draws the next ally and puts one of his own tokens on it. The current player picks among tied Cylons. With no Cylon holding trauma, the current player draws it, with an unseen pool token. An ally may be placed in a damaged location. | `ReplaceAllyEvent` |
| 8.2.1, 9.2.2, 9.3.1 | At the start of his turn, before drawing Skill Cards, a player in "Sickbay" or the "Brig" takes the token there (as in 4.5.3). An unseen pool token replaces it. | `ReceiveSkillsStepEventProcessor` |
| 8.3.6, 8.3.6.1, 8.3.6.2 | At the end of his own Movement step, a player in a location with an ally token must encounter it: one of his choice if there are several, one per turn. He reveals the ally's token. Benevolent resolves the card's upper result, antagonistic its lower one, and a disaster neither (and executes nobody). The token is discarded and the ally leaves the game. He draws the next ally, skipping any whose character is in play (in any version) or was executed, or whose location is gone. He places its token and puts one of his own trauma tokens on it face down (an unseen pool token if he has none). A move at any other time encounters nobody. | `MovementStepEventProcessor`, `EncounterAllyEvent`, `AllyCardFollowups` |
| 11.7.2.3 | A location that is damaged or leaves play loses its ally tokens: their trauma tokens are discarded, their cards leave the game, and new allies are drawn as in 7.5.1. | `RemoveAlliesEvent`, from the processors that damage or remove a location |
| 11.7.3.3, A2.5.10 | Two alternate basestar damage tokens. "Collateral Damage" destroys up to 3 raiders in the basestar's area. With "Damage to Personnel", each Cylon player draws 2 trauma tokens. Each counts as one damage. | `BasestarDamage`, `DamageBasestarEventProcessor` |
| 15, 15.1 | The Crossroads phase interrupts the current player's turn: set up the battle, draw and resolve Crossroads Cards, resolve "The Trial". Then the turn goes on. | `CrossroadsPhaseEvent` |
| 15.2 | The battle: a basestar and 4 raiders in each of the two areas above Galactica (placed as in 11.4.2), 2 vipers launched into each area with a launch icon, and the fleet marker to the start of the jump track. This replaces the jump's Reset step. | `SetUpIonianBattleEvent` |
| 15.3.1, 15.3.2 | Unrevealed Cylons count as humans for the whole phase. One who is eliminated reveals like an executed Cylon, but then leaves the game. A Cylon Leader is judged as a human if he was Infiltrating when the phase began, and as a Cylon otherwise. | `CrossroadsFact.PhaseStarted` |
| 15.3.3 | The current player shuffles the Crossroads deck and deals one card to each player. Each looks at his card and plays one of his trauma tokens face down beside it. A player with no token picks a result when his card is revealed. | `DealCrossroadsCardsEvent`, `PlayCrossroadsTokenEvent` |
| 15.3.4, 15.3.5 | Going clockwise from the current player, each reveals his card and token and resolves the matching result. An execution during this step resolves in full, but the executed player keeps his card and token, and his card is still resolved. | `RevealCrossroadsCardEvent`, `CrossroadsCardFollowups` |
| 15.4.1 | The Trial. (1) The played tokens and the tokens on allies, "Sickbay" and the "Brig" are discarded; the allies and the Crossroads Cards leave the game. (2) Everyone shows his tokens. Humans, unrevealed Cylons included, discard their benevolent ones, and Cylons their antagonistic ones. (3) A player with 2 or fewer left discards them. (4, 5) The player with the most left is eliminated. In a tie of humans the President picks one. In a tie of Cylons, all of them are eliminated. In a mixed tie, every tied Cylon and one human are, the President picking among several humans. (6) The trauma goes back into the box, and play resumes, from the next player's turn if the current one was executed or eliminated. | `TrialEvent`, `ChooseTrialEliminationEvent`, `EliminatePlayerEvent` |
| 15.4.1.1, 16.4 | An elimination first resolves the character's execution, with a human's morale loss, but a human picks no new character. A Cylon doesn't go to the "Resurrection Ship": his character leaves, and he discards his Super Crisis Cards. An eliminated player takes no more turns and has lost, whatever his side. The current player token passes on. | `PlayerFact.Eliminated`, `EndGame` |
| 15.4.2 | After the phase, the next jump draws no Destination Card: the End Game decides. | `JumpingTheFleetEventProcessor` |
| A2.3.14.2 | "Lion's Head Nebula" adds its 2 on the jump track where the Reset step would have come, also when the jump enters the Crossroads phase. | `ResolveDestinationCardEventProcessor` |
| A2.3.15, A2.5.12 | 35 Ally Cards and their tokens, with errata for the upper results of Helena Cain and Romo Lampkin. | `AllyCard`, `AllyCardFollowups` |
| A2.3.16 | 7 Crossroads Cards. | `CrossroadsCard`, `CrossroadsCardFollowups` |
| A2.5.13 | 38 trauma tokens. | the trauma pool |

### Ionian Nebula rules without the green background

| Rule | What it says | Where it lands |
|---|---|---|
| 2.1, the legend on page 6 | The objectives in general, and what the colours mark. | nothing |
| A4.5 "Allies for All Seasons" | A variant that plays allies under the other objectives. | out (roadmap G) |
| A5 | The BSG Campaign, with its own Ionian Nebula notes (the "Gaius Baltar" ally's campaign line among them). | out |

### The components (from the card images)

- **The Objective Card**: the Sleeper Agent phase at 4, the Crossroads phase at 8, and the next jump after the phase
  ends the game.
- **Trauma tokens**: 38 (A2.5.13), 2 of them disasters (4.5.3 speaks of "the other" one). The rulebook doesn't give the
  split of the other 36. The plan assumes 18 of each until the box says otherwise (open question 1).
- **The alternate basestar damage tokens**: 6. They are the four core ones ("Structural Damage", "Disabled Weapons",
  "Disabled Hangar Bay", "Critical Hit") plus "Collateral Damage" and "Damage to Personnel".
- **Crossroads Cards** (7). Each has an upper (benevolent) and a lower (antagonistic) result. In short:

| Card | Benevolent | Antagonistic |
|---|---|---|
| Disturbing Vision | discard 2 trauma tokens and 2 random Skill Cards | each Cylon player draws 2 trauma; then the Admiral is executed |
| Miraculous Return | +1 morale; a destroyed viper back to the Reserves if there is one; then raiders activate twice | −1 morale; a civilian ship drawn and destroyed; then a basestar of his choice on the main board is damaged |
| Perjury | discard 2 random Skill Cards, then may discard 2 trauma | draw 2 trauma, then may draw 2 Skill Cards |
| Scanned | remove 4 raiders of his choice from the main board; −1 morale | all raiders on the main board activate; +1 on the jump track |
| Strange Music | look at all Loyalty Cards of a player of his choice, then discard 1 trauma | a "You Are Not a Cylon" card is shuffled into the Loyalty deck; a human of his choice draws a Loyalty Card; each Cylon player draws 1 trauma |
| Testimony | another player of his choice discards 2 random Skill Cards and may discard 2 trauma | another player of his choice draws 2 Skill Cards and must draw 2 trauma |
| The Opera House | draw 3 trauma, then another player of his choice draws 3 | nothing |

- **Ally Cards** (35). Each names a location and has two results. In short ("you" is the player who encounters it):

| Ally | Location | Benevolent | Antagonistic |
|---|---|---|---|
| Aaron Doral | Administration | look at the top 3 Quorum Cards, resolve one (also if not the President), the others to the bottom | Galactica is damaged |
| Aaron Kelly | Command | activate up to 4 unmanned vipers | Galactica is damaged |
| Alex "Crashdown" Quartararo | Armory | look at the top Destination Card, put it on the top or the bottom | roll: 4 or less, −1 population |
| Anastasia "Dee" Dualla | Communications | look at every civilian ship on the board, and move any of them to adjacent areas | draw 2 trauma |
| Billy Keikeya | Administration | +1 morale | draw 1 trauma, discard 1 random Skill Card |
| Brendan "Hot Dog" Costanza | Weapons Control | destroy 2 raiders in one area | roll: 4 or less, −1 morale |
| Brother Cavil | Research Lab | discard 1 trauma of your choice, then 1 at random | a basestar and 3 raiders in front of Galactica, and a civilian ship behind it |
| Callandra "Cally" Tyrol | Hangar Deck | draw 3 Engineering | roll: 4 or less, −1 morale |
| Caprica Six | Brig | +1 on the jump track | discard 3 random Skill Cards, then take the top 2 cards of the Destiny deck into your hand |
| Chief Galen Tyrol | Hangar Deck | repair up to 2 Galactica locations or up to 4 vipers | you go to "Sickbay" |
| D'Anna Biers | Press Room | +1 morale | draw 2 trauma or discard 3 Skill Cards |
| Diana "Hardball" Seelix | Armory | 3 damaged vipers back to the Reserves | you go to "Sickbay" |
| Dr. Sherman Cottle | Sickbay | discard 3 trauma, then move to any location | discard 3 Skill Cards, then move to any location |
| Ellen Tigh | Admiral's Quarters | may give the President or the Admiral title to any human | you go to the "Brig" |
| Felix Gaeta | FTL Control | +1 on the jump track | draw 2 trauma or discard 3 Skill Cards |
| Gaius Baltar | Research Lab | may look at 1 random Loyalty Card of any player | at 7 distance or less: a "You Are Not a Cylon" card is shuffled into the Loyalty deck and you draw a Loyalty Card; otherwise nothing |
| Helena Cain | Command | may execute another character who isn't a revealed Cylon (errata) | the Admiral goes to the "Brig" |
| Kara "Starbuck" Thrace | Hangar Deck | one unmanned viper is activated 4 times | raiders activate |
| Karl "Helo" Agathon | Weapons Control | draw 3 Tactics | roll: 4 or less, −1 morale |
| Kendra Shaw | Weapons Control | may lose 1 morale to gain 1 fuel or 1 food | a civilian ship is drawn and destroyed |
| Laura Roslin | President's Office | discard 2 trauma | draw 2 trauma |
| Lee "Apollo" Adama | Hangar Deck | each unmanned viper may destroy a raider in its area | raiders launch |
| Leoben Conoy | Communications | destroy all Cylon ships in one area | draw 2 trauma |
| Louanne "Kat" Katraine | Hangar Deck | draw 3 Piloting | discard 3 Skill Cards |
| Louis Hoshi | Communications | shuffle 1 civilian ship in a space area back into the pile | basestars activate |
| Margaret "Racetrack" Edmondson | Weapons Control | +1 fuel | draw 1 trauma, discard 1 random Skill Card |
| Priestess Elosha | President's Office | look at the top Crisis Card, put it on the top or the bottom | draw 2 trauma |
| Romo Lampkin | Brig | move out of the "Brig" to any Galactica location (errata) | discard all your Skill Cards |
| Samuel T. Anders | Armory | every centurion moves one space back toward the start | 2 unmanned vipers of your choice in space go to "Damaged Vipers" |
| Saul Tigh | Command | may send another character to the "Brig" | you go to the "Brig" |
| Sharon "Boomer" Valerii | Armory | +1 food | Galactica is damaged |
| Simon O'Neill | Sickbay | draw 2 Skill Cards of any types, then move to any location | draw 2 trauma, then move to any location |
| Tom Zarek | Administration | may lose 1 population to gain 1 of another resource | you go to the "Brig" |
| Tory Foster | Press Room | draw 3 Politics | discard 2 random Skill Cards |
| William Adama | Admiral's Quarters | draw 3 Leadership | −1 on the jump track |

  The three activation icons were told apart by their artwork against Crisis Cards that print them: Kara's is "activate
  raiders", Lee's "launch raiders", Louis Hoshi's "activate basestars". Seven allies stand for no playable character
  (Aaron Kelly, Crashdown, Billy Keikeya, Hardball, Kendra Shaw, Racetrack, Elosha). The other 28 stand for one,
  in every version (Gaius Baltar for `GAIUS_BALTAR` and `GAIUS_BALTAR_ALT`, Lee Adama for both Lees, and so on).

- **What the results need that the engine lacks**: a die roll for an ally (a new `RollSource`); taking the top cards of
  the Destiny deck into a hand (Caprica Six); every unmanned viper striking a raider in its area (Lee Adama); the
  centurions pushed back (Samuel T. Anders); every civilian ship looked at and moved to adjacent areas (Dee); a move to
  any location without a discard (Cottle, O'Neill); a Quorum Card resolved by a player who isn't the President
  (Doral); a destroyed viper back to the Reserves ("Miraculous Return"); 4 raiders of his choice removed from the
  whole main board ("Scanned"); and the trauma events. Everything else is an event the engine has: resources, the jump
  track, Galactica's damage, "Sickbay" and the "Brig", executions, the titles, Skill Card draws and discards, the
  looks at a Loyalty Card or the top of a deck, the ship placements and destructions, the activation icons, the viper
  activations and repairs, and a "You Are Not a Cylon" card shuffled in.

## Target design

### Core

**The objective and its setup.**

- `ObjectiveCard.IONIAN_NEBULA(4, 8)` gets a third number, the distance of its Crossroads phase (8; none for the
  others). The final jump distance stays 8. The phase begins as the fleet reaches 8, so "the next jump after the phase"
  is any jump made at 8 or more, which `JumpingTheFleetEventProcessor` and the fuzzer's `Endings` already judge by
  `finalJumpDistance()` (decision 3).
- `StartGameEventProcessor` calls `ops.setUpIonianNebula()` beside `setUpEarth()` (A3.6.2). It fills the trauma pool,
  puts an unseen token on "Sickbay" and on the "Brig", and shuffles the Crossroads and Ally decks. `startGame()`'s
  shuffle of the basestar damage deck already covers the Ionian one, because the deck is built per objective. After
  `ReceiveStartingSkillsEvent` and before `StartTurnEvent` comes `SetUpTraumaAndAlliesEvent` (A3.10): each player draws
  3 trauma tokens with disasters replaced (decision 6), then the first three allies are drawn (decision 13). Nothing of
  this runs for Kobol or Earth.

**Trauma.**

- `TraumaToken {BENEVOLENT, ANTAGONISTIC, DISASTER}` in a new `state/trauma/`. A `Trauma` component in `Game` holds the
  pool as counts per kind (`EnumMap`) and the tokens on "Sickbay" and the "Brig". `Player.trauma` holds a player's
  tokens. It is empty under the other objectives, and a getter returns a copy.
- The pool is a bag, not a deck. A draw takes a random token weighted by the counts (`Game.randomness()`), and the fact
  names the token. Mixing the pool (4.5.1, 4.5.3 step 3) needs nothing more (decision 5).
- A new fact area, `TraumaFact`: `TokenDrawn(player, token, from)` (the pool, "Sickbay", the "Brig"),
  `TokenRevealed(player, token)`, `TokensDiscarded(player, tokens)`, `TokenPlacedOnLocation(location, token)`,
  `TokenPlacedOnAlly(card, token, placedBy)` (a player, or none for a pool token), `TokensBoxed`. The facts name every
  token; the projections decide who sees it.
- The events, in a new `event/trauma/`:
  - `DrawTraumaEvent(player, count)` runs 4.5.3 token by token. A disaster raises `TraumaDisasterEvent`, which
    executes a human (`ExecuteEvent`) or has a Cylon draw two more. The draw stops once its player is executed
    (decision 8).
  - `DrawStartingTraumaEvent(player)` draws 3, setting disasters aside and redrawing them, then returns them to the
    pool (A3.10, 7.6).
  - `DiscardTraumaEvent(player, count)` discards tokens of the player's choice, and `DiscardRandomTraumaEvent(player,
    count)` random ones.
  - `TakeLocationTraumaEvent(player, location)` takes the token on "Sickbay" or the "Brig" (8.2.1) and puts an unseen
    pool token in its place.
  - `PlaceTraumaOnAllyEvent(player, card)` places one of his tokens of his choice, or a pool token unseen if he has
    none.
- Hooks:
  - `ReceiveSkillsStepEventProcessor` takes the location's token before the draw (8.2.1). A disaster that executes him
    there ends his turn early, the way an execution does.
  - `ExecuteEventProcessor` discards a proven human's tokens with his Loyalty Cards, and a proven Cylon keeps his (7.6).
  - `FinishExecutionEventProcessor` has the new character draw his 3 right after `SelectCharacterEvent` (7.6), then
    removes and replaces the new character's ally (7.5, decision 14).

**Allies.**

- `AllyCard` (35, in a new `state/ally/`) with its location and the characters it stands for. `DeckId.ALLY` is
  appended. An ally leaves the game into `RemovedComponents`, never into a discard pile. An `Allies` component holds
  the allies in play: card, location, its trauma token and who placed it.
- A new fact area, `AllyFact`: `AllyDrawn(card, by)`, `AllySkipped(card, reason)` (a character in play or executed,
  its location gone, a chosen character at setup), `AllyPlaced(card, location)`, `AllyEncountered(player, card,
  token)`, `AllyRemoved(card, reason)` (encountered, location damaged or gone, its character chosen).
- The encounter: `MovementStepEventProcessor`, where the step ends (`EndOfMovementStepEvent`), queues
  `EncounterAllyEvent` when its player is human (`isHuman()`, which counts an Infiltrating Leader, 6.2.1.4), stands
  in a location with ally tokens, and hasn't encountered one this turn (`Turn`). With several allies there, he picks
  one (a `PlayerDecisionEvent`, an only answer when there is one). No other move triggers an encounter (8.3.6.2).
- `EncounterAllyEventProcessor` reveals the token and discards it (decision 12). It then queues the result
  (`AllyCardFollowups.benevolent(card)` or `antagonistic(card)`, nothing for a disaster), removes the ally, and queues
  `DrawAllyEvent(player)`. That event draws until a card fits (decision 13), places it, and queues
  `PlaceTraumaOnAllyEvent`.
- Replacements (7.5.1): `ReplaceAllyEvent` picks the drawer (decision 14) and runs `DrawAllyEvent` for him, once per
  removed ally. `RemoveAlliesEvent(location)` is queued by the processors that damage a Galactica location and by
  those that take a location out of play ("Colonial One" destroyed), then the replacements follow (11.7.2.3).
- `AllyCardFollowups` holds the 70 results, each card's text paraphrased in a comment, as `CrisisCardFollowups` does
  (decision 15). New events: `AllyRollEvent` (a `RollSource` per ally, so the roll interrupts apply),
  `TakeDestinyCardsEvent`, `UnmannedVipersStrikeEvent`, `PushCenturionsBackEvent`, `RearrangeCivilianShipsEvent`
  (all of them shown, then moves to adjacent areas), `MoveAnywhereEvent` (no discard, and outside the Movement step,
  so no encounter), and `ResolveQuorumCardsEvent` (decision 16).

**The Crossroads phase.**

- `ObjectiveInstructionsEventProcessor` queues `CrossroadsPhaseEvent` when the distance crosses 8 under the Ionian
  Nebula, whether from a jump's destination or from "Legendary Discovery" (one more distance). At a jump,
  `ResolveDestinationCardEventProcessor` leaves out `ResetJumpPreparationEvent` when the phase begins there (15.2 step 3
  replaces it). "Lion's Head Nebula"'s +2 stays where `afterReset` puts it, after the phase (A2.3.14.2).
- `CrossroadsPhaseEventProcessor` records `CrossroadsFact.PhaseStarted(sides)`, the side each Cylon Leader will be
  judged on (15.3.2). It then queues, in order:
  1. `SetUpIonianBattleEvent`: `PlaceShipsEvent(1, 4, 0, GALACTICA_SPACE_5_6)` and `(1, 4, 0, GALACTICA_SPACE_3)`,
     the two areas above Galactica, placed as in 11.4.2 with its shortages; vipers launched from the Reserves into
     `GALACTICA_SPACE_2` and `GALACTICA_SPACE_4` (decision 21); `ResetJumpPreparationEvent`.
  2. `DealCrossroadsCardsEvent`: one card off the top for each player, starting with the current player
     (`CrossroadsFact.CardDealt(player, card)`, which only that player sees).
  3. The token picks: a `SimultaneousDecisionsEvent` with one `PlayCrossroadsTokenEvent` (a `SecretEvent`) for each
     player who holds trauma. An answer only moves his token beside his card (decision 23).
  4. `RevealCrossroadsCardEvent(player)` for each player, clockwise from the current one, each built as it runs. It
     reveals the card and the token, then queues the matching result from `CrossroadsCardFollowups`. A player who
     played no token first picks the result (a `OneOf`). An executed player keeps his card and token, and his new
     character resolves it (15.3.5).
  5. `TrialEvent`, then `EndCrossroadsPhaseEvent`, which ends the turn early if the current player was executed or
     eliminated.
- A `Crossroads` component in `Game` holds the step, each player's card, his played token or choice, whether he has
  resolved, the sides from `PhaseStarted`, and the Trial's record. It is null outside the phase until the phase
  starts, and it stays afterwards for the projection.

**The Trial and elimination.**

- `TrialEvent` runs 15.4.1's steps, each a fact: `TrialCleared` (step 1), `TrialTokensShown(per player)` and
  `TrialSideDiscards` (step 2), `TrialFewDiscarded` (step 3), `TrialCounted(per player)` (step 4). The ties of step 5
  follow decision 25: the President's pick is `ChooseTrialEliminationEvent`, a `PlayerDecisionEvent`. Then comes
  `EliminatePlayerEvent` for each eliminated player, and `TokensBoxed` (step 6).
- A player's side in the Trial is `isHuman()` at that moment, except for the Cylon Leaders, whose side comes from
  `PhaseStarted` (decision 22).
- `EliminatePlayerEvent(player)` runs the execution's steps without a new character (decision 26):
  - a human: his Loyalty Cards revealed, −1 morale, his cards and tokens discarded, his titles passed on;
  - an unrevealed Cylon: a "You Are a Cylon" card revealed, but no move to the "Resurrection Ship";
  - a Cylon: his Super Crisis Cards and his other cards discarded.

  Then `PlayerFact.Eliminated(player)`, and the character leaves the game.
- What "eliminated" changes everywhere: `PlayerView.eliminated()`. `FollowupUtils.playersFrom`, the turn's passing,
  every "each player" effect, every choice of a player, the titles' succession, the skill checks and the votes skip
  an eliminated player. This is an audit of every loop over the players: processors, `FollowupUtils`, `LegalAnswers`,
  the projections and the bots, each going through one view method, with a test per kind of loop.
- After the Trial, no human player left means the Cylons win (decision 27). `EndGame` counts the eliminated players
  among the losers, whatever their side (16.4).

**The alternate basestar damage.**

- `BasestarDamage` gets `COLLATERAL_DAMAGE` and `DAMAGE_TO_PERSONNEL` appended. `DecksHolder` builds the basestar
  damage deck from the objective: today's four for Kobol and Earth, in today's order; all six for the Ionian Nebula
  (decision 19).
- `DamageBasestarEventProcessor` resolves the new two as they are attached, before the destruction check (decision 20).
  "Collateral Damage" lets the attacking player destroy up to 3 raiders in the basestar's area, choosing how many.
  "Damage to Personnel" queues `DrawTraumaEvent(2)` for each Cylon player, from the current player on. Each counts as
  one damage, like the core ones but "Critical Hit".

**What each viewer sees.**

- `PlayerProjection.trauma`: `HiddenCards<TraumaToken>`. Every viewer sees the count, the owner sees the faces, and
  everyone sees a revealed one.
- `PlayerProjection.eliminated`.
- `GameProjection.ionianNebula` (null under the other objectives) holds:
  - the pool's size (not its make-up, which is face down and mixed);
  - the tokens on "Sickbay" and the "Brig" (a face nobody sees);
  - the allies (card, location, their token as the viewer knows it);
  - the Ally deck's size and the allies out of the game;
  - the Crossroads deck's size;
  - `crossroads`: the step; per player, his card (face to him, or once revealed), his token (face to him, or once
    revealed, or "chooses at the reveal") and the result he resolved; the Trial's record per step.
- `Disclosure.CARD_COMPONENTS` marks the new events' components that hold a token or a Crossroads Card
  (`PlayCrossroadsTokenEvent.token`, `PlaceTraumaOnAllyEvent.token`, `DiscardTraumaEvent.tokens`, ...), so the others'
  copies of the log and the pending inputs hide them. `LiveUpdateProjector` maps every new fact.
- What a player learns is a fact. He learns his own drawn tokens through `TokenDrawn`, the token he puts on an ally
  through `TokenPlacedOnAlly`, and his own Crossroads Card through `CardDealt`. Nobody learns a pool token, nor the
  tokens on "Sickbay" and the "Brig" until someone takes them (decision 9).

**Bots.**

- The new decisions get policies, reading only the projections:
  - which ally to encounter: by the results, with a known token's or the expected value;
  - which token to put on an ally: a human puts benevolent tokens on allies with useful upper results, a Cylon
    antagonistic ones on allies with harmful lower results;
  - which token to play in the Crossroads: the kind the Trial would count against his side, unless its result is
    worse for his side than keeping it;
  - the President's pick in the Trial: the tied human the bot's memory most suspects;
  - which trauma to discard: the kind the Trial counts against his side;
  - the Cylon pick of 7.5.1.

  Until a policy exists, a decision falls back to its first listed answer, as today.
- The arena runs Ionian games (`-Pobjective=IONIAN_NEBULA`). `bot-report.md` gets a table for the objective.

### Backend

- Each phase that changes the journal's format raises `FORMAT_VERSION` once (57 first), updates the lock
  (`-DupdateFormatLock=true`) and adds its add-only migration, which raises the stored games' `format_version`
  (`V26__format_57.sql` first, as `V24__format_56.sql` did). It also runs `:backend:exportSchema`, then `npm run gen`
  in the frontend. A phase is a deployable step, since a push to `master` deploys.
- Rooms and rematches already carry the objective. The sandbox can start an Ionian Nebula game from phase 1 (as
  Earth's could). The lobby offers it only from phase 9.
- New sandbox tools, as the existing ones:
  - give or take a trauma token of a kind;
  - set the token on "Sickbay" or the "Brig";
  - stack the Ally and Crossroads decks;
  - place an ally from the deck;
  - a distance of 7 for a quick way into the phase.
- Regression journals: the fuzzer's Ionian findings join `fuzz/`, and `RegressionJournalsTest` replays them.

### Frontend

**Lobby and art.**

- The lobby's picker enables the Ionian Nebula in phase 9, and its sticker goes.
- The art goes into `materials-sorted/`, named after the enums, so that `art/images.ts` finds it:
  - `ObjectiveCard/IONIAN_NEBULA`;
  - `CrossroadsCard/<constant>` and `Back/CROSSROADS`;
  - `AllyCard/<constant>` (the 35) and `Back/ALLY`, with the ally tokens;
  - `Token/TRAUMA_BENEVOLENT`, `_ANTAGONISTIC`, `_DISASTER` and `Back/TRAUMA`;
  - `BasestarDamage/COLLATERAL_DAMAGE` and `DAMAGE_TO_PERSONNEL`.

  The four core damage tokens keep today's art (decision 19). The 24 cards of the other print set stay unsorted
  (decision 30).

**The table outside the phase.**

- **The mats** (`PlayersPanel`): a trauma chip on each mat, the token's back with the count. The viewer's own tokens
  lie face up beside his Skill Cards. A drawn token flies from the pool to the mat (face down for the others), and a
  revealed disaster flips over the mat before it flies back.
- **The board**:
  - each ally token on its location card, at a corner, fanned when there are several, with a small face-down trauma
    token on it (face up to a viewer who knows it);
  - hovering an ally shows its card beside the location's card, as a hovered location does, marked "you placed:
    benevolent" when known;
  - the tokens on "Sickbay" and the "Brig" as small face-down tokens on their cards;
  - when a player must pick among allies, their tokens are board answers (`boardAnswers.ts`).

  The encounter shows the Ally Card in the turn panel, as a Crisis Card shows, with its token flipping on it and the
  matching result lit.
- **The decks dialog**: the Ally deck (back, count, and the allies out of the game, face up), the Crossroads deck until
  it is dealt, and the trauma pool (a token's back with the count; its make-up isn't shown).
- **The basestars** show the two new damage tokens as the core ones.
- **The results**: an eliminated player is marked "eliminated" and is among the losers whatever his side (16.4).
- **Labels and the log**:
  - story lines for every new fact, with the token's face only for who knows it ("draws a trauma token", "draws a
    benevolent trauma token" to him);
  - the disaster, the encounter ("encounters Saul Tigh: benevolent"), the token placed on an ally, the phase's steps,
    the Trial's lines and the eliminations;
  - `labels/rules.ts` indexes the green articles and gives the new inputs their article (`ruleFor`);
  - the reference drawer lists the trauma kinds, the Ally deck, the Crossroads Cards and the Trial in short, and
    states the secrecy rule (3.2.7), which the table doesn't enforce (decision 29).

**The Crossroads modal and its board.**

The phase plays out on a board of its own, in a modal over the table (`table/crossroads/`): `CrossroadsDialog.tsx`, a
`TableDialog` (class `crossroads-dialog`); `CrossroadsBoard.tsx`, the board; `crossroadsView.ts`, a pure function from
the projection and the facts to what the board shows, unit-tested; and `crossroads.layout.ts`, the seats' places per
player count (3 to 7).

- **When it shows** (decision 31):
  - It opens by itself for every viewer (the seated players, the observers, a sandbox) twice: as the cards are dealt,
    after the battle's ships have landed on the main board, and as the Trial begins.
  - Between those, it stays as the viewer left it: Escape, a click outside or its ✕ close it.
  - It steps aside when the viewer's pending answer needs the main board (the raiders of "Scanned", the basestar of
    "Miraculous Return"), and comes back once he has answered, if it stepped aside by itself.
  - A "Crossroads" button in the objective's column, under the Objective Card, reopens it from the phase's start to
    the game's end. The button lights while an answer of the viewer's waits in the phase.
- **The board** is an oval table with the seats around it in turn order, clockwise. The viewer sits at the bottom; an
  observer has the current player there. In its middle lies the stage.
- **A seat** shows:
  - the player's portrait (his character's art clipped to a circle, as on the mats), his name, and the current player
    and President badges;
  - for a Cylon Leader, the side he will be judged on ("judged as a human", "judged as a Cylon");
  - his trauma stack, fanned face down with its count; the viewer's own face up;
  - in front of him, toward the stage, his Crossroads Card's slot (the back, then the face once revealed) and his token's
    slot (empty, then face down, then face up, or "chooses at the reveal" for a player with no token);
  - his state: "deciding", "ready", "resolving", "done".

  An executed player's portrait changes to his new character and keeps the card and token (15.3.5). An eliminated
  player is greyed and stamped "eliminated".
- **The step track** above the stage has three plates: "Battle", "Crossroads", "The Trial". The current one is lit and
  the done ones ticked. "Battle" sums up its ships (2 basestars, 8 raiders, the vipers launched).
- **The stage**, step by step:
  - **Deal**: the deck deals a card to each seat (flights). The viewer's own card flips face up in his slot, for him
    only.
  - **Picks**: the viewer's tokens are buttons, one per kind with its count, under his card shown large with its two
    results. Hovering a kind lights the result it would choose. The other seats show "deciding" until a face-down
    token lands beside their cards.
  - **Reveals**: the resolving seat is lit. Its card flies to the stage, large: the token flips onto its half (or "chose
    the upper result"), that result is lit and the other dimmed. Under it, the result's effects appear as they happen,
    from the log's story lines ("+1 morale", "the Admiral is executed"). The card then goes back to its slot face up,
    its result marked.
  - **The Trial** plays as six beats, one row each, in order:
    1. the played tokens and those on the allies, "Sickbay" and the "Brig" fly to the pool, and the Crossroads Cards
       fade out (the allies leave the main board too);
    2. every stack flips face up, sorted by kind;
    3. each human seat's benevolent tokens and each Cylon seat's antagonistic ones fly out;
    4. stacks of 2 or fewer empty;
    5. each seat's count becomes a large numeral, the highest ringed. A tie names the rule that settles it ("tied
       humans: the President picks", "tied Cylons: all are eliminated", "humans and Cylons tied: each Cylon and one
       human"). The President picks on the seats, and the others see "the President is choosing";
    6. the eliminated seats are stamped, the tokens fly into the box, and the track shows the phase done.
- **Answers on the board**: the token pick, the result pick of a player with no token, the "choose a player" answers of
  the Crossroads results, and the President's pick, the seats being the players. Every one of them stays in the turn
  panel too: the board is a second way to answer, through the same `submit`. Each button takes the keys.
- **Hidden information**: the board shows only the viewer's projection. The counts are public, a face only to its
  owner. A sandbox's hover reveal shows the hidden faces, as the board's does.
- **Afterwards**, the button reopens the phase's last picture until the game ends: each card with the result it
  resolved, the Trial's counts and the eliminations.
- **Motion**: the table's animation speed and reduced motion apply. With reduced motion, the flips and flights become
  fades. The modal follows `TablePlayback` like the table, driven by the facts in order.
- **Narrow screens**: the modal fills the screen, the stage on top and the seats as rows (portrait, slots, stack).

A sketch of the picks, for a seven-player game, with placeholders for the art:

```text
┌─ The Crossroads ───────────────────────────────────────────────────────────── ✕ ┐
│        [1 Battle ✓]──────[2 Crossroads ●]──────[3 The Trial]                     │
│                                                                                  │
│                  (P4) ▯ ◌  3 deciding         (P5) ▯ ◍  2 ready                  │
│      (P3) ▯ ◍  4 ready                                     (P6) ▯ ◌  1 deciding  │
│                         ╭──────────────────────────────╮                         │
│                         │  YOUR CARD                   │                         │
│      (P2) ▯ ◍  0 chooses │  upper result ◆ ............ │    (P7) ▯ ◍  5 ready    │
│              at reveal  │  lower result ✶ ............ │                         │
│                         ╰──────────────────────────────╯                         │
│                       (P1, you)  [card]   play:  [◆ ×2]  [✶ ×1]                  │
└──────────────────────────────────────────────────────────────────────────────────┘
  (Pn) portrait disc   ▯ Crossroads Card, face down   ◌ no token yet   ◍ token, face down
  ◆ benevolent   ✶ antagonistic   the number is the trauma stack's count
```

### Mockups

To make at the start of phase 8, before the modal is built, from the table's images and the card art. A character is
a disc with initials where the table shows his art, as in the Earth mockups:

1. the picks, as a human with three tokens;
2. a reveal half way round, with an executed player's new portrait;
3. the Trial's fifth beat, with a tie and the President choosing;
4. the last picture, after the phase;
5. a mat with its trauma chip, and an ally token on a location card with its hover.

### Fuzzer and tests

- `./gradlew :core:fuzz -Pobjective=IONIAN_NEBULA`, with `all` rotating the three objectives by seed. The Ionian
  Nebula runs to 10,000 seeds per player count with no finding but the valid "Brig" stall, through the fuzzing fix loop
  as before.
- **Kobol and Earth stay the same game.** Before phase 1, the digests of 1,000 seeds per player count are taken on
  `master` for each objective (`-Pdigests`). They are compared after every phase.
- Engine tests, playing through `submit` and `choose` and restoring at every pause:
  - `IonianSetupTest`;
  - `TraumaTest` (the draws, disasters for both sides, the turn start in "Sickbay" and the "Brig", the executions,
    the projections per viewer);
  - `AllyTest` (setup, the encounter's three outcomes, one per turn, none outside the Movement step, the draw's
    skips, the replacements and their ties, damaged and lost locations) and `AllyCardsTest` (both results of each of
    the 35);
  - `IonianBasestarDamageTest`;
  - `CrossroadsPhaseTest` (both triggers, the battle, the Reset step replaced with a result's jump track move kept,
    "Lion's Head Nebula" after the phase, the secret picks per viewer, a player with no token, the reveal order, an
    execution mid-reveal) and `CrossroadsCardsTest` (both results of each of the 7);
  - `TrialTest` (each step, the three ties, the Leaders' sides, an unrevealed Cylon eliminated, the President
    eliminated, the current player eliminated and the turn passing on, no human left);
  - `EliminationTest` (one test per kind of loop over the players);
  - `IonianEndGameTest`.
- Frontend: vitest for `crossroadsView` (each step's picture per viewer, hidden faces), `CrossroadsBoard` (the answers
  go through `submit`, the President's pick), the mats' trauma, the allies on the board and the decks dialog.
- e2e: `crossroads.spec.ts` (a sandbox at 7 distance jumps into the phase and plays it through the modal), the lobby
  picking the Ionian Nebula (`lobby.spec.ts`), and `playthrough.spec.ts` playing an Ionian game to an ending through
  the answers.

## Decisions

These are the choices where the rules are silent; each goes to `choices.md` in the phase that makes it.

1. **The Ionian Nebula comes into scope.** `CLAUDE.md` "Scope" keeps New Caprica and the Campaign (A5) out. The memory
   note on the scope changes with it.
2. **Kobol and Earth don't change by a byte**: no trauma, ally, Crossroads deck, new randomness, offer or fact. The
   journal digests per seed of both objectives prove it after each phase.
3. **The phase begins at 8, and the final jump is any jump at 8 or more**, as for Kobol: the phase always comes first,
   so that jump is "the next jump after the phase" (15.4.2). The phase happens once.
4. **The phase is followups.** It interrupts whatever queued the objective's instructions, and the agenda resumes after
   it. At a jump it replaces the Reset step, and "Lion's Head Nebula"'s +2 comes after it. Away from a jump
   ("Legendary Discovery") it replaces nothing, and 15.2's own reset still happens.
5. **The trauma pool is a bag of counts.** A draw is random by the counts, and its fact names the token. There are 38
   tokens, 18 + 18 + 2 (open question 1), in one constant.
6. **At setup and for a new character, a disaster is set aside and redrawn** and returned to the pool after the draw
   (A3.10, 7.6). It executes nobody there.
7. **"Human" in the trauma rules is `isHuman()`.** An unrevealed Cylon who draws a disaster is executed, and so
   revealed. So is an Infiltrating Leader, whose infiltration ends as an execution ends it. A revealed Cylon, and a
   Leader who isn't Infiltrating, draw two more.
8. **A draw of several tokens stops at an execution.** The new character draws his own 3 (7.6), not the rest of the
   draw that hit the old one.
9. **Who knows a token.** The owner knows his own, the one he put on an ally and the one beside his Crossroads Card.
   Nobody knows a pool token, the tokens on "Sickbay" and the "Brig", or a pool token put on an ally. Everyone knows a
   revealed one.
10. **"Sickbay"'s new token goes on "Sickbay".** 8.2.1 says the location where the player started his turn; 9.3.1's
    "Brig" is a misprint.
11. **The encounter** comes at the end of his own Movement step only. It is mandatory, one per turn (`Turn`), with a
    pick when several allies stand there. A revealed Cylon never encounters; an Infiltrating Leader does, as a human.
12. **The ally's token goes to the pool as it is revealed**, before its result resolves (8.3.6.1 step 1), so a result
    that draws trauma may draw it.
13. **An ally draw skips** (out of the game) a card whose character a player has, in any version (`Character`'s pairs,
    as `SelectCharacterEventProcessor` reads them), or one who was executed, or whose location is out of play
    ("Colonial One"'s three after its destruction). An empty deck draws nothing. At setup, a card for a chosen
    character goes back to the box and the draw goes on.
14. **Replacements (7.5.1).** A "Cylon player" is a player who isn't `isHuman()`. The one with the most trauma draws
    and places a token of his choice, and the current player picks among the tied ones. With no Cylon holding trauma,
    the current player draws, with an unseen pool token. A new ally may stand in a damaged location; only the damage
    itself removes allies (11.7.2.3). After an execution, the new character draws his trauma first (7.6, "right
    after"), then his ally is replaced.
15. **The cards' effects live in `AllyCardFollowups` and `CrossroadsCardFollowups`**, each card's text paraphrased in a
    comment. A "may" is a `OneOf` with a decline. "You" is the player who encounters or reveals.
16. **Aaron Doral's upper result**: the player looks at the top 3 Quorum Cards. One he can play now goes to his own
    Quorum Cards, and he plays it at once through its event, the path a held card takes. The others go to the bottom
    in his order. If none can be played, all three go to the bottom.
17. **An ally's "4 or less" is a die roll** with its own `RollSource`, open to the roll interrupts like any roll.
18. **The Crossroads deck is shuffled once, at setup** (A3.6.2). The phase deals from its top, since 15.3.3's shuffle
    adds nothing, and the sandbox can stack it.
19. **The basestar damage deck is built per objective.** Kobol and Earth keep today's four, in today's order. The
    Ionian Nebula has the six. The core four keep today's art.
20. **"Collateral Damage" and "Damage to Personnel" resolve as they are attached**, before a third damage destroys the
    basestar. With "Collateral Damage", the attacking player picks which raiders of the area to destroy, 0 to 3.
21. **The battle's vipers** come from the Reserves, one at a time, alternating between the two launch areas, so that a
    short Reserves spreads them.
22. **The sides in the Trial**: the Leaders' sides are recorded as the phase begins (15.3.2), everyone else's is
    `isHuman()` at the Trial. An unrevealed Cylon is a human there (15.3.1); one revealed during the phase is a Cylon.
23. **The token pick is a set of secret decisions**, one `SecretEvent` per player with trauma, so nobody sees who was
    asked or how fast an only answer came. A player with no trauma picks the result when his card is revealed.
24. **The reveals go clockwise from the current player**, each built as it runs. An executed player's new character
    resolves his card.
25. **Ties in the Trial**: the President picks among the tied humans, also when he is one of them. Several eliminated
    players are eliminated in turn order from the current player.
26. **Elimination** is the execution's steps without a new character, then `PlayerFact.Eliminated`. The character
    can't be chosen again. The player's Skill, Quorum, Mutiny and Super Crisis Cards and his miracle token are
    discarded, and his titles pass on. He takes no turn, is skipped by every "each player" and every choice of a
    player, and has lost (16.4).
27. **No human player left after the Trial: the Cylons win** (`CylonsWinEvent`), as when an execution leaves no
    character to choose. Nobody would draw a Crisis Card, nor bring the fleet to its final jump.
28. **The trauma, the allies and the Crossroads Cards leave the game at the Trial.** The table then shows none of them,
    only the modal's last picture.
29. **The secrecy rule (3.2.7) isn't enforced.** The chat stays free, and the reference states the rule.
30. **The rulebook's 35 Ally Cards.** The 24 of the other print set stay out.
31. **The modal**: it opens by itself at the deal and at the Trial, the viewer closes it as he likes, it steps aside
    for an answer on the main board, and a button in the objective's column reopens it during the phase and after it.
    Its answers are a second way to answer; the turn panel stays the first.

## Phases

Each phase ends green: `./gradlew build`, the Kobol and Earth digests unchanged, e2e where it touches the table, the
fuzzer where it touches the rules. Each fixes the lines of `CLAUDE.md` and the `agents/` topic files it makes wrong.

### Phase 1: the objective

- Before any change: the Kobol and Earth digests from `master`.
- `ObjectiveCard.IONIAN_NEBULA(4, 8)` with its Crossroads distance, and `setUpIonianNebula()` (empty for now). Until
  phase 5 an Ionian game plays Kobol's rules.
- Backend: the format (57, the lock, the migration, the schema). The sandbox can start one.
- Tests: an Ionian game starts, journals `IONIAN_NEBULA` and ends at its final jump.
- Docs:
  - `CLAUDE.md` "Scope": the Ionian Nebula is being built by this plan, and no agent should remove its parts;
    New Caprica and the Campaign stay out;
  - the javadoc of `ObjectiveCard` and `SkillCheckType`, and `StartGameEventProcessor`'s comment;
  - a new topic file, `agents/ionian-nebula.md` (trauma, allies, the Crossroads phase, the Trial, elimination), in
    `CLAUDE.md`'s table;
  - `roadmap.md` (H.2 started).

### Phase 2: trauma

- `TraumaToken`, the pool, `Player.trauma`, the location tokens, `TraumaFact`, the trauma events.
- The setup's draws and location tokens, the turn start in "Sickbay" and the "Brig", the executions (7.1, 7.6).
- The projections, `Disclosure`, `LiveUpdateProjector`, the sandbox's trauma tools.
- Tests: `IonianSetupTest` (trauma part), `TraumaTest`.

### Phase 3: allies

- `AllyCard`, `DeckId.ALLY`, `Allies`, `AllyFact`, the setup's allies.
- The encounter, the draws and their skips, the replacements, damaged and lost locations.
- `AllyCardFollowups` with the 70 results, and the new events they need.
- The projections, the sandbox's ally tools.
- Tests: `AllyTest`, `AllyCardsTest`.

### Phase 4: the alternate basestar damage

- The two constants, the deck per objective, their effects.
- Tests: `IonianBasestarDamageTest`. The Kobol and Earth digests prove their decks unchanged.

### Phase 5: the Crossroads phase, the Trial and elimination

- `CrossroadsCard`, `DeckId.CROSSROADS`, `Crossroads`, `CrossroadsFact`, `PlayerFact.Eliminated`.
- The trigger, the Reset step replaced, the battle, the deal, the picks, the reveals with `CrossroadsCardFollowups`.
- The Trial and elimination, with the audit of every loop over the players, and the end game.
- The projections.
- Tests: `CrossroadsPhaseTest`, `CrossroadsCardsTest`, `TrialTest`, `EliminationTest`, `IonianEndGameTest`.
- Docs: `agents/turn-loop.md` (the turn passing over eliminated players), `agents/jump-and-endgame.md` (the phase in
  the jump, the end), `agents/projections.md`.

### Phase 6: the fuzzer and the bots

- `-Pobjective=IONIAN_NEBULA` and `all` over three; 10,000 seeds per player count through the fix loop; the
  findings' journals into `fuzz/`.
- The bots' policies for the new decisions. The arena runs Ionian games, and `bot-report.md` is rewritten.
- Docs: `agents/testing.md`, `agents/bots.md`.

### Phase 7: the table outside the phase

- The art sorted.
- The mats' trauma, the allies and location tokens on the board with their hover and board answers, the encounter in
  the turn panel, the decks dialog, the new damage tokens.
- The results' eliminations; the labels, the log, the rules index and the reference.
- Tests: vitest for each.
- Docs: `agents/frontend-table.md`.

### Phase 8: the Crossroads modal

- The mockups first, for the user's review, then the changes they ask for.
- `CrossroadsDialog`, `CrossroadsBoard`, `crossroadsView`, the layout, the answers on the board, the motion, the narrow
  screen and the playback.
- Tests: vitest (`crossroadsView`, `CrossroadsBoard`), e2e `crossroads.spec.ts`.
- Docs: `agents/frontend-table.md`.

### Phase 9: open the Ionian Nebula, e2e and docs

- The lobby enables it. `lobby.spec.ts` picks it, and `playthrough.spec.ts` plays an Ionian game to an ending.
- `CLAUDE.md` ("Scope" without the "being built" note, "Status"), the topic files, `choices.md`, and `roadmap.md` (H.2
  out, and G's note on "Allies for All Seasons" no longer waiting).
- The `/roadmap` page (the Ionian Nebula reached), the home page's copy on the objectives, and the scope memory note.
- This file is then deleted, its decisions living on in `CLAUDE.md`, the topic files and `choices.md`.

## Open questions

1. **The trauma split.** The rulebook gives 38 tokens and 2 disasters, but not how the other 36 split. The plan assumes
   18 benevolent and 18 antagonistic. A count of the box's tokens settles it, and it is one constant.
2. **No human left after the Trial** (decision 27) is our rule, not the rulebook's. The alternative is to play on with
   the Cylon players alone, but with nobody to draw Crisis Cards the game could never end.
3. **A draw cut short by an execution** (decision 8): stop, as planned, or let the new character draw the rest as well.
4. **The modal's battle plate**: a count of the ships, as planned, or a small map of Galactica's six areas with the
   ships arriving, drawn in the modal.
5. **When the modal opens by itself**: at the deal and at the Trial, as planned, or at each reveal too.

## Not in this plan

- New Caprica, and the BSG Campaign (A5), with the Ionian Nebula notes some cards print for it.
- "Allies for All Seasons" (A4.5) and the other variants (roadmap G).
- The 24 Ally Cards of the other print set, and the fan-made character cards in `materials-unsorted/`.
- Bots that plan for the Trial beyond first policies (roadmap J's search).
- Any change to the Kobol or Earth rules and journals.
