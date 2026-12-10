# Bot report

Written by `./gradlew :core:arena` (bots plan, "The arena"): seeded games with a player per side, `default`
the default policy alone, `random` the fuzzer's answers. Notes go outside the markers.

<!-- arena:begin -->
## Run

2026-12-10 00:12 at `1bd311d4`, 1000 games per player count (3-7, seeds 1 to 1000), EARTH, humans `default`, Cylons `default`, a cap of 300 rounds, in 5 min 55 s.

## Results

| Players | Games | Humans won | Cylons won | No ending | "Brig" stalls | Rounds (mean) | Distance (mean) |
|---|---|---|---|---|---|---|---|
| 3 | 1000 | 0 (0%) | 1000 (100%) | 0 | 0 | 18.0 | 3.7 |
| 4 | 1000 | 0 (0%) | 1000 (100%) | 0 | 0 | 11.0 | 3.7 |
| 5 | 1000 | 0 (0%) | 1000 (100%) | 0 | 0 | 7.5 | 3.9 |
| 6 | 1000 | 0 (0%) | 1000 (100%) | 0 | 0 | 5.0 | 3.7 |
| 7 | 1000 | 0 (0%) | 1000 (100%) | 0 | 0 | 3.9 | 3.7 |

## Findings

None.

## Fallbacks

None.

## Decisions

3169709 bot answers, 2966716 (94%) of them by the default policy. The 40 most frequent kinds (D a decision on that action, C a choice among those events):

| Kind | Answers | By policy |
|---|---|---|
| anytime | 867633 | cylon_leader default 867633<br> |
| D PlayCardsIntoSkillCheckEvent | 319841 | cylon_leader default 66350<br>hidden_cylon default 29112<br>human default 209831<br>revealed_cylon default 14548<br> |
| D PlayCardsBeforeSkillCheckEvent | 263564 | cylon_leader default 26733<br>hidden_cylon default 28828<br>human default 208003<br> |
| D DrawSkillCardsEvent | 255626 | cylon_leader default 48709<br>hidden_cylon default 20773<br>hidden_cylon intent 5<br>human default 167739<br>human intent 11<br>revealed_cylon default 18389<br> |
| C ActionEvent/NoOpEvent | 248645 | cylon_leader default 43506<br>hidden_cylon default 19437<br>human default 169217<br>revealed_cylon default 16485<br> |
| D PlayInterruptCardEvent | 177613 | cylon_leader default 5213<br>hidden_cylon default 18150<br>human default 154250<br> |
| D DiscardSkillCardsEvent | 133666 | cylon_leader default 13917<br>hidden_cylon default 9507<br>human default 99012<br>revealed_cylon default 11230<br> |
| D ActionEvent | 126104 | cylon_leader default 8807<br>cylon_leader intent 13504<br>hidden_cylon intent 9821<br>human intent 85503<br>revealed_cylon intent 8469<br> |
| C MoveEvent/NoOpEvent | 106033 | cylon_leader default 25455<br>hidden_cylon default 8425<br>human default 55609<br>revealed_cylon default 16544<br> |
| D MoveEvent | 66251 | cylon_leader default 7337<br>cylon_leader intent 10768<br>hidden_cylon intent 5246<br>human intent 34394<br>revealed_cylon intent 8506<br> |
| C ResolveSkillCheckAbilityEvent | 57178 | cylon_leader default 4556<br>hidden_cylon default 5773<br>human default 46252<br>revealed_cylon default 597<br> |
| C ChooseCrisisSectionEvent | 51806 | cylon_leader default 2198<br>hidden_cylon default 6115<br>human default 43161<br>revealed_cylon default 332<br> |
| C MoveEvent/MovementAbilityEvent/NoOpEvent | 34756 | cylon_leader default 14742<br>hidden_cylon default 2529<br>human default 17485<br> |
| C ActivateRaiderAreaEvent | 30233 | cylon_leader default 2637<br>hidden_cylon default 2945<br>human default 24005<br>revealed_cylon default 646<br> |
| C MovementAbilityEvent/NoOpEvent | 27302 | cylon_leader default 530<br>hidden_cylon default 2179<br>human default 24593<br> |
| D SelectCharacterEvent | 27110 | human default 27110<br> |
| D MovementAbilityEvent | 25039 | cylon_leader default 2190<br>cylon_leader intent 2808<br>hidden_cylon intent 1943<br>human intent 18098<br> |
| C DamageGalacticaEvent/DamagePegasusEvent | 22700 | cylon_leader default 2169<br>hidden_cylon default 2273<br>human default 17717<br>revealed_cylon default 541<br> |
| D Discard1MutinyCardEvent | 19367 | cylon_leader default 1161<br>cylon_leader intent 4<br>hidden_cylon default 2007<br>hidden_cylon intent 7<br>human default 16116<br>human intent 72<br> |
| D PlaceCivilianShipEvent | 15170 | hidden_cylon default 1790<br>human default 13380<br> |
| C DestroyCivilianShipEvent | 13021 | cylon_leader default 1149<br>hidden_cylon default 1227<br>human default 10326<br>revealed_cylon default 319<br> |
| C ModificationsEvent/NoOpEvent | 12717 | cylon_leader default 12717<br> |
| C BlindDevotionEvent/NoOpEvent | 12356 | hidden_cylon default 1317<br>human default 11039<br> |
| C FastLearnerEvent/NoOpEvent | 11160 | hidden_cylon default 1200<br>human default 9960<br> |
| C ResolveCrisisCardEvent/SecretDestinyEvent | 11036 | hidden_cylon default 1353<br>human default 9683<br> |
| C HumanDelusionEvent/NoOpEvent | 10154 | cylon_leader default 10154<br> |
| C ChooseDestinationEvent | 8912 | cylon_leader default 2<br>hidden_cylon default 988<br>human default 7922<br> |
| D UseRollAbilityEvent | 8244 | hidden_cylon default 730<br>human default 7514<br> |
| C CommandAuthorityEvent/NoOpEvent | 8103 | hidden_cylon default 1009<br>human default 7094<br> |
| C ActivateRaidersEvent/ModificationsEvent | 7922 | cylon_leader default 7922<br> |
| C NecessaryStepsEvent | 7272 | hidden_cylon default 719<br>human default 6553<br> |
| C LookAtTopCardEvent | 6601 | cylon_leader default 62<br>hidden_cylon default 544<br>human default 5995<br> |
| C PlaceCrisisCardsEvent | 6599 | cylon_leader default 1338<br>hidden_cylon default 391<br>human default 3959<br>revealed_cylon default 911<br> |
| C MysteriousIntuitionEvent/NoOpEvent | 6546 | hidden_cylon default 807<br>human default 5739<br> |
| C NoOpEvent/ReconEvent | 6462 | hidden_cylon default 602<br>human default 5860<br> |
| C PlaceDestinationCardsEvent | 6200 | cylon_leader default 1380<br>hidden_cylon default 318<br>human default 3565<br>revealed_cylon default 937<br> |
| D ExploitAWeaknessEvent | 5696 | cylon_leader default 451<br>hidden_cylon default 562<br>human default 4618<br>revealed_cylon default 65<br> |
| C MementoEvent/NoOpEvent | 5691 | hidden_cylon default 735<br>human default 4956<br> |
| C BasestarBridgeAbilityEvent | 5422 | cylon_leader default 3464<br>revealed_cylon default 1958<br> |
| D QuickThinkingEvent | 5288 | cylon_leader default 333<br>hidden_cylon default 533<br>human default 4376<br>revealed_cylon default 46<br> |

## Time

| | Median | 99th percentile | Most |
|---|---|---|---|
| A bot's answer | 0.01 ms | 0.09 ms | 27.35 ms |
| Folding its log | 0.05 ms | 0.24 ms | 31.70 ms |

<!-- arena:end -->
