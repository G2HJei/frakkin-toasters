# Bot report

Written by `./gradlew :core:arena` (bots plan, "The arena"): seeded games with a player per side, `default`
the default policy alone, `random` the fuzzer's answers. Notes go outside the markers.

<!-- arena:begin -->
## Run

2026-12-10 06:42 at `95658199`, 200 games per player count (3-7, seeds 1 to 200), KOBOL, humans `steady`, Cylons `steady`, a cap of 300 rounds, in 1 min 13 s.

## Results

| Players | Games | Humans won | Cylons won | No ending | "Brig" stalls | Rounds (mean) | Distance (mean) |
|---|---|---|---|---|---|---|---|
| 3 | 200 | 0 (0%) | 200 (100%) | 0 | 0 | 13.1 | 4.9 |
| 4 | 200 | 0 (0%) | 200 (100%) | 0 | 0 | 9.3 | 4.2 |
| 5 | 200 | 0 (0%) | 200 (100%) | 0 | 0 | 6.9 | 4.3 |
| 6 | 200 | 0 (0%) | 200 (100%) | 0 | 0 | 5.3 | 4.0 |
| 7 | 200 | 0 (0%) | 200 (100%) | 0 | 0 | 4.3 | 4.3 |

## Skill checks

By their stakes when their cards were first asked for: how much better a pass left the humans than a fail, in resources at 8 (`PositionValue`). A check is flipped where its result would have been another without the hidden Cylons' cards.

| Stakes | Checks | Passed | Partly passed | Cards in (mean) | Flipped by hidden Cylons |
|---|---|---|---|---|---|
| 0 to 1 | 2655 | 511 (19%) | 11 (0%) | 1.3 | 87 (3%) |
| 1 to 3 | 9157 | 3636 (40%) | 180 (2%) | 3.5 | 153 (2%) |
| 3 to 10 | 3770 | 1378 (37%) | 94 (2%) | 4.5 | 98 (3%) |
| 10 and more | 384 | 95 (25%) | 6 (2%) | 4.3 | 2 (1%) |

## Suspicion

How suspect the human bots found the players who were hidden Cylons and those who were humans, once a turn each (`Suspicion`), by the round.

| Rounds | Hidden Cylons (mean) | Humans (mean) | Readings |
|---|---|---|---|
| 1 to 3 | 0.29 | 0.24 | 149319 |
| 4 to 6 | 0.52 | 0.36 | 59086 |
| 7 to 9 | 0.64 | 0.36 | 18685 |
| 10 on | 0.64 | 0.44 | 13383 |

## Cylons

The players who held a "You Are a Cylon" card (a Cylon Leader not counted): how many revealed, how many of them at their execution, and how many were sent to the "Brig" while hidden.

| Hidden Cylons | Revealed | At their execution | Never revealed | Sent to the "Brig" while hidden | Of those, revealed later |
|---|---|---|---|---|---|
| 1189 | 1082 (91%) | 18 (2%) | 107 (9%) | 232 (20%) | 212 (91%) |

The reveals by the reason of the bot's answer (its numbers left out; `executed` for the reveal an execution brings, `unrecorded` where no bot answered), with the round and the distance they came at, and how often the Cylons won in the turn of the reveal:

| Reason | Reveals | Round (mean) | Distance (mean) | Cylons won that turn |
|---|---|---|---|---|
| reveal: # revealed against # hidden | 519 | 3.2 | 2.5 | 0 (0%) |
| reveal: a turn in the Brig | 197 | 5.9 | 3.5 | 0 (0%) |
| reveal: exposed, # | 196 | 4.1 | 2.5 | 1 (1%) |
| reveal: accused into the Brig | 99 | 4.7 | 3.1 | 0 (0%) |
| reveal: no way out of the Brig, # | 47 | 4.6 | 3.6 | 0 (0%) |
| executed | 18 | 2.1 | 0.7 | 0 (0%) |
| reveal: it wins now | 5 | 4.6 | 4.6 | 5 (100%) |
| reveal: nobody has revealed | 1 | 11.0 | 5.0 | 0 (0%) |

| Power | Reveals | Round (mean) | Distance (mean) | Cylons won that turn |
|---|---|---|---|---|
| CYLON_CAN_PLACE_CENTURION | 149 | 4.0 | 2.9 | 0 (0%) |
| CYLON_DECREASE_JUMP_TRACK | 173 | 4.6 | 3.0 | 0 (0%) |
| CYLON_DRAW_TREACHERY_CARDS | 140 | 4.3 | 2.8 | 0 (0%) |
| CYLON_SEND_TO_BRIG | 152 | 3.6 | 2.4 | 0 (0%) |
| CYLON_DAMAGE_GALACTICA | 138 | 3.6 | 2.5 | 4 (3%) |
| CYLON_REDUCE_MORALE | 164 | 4.2 | 2.8 | 1 (1%) |
| CYLON_SEND_TO_SICKBAY | 166 | 4.0 | 2.8 | 1 (1%) |

## Findings

None.

## Fallbacks

None.

## Decisions

667753 bot answers, 440237 (66%) of them by the default policy. The 40 most frequent kinds (D a decision on that action, C a choice among those events):

| Kind | Answers | By policy |
|---|---|---|
| anytime | 189677 | cylon_leader default 189504<br>cylon_leader motive 173<br> |
| D PlayCardsIntoSkillCheckEvent | 86377 | cylon_leader skill check 17161<br>hidden_cylon skill check 4486<br>human skill check 55896<br>revealed_cylon skill check 8834<br> |
| D PlayCardsBeforeSkillCheckEvent | 67016 | cylon_leader motive 1<br>cylon_leader skill check 6633<br>hidden_cylon skill check 4486<br>human skill check 55896<br> |
| D DrawSkillCardsEvent | 46629 | cylon_leader default 9325<br>cylon_leader intent 1<br>cylon_leader motive 15<br>hidden_cylon default 2901<br>hidden_cylon intent 1<br>human default 30546<br>human intent 30<br>revealed_cylon default 3810<br> |
| C ActionEvent/NoOpEvent | 44308 | cylon_leader accuse 26<br>cylon_leader default 8388<br>cylon_leader motive 4<br>hidden_cylon accuse 48<br>hidden_cylon default 165<br>hidden_cylon reveal 2264<br>human accuse 2940<br>human default 26665<br>revealed_cylon cylon turn 3808<br> |
| D PlayInterruptCardEvent | 33829 | cylon_leader default 651<br>cylon_leader interrupt 7<br>cylon_leader motive 4<br>hidden_cylon default 1636<br>hidden_cylon interrupt 9<br>human default 30658<br>human interrupt 864<br> |
| D ActionEvent | 26619 | cylon_leader accuse 12<br>cylon_leader default 1698<br>cylon_leader intent 2557<br>hidden_cylon intent 1813<br>human intent 16640<br>revealed_cylon intent 3899<br> |
| C MoveEvent/NoOpEvent | 22416 | cylon_leader accuse 9<br>cylon_leader default 4773<br>cylon_leader motive 1<br>hidden_cylon accuse 124<br>hidden_cylon default 1329<br>human accuse 788<br>human default 11583<br>revealed_cylon cylon turn 3809<br> |
| D DiscardSkillCardsEvent | 19992 | cylon_leader default 1760<br>cylon_leader motive 2<br>hidden_cylon default 756<br>human default 16048<br>revealed_cylon default 1426<br> |
| D MoveEvent | 14314 | cylon_leader accuse 5<br>cylon_leader default 1439<br>cylon_leader intent 2029<br>hidden_cylon intent 1006<br>human intent 7900<br>revealed_cylon intent 1935<br> |
| C ChooseCrisisSectionEvent | 11491 | cylon_leader crisis 510<br>hidden_cylon crisis 875<br>human crisis 9740<br>revealed_cylon crisis 366<br> |
| C ActivateRaiderAreaEvent | 8302 | cylon_leader default 381<br>hidden_cylon default 290<br>human default 5103<br>revealed_cylon default 2528<br> |
| C MoveEvent/MovementAbilityEvent/NoOpEvent | 6793 | cylon_leader accuse 3<br>cylon_leader default 2903<br>hidden_cylon accuse 30<br>hidden_cylon default 490<br>human accuse 153<br>human default 3214<br> |
| D SelectCharacterEvent | 5296 | human default 5296<br> |
| D Discard1MutinyCardEvent | 4977 | cylon_leader default 249<br>hidden_cylon default 160<br>hidden_cylon intent 1<br>human default 4552<br>human intent 15<br> |
| C DamageGalacticaEvent/DamagePegasusEvent | 4950 | cylon_leader default 433<br>cylon_leader motive 1<br>hidden_cylon default 269<br>human default 3302<br>revealed_cylon default 945<br> |
| D MovementAbilityEvent | 3921 | cylon_leader default 456<br>cylon_leader intent 587<br>hidden_cylon intent 227<br>human intent 2651<br> |
| D PlaceCivilianShipEvent | 3634 | hidden_cylon default 345<br>human default 3289<br> |
| C MovementAbilityEvent/NoOpEvent | 3455 | cylon_leader default 101<br>hidden_cylon default 109<br>human default 3245<br> |
| C ResolveSkillCheckAbilityEvent | 3448 | cylon_leader default 327<br>hidden_cylon default 125<br>human default 2672<br>revealed_cylon default 324<br> |
| C FastLearnerEvent/NoOpEvent | 2938 | hidden_cylon default 201<br>human default 2737<br> |
| C BlindDevotionEvent/NoOpEvent | 2861 | hidden_cylon default 142<br>human default 2719<br> |
| C HumanDelusionEvent/NoOpEvent | 2786 | cylon_leader default 2786<br> |
| C ResolveCrisisCardEvent/SecretDestinyEvent | 2672 | hidden_cylon default 218<br>human default 2454<br> |
| C DestroyCivilianShipEvent | 2491 | cylon_leader default 151<br>hidden_cylon default 109<br>human default 1621<br>revealed_cylon default 610<br> |
| C ChooseDestinationEvent | 2118 | hidden_cylon default 165<br>human default 1953<br> |
| C CommandAuthorityEvent/NoOpEvent | 2062 | hidden_cylon default 133<br>human default 1929<br> |
| C ResolveCapricaCrisisCardEvent | 2002 | cylon_leader crisis 818<br>revealed_cylon crisis 1184<br> |
| C ActivateRaidersEvent/ModificationsEvent | 1881 | cylon_leader default 1878<br>cylon_leader motive 3<br> |
| C ModificationsEvent/NoOpEvent | 1673 | cylon_leader default 1672<br>cylon_leader motive 1<br> |
| C NecessaryStepsEvent | 1652 | hidden_cylon default 38<br>human default 1614<br> |
| D UseRollAbilityEvent | 1603 | hidden_cylon default 75<br>human default 1528<br> |
| D ExploitAWeaknessEvent | 1482 | cylon_leader default 143<br>hidden_cylon default 66<br>human default 1158<br>revealed_cylon default 115<br> |
| C MysteriousIntuitionEvent/NoOpEvent | 1401 | hidden_cylon default 141<br>human default 1260<br> |
| C LookAtTopCardEvent | 1179 | cylon_leader default 31<br>hidden_cylon default 49<br>human default 1099<br> |
| C MementoEvent/NoOpEvent | 1075 | hidden_cylon default 51<br>human default 1024<br> |
| D LeaveBrigEvent | 1022 | cylon_leader default 20<br>hidden_cylon default 3<br>human default 979<br>human intent 20<br> |
| C PlaceDestinationCardsEvent | 977 | cylon_leader default 263<br>hidden_cylon default 34<br>human default 680<br> |
| C PlaceCrisisCardsEvent | 974 | cylon_leader default 207<br>hidden_cylon default 36<br>human default 731<br> |
| C NoOpEvent/ReconEvent | 960 | hidden_cylon default 51<br>human default 909<br> |

## Time

| | Median | 99th percentile | Most |
|---|---|---|---|
| A bot's answer | 0.02 ms | 0.23 ms | 101.69 ms |
| Folding its log | 0.05 ms | 0.24 ms | 235.78 ms |

<!-- arena:end -->
