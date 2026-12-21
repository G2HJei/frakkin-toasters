# New Caprica objective plan (roadmap H)

Status (2026-12-21): phases 1 to 9 done. The Kobol, Earth and Ionian Nebula digests of 1,000 seeds per player count were
taken on `master` at `c1eb423b`, before it; a local copy is in `.claude/digests/master-c1eb423b/` (gitignored), and a
run at that commit makes them again. This plan brings the New Caprica
Objective Card into scope, the rules the combined rulebook prints on a blue background: the New Caprica phase from 7
distance, its board with six locations, "Detention" and the "Medical Center", the occupation forces, the Locked and
Prepared Civilian Ships, the 30 New Caprica Crisis Cards, Galactica's return to orbit, and the Admiral's order to
leave, which ends the game. The BSG Campaign (Appendix A5) stays out of scope.

## Context

- `ObjectiveCard` is `{KOBOL(4, 8, null), EARTH(4, 10, null), IONIAN_NEBULA(4, 8, 8)}` (the Sleeper Agent distance, the
  final jump distance, the Crossroads distance). Earth and the Ionian Nebula built the seams this plan uses: the
  objective as a start parameter (journaled by `GameFact.GameStarted`), setup by objective (`StartGameEventProcessor`,
  `ops.setUpEarth()`, `ops.setUpIonianNebula()`), `GameView.inPlay`, the projections' parts per objective (`earth`,
  `ionianNebula`), the table's `layoutFor(objective)`, the fuzzer's and the arena's `-Pobjective`, the fuzzer's
  `-Pdigests`, and the lobby's picker. The picker lists `NEW_CAPRICA` but keeps it disabled (`RoomPage.tsx`,
  `pickable`; `RoomPage.test.tsx` and `e2e/lobby.spec.ts` check that).
- The Ionian Nebula built the shape of a phase. `ObjectiveInstructionsEventProcessor` starts it when the distance first
  reaches its number, at a jump or away from one ("Legendary Discovery", the sandbox's `AddReachedDestinationEvent`).
  At a jump, `ResolveDestinationCardEventProcessor` leaves the reset to the phase, and "Lion's Head Nebula"'s
  `afterReset` comes after it. `SetUpIonianBattleEvent` places exactly what Galactica's return places: rule 14.5's two
  steps are rule 15.2's first two.
- The code says New Caprica is out: the javadoc of `ObjectiveCard` and `SkillCheckType`, `choices.md`'s "Out of scope"
  (the "Detention" clauses of Felix Gaeta's "Coup" and Kat's "Stim Junkie", rule 9.8.2.1), `CLAUDE.md` "Scope", roadmap
  H, the `/roadmap` page (`RoadmapPage.tsx`) and the scope memory note.
- Already in, for every objective: "Blind Jump" stops at 6 distance (`BlindJumpEventProcessor.MAX_DISTANCE`, FAQ), and
  a Cylon revealed or executed from 7 distance keeps his excess Loyalty Cards
  (`FinishSleeperAgentPhaseEventProcessor.canHandOffLoyaltyCards`, FAQ errata). The President's art
  (`assets/Title/PRESIDENT.webp`) is the Pegasus print, with the New Caprica roll. The Admiral's (`ADMIRAL.webp`) is
  the later print: a nuke at a space area, and no "jump the fleet" line.
- Where the rules land today:
  - `JumpPreparation` has no "Auto Jump" space: `IncreaseJumpPreparationEventProcessor` jumps when the token passes
    `MINUS_1`.
  - `ExecuteEventProcessor.canBeExecuted` is `isHuman()`: nothing executes a Cylon player.
  - `CharacterMoves.mayEnter` gives every location one side (`isHuman() != isCylonLocation()`), and
    `MoveEventProcessor` charges the discard when the `LocationsArea` changes.
  - `colonialOneDestroyed()` reads "Bomb on Colonial One" kept in play. `resurrectionLocation()` gives the
    "Resurrection Ship" or "Hub Destroyed". `PlaceInSetupLocationEventProcessor.startLocations` falls back to
    "Sickbay" (rule 7.4).
  - The Crisis deck is `genericDeck(CrisisCard.class, ...)`: every constant of the enum, plus the extra copies.
  - The "Brig" is read in 65 files (102 places), "Sickbay" in 32 files, the resurrection location in 26 places: the
    size of the "Detention" and "Medical Center" audit.
  - `finalJumpDistance()` is read by `JumpingTheFleetEventProcessor`, the fuzzer's `Endings` and four bot classes
    (`PositionValue`, `ActionValues`, `JumpPolicy`, `Outcomes`).
  - The Pursuit track places civilian ships (`AdvancePursuitTrackEventProcessor`, `placeCivilianShips`), and only a
    basestar activation advances it.
  - The journal's format was 67 (`V42__format_67.sql`) and the last migration `V48`; phase 1 made it 68
    (`V49__format_68.sql`).
- The art is in `materials-unsorted/`: the board (`New Caprica.webp`), its six location cards, the Objective Card, the
  30 New Caprica Crisis Cards and their back, and the Pegasus prints of the President and Admiral Title Cards. There
  is no scan of an occupation forces token: the table draws its own.

### How the blue rules were found

The combined rulebook marks New Caprica's rules with the fill `#0432ff` at about 30% opacity (the Ionian Nebula's
green is `#008f00`, Earth's orange `#ff9300`; the legend is on the rulebook's page 6). A walk of each page's drawing
operators with pdf.js listed the text drawn over a blue rectangle: on the rulebook's pages 14, 17, 18, 19, 20, 21, 23,
25, 32, 34, 35 and 38, and on the Appendix's pages 7, 8, 9, 11, 12, 14, 16 and 17. A box that covers only part of a
paragraph cuts its text, so each one was read again in the running text. A search for "Caprica", "Detention",
"Medical", "Resistance", "Occupation", "Locked", "Breeder", "Shipyard" and "evacuat" then found the rules printed
without the color (second table). The FAQ has no colors: its Pegasus section (pages 4 and 5, with "Combining Other
Expansions with New Caprica") and one ruling on page 9 were read whole.

## What New Caprica adds

### The blue rules

| Rule | What it says | Where it lands |
|---|---|---|
| A2.3.1, 12.4.3 | The Objective Card: the Sleeper Agent phase at 4 distance, the New Caprica phase at 7 or more. Once Galactica has returned and left, the End Game decides who won. | `ObjectiveCard.NEW_CAPRICA`, `ObjectiveInstructionsEventProcessor` |
| A3.6.1, A2.5.11, A2.3.11 | Setup: the 30 New Caprica Crisis Cards are shuffled and set aside, and the 4 occupation forces tokens wait for the phase. | `StartGameEventProcessor`, `ops.setUpNewCaprica()` |
| 14, 14.1 | The phase: Crisis Cards come from the New Caprica Crisis deck, humans and Cylons both move on the New Caprica board, and at "Auto Jump" Galactica returns. The humans win if the Admiral orders the final jump and what it leaves behind (humans executed, civilian ships destroyed) takes no resource to 0. | `NewCapricaPhaseEvent`, `NewCapricaBoard` |
| 14.2 | The phase's setup, in order: (1) the board beside the main one; (2) the centurions on the Boarding Party track and the Cylon ships a Destination Card placed stay, untouched until the return; (3) every human to "Resistance HQ", assault raptors in space to the Reserves, Colonial One's overlay flipped to its destroyed side; (4) every Cylon to "Occupation Authority"; (5) every civilian ship not destroyed, those in space too, in a stack on "Locked Civilian Ships"; (6) the New Caprica Crisis deck replaces the Crisis deck, which goes back to the box; (7) the fleet marker to the start. | `NewCapricaPhaseEventProcessor` |
| 14.3.1 | Preparing a ship: the top of the Locked stack goes to the bottom of the Prepared stack. | `PrepareCivilianShipEvent` |
| 14.3.2, 14.5.2, 8.7.2 | Evacuating, only after the return: the top Prepared ship goes to a space area with a viper launch icon. An evacuation icon evacuates one in the Prepare for Jump step; before the return it is ignored, and with no Prepared ship it does nothing. | `EvacuateCivilianShipEvent`, `PrepareForJumpStepEventProcessor` |
| 14.3.3, 14.6 | Once Galactica has returned, the Admiral may order it to leave, as an action: the ships in both stacks are destroyed, every human player on a New Caprica location is executed, and the game ends. | `OrderGalacticaToLeaveEvent`, `LeaveNewCapricaEvent` |
| 14.4, 14.4.1 to 14.4.5 | Until the return: effects that place, destroy or move ships in Galactica's space areas, or centurions on the Boarding Party track, are ignored; Galactica's and Pegasus' locations are neither damaged nor repaired; the Cylon ship icons and the evacuation icon are ignored; nobody moves off New Caprica; no civilian ship is placed in space. Raptors are still risked. | `GameView.galacticaAway()` and its audit |
| 14.4.6, 8.4 (bullet), 8.4.2 | A human on New Caprica may always attack the occupation forces in his location, as an action: 5 or more removes one. Discarding a "Maximum Firepower" rerolls it, and a "Strategic Planning" played on the roll adds its +2 to the reroll too. | `AttackOccupationForcesEvent` |
| 14.4.6, 8.4.3, FAQ errata | A Cylon in a location with a human and an occupation force may try to detain that human, as an action: 1 to 3 "Detention", 4 to 7 the "Medical Center", 8 nothing. | `DetainHumanEvent` |
| 14.4.7, 7.4 | A new character chosen after an execution before the return starts at "Resistance HQ". | `PlaceInSetupLocationEventProcessor.startLocations` |
| 14.5, 14.5.1 | At "Auto Jump" Galactica returns: a basestar and 4 raiders in each of the two areas above Galactica (placed as in 11.4.2), and 2 vipers launched into each area with a launch icon. From then on the Cylon ship icons count. | `GalacticaReturnsEvent` |
| 14.5.3, 8.3.3, 8.3.2 | Until the return, only New Caprica's locations. After it, a human moves between New Caprica and Galactica or Pegasus (if not destroyed), a Cylon between New Caprica and the Cylon locations, each for 1 Skill Card. Never to Colonial One. | `CharacterMoves`, `MoveEventProcessor` |
| 14.5.4 | After the return, civilian ships may be placed in space again, but never from the stacks, and the CAG places none when the Pursuit marker reaches a civilian ship space. | `AdvancePursuitTrackEventProcessor` |
| 8.5.4, A2.3.11 | In the phase the Crisis step draws from the New Caprica Crisis deck, and every effect that targets the Crisis deck targets it ("Launch Scout"). Its discards are reshuffled when it runs out. | the deck swap |
| 8.6.1, 8.6.1.1 | Until the return the Cylon ship icons are ignored, and the occupation forces icon activates the occupation forces. The heavy raiders and centurions icon doesn't activate them, and theirs moves no centurion. | `ActivateCylonShipsStepEventProcessor` |
| 8.6.1.2 | An activation (a card's icon or "Occupation Authority") moves each token one space right along the track at the board's bottom ("Occupation Authority", "Breeder's Canyon", "Shipyard"). A token activated on the "Shipyard" leaves the board and destroys the top Locked ship, else the top Prepared one, else none. With no token on the board when the activation begins, one goes on "Occupation Authority" instead. The 4 tokens are the limit. | `ActivateOccupationForcesEvent` |
| 8.7.2 | The prepare for jump icon moves the track as usual until the return; after it, the track and the jump icons aren't used. | `IncreaseJumpPreparationEventProcessor` |
| 9.8, 9.8.1 | Six locations. A "Human Action" is only for human players, a "Cylon Action" only for Cylon players. | `LocationsArea.NEW_CAPRICA`, `event/location/newcaprica/` |
| 9.8.2 | An effect that sends a character on New Caprica to the "Brig" sends him to "Detention". The Admiral and the CAG keep their titles there, and Cylon players can't be sent there. An ability that applies to the "Brig" applies to "Detention" while its character is on New Caprica. | `SendToBrigEventProcessor` and the audit |
| 9.8.2.1 | While the President is on New Caprica, a Quorum Card's effect on the "Brig" applies to "Detention". The President's Title Card: after playing a Quorum Card on New Caprica, a roll; 3 or less, "Detention". | `QuorumCardEventProcessor` |
| 9.8.2.2 | As in the "Brig", no Loyalty Card's reveal action is used in "Detention". | `RevealCylonEventProcessor` (its `inBrig`) |
| 9.8.3, 6.1.1 step 3, 7.1 step 4 | The "Medical Center" draws 1 Skill Card. Until the return, a character sent to the "Resurrection Ship" (by a reveal or an execution) goes there instead. | `GameView.resurrectionLocation()`, `ReceiveSkillsStepEventProcessor` |
| 10.3.1 | A character in "Detention" plays at most 2 Skill Cards into a check. | `PlayCardsIntoSkillCheckEventProcessor.maxCards` |
| 16.1, 16.3.1.1 | The humans may have won once the New Caprica phase is over. The Motive Cards that wait for the game's end are revealed after the ships are destroyed and the humans executed. | `EndGame` |
| A2.1.1.15, A2.1.1.17 | Boomer chosen for a character executed on New Caprica goes to "Detention", not the "Brig". "Friends in Low Places" changes the "Detention" check while Tom Zarek is on New Caprica. | `FinishExecutionEventProcessor`, `FriendsInLowPlacesEvent` |
| A2.2.6, A2.2.6.1 | The board. "Detention"'s action reads: pass the check to move to any New Caprica location. | `DetentionEvent` |
| A2.3.11.1 | A revealed Cylon can't ignore "Resistance Bombings"' execution. | the execution of Cylon players |
| A2.3.14.1, A2.3.14.2 | "Gas Cloud" at the jump that begins the phase looks at the New Caprica Crisis deck. "Lion's Head Nebula" still adds 2 after the reset (FAQ too). | `GasCloudEventProcessor`, `afterReset` |

### New Caprica rules without the blue background

| Rule | What it says | Where it lands |
|---|---|---|
| 4.4.1.2, 4.4.2.3, 4.4.3.2 | The President keeps the title in the "Brig" or "Detention"; the Admiral and the CAG keep theirs in "Detention". | `DetermineNextAdmiralEvent`, `DetermineNextCagEvent`, `BrigTitles` |
| 6.2.3.5 | An Infiltrating Leader who returns from "Detention" discards down to 3, as from the "Brig". | `ReturnToResurrectionShipEventProcessor` |
| 8.2.2, 8.3.1 | The "Medical Center" draws 1 card. It and "Detention" are hazardous. | `Location.isHazardousLocation()` |
| 10.3.3 | "Resistance HQ" and "Detention" are game board skill checks. | `SkillCheckType` |
| 13.4 | The New Caprica Crisis deck reshuffles like any deck. | `Deck` |
| A2.1.1.5, FAQ | "Coup" from "Detention": the Admiral title, then "Resistance HQ" before the return, "Command" after it, without a discard. | `CoupEventProcessor` |
| A2.1.1.8, FAQ | "Blind Jump" can't be used from 7 distance. | in already |
| A2.1.1.13, FAQ | "Stim Junkie" moves nobody out of the "Brig" or "Detention". | `EndOfActionStepEvent` |
| A2.3.3.1, A2.3.3.3, FAQ p. 9 | "Peaceful Resistance" and "Violent Protest" played from the "Brig": their player stays there. | in already; their "Sickbay" and "Brig" follow 9.8.2 on New Caprica |
| FAQ errata | An effect that sends a character on New Caprica to "Sickbay" sends him to the "Medical Center". | the audit |
| FAQ | Forced moves ("Stim Junkie", a Crisis Card's "go to Sickbay") don't move a character in the "Brig" or "Detention"; Movement abilities may be used there; "Detention"'s pass moves to any New Caprica location; nobody but the President rolls for a Quorum Card. | the audit |
| FAQ | Athena's "Resolute" may take either action of a New Caprica location. Before the return, "Resolute" and Hoshi's "Organized" reach only New Caprica's locations, and Doral's "Meticulous" ends the Infiltration, moves him to any New Caprica location, and gives another action. Romo's "Attorney" on New Caprica moves a character from "Detention" to any New Caprica location and takes all his Skill Cards. An executed Cylon Leader, or a revealed Cylon executed on New Caprica, keeps his Super Crisis Cards. | `RemoteActions`, `MeticulousEvent`, `AttorneyEventProcessor`, `ExecuteEventProcessor` |
| A5.4 | The Campaign's New Caprica. | out |

### The components (from the scans)

- **The Objective Card**: the Sleeper Agent phase at 4, the New Caprica phase at 7.
- **The board**: six locations; the occupation forces' track along its bottom ("Occupation Authority" to "Breeder's
  Canyon" to the "Shipyard", then off the board, destroying a Locked ship); the "Prepared Civilian Ships" and "Locked
  Civilian Ships" boxes; and a summary of the two actions open to everyone on it.

| Location | Human Action | Cylon Action | Also |
|---|---|---|---|
| Medical Center | none | none | hazardous; draws 1 Skill Card |
| Resistance HQ | choose a character on New Caprica (human or Cylon), then pass the check to execute him | none | check 7: Leadership, Tactics, Treachery |
| Detention | an "Action:" (no side named): pass the check to move to any New Caprica location | | hazardous; no move, at most 2 cards into a check; check 9: Politics, Tactics |
| Occupation Authority | the President may draw a Quorum Card, then may play one | activate 1 occupation force (an activation: every token moves), then place 1 there | |
| Breeder's Canyon | lose 1 of the highest resource to move the fleet marker 1 space | draw and resolve the top Crisis Card, and skip this turn's Prepare for Jump step | |
| Shipyard | prepare or evacuate a ship; after an evacuation, may move to any Galactica location | look at the top Locked ship, then put it back on top or at the bottom | |

  "Resistance HQ"'s Treachery is the tan bar beside the number, as on the "Airlock"'s card; "Detention" has the
  "Brig"'s colors.
- **The Title Cards' Pegasus prints**: the President's roll (already the art). The Admiral's adds an action: while
  Galactica is in orbit around New Caprica, jump the fleet; the humans left there are executed and the ships left
  destroyed. Its nuke line is the older "at a basestar".
- **Occupation forces**: 4 tokens (A2.5.11).
- **The 30 New Caprica Crisis Cards** (A2.3.11), in short. The checks are as read off the small scans (P Politics, L
  Leadership, T Tactics, Pi Piloting, E Engineering, partial pass after the slash, a partial pass doing nothing unless
  the row says). Phase 6 read them again, with the icons and "Contact Raptor"'s skill types, off these scans cropped
  and enlarged (no better scans are coming): "Intra-Atmos Entry" has Engineering too. "/" separates a chooser's two sections.

| Card | Chooser | Check | In short |
|---|---|---|---|
| A Cylon Ally | Admiral | none | prepare or evacuate a ship, then a roll: 5 or less, the current player to "Detention" (not offered when he isn't on New Caprica) / the Admiral discards 2 Skill Cards, the current player 3 |
| Attack on the Power Plant | President | none | −1 morale, each human draws 2 Skill Cards / −1 population, +1 morale |
| Demanded Surrender | President | none | the President sends a human on New Caprica to "Detention" / −1 morale |
| Establish Sanitation | President | none | skip this turn's Prepare for Jump step / −1 morale |
| Execution List | President | none | a roll: 5 or less, the President is executed / −1 population |
| Keeping Hera Hidden | President | none | 2 Treachery Cards shuffled into the Destiny deck / the President sends a human on New Caprica to "Detention" |
| Marine Reinforcements | Admiral | none | an occupation force destroyed, then the Admiral discards 2, the current player 3 / the Admiral sends a human on New Caprica to "Detention" |
| NCP Graduation | Admiral | none | −1 morale / −1 population |
| Arrests at Night | current player | 10 (L, T) | fail: −1 morale, the current player to "Detention" if on New Caprica / each player discards 2 Skill Cards, draws 2 Treachery |
| Brutal Treatment | current player | 9 (P, T) | fail: −1 morale, the current player to the "Medical Center" if on New Caprica / the current player sends a human on New Caprica to "Detention" |
| Contact Informant | current player | 9 (P, T) | fail: −1 morale, −1 population / −1 population |
| Held for Questioning | current player | 10 (P, L, T) | fail: −1 morale, the current player to "Detention" if on New Caprica / the current player discards 3 random Skill Cards |
| Hiding Underground | current player | 9 (L, T) | fail: −1 food / the current player sends a human on New Caprica to "Detention" |
| NCP Recruitment | current player | 8 (P, L) | fail: −1 morale / each player discards 2 Skill Cards, draws 2 Treachery |
| Playing with Emotions | current player | 7 (P, T) | fail: −1 morale / the current player discards 2 random Skill Cards, draws 2 Treachery |
| Prepare for a Fight | current player | 8 (L, T, E) | pass: an occupation force destroyed; fail: −1 morale, the current player to "Detention" if on New Caprica / the current player sends a human on New Caprica to the "Medical Center" |
| Rescue Detainees | current player | 9 (L, T) | pass: the current player may move a character from "Detention" to another New Caprica location; fail: −1 morale / a roll: 4 or less, the current player sends a human on New Caprica to "Detention" |
| Betrayed from Within | none | 9/6 (P, L) | partial: the current player discards 2 random Skill Cards, draws 2 Treachery; fail: the current player is executed |
| Centurion Ambush | none | 7 (T, Pi) | fail: −1 population, the current player to the "Medical Center" if on New Caprica |
| Contact Raptor | none | 7 (P, E) | fail: −1 morale, the current player discards 2 Skill Cards |
| Decode Cylon Maps | none | 8 (T, E) | pass: prepare or evacuate a ship; fail: −1 morale, an occupation force on "Occupation Authority" |
| Dissent Among Cylons | none | 12/7 (P, L) | pass: each human may draw 2 Skill Cards; fail: −1 morale |
| Intra-Atmos Entry | none | 15/9 (L, T, Pi, E) | pass: prepare or evacuate a ship, then +1 on the jump track; fail: −1 fuel, then Galactica damaged if it is in orbit |
| Labor Union Strike | none | 13/10 (P, T) | pass: +1 morale; fail: −1 food, the current player to "Detention" if on New Caprica |
| Meet Liaison Officer (printed "Liason") | none | 10 (P, T) | fail: −1 fuel, a raptor destroyed |
| Organize the Pilots | none | 9 (P, Pi) | pass: prepare or evacuate a ship; fail: the top Locked ship destroyed, else the top Prepared one |
| Prepare the Civilians | none | 9 (P, L) | fail: −1 food, an occupation force on "Occupation Authority" |
| Recover Launch Keys | none | 10 (L, T, E) | pass: prepare or evacuate a ship; fail: −1 population, the current player to "Detention" if on New Caprica |
| Resistance Bombings | none | 12/7 (L, T, E) | pass: the Admiral may lose 1 morale to execute a revealed Cylon, or to destroy 2 occupation forces; fail: −1 morale, −1 population |
| Second Thoughts | none | 9 (P, L) | pass: the current player may move a character from "Detention" to another New Caprica location; fail: −1 morale |

- **What the cards and the board need that the engine lacks**: preparing and evacuating a ship; placing, destroying and
  activating occupation forces; destroying a ship from a stack; sending the current player ("if he is on New Caprica")
  or a chosen human on New Caprica to "Detention" or the "Medical Center"; moving a character out of "Detention"; 2
  Treachery Cards shuffled into the Destiny deck; skipping the Prepare for Jump step; damaging Galactica only "if it is
  in orbit"; executing a Cylon player. The rest is there: the resources, the jump track, discards and draws (Treachery
  among them), rolls, executions, a raptor destroyed.

## Target design

### Core

**The objective, its setup and the trigger.**

- `ObjectiveCard.NEW_CAPRICA(4, null, null, 7)`. `finalJumpDistance` becomes an `Integer`, null for New Caprica: no
  jump ends that game, the Admiral's order does (decision 4). A new `newCapricaDistance` (7; null for the others).
  The readers of `finalJumpDistance()` (above) handle null.
- `StartGameEventProcessor` calls `ops.setUpNewCaprica()` beside `setUpEarth()` (A3.6.1): the 30 New Caprica Crisis
  Cards are shuffled into `DeckId.NEW_CAPRICA_CRISIS` (appended), set aside. The 4 occupation forces need no fact: an
  objective implies them, as it implies Demetrius. Nothing of this runs for the other objectives.
- `ObjectiveInstructionsEventProcessor.newCapricaBegins(game, distanceBefore)` queues `NewCapricaPhaseEvent` when the
  distance first reaches 7 under New Caprica: at a jump's destination, through "Legendary Discovery", or through the
  sandbox's `AddReachedDestinationEvent`. At a jump, `ResolveDestinationCardEventProcessor` leaves out
  `ResetJumpPreparationEvent`, since setup step 7 resets the track, and "Lion's Head Nebula"'s `afterReset` +2 stays
  after the phase's setup (A2.3.14.2, FAQ), as for the Crossroads phase.

**The board and the phase's state.**

- `Location` gets six constants, appended (the codec writes enums by name): `MEDICAL_CENTER`, `RESISTANCE_HQ`,
  `DETENTION`, `OCCUPATION_AUTHORITY`, `BREEDERS_CANYON`, `SHIPYARD`, in a new `LocationsArea.NEW_CAPRICA`.
  `HAZARDOUS_LOCATIONS` gains the "Medical Center" and "Detention" (8.3.1). The exhaustive switches over `Location` map
  them; their locations are never damaged (`DamageTokens.of` gives none).
- `NewCapricaBoard` (`BoardsHolder.newCaprica`, `NewCapricaBoardView`, in `state/board/` like `RebelBasestarBoard`)
  holds the characters on its locations, the phase's `NewCapricaStep` (null until the phase, then `OCCUPIED`,
  `GALACTICA_IN_ORBIT`, `LEFT`), the occupation forces on each track location and in the supply (4 in all), and the
  Locked and Prepared stacks (ordered `CivilianShip`s, top first).
- `GameView.inPlay` is true for the six from `PhaseStarted` on. `GameView.galacticaAway()`: the phase began and
  Galactica hasn't returned. `GameView.onNewCaprica(player)`: his location is in `LocationsArea.NEW_CAPRICA`.
  `colonialOneDestroyed()` is also true from the phase on (setup step 3).
- A new fact area, `NewCapricaFact`, recorded by a new `NewCapricaOps`:
  - `PhaseStarted`, `CrisisDeckReplaced(removed)`, `ShipsLocked(ships)` (the stack's order, every ship named; who sees
    it is the projections' job);
  - `OccupationForcePlaced(location)`, `OccupationForceMoved(from, to)`, `OccupationForceLeft(from)` (off the track),
    `OccupationForceDestroyed(location)`;
  - `ShipPrepared(shipId)`, `LockedShipSeen(player, ship)`, `LockedShipPutBack(player, onTop)`; an evacuation and a
    stacked ship's destruction are `ShipFact.ShipMoved`, as every ship's move;
  - `GalacticaReturned`, `GalacticaLeft`.
  - The characters' moves and the resource losses use the facts there are.

**Moves.**

- `CharacterMoves.mayEnter`: a New Caprica location is open to both sides (9.8), the hazardous two only through
  effects. While Galactica is away, only New Caprica's locations (14.4.3). After the return a human may also enter
  Galactica and Pegasus (not destroyed), a Cylon the Cylon locations (14.5.3, 8.3.3). Never Colonial One, destroyed from
  setup step 3. The discard comes from `MoveEventProcessor`, New Caprica being an area of its own.

**The phase's setup** (`NewCapricaPhaseEventProcessor`, 14.2, decisions 3, 5 to 7):

1. `PhaseStarted` puts the board in play.
2. The ships in space and the centurions stay where they lie (decision 7).
3. Every human player (`isHuman()`) to "Resistance HQ", from wherever he is; assault raptors in space to the Reserves;
   Colonial One destroyed.
4. Every Cylon player to "Occupation Authority".
5. Every civilian ship not destroyed, from the pile and from space, into the Locked stack in a random order
   (`ShipsLocked`).
6. The Crisis deck's draw and discard piles leave the game, and the set-aside New Caprica deck becomes its draw pile in
   its order (`CrisisDeckReplaced`; from phase 6 on, decision 10).
7. The fleet marker to the start.

**Galactica away** (14.4, decision 8).

- `galacticaAway()` gates every effect that places, destroys, moves, launches or activates ships in Galactica's space
  areas, every centurion moved or destroyed on the Boarding Party track, every damage to and repair of Galactica's and
  Pegasus' locations, and every civilian ship placed in space (14.4.4). An effect that is only one of those isn't
  offered (the nuke, the CAG's activations, "Launch Reserves", "Command", a pilot's activation); the part of a larger
  effect is skipped ("Intra-Atmos Entry"'s damage reads "if it is in orbit"). Raptors are still risked from the
  Reserves (14.4.5).
- This is an audit like the Ionian Nebula's of the eliminated players: every processor of those kinds asks the one view
  method, with a test per kind. `cylonShipsHeld()` ("Negotiation") is the model: processors that launch or activate
  Cylon ships already ask one method.
- The Cylon ship icons do nothing (14.4.1), so no basestar advances the Pursuit track, and the Cylon Fleet board stands
  still; the occupation forces icon activates the tokens (8.6.1.1).

**"Detention", the "Medical Center" and the executions** (9.8.2, 9.8.3, decisions 16 to 23).

- One place each decides where an effect sends a character: `GameView.brigFor(player)` is "Detention" for a character
  on New Caprica, else the "Brig", but a Quorum Card's "Brig" asks where the President is instead (9.8.2.1, decision
  18); `sickbayFor(player)` is the "Medical Center" there (FAQ errata);
  `resurrectionLocation()` is the "Medical Center" while Galactica is away (9.8.3, 6.1.1, 7.1). `SendToBrigEvent`,
  `SendToSickbayEvent` and every direct send go through them: the reveal powers, "Kleptomania", "Sleeper Agent", the
  Mutiny Cards ("Peaceful Resistance", "Violent Protest", "Assume Command", "Make a Deal"), the Crisis Cards' results.
  A Cylon player is never sent to "Detention" (9.8.2).
- `GameView.imprisoned(player)` ("Brig" or "Detention") beside today's checks of `BRIG`. Each of the 65 files' reads
  picks one:
  - shared: no move (the Movement step offers none, Movement abilities stay, FAQ); forced moves leave him there (FAQ:
    "Stim Junkie", a "go to Sickbay"); no Loyalty Card reveal action (9.8.2.2); the card limit (1 in the "Brig", 2 in
    "Detention", 10.3.1); the abilities that name the "Brig", while their character is on New Caprica (9.8.2:
    "Friends in Low Places", "Stim Junkie", "Attorney", "Coup"); the President's Quorum Cards while he is on New
    Caprica (9.8.2.1: "Execute Prisoner", "Presidential Pardon");
  - the "Brig"'s alone: the titles (the Admiral and the CAG keep theirs in "Detention", so `DetermineNextAdmiralEvent`,
    `DetermineNextCagEvent` and `BrigTitles` read only the "Brig"), the Crisis Card ban (a character in "Detention"
    draws one), the "Airlock"'s −4.
- The "Medical Center": 1 Skill Card in the Receive Skills step (8.2.2, 9.8.3); no action.
- Executing a Cylon player (7.1 steps 1 and 4, decision 20): `ExecuteEvent` gets a component for the effects that may
  execute one ("Resistance HQ", "Resistance Bombings"); `canBeExecuted` stays `isHuman()` for every other effect
  (6.1.2.1). A revealed Cylon or a Leader who isn't Infiltrating discards his Skill and Mutiny Cards and moves to
  `resurrectionLocation()`. He keeps his Super Crisis Cards (FAQ), costs no morale and picks no new character.
- New characters while Galactica is away start at "Resistance HQ" (`startLocations`, 7.4, 14.4.7). Boomer, chosen for a
  character executed on New Caprica after the Sleeper Agent phase, goes to "Detention" (A2.1.1.15).
- The abilities of the FAQ: "Coup" from "Detention" (A2.1.1.5); "Attorney" on New Caprica; "Meticulous" while Galactica
  is away; "Resolute" (either action) and "Organized" (New Caprica's locations only while away, `RemoteActions`); "Stim
  Junkie" to the "Medical Center" on New Caprica and never from "Detention"; "Friends in Low Places" at "Detention"
  while Tom Zarek is on New Caprica. An Infiltrating Leader's return while away goes to the "Medical Center" (decision
  23).
- The President's roll (the Title Card, 9.8.2.1, decision 19): after a Quorum Card the President played on a New Caprica
  location resolves, `PresidentDetentionRollEvent` rolls (a new `RollSource`); 3 or less, "Detention".

**The board's actions** (`event/location/newcaprica/`, each a `LocationEvent` with `LocationActionProcessor`; "Human
Action" and "Cylon Action" by `isHuman()`, 9.8.1, decision 9).

- `ResistanceHqEvent(target)`: `SkillCheckType.RESISTANCE_HQ` (7: Leadership, Tactics, Treachery) on any other
  character on New Caprica; the pass executes him, a Cylon player as above.
- `DetentionEvent`: `SkillCheckType.DETENTION` (9: Politics, Tactics); the pass offers `MoveFromDetentionEvent(to)`, any
  New Caprica location (A2.2.6.1).
- `OccupationAuthorityEvent` (the President alone): `DrawQuorumCardEvent`, then `one(decision<QuorumCardEvent>,
  NoOpEvent)`, the "Quorum Chamber"'s pattern; the play rolls as above.
- `OccupationAuthorityCylonEvent`: activates the occupation forces (`ActivateOccupationForcesEvent`, every token,
  decision 13), then places one on "Occupation Authority".
- `BreedersCanyonEvent`: the highest resource −1 (the current player picks among tied ones, 13.2), then
  `IncreaseJumpPreparationEvent`; only while Galactica is away (decision 25).
- `BreedersCanyonCylonEvent`: draws the top Crisis Card and resolves it as "Caprica"'s card resolves
  (`ResolveCapricaCrisisCardEvent`'s path), as the turn's Crisis Card, and records `GameFact.PrepareForJumpSkipped`
  (decision 24).
- `ShipyardEvent`: prepare or evacuate (decision 15); after an evacuation, `one(MoveToGalacticaEvent, NoOpEvent)`, no
  discard.
- `ShipyardCylonEvent`: `LockedShipSeen` for him, then `PlaceLockedShipEvent(top, bottom)`, `PlaceCrisisCardsEvent`'s
  way: the ship in one of the two fields, both private, so the others don't learn where it went.
- Open to everyone on the board (8.4, 14.4.6), offered through `Actions.canTakeOtherAction`:
  - `AttackOccupationForcesEvent`, for a human where a token stands: a roll (`RollSource`), 5 or more removes one.
    After the roll the window `AfterOccupationForcesAttacked` takes a "Maximum Firepower" through
    `PlayInterruptCardEvent`, whose close rerolls; a "Strategic Planning" played on the roll stays on the new one
    (8.4.2).
  - `DetainHumanEvent(target)`, for a Cylon player who shares a location with the human and a token: a roll, 1 to 3
    "Detention", 4 to 7 the "Medical Center", 8 nothing (FAQ errata).

**Occupation forces and the stacks.**

- `ActivateOccupationForcesEvent` follows decision 12. `PlaceOccupationForceEvent(location)` takes a token from the
  supply, none when it is empty. `DestroyOccupationForceEvent` lets the player the card names pick the location when
  tokens stand in several ("Marine Reinforcements" and "Resistance Bombings" the Admiral, "Prepare for a Fight" the
  current player).
- `PrepareCivilianShipEvent` and `EvacuateCivilianShipEvent(area)`, offered together as decision 15 says.
- `DestroyStackedShipEvent`: the top Locked ship, else the top Prepared one, else nothing (8.6.1.2, "Organize the
  Pilots"). Its costs are lost through `AbstractOps.loseResource` (11.7.1.3) and shown. "Escort" doesn't apply: the
  ship isn't in space.

**The New Caprica Crisis deck** (decisions 10, 11, 14, 24, 27).

- `CrisisCard` gets the 30 constants, a group appended, with what the scans print: the chooser, the check, the Cylon
  activation icon, and two new fields, the occupation forces icon and the evacuation icon, beside the jump icon.
  `CrisisCard.NEW_CAPRICA` lists them. `DecksHolder`'s Crisis deck, today `AllCardsProvider.genericDeck` over every
  constant, leaves them out, in today's order.
- `SkillCheckType` gets the 22 checks, `RESISTANCE_HQ` and `DETENTION`. `CrisisCardFollowups` and
  `SkillCheckResultFollowups` get the effects, each card's text paraphrased in a comment, as every Crisis Card has.
- New events for what only these cards do: `SendHumanOnNewCapricaEvent(chooser, place)` (a choice of a human on New
  Caprica, nobody asked when there is none, as `ChooseCrisisTargetEventProcessor.legalTargets`),
  `MoveFromDetentionEvent` (a "may": a character there to another New Caprica location),
  `ShuffleTreacheryIntoDestinyEvent(2)`, and the stacks' and the tokens' events above.
- The deck swap at setup step 6 (`CrisisDeckReplaced`): the deck keeps its `DeckId.CRISIS`, so from then on every
  effect on the Crisis deck reaches the New Caprica deck unchanged (8.5.4): the Crisis step, "Caprica", "Human Fleet",
  "Launch Scout", "Recon", "Raptor Pilot", "Religious Visions", "Delusional Intuition", "Secret Destiny", "Armed
  Resistance", the sandbox's `PutCrisisCardOnTopEvent`, and "Breeder's Canyon". An empty deck reshuffles its discards
  (13.4), as today.
- "Gas Cloud" looks at the set-aside deck's top 3 when its jump begins the phase, and puts them back on it.
- The steps: the Activate Cylon Ships step activates the tokens for the occupation forces icon, and the Cylon ships
  only once Galactica is in orbit, before the tokens (decision 14). The Prepare for Jump step runs for a jump icon, and
  after the return for an evacuation icon (decision 27); `PrepareForJumpSkipped` ("Establish Sanitation", "Breeder's
  Canyon") skips it.

**Galactica's return** (14.5, decisions 26, 28).

- `IncreaseJumpPreparationEventProcessor`: while Galactica is away, the step past `MINUS_1` queues
  `GalacticaReturnsEvent` instead of `JumpingTheFleetEvent`. Once Galactica is in orbit the track isn't used (8.7.2):
  nothing moves it, and "FTL Control" has no action.
- `GalacticaReturnsEventProcessor` records `GalacticaReturned`, then places a basestar and 4 raiders in each area above
  Galactica and launches 2 vipers into each launch area through the code the Ionian battle uses, with "Alert Viper
  Pilot" offered as there. The ships and centurions that lay still come back as they lie.
- From then on: the moves between New Caprica and the ships for a card; new characters at their own starts; the
  "Resurrection Ship" again; no civilian ship placed by the Pursuit track (14.5.4).

**Leaving New Caprica and the end** (14.6, 16, decision 29).

- `OrderGalacticaToLeaveEvent(playerNumber)` (`action/title/`, through `TitleActions.canAct`): the Admiral's action
  while Galactica is in orbit, from anywhere.
- `LeaveNewCapricaEventProcessor` records `GalacticaLeft`; destroys every ship on New Caprica, the Locked stack from the
  top, then the Prepared one, each costing its resources; executes every human player on a New Caprica location
  without a new character; then queues `EndGameEvent`: the Personal Goals (16.2), the resource check, and the Motive
  Cards that wait for the end, now after the destruction and the executions (16.3.1.1).

**What each viewer sees.**

- `GameProjection.newCaprica` (`NewCapricaProjection`, null under the other objectives): the step (null before the
  phase); the occupation forces on each location and in the supply; the Locked and Prepared stacks' sizes and, to a
  viewer who knows one, the costs of the ship at its place (the "Shipyard"'s look); the set-aside deck's size until the
  swap.
- The decks dialog's Crisis deck shows the New Caprica back after the swap, so `DeckProjection` names the deck's kind.
- `Disclosure.CARD_COMPONENTS` names `PlaceLockedShipEvent.top` and `.bottom` private, as `PlaceCrisisCardsEvent`'s;
  `LiveUpdateProjector` maps every new fact; a destroyed stacked ship shows its costs to everyone, an evacuated one lies
  face down like any civilian ship in space.
- The legal answers' domains (`engine/answer/Domains`) learn the new answers' components: the New Caprica locations,
  the launch areas, the stacks' top.

**Bots.**

- Policies for the new decisions, reading only the projections:
  - prepare or evacuate; which launch area;
  - attack the occupation forces, the token nearest the "Shipyard" first;
  - "Resistance HQ"'s target: a revealed Cylon (to the "Medical Center" and out of the way), else the most suspected;
  - "Detention"'s check; the "Occupation Authority"'s draw and play; "Breeder's Canyon" (the highest resource against
    the return's distance); after the return, who goes back to Galactica and when;
  - a Cylon's detain, his "Shipyard" look (the costliest ship on top, to be destroyed first), his "Occupation
    Authority";
  - the Admiral's order: a human Admiral leaves when what stays behind can't cost the game and waiting costs more, a
    Cylon one as soon as it would cost the game.
- `PositionValue`, `ActionValues`, `JumpPolicy` and `Outcomes` read the objective's goal from it: 7 distance, then the
  return, then the ships and humans off New Caprica, instead of `finalJumpDistance()`.
- The arena runs New Caprica games (`-Pobjective=NEW_CAPRICA`), and `bot-report.md` gets a table for it. Until a policy
  exists, a decision falls back to its first listed answer, as today.

### Backend

- Each phase that changes the journal's format raises `FORMAT_VERSION` once (68 first), updates the lock
  (`-DupdateFormatLock=true`) and adds its migration, which raises the stored games' `format_version`
  (`V49__format_68.sql` first, as `V42__format_67.sql` did). It also runs `:backend:exportSchema`, then `npm run gen`
  in the frontend. A push to `master` deploys, so each phase is a deployable step.
- Rooms and rematches already carry the objective. The sandbox can start a New Caprica game from phase 1; the lobby
  offers it only from phase 10.
- New sandbox tools, as the existing ones: place or remove an occupation force; move a ship between the pile, the
  stacks and space; stack the set-aside deck (as `PutCrossroadsCardOnTopEvent`); bring Galactica back now.
  `AddReachedDestinationEvent` already reaches 7 distance.
- Regression journals: the fuzzer's New Caprica findings join `fuzz/`, and `RegressionJournalsTest` replays them.

### Frontend

**Lobby and art.**

- The picker enables New Caprica (`pickable`) in phase 10; `RoomPage.test.tsx` and `lobby.spec.ts` change with it.
- The art goes into `assets/`, named after the enums (`art/images.ts`), and into the assets repository
  ([assets.md](agents/assets.md)): `ObjectiveCard/NEW_CAPRICA`, `CrisisCard/<constant>` for the 30 and the New Caprica
  back, `Location/<constant>` for the six, and the board as `Board/new-caprica` (measured in `new-caprica.layout.json`).
- The occupation forces token is the board's own piece, cut from the New Caprica board's scan along its outline
  (`Token/OCCUPATION_FORCE`), as phase 9's review asked.

**The table.**

- **The Cylon locations from the start**: under New Caprica, `layoutFor('NEW_CAPRICA')` lays the Cylon locations
  overlay at the top and the Cylon reserves' frame on the Cylon Fleet board from the game's start, where Earth's layout
  puts them (`slots.cylonLocations`, `.cylonReserves` and `.cylonLocationsLabel` get a `NEW_CAPRICA` entry with
  Earth's places, and `layoutFor`'s cache keys by objective layout, not by Earth alone). Earth's ship box doesn't come:
  the room under the overlay is free starfield until the phase.
- **The board's place**: once the phase begins, the New Caprica board shows in Colonial One's place and the room the
  overlay left above it (a new `slots.newCapricaBoard`, measured in phase 9 so it clears Pegasus and the jump track).
  As phase 9's review asked, the board is composed anew, narrower: the settlement picture behind it, its title a
  section label as Pegasus' is, "Detention", the "Medical Center" and "Resistance HQ" in a row, "Occupation
  Authority", "Breeder's Canyon" and the "Shipyard" under them with the Prepared stack above the Locked one, and the
  occupation forces' empty slots under the bottom row, each location a name panel of Colonial One's size whose hover
  shows the whole card cut from the scan.
  It fades in as Colonial One goes: setup step 3 destroys Colonial One for the rest of the game, so nothing of it shows
  during the phase. Before the phase, Colonial One lies where it always does. The board's image fades out at its edges
  into the starfield (a mask, as `BoardFade` fades the starfield's edges), with no hard rectangle, the fade narrow
  enough to leave the location cards and the title box whole. Its locations work as any other (standees, hovers with
  the location's card, board answers). The occupation forces stand as tokens on their slots under their three
  locations, the track's arrows between them, and the attack and the detain stay turn panel answers; the two stacks lie on their boxes as piles of civilian ships with their counts, a hover showing
  the costs the viewer knows.
- **Galactica away**: Galactica's and Pegasus' locations are veiled as destroyed ones are, under plates ("Galactica
  away", "returns at the jump track's end"; "Pegasus away"); Galactica's space areas are dimmed; Colonial One's place is the New Caprica board's. The jump track's "Auto
  Jump" reads "Galactica returns", and after the return the track shows "in orbit" and stops.
- **The turn panel**: the New Caprica Crisis Cards as any; the attack and detain rolls with the reroll window; the
  "Shipyard"'s look; the Admiral's order as an answer that says what it leaves behind ("leaves 3 ships and 2 humans
  on New Caprica").
- **The decks dialog**: the set-aside deck until the phase, then the Crisis deck with the New Caprica back.
- **The results**: the New Caprica ending (the ships and humans left behind, the losses they cost), with its story
  lines.
- **Labels and the log**: story lines for every new fact; `labels/rules.ts` indexes the blue articles and gives the new
  inputs theirs (`ruleFor`); the reference drawer explains the phase, the board, the stacks, the occupation forces and
  the end.

A sketch of the board during the occupation, for the mockups (placeholders for the art):

```text
┌─ New Caprica ─────────────────────────────────────────────────────────────────┐
│ [Medical Center] (A)          [Resistance HQ] (B)(C)        Prepared  ▯▯ 2   │
│                                                                              │
│ [Detention] (D)      [Occupation Authority]  [Breeder's Canyon]  [Shipyard]   │
│                        ◆ ◆                      ◆                 (E)        │
│                        ◆───────────────────────►◆────────────────►◆──► ✕ ▯   │
│                                                           Locked ▯▯▯▯▯ 9     │
└──────────────────────────────────────────────────────────────────────────────┘
  (X) standee   ◆ occupation force   ▯ civilian ship, face down   ✕ a ship destroyed off the track
```

### Mockups

To make at the start of phase 9, before the table changes, from the table's images and the scans:

1. the table under New Caprica before the phase (the Cylon locations at the top, the room under them free) and during
   the occupation (the board in Colonial One's place and that room, its edges fading into the starfield);
2. after the return: the battle above Galactica, an evacuation flying from the Prepared stack to a launch area;
3. the Admiral's order in the turn panel, and the results after it;
4. an attack on the occupation forces, with its reroll window;
5. the narrow screen.

### Fuzzer and tests

- `./gradlew :core:fuzz -Pobjective=NEW_CAPRICA`, with `all` rotating the four objectives by seed; `Endings.classify`
  knows the New Caprica endings (the order to leave, a Cylon win in the phase). New Caprica runs to 10,000 seeds per
  player count with no finding but the valid "Brig" stall, through the fuzzing fix loop.
- **Kobol, Earth and the Ionian Nebula stay the same game.** Before phase 1, the digests of 1,000 seeds per player
  count are taken on `master` for each (`-Pdigests`), and compared after every phase.
- Engine tests, playing through `submit` and `choose` and restoring at every pause:
  - `NewCapricaPhaseTest` (both triggers, each setup step, the reset left to the phase, "Lion's Head Nebula", the moves
    before the return);
  - `GalacticaAwayTest` (one test per kind of ignored effect, a raptor risked);
  - `DetentionTest` (every kind of send, what it shares with the "Brig" and what it doesn't, the titles, the President's
    roll), `MedicalCenterTest`, `CylonExecutionTest`, `NewCapricaAbilitiesTest` (the FAQ's rulings);
  - `OccupationForcesTest`, `CivilianStacksTest`, `NewCapricaLocationsTest` (each action, both sides);
  - `NewCapricaCrisisCardsTest` (each section and result of the 30), `NewCapricaCrisisDeckTest` (the swap, the effects
    on the Crisis deck, "Gas Cloud", the reshuffle);
  - `GalacticaReturnTest`, `LeaveNewCapricaTest` (the order from New Caprica and from Galactica, the losses, the
    executions, the Personal Goals and the Motive Cards' timing).
- Frontend: vitest for the board's view (tokens, stacks, the veil, per viewer), its answers and the decks dialog.
- e2e: `new-caprica.spec.ts` (a sandbox at 6 distance jumps into the phase, attacks a token, brings Galactica back and
  orders the leave), `lobby.spec.ts` picking New Caprica, and `playthrough.spec.ts` playing a New Caprica game to its
  end.

## Decisions

These are the choices where the rules are silent or unclear; each goes to `choices.md` in the phase that makes it.

1. **New Caprica comes into scope.** `CLAUDE.md` "Scope" keeps the Campaign (A5) out. The scope memory note changes
   with it.
2. **Kobol, Earth and the Ionian Nebula don't change by a byte**: their Crisis deck leaves the 30 new constants out, in
   today's order, and they get no new randomness, offer or fact. The digests per seed of the three prove it after each
   phase.
3. **The phase begins once, when the distance first reaches 7**, wherever that happens. At a jump, setup step 7
   replaces the jump's reset, and "Lion's Head Nebula"'s +2 comes after it (A2.3.14.2, FAQ). Away from a jump
   ("Legendary Discovery", the sandbox), the turn goes on after the setup, on New Caprica.
4. **No jump ends a New Caprica game.** `finalJumpDistance()` is null for it; the Admiral's order or a Cylon win ends
   it.
5. **The setup's sides.** A "human player" is `isHuman()` (an unrevealed Cylon, an Infiltrating Leader). He goes to
   "Resistance HQ" from wherever he is, the "Brig" and "Sickbay" too; leaving the "Brig" settles the titles as
   `BrigTitles.afterLeaving` does. A pilot's viper goes back to the Reserves, as at a reveal. Everyone else (revealed
   Cylons, Leaders not Infiltrating) goes to "Occupation Authority". A Stranded Helo stays off the board, and arrives
   at "Resistance HQ" while Galactica is away.
6. **The Locked stack** takes every civilian ship not destroyed, from the pile and from space, in a random order
   (`Game.randomness()`, one fact naming it). Nobody knows the order. A ship's costs show when it is destroyed, and to
   whoever looks at it.
7. **What lies in space stays**, untouched until the return (14.2 step 2, 14.4): what a Destination Card placed and,
   away from a jump, everything there, vipers included, unmanned. Assault raptors go back to the Reserves (step 3).
8. **"Galactica away" is one view method**, `galacticaAway()`, and 14.4's list is an audit of every processor of those
   kinds, with a test per kind. An effect that is only what 14.4 ignores isn't offered; the part of a larger effect is
   skipped. The Cylon Fleet board and the Pursuit track stand still, as nothing but the ignored icons moves them.
9. **Both sides on New Caprica.** Its locations are open to humans and Cylons, the hazardous two only through effects.
   "Human Action" and "Cylon Action" go by `isHuman()`, so an Infiltrating Leader takes the human ones; "Resolute" may
   take either (FAQ).
10. **The Crisis deck is replaced, not doubled.** The 30 cards are `CrisisCard` constants. At setup step 6 the Crisis
    deck's draw and discard piles leave the game, and the set-aside New Caprica deck becomes the draw pile, in its
    order. Every effect on the Crisis deck then reaches the New Caprica one (8.5.4); a card kept in play stays in play.
11. **"Gas Cloud"** looks at the set-aside deck when its jump begins the phase (A2.3.14.1).
12. **An activation of the occupation forces** (8.6.1.2), by an icon, "Occupation Authority" or a card: with no token
    on the board when it begins, one goes on "Occupation Authority" and nothing moves (the supply holds all 4 then).
    Otherwise every token moves one step: the tokens on the "Shipyard" leave first, each destroying a ship, then those
    on "Breeder's Canyon" step to the "Shipyard", and those on "Occupation Authority" to "Breeder's Canyon". A board
    that the moves leave empty gets no new token. The tokens are alike, so nothing is chosen.
13. **"Activate 1 occupation force"** ("Occupation Authority"'s Cylon action) is an activation as in decision 12, which
    moves every token (8.6.1.2: "each time they are activated, each token is moved"), or places one when none is on
    the board. Then the action places one more there, from the supply (none when it is empty), so an activation that
    began with an empty board leaves 2 on "Occupation Authority".
14. **The occupation forces icon still counts after the return**: 14.5.1 lifts the ban on the ships' icons and says
    nothing of it. The ships activate first, then the tokens.
15. **"Prepare or evacuate"** offers only what can happen: preparing needs a Locked ship, evacuating needs Galactica in
    orbit and a Prepared ship, and with neither it does nothing. The current player picks the launch area (14.5.2),
    the acting player at the "Shipyard". The "Shipyard"'s move after an evacuation costs no card, and goes to a
    Galactica location that isn't hazardous.
16. **One place each decides where a character goes**: "Brig" to "Detention" and "Sickbay" to the "Medical Center" for
    a character on New Caprica (9.8.2, FAQ errata), the "Resurrection Ship" to the "Medical Center" while Galactica is
    away (9.8.3, 6.1.1, 7.1). Every send goes through them. A Cylon player sent to "Detention" stays where he is.
17. **What "Detention" shares with the "Brig"**: no move (Movement abilities allowed, FAQ), no forced move out of it
    (FAQ), no Loyalty Card reveal action (9.8.2.2), and the abilities that name the "Brig" while their character is on
    New Caprica (9.8.2).
    **What it doesn't**: the titles (kept), the Crisis Card ban (its card prints none), the 1 card limit (its own is 2),
    and the "Airlock"'s −4 (a location's rule, not an ability).
18. **9.8.2.1 as printed**: while the President is on New Caprica, a Quorum Card's "Brig" is "Detention", wherever its
    target is: after the return, a target on Galactica goes to "Detention" too. A President off New Caprica sends to
    the "Brig", whoever the target is.
19. **The President's roll** comes after the Quorum Card resolves, only for a card the President played while on New
    Caprica (FAQ: nobody else rolls). It is a die roll, open to the roll interrupts.
20. **A Cylon player is executed only by an effect that names one**: "Resistance HQ"'s target and "Resistance
    Bombings" (A2.3.11.1). It follows 7.1 steps 1 and 4: Skill and Mutiny Cards discarded, the resurrection location
    (the "Medical Center" while Galactica is away), Super Crisis Cards kept (FAQ), no morale, no new character.
21. **"Resistance HQ"'s target** is any other character on New Caprica.
22. **New characters while Galactica is away start at "Resistance HQ"** (7.4, 14.4.7), whatever their sheet says:
    Apollo starts there without a viper. Boomer chosen for a character executed on New Caprica goes to "Detention"
    (A2.1.1.15).
23. **An Infiltrating Leader's return while Galactica is away** goes to the "Medical Center", 9.8.3's place for the
    "Resurrection Ship", with the discard down to 3 from "Detention" (6.2.3.5). "Meticulous" sends him to any New
    Caprica location instead (FAQ).
24. **"Breeder's Canyon"'s Cylon draw** resolves as "Caprica"'s card does (the Cylon ignores what targets him,
    6.1.2.1). It is the turn's Crisis Card, so the Activate Cylon Ships step activates its icons, in a Cylon's turn
    too; its Prepare for Jump step is skipped, as the location says.
25. **"Breeder's Canyon"'s human action** is offered only while Galactica is away. Among tied highest resources, the
    current player picks (13.2).
26. **The jump track isn't used after the return** (8.7.2): nothing moves it, no jump comes from it, a jump icon does
    nothing, and "FTL Control" has no action.
27. **Evacuation icons**: after the return, one ship per icon in the Prepare for Jump step, which then also runs for an
    evacuation icon alone.
28. **Galactica's return** places what the Ionian battle places, through the same code. `SetUpIonianBattleEvent` keeps
    its name, so no stored journal changes.
29. **The Admiral's order** may come from anywhere, "Detention" and New Caprica included; he is then executed with the
    others. Ships first (the Locked stack from the top, then the Prepared one), then every human on a New Caprica
    location, clockwise from the current player: the execution's steps without a new character (a human costs 1
    morale, an unrevealed Cylon reveals, an Infiltration ends). Then the End Game: Personal Goals, the resource check,
    the Motive Cards (16.3.1.1).
30. **The cards' targets**: "a human player on New Caprica" is an `isHuman()` player on a New Caprica location; with
    none, nobody is asked. "If the current player is on New Caprica" reads his location as the effect resolves. "A
    Cylon Ally"'s first section isn't offered when he isn't there (its card).
31. **"Each player" on these cards** follows the Crisis Cards' `eachHuman`, as every "each player" there does.
32. **"Resistance Bombings"' pass**: the Admiral picks between 1 morale for the execution of a revealed Cylon (any,
    wherever he is), the destruction of 2 occupation forces, and neither.
33. **Hidden information**: the stacks lie face down, their sizes public. The "Shipyard"'s look shows the top ship to
    the Cylon alone, a destroyed ship's costs show to everyone, and an evacuated ship lies face down in space like any
    civilian ship.
34. **The Admiral's art stays today's print**, whose nuke is the one the code follows (11.6.1). The order is rule 14.6's
    action, which the turn panel and the reference name. The Pegasus print isn't used.

## Phases

Each phase ends green: `./gradlew build`, the Kobol, Earth and Ionian Nebula digests unchanged, e2e where it touches
the table, the fuzzer where it touches the rules. Each fixes the lines of `CLAUDE.md` and the `agents/` topic files it
makes wrong, and updates `roadmap.md`.

### Phase 1: the objective

- Before any change: the Kobol, Earth and Ionian Nebula digests from `master`.
- `ObjectiveCard.NEW_CAPRICA` with its New Caprica distance, and `setUpNewCaprica()` (empty for now). Until phase 7 a
  New Caprica game keeps Kobol's final jump at 8, so it plays Kobol's rules and ends.
- Backend: the format (68, the lock, `V49__format_68.sql`, the schema). The sandbox can start one; the lobby refuses
  it (`Lobby.objective`, and `RoomPage`'s `NOT_OPEN` keeps its tile disabled).
- Tests: a New Caprica game starts, journals `NEW_CAPRICA` and ends at its final jump.
- Docs:
  - `CLAUDE.md` "Scope": New Caprica is being built by this plan, and no agent removes its parts; the Campaign stays
    out;
  - the javadoc of `ObjectiveCard` and `SkillCheckType`;
  - a new topic file, `agents/new-caprica.md`, in `CLAUDE.md`'s table;
  - `roadmap.md` (H started), and the scope memory note.

### Phase 2: the phase, its board and its moves

- The six `Location`s, `LocationsArea.NEW_CAPRICA`, the hazardous two, `NewCapricaBoard`, `inPlay`; the exhaustive
  switches, with the locations' actions to come in phase 5.
- `NewCapricaFact`, `NewCapricaOps`, the trigger, the setup's steps but the sixth (the Crisis deck stays until phase 6),
  the Locked stack, Colonial One destroyed, `galacticaAway()`, the moves.
- The projections (the step, the board, the stacks' sizes), `LiveUpdateProjector`, the sandbox's stack tools.
- Tests: `NewCapricaPhaseTest`.
- Docs: `agents/new-caprica.md`, `agents/jump-and-endgame.md` (the phase in the jump), `agents/turn-loop.md`,
  `agents/packages.md`, `agents/projections.md`.

### Phase 3: Galactica away

- The audit of 14.4's list, and the offers withdrawn.
- Tests: `GalacticaAwayTest`.
- Docs: `agents/combat.md`, `agents/actions.md`.

### Phase 4: "Detention", the "Medical Center" and the executions

- `brigFor`, `sickbayFor`, `resurrectionLocation()`, and every send through them; `isImprisoned()` and the audit of
  the "Brig"'s readers, the titles among them; the card limit, the reveal, the "Medical Center"'s draw.
- The execution of Cylon players; the start locations; Boomer; the FAQ's abilities; the Infiltrating Leader's return;
  the Quorum Cards with the President on New Caprica, and the President's roll.
- Tests: `DetentionTest`, `MedicalCenterTest`, `CylonExecutionTest`, `NewCapricaAbilitiesTest`.
- Docs: `agents/cylons-and-loyalty.md`, `agents/character-abilities.md`, `agents/quorum-and-mutiny-cards.md`,
  `agents/skill-checks.md`, `agents/jump-and-endgame.md` (the titles).

### Phase 5: occupation forces, the stacks and the board's actions

- The tokens and their events; the stacks and their events (evacuation built, and reachable from phase 7).
- The six locations' actions, with `SkillCheckType.RESISTANCE_HQ` and `DETENTION`; the attack and the detain, with
  their `RollSource`s and the "Maximum Firepower" reroll.
- The projections (the tokens, the known ships), `Disclosure`, the answers' domains, the sandbox's token tools.
- Tests: `OccupationForcesTest`, `CivilianStacksTest`, `NewCapricaLocationsTest`.
- Docs: `agents/new-caprica.md`, `agents/interrupts.md`.

### Phase 6: the New Caprica Crisis deck

- The 30 constants with their checks and icons, read off the scans (cropped and enlarged where small, "Contact Raptor"'s
  skill types among them); their effects in the followup builders; the new
  events; setup step 6; "Gas Cloud"; the steps (the occupation forces icon, the skipped Prepare for Jump step).
- Tests: `NewCapricaCrisisCardsTest`, `NewCapricaCrisisDeckTest`.
- Docs: `agents/crisis-cards.md`, `agents/turn-loop.md`.

### Phase 7: Galactica's return and the end

- The return; the moves after it; the evacuation icon; the Pursuit track's civilian ships; the jump track's end and
  "FTL Control".
- The Admiral's order and `LeaveNewCapricaEvent`; `finalJumpDistance()` null, with its readers safe (the bots' goal
  comes in phase 8).
- Tests: `GalacticaReturnTest`, `LeaveNewCapricaTest`.
- Docs: `agents/jump-and-endgame.md`, `agents/new-caprica.md`.

### Phase 8: the fuzzer and the bots

- `-Pobjective=NEW_CAPRICA` and `all` over four; `Endings`; 10,000 seeds per player count through the fix loop; the
  findings' journals into `fuzz/`.
- The bots' policies and the objective's goal; the arena runs New Caprica games, and `bot-report.md` is rewritten.
- Docs: `agents/testing.md`, `agents/bots.md`.

### Phase 9: the table

- The mockups first, for the user's review, then the changes asked for.
- The art sorted into `assets/` and committed in the assets repository, not pushed; the occupation forces token cut
  from the scan.
- The Cylon locations at Earth's places from the start; the board in Colonial One's place with its edges fading;
  Galactica away, the jump track's words, the turn panel, the decks dialog, the results, the labels, the log, the
  rules index and the reference.
- Tests: vitest for each; e2e `new-caprica.spec.ts`.
- Docs: `agents/frontend-table.md`, `agents/frontend.md`.

### Phase 10: open New Caprica, e2e and docs

- The lobby enables it: `Lobby.objective`'s refusal and `RoomPage`'s `NOT_OPEN` go. `lobby.spec.ts` picks it, and
  `playthrough.spec.ts` plays a New Caprica game to its end.
- `CLAUDE.md` ("Scope" without the "being built" note, "Status"), the topic files, `choices.md` (a "New Caprica"
  section; "Out of scope" keeps only the Campaign), and `roadmap.md` (H out, its chart going from G to the Campaign).
- The `/roadmap` page (New Caprica reached), the home page's copy on the objectives, and the scope memory note.
- You push the assets repository's commit from phase 9 before this phase reaches `master` (agents commit there and
  don't push): the deployed site takes its art from GitHub Pages, local runs from the mirror. After the deploy, a
  sandbox New Caprica game brought to 7 distance shows the board, its location cards and the new Crisis Cards.
- This file is then deleted, its decisions living on in `CLAUDE.md`, the topic files and `choices.md`.

## Open questions

None. The eight were answered on 2026-12-20:

1. "Activate 1 occupation force" is an activation, which moves every token; a new one is placed only when none is on
   the board as the activation begins, not when the moves empty it (decisions 12 and 13).
2. The occupation forces icon still counts after the return (decision 14).
3. "Breeder's Canyon"'s Cylon draw activates its card's icons in the Cylon's turn, and its Prepare for Jump step is
   skipped (decision 24).
4. The Cylon locations lie where Earth puts them from the game's start; the New Caprica board takes Colonial One's
   place and the room they left, shows once the phase begins, and fades out at its edges (Frontend, "The table").
5. The table draws the occupation forces token (Frontend, "Lobby and art").
6. The Admiral's art stays today's print (decision 34).
7. Phase 6 reads "Contact Raptor"'s skill types and the cards' icons off these scans.
8. 9.8.2.1 as printed: a Quorum Card played by a President on New Caprica sends a target on Galactica to "Detention"
   too (decision 18).

## Not in this plan

- The BSG Campaign (A5), with its New Caprica notes (A5.4).
- The variants (roadmap G).
- Bots that plan for the phase beyond first policies (roadmap J's search).
- Any change to the Kobol, Earth or Ionian Nebula rules and journals.
- The fan-made material in `materials-unsorted/`.
