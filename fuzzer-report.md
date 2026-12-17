# Fuzzer report

Random games played by `./gradlew :core:fuzz`. The block between the markers is rewritten by every run;
"Fixes" and "Questions" are written by hand.

<!-- fuzz:begin -->

## Last run

2026-12-17 07:34, `7d7f1e10` (9 changed files), seeds 10001-17500, 3-7 players, the three objectives by turns, 13m 49s.

| Players | Games | Finished | Failed | Humans won | Cylons won | Rounds (median / max) |
|---|---|---|---|---|---|---|
| 3 | 7500 | 7353 | 147 | 0 | 7353 | 9 / 50 |
| 4 | 7500 | 7492 | 8 | 0 | 7492 | 7 / 49 |
| 5 | 7500 | 7500 | 0 | 0 | 7500 | 5 / 47 |
| 6 | 7500 | 7500 | 0 | 0 | 7500 | 4 / 35 |
| 7 | 7500 | 7500 | 0 | 0 | 7500 | 3 / 34 |
| All | 37500 | 37345 | 155 | 0 | 37345 | 5 / 50 |

### Endings

| Ending | 3 | 4 | 5 | 6 | 7 |
|---|---|---|---|---|---|
| Fuel at 0 | 639 | 647 | 675 | 773 | 809 |
| Food at 0 | 331 | 343 | 293 | 296 | 295 |
| Morale at 0 | 3645 | 3522 | 3518 | 3462 | 3484 |
| Population at 0 | 1553 | 1688 | 1782 | 1724 | 1737 |
| 6 damaged Galactica locations | 514 | 569 | 566 | 529 | 479 |
| Centurions at the end of the Boarding Party track | 613 | 655 | 609 | 658 | 613 |
| No character left to choose | 0 | 0 | 0 | 0 | 0 |
| Kobol, the humans win | 0 | 0 | 0 | 0 | 0 |
| Kobol, a resource at 0 after the Personal Goals | 28 | 32 | 28 | 28 | 44 |
| Earth, the humans win | 0 | 0 | 0 | 0 | 0 |
| Earth, a resource at 0 after the Personal Goals | 2 | 2 | 4 | 1 | 1 |
| Ionian Nebula, the humans win | 0 | 0 | 0 | 0 | 0 |
| Ionian Nebula, a resource at 0 after the Personal Goals | 28 | 34 | 25 | 29 | 38 |
| No human left after the Trial | 0 | 0 | 0 | 0 | 0 |

### Findings

| ID | Kind | What | Games | Example | Status |
|---|---|---|---|---|---|
| F-e700fd | NO_END | No ending after 50 rounds | 155 | 3p seed 10081 | question |

- **F-e700fd**: `./gradlew :core:fuzz -Pplayers=3 -Pseed=10081`, trace `core/build/fuzz/F-e700fd-3p-10081.txt`. Turn 153, `RECEIVE_SKILLS`, player 1 asked for `DrawSkillCardsEvent [DRAW_EXACTLY_5]`.

### Watch

- 3 players: the humans never won in 7500 games.
- 4 players: the humans never won in 7500 games.
- 5 players: the humans never won in 7500 games.
- 6 players: the humans never won in 7500 games.
- 7 players: the humans never won in 7500 games.
- No "No character left to choose" ending in 37500 games.
- No "No human left after the Trial" ending in 37500 games.

<details><summary>Event types that never ran (3)</summary>

`DiscardQuorumCardsEvent`, `FirstRerollEvent`, `RescueHeraPassEvent`

</details>

### History

| Run | Commit | Games | Failed | Open findings |
|---|---|---|---|---|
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

## Questions

- **F-e700fd** (NO_END): answered 2026-11-22, every human in the "Brig" is a valid state: nobody there draws a Crisis
  Card. Of the 329 NO_END games at 10,000 seeds per player count, 278 were that, and 51 (48 with 3 players, 3 with 4) a
  game where a human gets out of the "Brig" now and then: each ended on its own in 51 to 82 rounds with a cap of 300.
  The Earth run of 2026-12-05 has it in 356 of 50,000 games, the same stall at Kobol's rate. The Ionian Nebula run of
  2026-12-12 has it in 6 of 50,000 games, all with 3 players.
