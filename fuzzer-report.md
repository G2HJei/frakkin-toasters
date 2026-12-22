# Fuzzer report

Games played by `./gradlew :core:fuzz`: at every pause every answer is tried on a copy of the game, then a
bot answers. The block between the markers is rewritten by every run; "Fixes" and "Questions" are written by
hand. The runs up to 2026-12-21 answered at random.

<!-- fuzz:begin -->

## Last run

2026-12-22 15:44, `b542e6e7` (131 changed files), seeds 1-40, 3-7 players, the four objectives by turns, 2m 48s.

| Players | Games | Finished | Failed | Humans won | Cylons won | Rounds (median / max) |
|---|---|---|---|---|---|---|
| 3 | 40 | 40 | 0 | 3 | 37 | 11 / 22 |
| 4 | 40 | 40 | 0 | 10 | 30 | 8 / 16 |
| 5 | 40 | 40 | 0 | 6 | 34 | 6 / 11 |
| 6 | 40 | 40 | 0 | 1 | 39 | 5 / 9 |
| 7 | 40 | 40 | 0 | 2 | 38 | 4 / 9 |
| All | 200 | 200 | 0 | 22 | 178 | 6 / 22 |

1198389 answers tried on copies at 106278 pauses (a finding there stops no game); at 6827 of them a pick had more than 32 ways, and a sample of those was tried.

### Endings

| Ending | 3 | 4 | 5 | 6 | 7 |
|---|---|---|---|---|---|
| Fuel at 0 | 7 | 4 | 6 | 5 | 4 |
| Food at 0 | 0 | 0 | 1 | 1 | 0 |
| Morale at 0 | 9 | 6 | 4 | 8 | 4 |
| Population at 0 | 3 | 11 | 11 | 10 | 15 |
| 6 damaged Galactica locations | 6 | 2 | 2 | 4 | 6 |
| Centurions at the end of the Boarding Party track | 5 | 1 | 1 | 2 | 0 |
| No character left to choose | 0 | 0 | 1 | 2 | 2 |
| Kobol, the humans win | 2 | 3 | 3 | 0 | 1 |
| Kobol, a resource at 0 after the Personal Goals | 2 | 0 | 2 | 4 | 3 |
| Earth, the humans win | 0 | 1 | 0 | 1 | 1 |
| Earth, a resource at 0 after the Personal Goals | 1 | 2 | 2 | 1 | 0 |
| Ionian Nebula, the humans win | 0 | 2 | 2 | 0 | 0 |
| Ionian Nebula, a resource at 0 after the Personal Goals | 4 | 4 | 3 | 2 | 2 |
| New Caprica, the humans win | 1 | 4 | 1 | 0 | 0 |
| New Caprica, a resource at 0 after the Personal Goals | 0 | 0 | 0 | 0 | 1 |
| No human left after the Trial | 0 | 0 | 0 | 0 | 0 |
| The humans' win given to the Cylons for their handicap | 0 | 0 | 1 | 0 | 1 |

### Findings

None.

### Watch

- No "No human left after the Trial" ending in 200 games.

<details><summary>Event types that never ran (28)</summary>

`BasestarBridgeAbilityEvent`, `BasestarBridgeAbilityResultEvent`, `BasestarBridgeEvent`, `BasestarBridgeShipsEvent`, `ChooseGalacticaDamageEvent`, `DatastreamEvent`, `DatastreamPickEvent`, `DefendPresidencyEvent`, `DestroyBasestarEvent`, `FirstRerollEvent`, `FootageTransmittedFailEvent`, `GlimpseTheFaceOfGodPlaceEvent`, `HereticDiscardEvent`, `HumanPrisonerFailEvent`, `HumanPrisonerTakeHandEvent`, `HybridTankEvent`, `KleptomaniaBrigEvent`, `MaintenanceEngineerEvent`, `MeticulousEvent`, `MoveAnywhereEvent`, `OfferTraumaDiscardEvent`, `PlaceLockedShipEvent`, `RaiderBayEvent`, `ReorderTopCrisisCardsEvent`, `RepairLocationsEvent`, `ResolveFinalFiveCardsEvent`, `TakeQuorumCardEvent`, `UnmannedVipersStrikeEvent`

</details>

### History

| Run | Commit | Games | Failed | Open findings |
|---|---|---|---|---|
| 2026-12-22 15:44 | `b542e6e7` | 200 | 0 | 0 |
| 2026-12-22 15:43 | `b542e6e7` | 60 | 0 | 0 |
| 2026-12-22 15:24 | `b542e6e7` | 80 | 0 | 1 |
| 2026-12-22 13:22 | `ad76bea4` | 200 | 0 | 0 |
| 2026-12-22 13:17 | `ad76bea4` | 200 | 0 | 1 |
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

New Caprica (`-Pobjective=NEW_CAPRICA`), 10,000 seeds per player count:

- **F-cdb028** (CRASH): the Admiral's order to leave executed every human on New Caprica, and a hidden Cylon
  President revealed by the last execution had nobody to hand the title to. It stays vacant then, as the Admiral's and
  the CAG's do (`DetermineNextPresidentEventProcessorTest`, `LeaveNewCapricaTest`; journal
  `fuzz-3p-297-new_caprica.json`).
- **F-ad8366** (DEAD_OPTION, a new cause behind the old ID, 2 games): Leoben's "Clouded" left him no destination
  while Galactica was away and the other characters stood on New Caprica's other open locations, yet the Movement step
  offered him the move. It is offered only with a destination now (`MoveEventProcessor.hasDestination`,
  `NewCapricaAbilitiesTest`).

Every answer tried on a copy, bots playing (all four objectives, seeds 1-40 per player count):

- **F-e29216** (HINT_MISSING): no bug of the game. `RevealPersonalGoalEvent` takes a missing list of discards, or one
  with a null in it, as an empty one, and `covers` didn't. It reads a list the same way now
  (`LegalAnswersTest.aMissingListIsAnEmptyOne`).
- **F-68c8a8** (INPUT_CRASH): a `LaunchReservesEvent` without a kind of ship threw a `NullPointerException`, a bug
  older than the game options, whose first run found it. It is rejected now
  (`LaunchReservesEventProcessorTest.notAnUnnamedShip`).

## Questions

- **F-e700fd** (NO_END): answered 2026-11-22, every human in the "Brig" is a valid state: nobody there draws a Crisis
  Card. Of the 329 NO_END games at 10,000 seeds per player count, 278 were that, and 51 (48 with 3 players, 3 with 4) a
  game where a human gets out of the "Brig" now and then: each ended on its own in 51 to 82 rounds with a cap of 300.
  The Earth run of 2026-12-05 has it in 356 of 50,000 games, the same stall at Kobol's rate. The Ionian Nebula run of
  2026-12-12 has it in 6 of 50,000 games, all with 3 players. The New Caprica run of 2026-12-21 has it in 355 games (328
  with 3 players, 25 with 4, 2 with 5), and none is the stall: with a cap of 300 rounds every one of the 30,000
  games with 3 to 5 players ended, the longest in 138 rounds.
