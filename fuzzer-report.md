# Fuzzer report

Random games played by `./gradlew :core:fuzz`. The block between the markers is rewritten by every run;
"Fixes" and "Questions" are written by hand.

<!-- fuzz:begin -->

## Last run

2026-12-05 14:02, `81220e1` (31 changed files), seeds 1-10000, 3-7 players, Earth, 16m 37s.

| Players | Games | Finished | Failed | Humans won | Cylons won | Rounds (median / max) |
|---|---|---|---|---|---|---|
| 3 | 10000 | 9673 | 327 | 0 | 9673 | 9 / 50 |
| 4 | 10000 | 9974 | 26 | 0 | 9974 | 7 / 50 |
| 5 | 10000 | 9997 | 3 | 0 | 9997 | 5 / 47 |
| 6 | 10000 | 10000 | 0 | 0 | 10000 | 4 / 36 |
| 7 | 10000 | 10000 | 0 | 0 | 10000 | 3 / 35 |
| All | 50000 | 49644 | 356 | 0 | 49644 | 5 / 50 |

### Endings

| Ending | 3 | 4 | 5 | 6 | 7 |
|---|---|---|---|---|---|
| Fuel at 0 | 1323 | 1389 | 1456 | 1495 | 1552 |
| Food at 0 | 580 | 561 | 552 | 537 | 495 |
| Morale at 0 | 4324 | 4125 | 4044 | 4038 | 4078 |
| Population at 0 | 2230 | 2533 | 2567 | 2616 | 2601 |
| 6 damaged Galactica locations | 282 | 323 | 309 | 298 | 258 |
| Centurions at the end of the Boarding Party track | 926 | 1040 | 1058 | 1012 | 1009 |
| No character left to choose | 0 | 0 | 0 | 0 | 0 |
| Kobol, the humans win | 0 | 0 | 0 | 0 | 0 |
| Kobol, a resource at 0 after the Personal Goals | 0 | 0 | 0 | 0 | 0 |
| Earth, the humans win | 0 | 0 | 0 | 0 | 0 |
| Earth, a resource at 0 after the Personal Goals | 8 | 3 | 11 | 4 | 7 |

### Findings

| ID | Kind | What | Games | Example | Status |
|---|---|---|---|---|---|
| F-e700fd | NO_END | No ending after 50 rounds | 356 | 3p seed 29 | question |

- **F-e700fd**: `./gradlew :core:fuzz -Pplayers=3 -Pseed=29 -Pobjective=EARTH`, trace `core/build/fuzz/F-e700fd-3p-29-earth.txt`. Turn 153, `RECEIVE_SKILLS`, player 2 asked for `DrawSkillCardsEvent [DRAW_EXACTLY_5]`.

### Watch

- 3 players: the humans never won in 10000 games.
- 4 players: the humans never won in 10000 games.
- 5 players: the humans never won in 10000 games.
- 6 players: the humans never won in 10000 games.
- 7 players: the humans never won in 10000 games.
- No "No character left to choose" ending in 50000 games.

<details><summary>Event types that never ran (2)</summary>

`DiscardQuorumCardsEvent`, `EndGameEvent`

</details>

### History

| Run | Commit | Games | Failed | Open findings |
|---|---|---|---|---|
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

## Questions

- **F-e700fd** (NO_END): answered 2026-11-22, every human in the "Brig" is a valid state: nobody there draws a Crisis
  Card. Of the 329 NO_END games at 10,000 seeds per player count, 278 were that, and 51 (48 with 3 players, 3 with 4) a
  game where a human gets out of the "Brig" now and then: each ended on its own in 51 to 82 rounds with a cap of 300.
  The Earth run of 2026-12-05 has it in 356 of 50,000 games, the same stall at Kobol's rate.
