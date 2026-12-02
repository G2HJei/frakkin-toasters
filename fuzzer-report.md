# Fuzzer report

Random games played by `./gradlew :core:fuzz`. The block between the markers is rewritten by every run;
"Fixes" and "Questions" are written by hand.

<!-- fuzz:begin -->

## Last run

2026-12-02 09:28, `015c644` (60 changed files), seeds 1-100, 3-7 players, 11s.

| Players | Games | Finished | Failed | Humans won | Cylons won | Rounds (median / max) |
|---|---|---|---|---|---|---|
| 3 | 100 | 97 | 3 | 0 | 97 | 9 / 49 |
| 4 | 100 | 100 | 0 | 0 | 100 | 7 / 31 |
| 5 | 100 | 100 | 0 | 0 | 100 | 5 / 39 |
| 6 | 100 | 100 | 0 | 0 | 100 | 4 / 20 |
| 7 | 100 | 100 | 0 | 0 | 100 | 3 / 18 |
| All | 500 | 497 | 3 | 0 | 497 | 5 / 49 |

### Endings

| Ending | 3 | 4 | 5 | 6 | 7 |
|---|---|---|---|---|---|
| Fuel at 0 | 8 | 12 | 13 | 12 | 17 |
| Food at 0 | 7 | 2 | 5 | 4 | 5 |
| Morale at 0 | 46 | 50 | 37 | 45 | 38 |
| Population at 0 | 22 | 22 | 28 | 27 | 27 |
| 6 damaged Galactica locations | 2 | 3 | 4 | 3 | 3 |
| Centurions at the end of the Boarding Party track | 11 | 9 | 11 | 6 | 9 |
| No character left to choose | 0 | 0 | 0 | 0 | 0 |
| Kobol, the humans win | 0 | 0 | 0 | 0 | 0 |
| Kobol, a resource at 0 after the Personal Goals | 1 | 2 | 2 | 3 | 1 |

### Findings

| ID | Kind | What | Games | Example | Status |
|---|---|---|---|---|---|
| F-e700fd | NO_END | No ending after 50 rounds | 3 | 3p seed 11 | question |

- **F-e700fd**: `./gradlew :core:fuzz -Pplayers=3 -Pseed=11`, trace `core/build/fuzz/F-e700fd-3p-11.txt`. Turn 153, `RECEIVE_SKILLS`, player 1 asked for `DrawSkillCardsEvent [DRAW_EXACTLY_5]`.

### Watch

- 3 players: the humans never won in 100 games.
- 4 players: the humans never won in 100 games.
- 5 players: the humans never won in 100 games.
- 6 players: the humans never won in 100 games.
- 7 players: the humans never won in 100 games.
- No "No character left to choose" ending in 500 games.

<details><summary>Event types that never ran (9)</summary>

`BroadcastEvent`, `DefendPresidencyEvent`, `DiscardQuorumCardsEvent`, `EndGameEvent`, `MaximumFirepowerEvent`, `MysteriousMessagePassEvent`, `ResolveFinalFiveCardsEvent`, `SacrificeEvent`, `UseArbitratorEvent`

</details>

### History

| Run | Commit | Games | Failed | Open findings |
|---|---|---|---|---|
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

## Questions

- **F-e700fd** (NO_END): answered 2026-11-22, every human in the "Brig" is a valid state: nobody there draws a Crisis
  Card. Of the 329 NO_END games at 10,000 seeds per player count, 278 were that, and 51 (48 with 3 players, 3 with 4) a
  game where a human gets out of the "Brig" now and then: each ended on its own in 51 to 82 rounds with a cap of 300.
