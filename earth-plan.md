# Earth objective plan (roadmap H.3)

Status (2026-12-05): planned, nothing executed. The table's open questions are decided, and the mockups show the
target with the user's changes of 2026-12-05 (see [Mockups](#mockups)). This plan brings the Earth Objective Card
into scope: the Demetrius and Rebel Basestar boards, the Mission Cards, the basestar allegiance marker and the Hub
Destroyed overlay. New Caprica, the Ionian Nebula and the BSG Campaign (Appendix A5) stay out of scope.

## Context

- `core` plays Kobol only. `ObjectiveCard` is `{KOBOL}`, `Game.objective` defaults to it, and `GameEngine.start`
  builds the game without one. `GameFact.GameStarted(playerCount, objective)` already journals the objective, and
  `GameReplayer` builds a restored game from it.
- The lobby's picker (`RoomPage`, commit `a7e0d30`) lists the four objectives, keeps the choice in the page and
  starts Kobol whatever is checked. Earth carries a "coming soon" sticker.
- `frontend/src/table/board/demetrius.png` and `rebel-basestar.png` are done and still unused. Both are 957×350: the
  size of the deck rack's frame on `board.jpg` (about x 196, y 23). Demetrius has Bridge, Tactical Plot and Captain's
  Cabin, with the "Active Mission" space on the right. The Rebel Basestar has Hybrid Tank, Datastream and Raider Bay.
  `demetrius.png` is cut from a render of the ship, now in `materials-unsorted/Daybreak - Demetrius Render.png`
  (1600×921): the render at scale 0.5618 with its origin at (−25.2, −121.9), its levels lifted (about 0.935 × the
  render + 23 per channel). `mockups/earth-demetrius.png` rebuilds it without "Active Mission" (see the table).
- `board.jpg` prints the deck rack, the Cylon locations (x 195–1151, y 412–654), the objective's slot
  ([24, 58, 140, 217]) and the Cylon reserves' frame ([1344, 613, 471, 103], under the basestar). The board draws the
  section labels and the reserves' piles (`SUPPLY` in `BoardSvg`, at absolute x). The Cylon Fleet board's basestar is
  centred on y 371 (`cylonSectors.centre`).
- The other Earth images are in `materials-unsorted/`: the 8 Mission Cards and their back, the Earth Objective Card, the
  six location cards, the Cylon Locations overlay's "Hub Destroyed" side, and the allegiance marker's two sides
  ("Rebel Basestar Human Token" with the Colonial emblem, "Rebel Basestar Cylon Token" with a centurion).
- Stubs that wait for Earth: `JumpingTheFleetEventProcessor` (step 3, "Remove Mission Cards"), `KOBOL_DISTANCE` (also
  in the fuzzer's `Endings`), the comments on `StartGameEvent`, `EndGameEvent`, `ObjectiveInstructionsEvent`,
  `PrepareForJumpStepEventProcessor` and `SkillCheckType`, and `choices.md` "Out of scope" (D'Anna Biers' "Hub
  Destroyed" clause).

### How the orange rules were found

The orange background is the fill `(1.0, 0.58, 0.0)` in the PDFs' drawings. A scan of every rendered page for its
pale tint found the same pages, so no orange section is missing: the rulebook's pages 20, 23, 24, 32 and 38, and the
Appendix's pages 8, 9, 11, 14, 16 and 17. Page 6 only names the colour in the legend. A text search for "Mission",
"Demetrius", "Rebel Basestar", "Hub Destroyed" and "Earth" then found the Earth rules printed without an orange
background (second table below).

## What Earth adds

### The orange rules

| Rule | What it says | Where it lands |
|---|---|---|
| A2.3.1, 12.4.5, 16.1 (Earth bullet), A2.2.7–A2.2.8 | The Earth Objective Card: Sleeper Agent phase at 4 distance. After 10 or more, the next jump draws no Destination Card, and the End Game decides who won. | `ObjectiveCard.EARTH` with its distances, `JumpingTheFleetEventProcessor` |
| A3.6.3, board legend 18–19 | Setup: Demetrius in play beside the main board, the Mission deck shuffled beside it. The Rebel Basestar and the marker stay out until "Cylon Civil War" puts them in. Without Earth, none of these is used. | `StartGameEventProcessor` |
| 9.9 | Demetrius is a ship. Moving to or from it (from another ship or from a viper) costs a Skill Card discard. Its locations can't be damaged. | `Location`, `LocationsArea.DEMETRIUS`, `MoveEventProcessor` |
| 8.5.3, 9.9.1 | Once anyone activates the "Bridge" in a turn, the current player draws no Crisis Card in that turn's Crisis step. | a turn fact read by `CrisisStepEventProcessor` |
| 9.9.2 | The "Bridge" puts the top Mission Card face up on "Active Mission". While a card lies there, nobody can activate the "Bridge". The card stays until the next jump. | `BridgeEvent`, `Missions` state |
| 9.9.3 | Each Mission Card is a skill check with a pass and a fail. Limits on how many cards a player puts in (the "Brig", a Cylon player, "Vanity") still apply. | `SkillCheckType.MISSION_*` |
| 9.9.3.1 | Abilities that affect Crisis Cards don't affect Mission Cards. Character and card abilities that affect skill checks don't affect a Mission Card's check: named are "Command Authority", "Blind Devotion", "For Love", "Investigative Committee", "Restore Order", "Declare Emergency" and "Support the People". | the existing gates, audited (decision 8) |
| 9.9.3.2 | Skill check abilities (rule 10.4.2) don't resolve on a Mission Card. | `ShuffleAndDivideCardsEventProcessor.abilitiesNotResolved` |
| 9.9.3.3 | A distance mission counts its distance as soon as its pass resolves. On a fail it is turned face down and counts nothing. | `GameView.distanceTraveled()` |
| 12.1.1 step 3 | At a jump, the card on "Active Mission" leaves: face up with a distance, next to the Objective Card; face up without one, onto the discard pile face up; face down, shuffled back into the Mission deck. | `RemoveMissionCardEvent` |
| A2.3.12 | An empty Mission deck reshuffles its discard pile (also rule 13.4). Errata: "Attack on the Colony" and "The Red Stripes" clear only the main game board, not the Cylon Fleet board. | `Missions`, `SkillCheckResultFollowups` |
| 9.10 | The Rebel Basestar comes into play once the "Cylon Civil War" check resolves. Its locations can't be damaged. Its "Basestar Allegiance" space holds the marker. | `RebelBasestarBoard` |
| 9.10.1.1 | Human allegiance: humans treat it as another ship (a Skill Card discard to move between it and another ship or a viper). Cylon players can't move there or activate its locations. | `CharacterMoves.mayEnter`, `LocationActionProcessor` |
| 9.10.1.2 | Cylon allegiance: Cylon players discard a Skill Card to move between the Cylon locations overlay and the basestar. Humans can't move there or activate its locations. | the same |
| 9.10.2 | "Raider Bay" activates only the 2 raiders or 4 vipers it placed. Apollo's "Alert Viper Pilot" may pilot one of those vipers and use the action it grants, although that interrupts the activating player. | `RaiderBayEvent` |
| A2.5.14 | The double-sided allegiance marker. | `RebelBasestarBoard.allegiance` |

### Earth rules without the orange background

| Rule | What it says | Where it lands |
|---|---|---|
| 9.5.1 | Flipping the Cylon Locations overlay to "Hub Destroyed": the tokens keep their places, a token on the "Resurrection Ship" goes to "Hub Destroyed", and any reference to the "Resurrection Ship" means "Hub Destroyed" from then on. Only "Destroy the Hub" flips it. | `Location.HUB_DESTROYED`, `GameView.resurrectionLocation()` |
| 6.x, 9.x ("Resurrection Ship (or Hub Destroyed)") | The reveal, the Cylon Leaders' return as an action, and the other moves to the "Resurrection Ship" go to "Hub Destroyed" once it is flipped. | the 24 `RESURRECTION_SHIP` references in 12 files |
| 8.3.4, 11.x | A pilot may discard a Skill Card to move from a viper to Demetrius or the Rebel Basestar (if allowed). | `MoveEventProcessor` (area change) |
| 13.4 | The Mission deck reshuffles like the other decks. | `Missions` |
| A2.3.10.1 | After the fail of "The Farm", miracle tokens still pay for the Rebel Basestar's locations. | the locations' cost |
| A2.1.1.1 | Athena (Cylon Leader) who activates "Hub Destroyed" while Infiltrating moves to the "Cylon Fleet" and stops Infiltrating. | `HubDestroyedEvent` |
| D'Anna Biers' sheet | "Heretic" costs a Super Crisis Card to leave the "Resurrection Ship", not "Hub Destroyed". | `CharacterMoves.hereticCost` keeps `RESURRECTION_SHIP` literal |

Out of scope, though they mention Earth: the Campaign's 13 distance (A5.6), A4's variants, and the "Medical
Center" (New Caprica).

### The components (from the card images)

Locations (their actions, in short):

- Demetrius:
  - **Bridge**: if "Active Mission" is empty, activate the top Mission Card. No Crisis Card this turn.
  - **Tactical Plot**: look at the top Mission Card and put it on the top or the bottom of the deck.
  - **Captain's Cabin**: choose a skill type, from outside your skill set too. Every player, Cylons included, draws 1
    card of it.
- Rebel Basestar (each action costs a miracle token or a Super Crisis Card):
  - **Hybrid Tank**: look at the top 5 Crisis Cards and put them back in any order.
  - **Datastream**: take any 3 cards from one Skill deck and its discard pile, then shuffle that discard pile into
    the deck.
  - **Raider Bay**: choose a space area, place 2 raiders or 4 unmanned vipers there, and activate them at once.
- Hub Destroyed (the overlay's 4th space; Caprica, Cylon Fleet and Human Fleet are the same on both sides): in the
  Receive Skills step, discard all Super Crisis Cards and draw no Skill Cards. Action: discard 3 Skill Cards to draw 1
  Super Crisis Card and move to the "Cylon Fleet".

Mission Cards (8). Difficulty and colours are read from the images: confirm each against its card when its constant is
written.

| Card | Difficulty | Colours | Pass | Fail | Distance |
|---|---|---|---|---|---|
| Attack on the Colony | 14 | Tactics, Piloting | every basestar off the main board, then 1 basestar out of the game | 1 basestar in front of Galactica, damage Galactica | – |
| Cylon Civil War | 21 | Politics, Leadership, Tactics | Rebel Basestar in play, human side up | Rebel Basestar in play, Cylon side up | – |
| Destroy the Hub | 14 | Leadership, Tactics, Piloting | flip the Cylon Locations overlay | −1 population, every viper in space back to the Reserves, then damage 2 vipers | – |
| Digging up the Past | 14 | Politics, Leadership | counts 1 distance, next to the Objective at the next jump | shuffle 2 Treachery into the Destiny deck, card face down | 1 |
| Needs of the People | 18 | Politics, Leadership, Engineering | +2 food, repair 1 damaged location | −1 food, each human draws 1 Treachery Card | – |
| Rescue Hera | 20 | Politics, Tactics, Piloting | each human without a miracle token gains 1 | −1 morale, destroy a raptor | – |
| The Red Stripes | 16 | Tactics, Piloting, Engineering | every heavy raider and centurion off the main board, then 2 of each out of the game | 1 heavy raider in front of Galactica, 1 centurion at the start of the Boarding Party track | – |
| The Search for Home | 25 | Politics, Leadership, Tactics, Engineering | counts 2 distance, next to the Objective at the next jump | −1 fuel, card face down | 2 |

## Target design

### Core

- **The objective is a start parameter.** `GameEngine.start(playerCount, seed, objective)` builds the game with it
  (`Game.builder(...).objective(...)`), and the overloads without one stay Kobol. `GameStarted` already journals it
  and the replayer already reads it. `ObjectiveCard` holds its distances: `sleeperAgentDistance()` (4 for both) and
  `finalJumpDistance()` (8 Kobol, 10 Earth), which replace `KOBOL_DISTANCE` and `SLEEPER_AGENT_DISTANCE`.
- **Setup (A3.6.3).** For Earth, `StartGameEventProcessor` shuffles the Mission deck (`DeckId.MISSION`) and puts
  Demetrius in play. A Kobol game does neither and draws no randomness for them (decision 3).
- **Locations.** New `Location` constants `BRIDGE`, `TACTICAL_PLOT`, `CAPTAINS_CABIN` (area `DEMETRIUS`),
  `HYBRID_TANK`, `DATASTREAM`, `RAIDER_BAY` (area `REBEL_BASESTAR`) and `HUB_DESTROYED` (area `CYLON_LOCATIONS`,
  hazardous like the "Resurrection Ship"). `isCylonLocation()` stops relying on the declaration order and asks the
  areas, with its meaning unchanged (the Cylon locations, the Basestar Bridge, the Cylon Fleet board's space areas).
  The exhaustive switches over `Location` map the new ones.
- **Boards.** `DemetriusBoard` (characters only) and `RebelBasestarBoard` (characters, plus `allegiance`: `HUMAN` or
  `CYLON`) join `BoardsHolder`, each in play or not. `GameView.inPlay(location)` gives the answer for every location:
  Demetrius with Earth, the Rebel Basestar once placed, `HUB_DESTROYED` or `RESURRECTION_SHIP` by the overlay's side.
  Every list of candidate locations asks it: moves, remote actions (`RemoteActions.locations`), "Executive Order"
  moves, setup starts, and the sandbox.
- **Who may enter.** One rule, `CharacterMoves.mayEnter(game, player, location)`, replaces `isHuman != cylonLocation`
  in `MoveEventProcessor` and the other moves (`LeaveBrigEvent`, `MoveFromBrigEvent`, the "Human Fleet"
  infiltration, the movement abilities). A Rebel Basestar location follows the allegiance (decision 10), and
  everything else is as today. The Skill Card discard needs no new code: a move between two areas already costs one,
  so Galactica, Demetrius, Colonial One, the Rebel Basestar, the Cylon locations and a viper are each an area.
  `LocationActionProcessor` refuses a Rebel Basestar action to a player of the wrong side.
- **Location actions**, one event and processor each, in `event/location/demetrius/` and
  `event/location/rebelbasestar/`:
  - `BridgeEvent`: valid only while "Active Mission" is empty. It records `GameFact.CrisisDrawSkipped` (read by
    `CrisisStepEventProcessor`, which then draws nothing, "Religious Visions" and a return to the step included),
    activates the top Mission Card (reshuffling the discard pile into an empty deck first), starts its skill check and
    returns `beforeSkillCheckFollowups`.
  - `TacticalPlotEvent`: `LookAtTopCardEvent` on `MISSION`, then top or bottom, as the "Human Fleet" does with its deck.
  - `CaptainsCabinEvent(color)`: one event per colour (6, Treachery included, decision 13), and each player draws 1
    of it, from the current player clockwise.
  - The Rebel Basestar's cost is a field of each event: `RebelBasestarCost.MIRACLE_TOKEN` or a Super Crisis Card the
    player holds. It is paid before the action, as other costs are (`choices.md`). Paying with a token is not a
    "miracle ability", so "The Farm" doesn't block it (A2.3.10.1).
  - `HybridTankEvent(cost)`: the player sees the top 5 (or fewer) Crisis Cards (`PlayerOps.see`, a `CardsSeen` only
    he gets), then `ReorderTopCrisisCardsEvent(order)`, as `ReorderTopQuorumCardsEvent` does.
  - `DatastreamEvent(cost, color)`: the player sees the deck and its discard pile, picks 3 cards
    (`DatastreamPickEvent`), and the discard pile is shuffled into the deck.
  - `RaiderBayEvent(cost, area, kind)`: places up to 2 raiders or 4 unmanned vipers (as many as are in the supply,
    decision 12), then activates exactly those ships, by id: the raiders through the existing raider activation, the
    vipers through `ActivateUnmannedViperEvent`. Apollo's "Alert Viper Pilot" is offered on those vipers (9.10.2).
  - `HubDestroyedEvent`: discard 3 Skill Cards (`DISCARD_EXACTLY_3`), draw 1 Super Crisis Card, move to the "Cylon
    Fleet". An Infiltrating Athena stops Infiltrating (A2.1.1.1).
- **Hub Destroyed.** `BoardFact.CylonOverlayFlipped` (next to `PegasusDestroyed`) moves whoever is on the "Resurrection Ship" to "Hub Destroyed".
  `GameView.resurrectionLocation()` answers every reference to the "Resurrection Ship" (the reveal, the return as an
  action, "Meticulous", the end of an Infiltration, `PlayerOps`). The Receive Skills step at "Hub Destroyed" discards
  the Super Crisis Cards and draws nothing (`ReceiveSkillsStepEventProcessor`, `DrawSkillCardsEventProcessor`).
  "Heretic" stays on the literal `RESURRECTION_SHIP`, as the sheet says.
- **Missions.** A `MissionCard` enum (8, each with its `SkillCheckType` and distance 0, 1 or 2), `DeckId.MISSION`, and
  a `Missions` component in `Game`: the deck, the discard pile (face up), the card on "Active Mission" with its side
  and its outcome (none while its check runs, then passed or failed), and the cards reached (next to the Objective).
  The outcome is kept apart from the side because a failed mission without a distance stays face up (12.1.1 step 3).
  The table shows it on the Bridge. Facts: `MissionFact.Activated`, `Resolved(passed)`, `TurnedFaceDown`, `Reached`,
  `Discarded`, `ShuffledBack`, plus the deck's usual draw and shuffle facts.
  - `SkillCheckType` gets `MISSION_ATTACK_ON_THE_COLONY` ... `MISSION_THE_SEARCH_FOR_HOME` and `isMission()`. Each
    card's pass and fail is in `SkillCheckResultFollowups` with the card's text in a comment, beside the crises.
    They reuse the existing events: `DamageBattlestarEvent`, `ReturnVipersToReservesEvent`, `DamageChosenViperEvent`,
    `ShuffleTreacheryIntoDestinyDeckEvent`, the treachery draws, the placements in front of Galactica, the boarding
    party, `RemovedComponents`. New ones: `PlaceRebelBasestarEvent(allegiance)` and `FlipCylonOverlayEvent`.
  - `distanceTraveled()` adds the reached missions and a passed distance mission still on "Active Mission" (9.9.3.3).
    A pass that adds distance queues `ObjectiveInstructionsEvent(distanceBefore)`, as "Legendary Discovery" does, so
    crossing 4 starts the Sleeper Agent phase. Crossing 10 waits for the next jump (12.4.5).
  - Jump step 3: `JumpingTheFleetEventProcessor` queues `RemoveMissionCardEvent` before `DrawDestinationCardsEvent`
    while a card lies on "Active Mission", with the three outcomes of 12.1.1.
  - Who decides inside a mission's effects (which location to repair, which vipers to damage, which raptor): the
    current player, as on a Crisis Card without a named chooser (decision 9).
- **A mission's skill check** runs the usual sequence with fewer hooks (9.9.3.1–9.9.3.2): `onCrisisCard()` is false
  for a mission (the Crisis Card abilities), `CharacterAbilities.canAffectSkillCheck` is false as for a Super Crisis
  Card's check (rule 6.1.2.5), the Skill Card and Quorum Card effects on a check aren't offered, and
  `abilitiesNotResolved` is true. `PlayCardsIntoSkillCheckEventProcessor.maxCards` and `canContribute` stay. The turn
  panel shows the Mission Card where it shows a Crisis Card's check.
- **The end.** `JumpingTheFleetEventProcessor` compares with `game.objective().finalJumpDistance()`. `EndGameEvent` and
  the end game read the same for both objectives (16.1).
- **Projections.** `GameProjection` gets `demetrius` (its locations and standees), `rebelBasestar` (null until in play:
  allegiance, locations, standees), the overlay's side (as `HUB_DESTROYED` in the locations), and `missions`: the deck
  size, the discard pile (face up to everyone), the "Active Mission" card with its side and its outcome, and the
  cards reached with their distance. The Mission deck's order is hidden: "Tactical Plot"'s look is a `CardsSeen` for
  the looker only, as are "Hybrid Tank"'s 5 cards and "Datastream"'s search. `Disclosure` lists `MISSION` among the
  face-up discard piles. Each phase maps its facts in `FactApplier` and `LiveUpdateProjector`, whose exhaustive
  switches force it.
- **Legal answers.** Nothing new in `LegalAnswers`, but three decisions to check against the search's limits:
  "Datastream"'s pick of 3 from up to 35 cards plus a discard pile (the pick cap of 20 elements: alike cards group),
  "Hybrid Tank"'s order of 5 (120 orders, a shape like the Quorum reorder), and "Raider Bay"'s area and kind (12
  options).

### Backend

- `game_bundle.objective` (a migration, `KOBOL` by default), `Room.objective`, and a host-only room command to set it
  before the start, which the room broadcasts. `Lobby.start` passes it to `GameSessions.start(id, playerCount,
  objective)`, the rematch copies it, and a sandbox is created with one.
- `JournalCodec.FORMAT_VERSION` goes up with the new facts and events, as it does today: the format isn't frozen
  before launch (roadmap F). `WireSchemaTest`, `ProcessorRegistryCheck` and the regression journals follow.
- The sandbox gets Earth tools on `SandboxOps`: stack a Mission Card on top, put the Rebel Basestar in play on a side,
  and flip the overlay, so a tester reaches each state without luck.

### Frontend

- **Lobby.** The picker sends the host's choice and shows the room's (no `defaultChecked`). Earth loses its sticker
  once the last phase enables it.
- **The board loses its deck rack, for every objective.** `board.jpg` gets starfield where the rack was, and where
  the Cylon locations, the objective's slot and the Cylon reserves' frame are printed today. The decks are seen only
  in the decks dialog, opened by the decks button: a deck of cards and nothing else (a line icon of three fanned
  cards in `art/Glyph.tsx`, the hint "Decks").
- **The objective's column**, the same for every objective: the decks button at its top, above the objective
  ([24, 24, 140, 100]), then the "Objective" label (`labels.objective`, y 146), the Objective Card ([24, 164, 140,
  217]), and the destination strips under it.
- **The Cylon reserves' frame** is drawn by the board (in the printed frame's style), at `slots.cylonReserves` per
  objective. The piles become offsets inside the frame, and the "Cylon reserves" label (`labels.cylonReserves`)
  moves with it, on its top edge.
  - Kobol (and any objective but Earth): above the Cylon locations, at their right end ([680, 110, 471, 103]), where
    the rack was.
  - Earth: today's place on the Cylon Fleet board ([1344, 613, 471, 103]), since the Cylon locations take the top.
- **The Cylon locations become an overlay**, as on the table the Cylon Locations overlay lies on the main board:
  `cylon-locations.png`, cut from `board.jpg` along its outline, with its five locations measured in its own pixels
  (`cylon-locations.layout.json`). Its place depends on the objective (`slots.cylonLocations` in
  `board.layout.json`):
  - Kobol (and any objective but Earth): centred on the Cylon Fleet board's basestar, its cards at y 250–492 around
    the basestar's centre line (y 371).
  - Earth: at the top, where the rack was, its cards at y 40–282, and the ship box under them.

  `LAYOUT` becomes `layoutFor(objective)`: the board's own places, the overlay's at its place, and under Earth the
  ship box's. The table reads it once per game, so the standees, the targets, the "Act" chips, `motion.ts` and the
  layout test all use the same one. "Hub Destroyed" (`HUB_DESTROYED`) shows its own card art over the "Resurrection
  Ship" in the overlay.
- **The decks dialog** opens over the table, centred, and closes with Escape, a click outside or its ✕. Each deck
  shows its back at the card art's own resolution, with the draw pile's count, and beside it, overlapping the back,
  the top of its discard pile, large enough to read, with the pile's count. A face-down discard pile (Destination,
  Loyalty, Motive, Destiny: `FACEDOWN_DISCARDS`) shows its back marked "face down". An empty one shows an outline.
  The decks lie in 3 rows of 5: the decks of today's top rack row, then Mission (Earth only), Loyalty, Motive,
  Destiny and Treachery, then the five skill colours. The hover reveal works as on the rack today: a sandbox shows
  the hidden draw piles. The dialog scrolls on a screen too short for it.
- **Card flights.** With no deck on the board, `cardFlights` finds no place for them (it ignores the places inside a
  popover, the open dialog's too), so the decks button carries a stand-in `data-flight` place for each deck: a draw
  flies out of the button and a discard into it.
- **The ship box under the Cylon locations (Earth)**, [196, 316, 957, 350], shows Demetrius or the Rebel Basestar in
  full. Before "Cylon Civil War" that is Demetrius, with nothing to swap. Once the Rebel Basestar is in play, the
  other board is a button floating over the box's top left corner, right of the objective's column (about 112×212,
  clear of the first location of either board). A click swaps them. Each board's locations come from a layout
  measured in its image's pixels (`demetrius.layout.json`, `rebel-basestar.layout.json`), and work like every other
  location: standees, the "Act" chip, the hovered card, the board answers, the flash.
  - Demetrius in full: `demetrius.png` rebuilt from the render (`mockups/earth-demetrius.png`). The render fills
    everything no location card covers. The "Active Mission" space is gone, and the ship is centred in the frame
    where the space was, its three cards moving 53 px right with it. The frame stays, to match the Rebel Basestar's.
  - The Bridge's plate: from a mission's result until the jump, the Bridge shows "mission completed" (amber, the
    `accent` chip) or "mission failed" (`--cylon` red), where the Engine Room shows "activated" (the location's top
    left, x + 10, y + 20). It's two lines, "MISSION" over the outcome, sized from its measured text. One line at
    the Engine Room's size would be 266 px wide on a 174 px card. There is no plate while the check runs, since the
    turn panel shows it. The jump's step 3 removes the card, and the plate goes with it: the Bridge can be
    activated again.
  - Hovering the Bridge after a completed mission shows the mission card beside the Bridge's card. A failed one
    shows only the Bridge.
  - The Rebel Basestar in full: its allegiance marker lies in the image's free right part with the side named under
    it, and the box's frame takes the side's colour.
  - The Rebel Basestar as the button: its name, the marker's face (the Colonial emblem or the centurion), the side
    named ("human side", "Cylon side"), and an edge in that side's colour (the table's amber for the humans,
    `--cylon` red for the Cylons). Below them, a row of round portraits (the characters' art clipped to circles, as on
    the mats) of everyone on its locations, up to 4, then "+n". No portraits means nobody is aboard.
  - Demetrius as the button: its name, a thumbnail of the board, the Bridge's plate when there is one, and the same
    row of portraits.
  - Which board shows is the viewer's own choice, kept per game in this browser (`localStorage`, guarded, Demetrius by
    default), never sent to the server. The table never swaps by itself. The button lights when a pending answer
    names a location on the board it stands for (a move there, an "Act" chip), so a player finds the target and
    swaps. A standee that moves to or from the board out of sight glides to or from the button (`motion.ts`).
  - A Mission Card flies out of the decks button to the turn panel, as a Crisis Card does. At the jump it flies to
    the strips (a distance reached) or into the decks button (discarded, or shuffled back).
- **The destination strips** keep their column, and the Mission Cards reached lie among them with their distance.
  For every objective they start under the Objective Card (y 381) and close up past 8 strips, as today (the stack
  and its total end by y 720, above Colonial One), and the total moves with it.
- **Art.** Into `materials-sorted/`, named after the enums: `ObjectiveCard/EARTH`, `MissionCard/<constant>` and
  `Back/MISSION`, `DeckId/MISSION`, `Location/BRIDGE` ... `Location/RAIDER_BAY`, `Location/HUB_DESTROYED` (cut from the
  overlay image) and `Token/REBEL_BASESTAR_HUMAN`/`_CYLON`.
- **Labels and the log.** The new constants, events and facts in `src/labels/`, with story lines ("activates The Search
  for Home", "turns it face down", "the Rebel Basestar joins the fleet on the Cylons' side", "the hub is destroyed").
  `labels/rules.ts` indexes the Earth articles (8.5.3, 9.5.1, 9.9, 9.10, 12.4.5, 16.1, A2.3.12, A3.6.3) and gives
  the new inputs their article (`ruleFor`). The reference drawer lists the Mission deck, the six location cards and
  "Hub Destroyed".

### Mockups

Composed from the board and card images the table uses, with the decisions of 2026-12-04 and 2026-12-05. A character
is drawn as a disc with initials where the table shows his art. The positions are the layout's estimates, to be
measured in phase 6 and phase 7. The repainted starfield is a quick fill for the mock.

The table under Earth: the Cylon locations at the top, Demetrius under them with the Bridge's plate, and the Rebel
Basestar (Cylon side, 2 aboard) as the button:

![The Earth table](mockups/earth-table.png)

The table under Kobol: no deck rack, the Cylon reserves above the Cylon locations, the locations centred on the
basestar's line (dashed), and the decks button above the objective:

![The Kobol table](mockups/earth-kobol-table.png)

The ship box's two states, the Bridge before a mission and after one (completed with its hover, failed), and the
buttons up close (the Rebel Basestar on either side, Demetrius, the decks):

![The Demetrius and Rebel Basestar boards](mockups/earth-boards.png)

The decks dialog: each deck's back and count, and the top of its discard pile with the pile's count:

![The decks dialog](mockups/earth-decks.png)

Demetrius rebuilt from the render, the candidate for `demetrius.png` (957×350):

![Demetrius rebuilt](mockups/earth-demetrius.png)

### Fuzzer and tests

- `./gradlew :core:fuzz -Pobjective=EARTH` (and `all`, alternating by seed). `Endings` judges the final jump by the
  objective's distance. Earth runs to 10,000 seeds per player count with no finding but the valid "Brig" stall, with
  the fuzzing fix loop as before.
- **Kobol stays the same game.** Before phase 1, the fuzzer writes a digest of each game's journal per seed (a new
  `-Pdigests` output in `core/build/fuzz`). The Kobol digests of 1,000 seeds per player count are taken on `master`
  and compared after every phase.
- Engine tests, playing through `submit` and `choose` and restoring at every pause: `EarthSetupTest`, `MissionTest`
  (each card's pass and fail, the immediate distance, the three outcomes at the jump, the reshuffle, the rulebook's
  example of "The Search for Home" at 8 distance), `DemetriusTest` (moves, the skipped Crisis Card, "Tactical Plot",
  "Captain's Cabin"), `RebelBasestarTest` (both allegiances, moves and actions per side, both costs, "The Farm",
  "Raider Bay" with Apollo), `HubDestroyedTest` (the flip, a reveal and a return after it, the Receive Skills step,
  the action, "Heretic", Athena), `EarthEndGameTest`.
- e2e: the lobby picks Earth (`lobby.spec.ts`), and `playthrough.spec.ts` plays an Earth game to an ending through
  the answers.

## Decisions

1. **Earth comes into scope.** `CLAUDE.md` "Scope" keeps New Caprica and the Ionian Nebula out, and the Campaign (A5).
   The memory note on the scope is updated with it.
2. **The objective is a start parameter**, built into the game and journalled by `GameStarted`, which already holds it.
   Roadmap G's options record takes it over later. `StartGameEvent` stays empty.
3. **A Kobol game doesn't change by a byte**: no Mission deck, no new randomness, no new offer, no new fact. The
   journal digests per seed prove it after each phase.
4. **The new locations are `Location` constants in areas of their own.** `isCylonLocation()` asks the areas, not the
   declaration order. The codec writes enums by name, so new constants don't shift old journals.
5. **"Hub Destroyed" is its own location, not a flag on the "Resurrection Ship".** The facts then name where a
   character really is (the log, the replay), "Heretic" can tell the two apart, and the Receive Skills step and the
   action differ. `GameView.resurrectionLocation()` keeps "the Resurrection Ship (or Hub Destroyed)" in one place.
6. **Missions are skill check types**, with their text in `SkillCheckResultFollowups` like the crises (card text in one
   place), and a `MissionCard` enum for the deck.
7. **Distance counts at once** on a mission's pass, and triggers the Objective Card's instructions as "Legendary
   Discovery" does. The final jump still waits for a jump.
8. **A mission's check reuses the existing gates** (`onCrisisCard()`, `canAffectSkillCheck`, `abilitiesNotResolved`) and
   adds a `isMission()` check where those don't reach: the Skill Card plays before and after a check, and the Quorum
   Cards in play. Phase 4 starts with an audit table of every hook in the sequence (`skill-checks.md`,
   `character-abilities.md`), each marked "off on a mission" or "stays", with the seven cards 9.9.3.1 names as the
   anchors. Card-count limits stay (9.9.3).
9. **Inside a mission's effects the current player chooses**, as on a Crisis Card that names no chooser. `choices.md`.
10. **Who enters the Rebel Basestar is `isHuman()`'s answer.** An Infiltrating Cylon Leader counts as human, as he does
    for the Crisis step (rule 6.2.3.4), and a Cylon Leader who isn't Infiltrating counts as a Cylon. `choices.md`.
11. **A second "Cylon Civil War"** (the card can come back once the discard pile is reshuffled) sets the marker again to
    its new result. Whoever is on the board stays: the wrong side can't activate its locations, and may leave with
    the usual discard. `choices.md`.
12. **"Raider Bay" with a short supply** places what is left (rule 13.4) and activates those.
13. **"Captain's Cabin" and "Datastream" may pick Treachery**, as "Consolidate Power" and "Consult the Hybrid" may draw
    it.
14. **"Destroy the Hub"'s fail returns the piloted vipers too**, their pilots to the "Hangar Deck" as at a jump
    (`ReturnVipersToReservesEvent(true)`). `choices.md`.
15. **The ship box holds the ships** (the user, 2026-12-04, placed under the Cylon locations on 2026-12-05). Under
    Earth, Demetrius lies under the Cylon locations. Once the Rebel Basestar is in play, the box shows one of the two
    in full and the other as a button at its top left, right of the objective, floating over the shown board. A
    click swaps them. The Rebel Basestar's button shows the allegiance by the marker's face, the side's name and an
    edge colour. Either button shows who is aboard by round portraits.
16. **The swap is the viewer's**, kept per game in the browser, Demetrius by default. The table never swaps by itself,
    since a board that changed under someone's pointer would misdirect a click. The button lights instead when the
    hidden board holds a target.
17. **The decks are a dialog, for every objective** (the user, 2026-12-04 and 2026-12-05). The deck rack leaves the
    board. The button is a deck of cards with nothing else on it. The dialog shows each deck's back at the art's
    resolution and the top of its discard pile large enough to read, both with their counts. The Mission deck is
    among them under Earth. The button has one place for every objective, at the top of the objective's column,
    above the objective (the user, 2026-12-05).
18. **The Cylon locations' place depends on the objective** (the user, 2026-12-05). Under Earth they lie at the top
    with the ship box under them. Under any other objective they are centred on the Cylon Fleet board's basestar.
    They become an overlay with a layout of its own, as the Cylon Locations overlay is a piece of its own on the
    table, so the board's layout is per objective (`layoutFor`).
19. **No "Active Mission" space on the table** (the user, 2026-12-05). The Bridge carries the mission's outcome as a
    plate, "mission completed" or "mission failed", like the Engine Room's "activated", until the jump removes the
    card. Hovering it after a completed mission shows the card. The space stays in `core`, since the card lies there
    for rule 12.1.1 step 3. Only its drawing goes, and `Missions` keeps the outcome for the plate.
20. **Demetrius is rebuilt from the render** (the user, 2026-12-05), without the "Active Mission" space. The rest
    are my picks: the frame stays (the Rebel Basestar has the same one), and the ship is centred in it now that
    nothing lies on its right. The plate is two lines, since one would be wider than the card. The failed plate is
    in the Cylons' red, the completed one in the table's amber.
21. **The Cylon reserves move with the Cylon locations** (the user, 2026-12-05). Under any objective but Earth they
    lie above the Cylon locations at their right end, in the band the rack leaves. Under Earth that band holds the
    Cylon locations, so the reserves stay on the Cylon Fleet board. Their frame is drawn instead of printed, so
    that it can lie in either place.

## Phases

Each phase ends green (`./gradlew build`, the Kobol digests unchanged, e2e where it touches the table, the fuzzer
where it touches the rules), and fixes the lines of `CLAUDE.md` and the `agents/` topic files it makes wrong.

### Phase 1: the objective as a start parameter

- Before any change: the fuzzer's journal digests (`-Pdigests`), and the Kobol baseline from `master`.
- `ObjectiveCard.EARTH` with both distances, `GameEngine.start(..., objective)`, `finalJumpDistance()` in the jump and
  in `Endings`, the Earth setup step (only the Mission deck, which phase 4 fills; an empty deck until then).
- Backend: the migration, `Room.objective`, the room command, the start, the rematch and the sandbox's objective.
- Frontend: the picker sends and shows the room's objective. Earth stays disabled with its sticker until phase 8.
- Tests: the lobby keeps the objective through a rematch, and an Earth game starts and journals `EARTH`.

### Phase 2: Hub Destroyed

- `HUB_DESTROYED`, `isCylonLocation()` by area, `GameView.resurrectionLocation()` across the 12 files,
  `CylonOverlayFlipped`, `FlipCylonOverlayEvent`, `HubDestroyedEvent`, the Receive Skills step, "Heretic", Athena,
  `choices.md`'s "Out of scope" line on D'Anna.
- The sandbox's flip. `HubDestroyedTest`.

### Phase 3: the Rebel Basestar

- `RebelBasestarBoard`, its three locations and their events, `RebelBasestarCost`, `PlaceRebelBasestarEvent`,
  `CharacterMoves.mayEnter` and `GameView.inPlay` across every move and candidate list, "Raider Bay" with Apollo, the
  projection's `rebelBasestar`.
- The sandbox's placement on either side. `RebelBasestarTest`.

### Phase 4: Demetrius and the missions

- The audit table of decision 8, first, kept in `skill-checks.md`.
- `DemetriusBoard`, its locations and events, `GameFact.CrisisDrawSkipped`, `MissionCard`, `DeckId.MISSION`,
  `Missions`, the mission facts, the 8 cards' results, the distance, the jump's step 3, the gates, the projection's
  `demetrius` and `missions`.
- The sandbox's Mission Card on top. `EarthSetupTest`, `MissionTest`, `DemetriusTest`, `EarthEndGameTest`.

### Phase 5: the fuzzer on Earth

- `-Pobjective`, the fuzz loop to 10,000 seeds per player count, the regression journals for what it finds, and a
  check of the three decisions against the answer search's limits.

### Phase 6: the board without the deck rack (every objective)

Frontend only, with no rule and no game changed, so it can go before phase 1.

- `board.jpg` with starfield where the rack and the Cylon locations were, `cylon-locations.png` cut along its
  outline with `cylon-locations.layout.json`, `slots.cylonLocations` per objective, and `layoutFor(objective)` for
  every reader of `LAYOUT`.
- The objective's column (the decks button above the objective, the card and its strips under it), the Cylon
  reserves' frame drawn above the Cylon locations with its piles and label, and the dialog with stand-in flight
  places.
- `frontend-table.md`'s lines on the rack and the layout.
- Tests: the layout test for every objective (the reserves' frame and its piles included), `BoardSvg.test.tsx`'s
  rack cases moved to the button and the dialog (counts, the face-down and empty discard piles, the sandbox's
  reveal), and the e2e steps that read a deck. The Kobol mockup is the target.

### Phase 7: the Earth table

- The art into `materials-sorted/`, the rebuilt `demetrius.png` (`mockups/earth-demetrius.png`), the layouts of the
  two ships, the Cylon locations at the top, the ship box with the swap button, the Bridge's plate and its hover,
  the Mission Card's flights, "Hub Destroyed"'s art, the turn panel's mission, the labels, the log lines, the rule
  index and the reference. The Earth mockups are the target.
- `BoardSvg.test.tsx` cases for Earth: the Cylon locations at the top and Demetrius under them, no swap button
  before "Cylon Civil War", the swap and the button's side and portraits, the button lit for a target on the hidden
  board, the Bridge's plate for each outcome and none while the check runs or after the jump, the hover's mission
  card, and the Mission deck in the dialog.

### Phase 8: open Earth, e2e and docs

- The lobby enables Earth. `lobby.spec.ts` picks it, and `playthrough.spec.ts` plays an Earth game to an ending.
- `CLAUDE.md` ("Scope", "Status"), the topic files (`jump-and-endgame.md`, `skill-checks.md`, `combat.md`,
  `cylons-and-loyalty.md`, `projections.md`, `frontend-table.md`, `testing.md`, `packages.md`), `choices.md`,
  `roadmap.md` (H.3 out, H's opening on the regression pass done for Earth), the `/roadmap` page (Earth reached), the
  home page's copy that says Kobol only, and the scope memory note.
- This file is then deleted, its decisions living on in `CLAUDE.md` and the topic files.

## Open questions

None left. The user decided the three of the first draft on 2026-12-04:

1. The Rebel Basestar's place: the swap button at the ship box's top left (decisions 15 and 16).
2. The Mission deck's place: among the other decks (decision 17).
3. The decks button's face: a deck of cards, and the dialog shows the cards in full (decision 17).

and on 2026-12-05 moved the Cylon locations per objective, took the deck rack off the board for every objective,
replaced "Active Mission" with the Bridge's plate, had Demetrius rebuilt from the render, put the decks button above
the objective, and moved the Cylon reserves above the Cylon locations outside Earth (decisions 17 to 21).

## Not in this plan

- New Caprica, the Ionian Nebula, and the BSG Campaign (A5: Earth at 13 distance, the objectives in a row).
- Roadmap G's options record and its other options. Only the objective is a start parameter here.
- Variants (A4), bots, and any change to the Kobol game. Its table changes (phase 6), its rules and journal don't.
