# Bot report

Written by `./gradlew :core:arena` (bots plan, "The arena"): seeded games with a player per side, `default`
the default policy alone, `random` the fuzzer's answers. Notes go outside the markers.

<!-- arena:begin -->
## Run

2026-12-10 04:42 at `ef4e43c8`, 200 games per player count (3-7, seeds 1 to 200), KOBOL, humans `steady`, Cylons `steady`, a cap of 300 rounds, in 1 min 25 s.

## Results

| Players | Games | Humans won | Cylons won | No ending | "Brig" stalls | Rounds (mean) | Distance (mean) |
|---|---|---|---|---|---|---|---|
| 3 | 200 | 2 (1%) | 198 (99%) | 0 | 0 | 17.5 | 5.3 |
| 4 | 200 | 0 (0%) | 200 (100%) | 0 | 0 | 11.8 | 4.9 |
| 5 | 200 | 1 (1%) | 199 (100%) | 0 | 0 | 7.8 | 5.1 |
| 6 | 200 | 1 (1%) | 199 (100%) | 0 | 0 | 6.4 | 5.1 |
| 7 | 200 | 0 (0%) | 200 (100%) | 0 | 0 | 4.8 | 5.0 |

## Skill checks

By their stakes when their cards were first asked for: how much better a pass left the humans than a fail, in resources at 8 (`PositionValue`). A check is flipped where its result would have been another without the hidden Cylons' cards.

| Stakes | Checks | Passed | Partly passed | Cards in (mean) | Flipped by hidden Cylons |
|---|---|---|---|---|---|
| 0 to 1 | 1899 | 292 (15%) | 18 (1%) | 1.4 | 70 (4%) |
| 1 to 3 | 8565 | 3840 (45%) | 213 (2%) | 3.7 | 355 (4%) |
| 3 to 10 | 3664 | 1628 (44%) | 97 (3%) | 5.0 | 343 (9%) |
| 10 and more | 339 | 118 (35%) | 9 (3%) | 5.3 | 11 (3%) |

## Suspicion

How suspect the human bots found the players who were hidden Cylons and those who were humans, once a turn each (`Suspicion`), by the round.

| Rounds | Hidden Cylons (mean) | Humans (mean) | Readings |
|---|---|---|---|
| 1 to 3 | 0.34 | 0.24 | 152270 |
| 4 to 6 | 0.63 | 0.48 | 65626 |
| 7 to 9 | 0.68 | 0.47 | 23409 |
| 10 on | 0.75 | 0.35 | 26249 |

## Findings

None.

## Fallbacks

None.

## Decisions

704993 bot answers, 526417 (75%) of them by the default policy. The 40 most frequent kinds (D a decision on that action, C a choice among those events):

| Kind | Answers | By policy |
|---|---|---|
| anytime | 190055 | cylon_leader default 190055<br> |
| D PlayCardsIntoSkillCheckEvent | 77521 | cylon_leader default 15735<br>hidden_cylon skill check 7808<br>human skill check 49868<br>revealed_cylon skill check 4110<br> |
| D PlayCardsBeforeSkillCheckEvent | 63791 | cylon_leader default 6115<br>hidden_cylon skill check 7808<br>human skill check 49868<br> |
| D DrawSkillCardsEvent | 55815 | cylon_leader default 10561<br>cylon_leader intent 1<br>hidden_cylon default 5375<br>hidden_cylon intent 6<br>human default 35490<br>human intent 38<br>revealed_cylon default 4344<br> |
| C ActionEvent/NoOpEvent | 54147 | cylon_leader default 9487<br>hidden_cylon default 5269<br>human default 35472<br>revealed_cylon default 3919<br> |
| D PlayInterruptCardEvent | 39146 | cylon_leader default 1558<br>hidden_cylon default 5819<br>hidden_cylon interrupt 21<br>human default 30926<br>human interrupt 822<br> |
| D DiscardSkillCardsEvent | 28197 | cylon_leader default 2773<br>hidden_cylon default 2986<br>human default 20201<br>revealed_cylon default 2237<br> |
| D ActionEvent | 27539 | cylon_leader default 1911<br>cylon_leader intent 2961<br>hidden_cylon intent 2705<br>human intent 17935<br>revealed_cylon intent 2027<br> |
| C MoveEvent/NoOpEvent | 25203 | cylon_leader default 5480<br>hidden_cylon default 2106<br>human default 13698<br>revealed_cylon default 3919<br> |
| D MoveEvent | 15506 | cylon_leader default 1530<br>cylon_leader intent 2271<br>hidden_cylon intent 1367<br>human intent 8349<br>revealed_cylon intent 1989<br> |
| C ChooseCrisisSectionEvent | 12560 | cylon_leader default 560<br>hidden_cylon crisis 1527<br>human crisis 10382<br>revealed_cylon crisis 91<br> |
| C MoveEvent/MovementAbilityEvent/NoOpEvent | 7850 | cylon_leader default 3226<br>hidden_cylon default 744<br>human default 3880<br> |
| C ActivateRaiderAreaEvent | 7444 | cylon_leader default 593<br>hidden_cylon default 812<br>human default 5890<br>revealed_cylon default 149<br> |
| D SelectCharacterEvent | 5276 | human default 5276<br> |
| D MovementAbilityEvent | 5188 | cylon_leader default 523<br>cylon_leader intent 672<br>hidden_cylon intent 553<br>human intent 3440<br> |
| C MovementAbilityEvent/NoOpEvent | 4944 | cylon_leader default 151<br>hidden_cylon default 582<br>human default 4211<br> |
| C DamageGalacticaEvent/DamagePegasusEvent | 4740 | cylon_leader default 449<br>hidden_cylon default 519<br>human default 3627<br>revealed_cylon default 145<br> |
| D Discard1MutinyCardEvent | 4644 | cylon_leader default 229<br>cylon_leader intent 1<br>hidden_cylon default 598<br>hidden_cylon intent 3<br>human default 3776<br>human intent 37<br> |
| D PlaceCivilianShipEvent | 4139 | hidden_cylon default 533<br>human default 3606<br> |
| C ResolveSkillCheckAbilityEvent | 3592 | cylon_leader default 469<br>hidden_cylon default 372<br>human default 2671<br>revealed_cylon default 80<br> |
| C ResolveCrisisCardEvent/SecretDestinyEvent | 3100 | hidden_cylon default 350<br>human default 2750<br> |
| C BlindDevotionEvent/NoOpEvent | 2909 | hidden_cylon default 422<br>human default 2487<br> |
| C ModificationsEvent/NoOpEvent | 2890 | cylon_leader default 2890<br> |
| C FastLearnerEvent/NoOpEvent | 2880 | hidden_cylon default 345<br>human default 2535<br> |
| C HumanDelusionEvent/NoOpEvent | 2764 | cylon_leader default 2764<br> |
| C DestroyCivilianShipEvent | 2569 | cylon_leader default 221<br>hidden_cylon default 309<br>human default 1989<br>revealed_cylon default 50<br> |
| C ChooseDestinationEvent | 2412 | hidden_cylon default 282<br>human default 2130<br> |
| C ActivateRaidersEvent/ModificationsEvent | 2107 | cylon_leader default 2107<br> |
| C CommandAuthorityEvent/NoOpEvent | 2025 | hidden_cylon default 228<br>human default 1797<br> |
| D UseRollAbilityEvent | 1849 | hidden_cylon default 202<br>human default 1647<br> |
| C NecessaryStepsEvent | 1784 | hidden_cylon default 145<br>human default 1639<br> |
| C MysteriousIntuitionEvent/NoOpEvent | 1736 | hidden_cylon default 294<br>human default 1442<br> |
| C LookAtTopCardEvent | 1597 | cylon_leader default 29<br>hidden_cylon default 149<br>human default 1419<br> |
| C PlaceCrisisCardsEvent | 1560 | cylon_leader default 295<br>hidden_cylon default 96<br>human default 952<br>revealed_cylon default 217<br> |
| C PlaceDestinationCardsEvent | 1406 | cylon_leader default 251<br>hidden_cylon default 91<br>human default 857<br>revealed_cylon default 207<br> |
| C NoOpEvent/ReconEvent | 1394 | hidden_cylon default 199<br>human default 1195<br> |
| C BasestarBridgeAbilityEvent | 1272 | cylon_leader default 788<br>revealed_cylon default 484<br> |
| C GrantEvent | 1239 | cylon_leader default 66<br>hidden_cylon default 157<br>human default 1016<br> |
| C MementoEvent/NoOpEvent | 1169 | hidden_cylon default 140<br>human default 1029<br> |
| C ResolveCapricaCrisisCardEvent | 1159 | cylon_leader default 885<br>revealed_cylon crisis 274<br> |

## Time

| | Median | 99th percentile | Most |
|---|---|---|---|
| A bot's answer | 0.02 ms | 0.21 ms | 45.33 ms |
| Folding its log | 0.05 ms | 0.23 ms | 51.02 ms |

<!-- arena:end -->
