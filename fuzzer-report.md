# Fuzzer report

Random games played by `./gradlew :core:fuzz`. The block between the markers is rewritten by every run;
"Fixes" and "Questions" are written by hand.

<!-- fuzz:begin -->

## Last run

2026-12-21 07:27, `19d97abe` (31 changed files), seeds 1-10000, 3-7 players, New Caprica, 24m 40s.

| Players | Games | Finished | Failed | Humans won | Cylons won | Rounds (median / max) |
|---|---|---|---|---|---|---|
| 3 | 10000 | 9672 | 328 | 0 | 9672 | 9 / 50 |
| 4 | 10000 | 9975 | 25 | 0 | 9975 | 7 / 50 |
| 5 | 10000 | 9998 | 2 | 0 | 9998 | 5 / 49 |
| 6 | 10000 | 10000 | 0 | 0 | 10000 | 4 / 35 |
| 7 | 10000 | 10000 | 0 | 0 | 10000 | 3 / 43 |
| All | 50000 | 49645 | 355 | 0 | 49645 | 5 / 50 |

### Endings

| Ending | 3 | 4 | 5 | 6 | 7 |
|---|---|---|---|---|---|
| Fuel at 0 | 1027 | 981 | 1117 | 1127 | 1185 |
| Food at 0 | 489 | 515 | 446 | 416 | 402 |
| Morale at 0 | 4434 | 4299 | 4183 | 4287 | 4264 |
| Population at 0 | 2195 | 2413 | 2511 | 2548 | 2555 |
| 6 damaged Galactica locations | 699 | 835 | 808 | 698 | 672 |
| Centurions at the end of the Boarding Party track | 822 | 930 | 927 | 922 | 920 |
| No character left to choose | 0 | 0 | 0 | 0 | 0 |
| Kobol, the humans win | 0 | 0 | 0 | 0 | 0 |
| Kobol, a resource at 0 after the Personal Goals | 0 | 0 | 0 | 0 | 0 |
| Earth, the humans win | 0 | 0 | 0 | 0 | 0 |
| Earth, a resource at 0 after the Personal Goals | 0 | 0 | 0 | 0 | 0 |
| Ionian Nebula, the humans win | 0 | 0 | 0 | 0 | 0 |
| Ionian Nebula, a resource at 0 after the Personal Goals | 0 | 0 | 0 | 0 | 0 |
| New Caprica, the humans win | 0 | 0 | 0 | 0 | 0 |
| New Caprica, a resource at 0 after the Personal Goals | 6 | 2 | 6 | 2 | 2 |
| No human left after the Trial | 0 | 0 | 0 | 0 | 0 |

### Findings

| ID | Kind | What | Games | Example | Status |
|---|---|---|---|---|---|
| F-e700fd | NO_END | No ending after 50 rounds | 355 | 3p seed 32 | question |

- **F-e700fd**: `./gradlew :core:fuzz -Pplayers=3 -Pseed=32 -Pobjective=NEW_CAPRICA`, trace `core/build/fuzz/F-e700fd-3p-32-new_caprica.txt`. Turn 153, `RECEIVE_SKILLS`, player 2 asked for `DrawSkillCardsEvent [DRAW_EXACTLY_5]`.

### Watch

- 3 players: the humans never won in 10000 games.
- 4 players: the humans never won in 10000 games.
- 5 players: the humans never won in 10000 games.
- 6 players: the humans never won in 10000 games.
- 7 players: the humans never won in 10000 games.
- No "No character left to choose" ending in 50000 games.

<details><summary>Event types that never ran (74)</summary>

`AllyTargetEvent`, `ArrangeCivilianShipsEvent`, `AttackOnTheColonyPassEvent`, `BridgeEvent`, `CaptainsCabinEvent`, `ChooseAllyDrawerEvent`, `ChooseCrossroadsResultEvent`, `ChooseTrialEliminationEvent`, `CollateralDamageEvent`, `ConsiderQuorumCardsEvent`, `CrossroadsPhaseEvent`, `CrossroadsTargetEvent`, `DamageChosenBasestarEvent`, `DatastreamEvent`, `DatastreamPickEvent`, `DealCrossroadsCardsEvent`, `DealStartingAlliesEvent`, `DestroyBasestarEvent`, `DestroyShipsInAreaEvent`, `DiscardQuorumCardsEvent`, `DiscardRandomTraumaEvent`, `DiscardTraumaEvent`, `DrawAllyEvent`, `DrawStartingTraumaEvent`, `DrawTraumaEvent`, `EliminatePlayerEvent`, `EncounterAllyEvent`, `EndCrossroadsPhaseEvent`, `FinishTrialEvent`, `FirstRerollEvent`, `FlipCylonOverlayEvent`, `HubDestroyedDrawEvent`, `HubDestroyedEvent`, `HybridTankEvent`, `MissionResolvedEvent`, `MoveAnywhereEvent`, `MoveToGalacticaEvent`, `NeedsOfThePeoplePassEvent`, `OfferAllyEncounterEvent`, `OfferMoveAnywhereEvent`, `OfferTraumaDiscardEvent`, `PlaceMissionCardsEvent`, `PlaceRebelBasestarEvent`, `PlaceTraumaOnAllyEvent`, `PlayCrossroadsTokenEvent`, `PushCenturionsBackEvent`, `RaiderBayEvent`, `ReceiveSkillCardsEvent`, `RemoveAlliesEvent`, `RemoveChosenAllyEvent`, `RemoveMissionCardEvent`, `ReorderTopCrisisCardsEvent`, `RepairDamagedVipersEvent`, `RepairLocationsEvent`, `ReplaceAllyEvent`, `RescueHeraPassEvent`, `ResolveAllyRollEvent`, `ReturnCivilianShipEvent`, `ReturnDestroyedViperEvent`, `RevealCrossroadsCardEvent`, `ScanRaidersEvent`, `SetUpIonianBattleEvent`, `SetUpTraumaAndAlliesEvent`, `ShuffleNotACylonInEvent`, `TacticalPlotEvent`, `TakeDestinyCardsEvent`, `TakeLocationTraumaEvent`, `TakeQuorumCardEvent`, `TheRedStripesFailEvent`, `TheRedStripesPassEvent`, `TraumaDisasterEvent`, `TrialEvent`, `TurnMissionFaceDownEvent`, `UnmannedVipersStrikeEvent`

</details>

### History

| Run | Commit | Games | Failed | Open findings |
|---|---|---|---|---|
| 2026-12-21 07:27 | `19d97abe` | 50000 | 355 | 0 |
| 2026-12-21 07:00 | `19d97abe` | 50000 | 355 | 1 |
| 2026-12-21 06:55 | `19d97abe` | 5000 | 1 | 1 |
| 2026-12-21 06:52 | `19d97abe` | 5000 | 30 | 1 |
| 2026-12-21 06:52 | `19d97abe` | 100 | 0 | 0 |
| 2026-12-20 23:44 | `6a24c4c7` | 5000 | 0 | 0 |
| 2026-12-20 23:42 | `6a24c4c7` | 5000 | 35 | 0 |
| 2026-12-20 23:40 | `6a24c4c7` | 5000 | 37 | 0 |
| 2026-12-17 07:34 | `7d7f1e10` | 37500 | 155 | 0 |
| 2026-12-12 23:47 | `a559f953` | 50000 | 6 | 0 |
| 2026-12-12 23:25 | `a559f953` | 50000 | 18 | 4 |
| 2026-12-05 14:02 | `81220e1` | 50000 | 356 | 0 |
| 2026-12-05 13:35 | `81220e1` | 50000 | 359 | 2 |
| 2026-12-02 09:28 | `015c644` | 500 | 3 | 0 |
| 2026-11-22 18:28 | `78a0421` | 50000 | 332 | 0 |
| 2026-11-22 18:07 | `78a0421` | 50000 | 334 | 4 |
| 2026-11-22 17:56 | `78a0421` | 5000 | 28 | 1 |
| 2026-11-22 17:56 | `78a0421` | 100 | 0 | 1 |

<!-- fuzz:end -->

## Fixes

Milestone B (`roadmap.md`): the fuzzer answers from the game's `LegalAnswers`, and a probe or a mutation the
game takes outside them is a `HINT_MISSING`.

- **F-9dd6f5** (HINT_MISSING): a draw that names a color at 0 draws nothing of it, so `covers` compares the counts per
  color without the zeros (`LegalAnswersTest`).
- **F-5945fa** (NO_ANSWER): a pick took at most 20 elements, and "Command Authority" left a hand of more than 30 cards
  to discard down from. A pick takes every element now (`LegalAnswersTest.aDiscardOfMoreThanTwentyCardsIsAPickToo`).
- **F-3bdf77** (CRASH): the result of a viper's attack is queued before the roll, and "Hotshot"'s discard of a
  Treachery card drew a second Mutiny Card that sent the pilot to the "Brig": the result now misses when its fighter or
  its target is gone (`AttackCylonShipResultEventProcessorTest`).
- **F-c3d2d0** (CRASH): "Assume Command"'s discard of a "Bait" drew a second Mutiny Card that sent its player to the
  "Brig" before `MakeAdmiralEvent` ran: the event now gives the title only to a character who can hold it when it runs
  (`MakeAdmiralEventProcessorTest`).

The Earth objective (`-Pobjective=EARTH`), 10,000 seeds per player count:

- **F-4b8367** (NO_ANSWER) and **F-bc4586** (FUZZER): the search had no pick of Crisis Cards for "Hybrid Tank"'s new
  order of the top 5. `Pick.CrisisCardPick` is one, ordered like the Quorum reorder
  (`LegalAnswersTest.hybridTankPutsTheTopFiveCrisisCardsInOrder`, journal `fuzz-4p-135-earth.json`).
- **F-281170** (NO_ANSWER): "Resolute" offered "Raider Bay" to an Athena whose only payment was the miracle token the
  ability itself spends. A remote action asked before the spend counts it, for "Organized" too
  (`ResoluteEventProcessorTest`, `OrganizedEventProcessorTest`).
- **F-ad8366** (DEAD_OPTION): a fail lost morale and then sent Dualla to "Sickbay"; the morale loss made "Emotionally
  Fragile" reveal her first, and the send moved the revealed Cylon to "Sickbay", where "State of Emergency" offered her
  a move she had no destination for. `SendToSickbayEvent` ignores a revealed Cylon when it runs, as `SendToBrigEvent`
  does (`SendToSickbayEventProcessorTest`). A Kobol game can reach it too.

The Ionian Nebula (`-Pobjective=IONIAN_NEBULA`), 10,000 seeds per player count:

- **F-fdd82f** (CRASH, in a run while phase 5 was built): an ally's move of a player anywhere left a pilot's viper
  in space with him aboard, and he stood on two boards. The move lands his ship first, as a move to a location does
  (`MoveAnywhereEventProcessorTest`).
- **F-99e67e**, **F-4b30a1**, **F-e29ceb** and **F-8d5876** (CRASH): a jump in the middle of an effect began the
  Crossroads phase there, and the Trial eliminated a player whose events the rest of the effect still held: a Mutiny
  Card's draw, "Executive Order"'s second action, an ally's draw, and Dualla's "Emotionally Fragile" for the morale
  her own elimination cost. A queued event of a player eliminated since does nothing (`EventProcessor.prepareQueued`),
  and `AbilityTriggers` offers no ability of his (`EliminationTest`; journals `fuzz-4p-9045-ionian_nebula.json`,
  `fuzz-3p-4178-ionian_nebula.json`, `fuzz-4p-2748-ionian_nebula.json`, `fuzz-3p-2115-ionian_nebula.json`).

New Caprica (`-Pobjective=NEW_CAPRICA`, `new-caprica-plan.md` phase 8), 10,000 seeds per player count:

- **F-cdb028** (CRASH): the Admiral's order to leave executed every human on New Caprica, and a hidden Cylon
  President revealed by the last execution had nobody to hand the title to. It stays vacant then, as the Admiral's and
  the CAG's do (`DetermineNextPresidentEventProcessorTest`, `LeaveNewCapricaTest`; journal
  `fuzz-3p-297-new_caprica.json`).
- **F-ad8366** (DEAD_OPTION, a new cause behind the old ID, 2 games): Leoben's "Clouded" left him no destination
  while Galactica was away and the other characters stood on New Caprica's other open locations, yet the Movement step
  offered him the move. It is offered only with a destination now (`MoveEventProcessor.hasDestination`,
  `NewCapricaAbilitiesTest`).

## Questions

- **F-e700fd** (NO_END): answered 2026-11-22, every human in the "Brig" is a valid state: nobody there draws a Crisis
  Card. Of the 329 NO_END games at 10,000 seeds per player count, 278 were that, and 51 (48 with 3 players, 3 with 4) a
  game where a human gets out of the "Brig" now and then: each ended on its own in 51 to 82 rounds with a cap of 300.
  The Earth run of 2026-12-05 has it in 356 of 50,000 games, the same stall at Kobol's rate. The Ionian Nebula run of
  2026-12-12 has it in 6 of 50,000 games, all with 3 players. The New Caprica run of 2026-12-21 has it in 355 games (328
  with 3 players, 25 with 4, 2 with 5), and none is the stall: with a cap of 300 rounds every one of the 30,000
  games with 3 to 5 players ended, the longest in 138 rounds.
