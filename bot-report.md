# Bot report

Written by `./gradlew :core:arena` (bots plan, "The arena"): seeded games with a player per side, `default`
the default policy alone, `random` the fuzzer's answers. Notes go outside the markers.

<!-- arena:begin -->
## Run

2026-12-10 04:11 at `82a0bda4`, 200 games per player count (3-7, seeds 1 to 200), KOBOL, humans `steady`, Cylons `default`, a cap of 300 rounds, in 1 min 10 s.

## Results

| Players | Games | Humans won | Cylons won | No ending | "Brig" stalls | Rounds (mean) | Distance (mean) |
|---|---|---|---|---|---|---|---|
| 3 | 200 | 0 (0%) | 200 (100%) | 0 | 0 | 15.5 | 3.8 |
| 4 | 200 | 0 (0%) | 200 (100%) | 0 | 0 | 10.6 | 3.7 |
| 5 | 200 | 0 (0%) | 200 (100%) | 0 | 0 | 7.5 | 3.6 |
| 6 | 200 | 0 (0%) | 200 (100%) | 0 | 0 | 4.7 | 3.8 |
| 7 | 200 | 0 (0%) | 200 (100%) | 0 | 0 | 4.0 | 3.7 |

## Skill checks

By their stakes when their cards were first asked for: how much better a pass left the humans than a fail, in resources at 8 (`PositionValue`).

| Stakes | Checks | Passed | Partly passed | Cards in (mean) |
|---|---|---|---|---|
| 0 to 1 | 3504 | 187 (5%) | 20 (1%) | 3.7 |
| 1 to 3 | 4909 | 364 (7%) | 110 (2%) | 5.2 |
| 3 to 10 | 3014 | 213 (7%) | 46 (2%) | 5.1 |
| 10 and more | 425 | 29 (7%) | 7 (2%) | 4.7 |

## Suspicion

How suspect the human bots found the players who were hidden Cylons and those who were humans, once a turn each (`Suspicion`), by the round.

| Rounds | Hidden Cylons (mean) | Humans (mean) | Readings |
|---|---|---|---|
| 1 to 3 | 0.50 | 0.43 | 143403 |
| 4 to 6 | 0.84 | 0.73 | 47077 |
| 7 to 9 | 0.87 | 0.64 | 15106 |
| 10 on | 0.92 | 0.51 | 26352 |

## Findings

None.

## Fallbacks

None.

## Decisions

613135 bot answers, 574132 (94%) of them by the default policy. The 40 most frequent kinds (D a decision on that action, C a choice among those events):

| Kind | Answers | By policy |
|---|---|---|
| anytime | 167836 | cylon_leader default 167836<br> |
| D PlayCardsIntoSkillCheckEvent | 63333 | cylon_leader default 13144<br>hidden_cylon default 5754<br>human default 41329<br>revealed_cylon default 3106<br> |
| D PlayCardsBeforeSkillCheckEvent | 52207 | cylon_leader default 5124<br>hidden_cylon default 5754<br>human default 41329<br> |
| D DrawSkillCardsEvent | 48721 | cylon_leader default 9353<br>hidden_cylon default 3963<br>human default 31770<br>human intent 1<br>revealed_cylon default 3634<br> |
| C ActionEvent/NoOpEvent | 47269 | cylon_leader default 8316<br>hidden_cylon default 3743<br>human default 31944<br>revealed_cylon default 3266<br> |
| D PlayInterruptCardEvent | 32646 | cylon_leader default 1105<br>hidden_cylon default 3512<br>human default 28029<br> |
| D DiscardSkillCardsEvent | 24379 | cylon_leader default 2436<br>hidden_cylon default 1779<br>human default 18012<br>revealed_cylon default 2152<br> |
| D ActionEvent | 24006 | cylon_leader default 1672<br>cylon_leader intent 2622<br>hidden_cylon intent 1908<br>human intent 16158<br>revealed_cylon intent 1646<br> |
| C MoveEvent/NoOpEvent | 20733 | cylon_leader default 4826<br>hidden_cylon default 1584<br>human default 11056<br>revealed_cylon default 3267<br> |
| D MoveEvent | 12907 | cylon_leader default 1378<br>cylon_leader intent 2062<br>hidden_cylon intent 991<br>human intent 6805<br>revealed_cylon intent 1671<br> |
| C ResolveSkillCheckAbilityEvent | 11931 | cylon_leader default 1106<br>hidden_cylon default 1241<br>human default 9429<br>revealed_cylon default 155<br> |
| C ChooseCrisisSectionEvent | 10197 | cylon_leader default 470<br>hidden_cylon default 1168<br>human default 8508<br>revealed_cylon default 51<br> |
| C MoveEvent/MovementAbilityEvent/NoOpEvent | 6917 | cylon_leader default 2927<br>hidden_cylon default 541<br>human default 3449<br> |
| C ActivateRaiderAreaEvent | 5845 | cylon_leader default 474<br>hidden_cylon default 566<br>human default 4667<br>revealed_cylon default 138<br> |
| D SelectCharacterEvent | 5408 | human default 5408<br> |
| D MovementAbilityEvent | 4827 | cylon_leader default 470<br>cylon_leader intent 594<br>hidden_cylon intent 389<br>human intent 3374<br> |
| C MovementAbilityEvent/NoOpEvent | 4785 | cylon_leader default 89<br>hidden_cylon default 352<br>human default 4344<br> |
| C DamageGalacticaEvent/DamagePegasusEvent | 4373 | cylon_leader default 442<br>hidden_cylon default 402<br>human default 3431<br>revealed_cylon default 98<br> |
| D Discard1MutinyCardEvent | 3936 | cylon_leader default 218<br>hidden_cylon default 419<br>hidden_cylon intent 3<br>human default 3282<br>human intent 14<br> |
| D PlaceCivilianShipEvent | 2967 | hidden_cylon default 342<br>human default 2625<br> |
| C DestroyCivilianShipEvent | 2515 | cylon_leader default 226<br>hidden_cylon default 301<br>human default 1919<br>revealed_cylon default 69<br> |
| C ResolveCrisisCardEvent/SecretDestinyEvent | 2449 | hidden_cylon default 290<br>human default 2159<br> |
| C BlindDevotionEvent/NoOpEvent | 2268 | hidden_cylon default 263<br>human default 2005<br> |
| C ModificationsEvent/NoOpEvent | 2210 | cylon_leader default 2210<br> |
| C HumanDelusionEvent/NoOpEvent | 2194 | cylon_leader default 2194<br> |
| C FastLearnerEvent/NoOpEvent | 2185 | hidden_cylon default 233<br>human default 1952<br> |
| C ChooseDestinationEvent | 1766 | hidden_cylon default 169<br>human default 1597<br> |
| C ActivateRaidersEvent/ModificationsEvent | 1726 | cylon_leader default 1726<br> |
| C CommandAuthorityEvent/NoOpEvent | 1685 | hidden_cylon default 155<br>human default 1530<br> |
| C NecessaryStepsEvent | 1454 | hidden_cylon default 80<br>human default 1374<br> |
| D UseRollAbilityEvent | 1445 | hidden_cylon default 137<br>human default 1308<br> |
| C MysteriousIntuitionEvent/NoOpEvent | 1319 | hidden_cylon default 203<br>human default 1116<br> |
| C PlaceCrisisCardsEvent | 1296 | cylon_leader default 257<br>hidden_cylon default 79<br>human default 772<br>revealed_cylon default 188<br> |
| C LookAtTopCardEvent | 1229 | cylon_leader default 17<br>hidden_cylon default 112<br>human default 1100<br> |
| D ExploitAWeaknessEvent | 1192 | cylon_leader default 105<br>hidden_cylon default 129<br>human default 942<br>revealed_cylon default 16<br> |
| C NoOpEvent/PoliticallyAdroitEvent | 1164 | hidden_cylon default 70<br>human default 1094<br> |
| C PlaceDestinationCardsEvent | 1123 | cylon_leader default 229<br>hidden_cylon default 59<br>human default 655<br>revealed_cylon default 180<br> |
| C ResolveCapricaCrisisCardEvent | 1099 | cylon_leader default 841<br>revealed_cylon default 258<br> |
| D QuickThinkingEvent | 1078 | cylon_leader default 77<br>hidden_cylon default 104<br>human default 886<br>revealed_cylon default 11<br> |
| C NoOpEvent/ReconEvent | 1054 | hidden_cylon default 123<br>human default 931<br> |

## Time

| | Median | 99th percentile | Most |
|---|---|---|---|
| A bot's answer | 0.01 ms | 0.09 ms | 24.43 ms |
| Folding its log | 0.05 ms | 0.24 ms | 32.95 ms |

<!-- arena:end -->
