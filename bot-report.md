# Bot report

Written by `./gradlew :core:arena` (bots plan, "The arena"): seeded games with a player per side, `default`
the default policy alone, `random` the fuzzer's answers. Notes go outside the markers.

<!-- arena:begin -->
## Run

2026-12-10 08:03 at `4e2858b5`, 200 games per player count (3-7, seeds 1 to 200), KOBOL, humans `steady`, Cylons `steady`, a cap of 300 rounds, in 1 min 19 s.

## Results

| Players | Games | Humans won | Cylons won | No ending | "Brig" stalls | Rounds (mean) | Distance (mean) |
|---|---|---|---|---|---|---|---|
| 3 | 200 | 5 (3%) | 195 (98%) | 0 | 0 | 11.0 | 5.7 |
| 4 | 200 | 5 (3%) | 195 (98%) | 0 | 0 | 7.0 | 5.8 |
| 5 | 200 | 8 (4%) | 192 (96%) | 0 | 0 | 5.1 | 5.5 |
| 6 | 200 | 5 (3%) | 195 (98%) | 0 | 0 | 4.1 | 5.9 |
| 7 | 200 | 6 (3%) | 194 (97%) | 0 | 0 | 3.5 | 5.4 |

## Skill checks

By their stakes when their cards were first asked for: how much better a pass left the humans than a fail, in resources at 8 (`PositionValue`). A check is flipped where its result would have been another without the hidden Cylons' cards.

| Stakes | Checks | Passed | Partly passed | Cards in (mean) | Flipped by hidden Cylons |
|---|---|---|---|---|---|
| 0 to 1 | 1993 | 740 (37%) | 29 (1%) | 2.8 | 93 (5%) |
| 1 to 3 | 9131 | 3860 (42%) | 197 (2%) | 4.1 | 273 (3%) |
| 3 to 10 | 3341 | 1243 (37%) | 98 (3%) | 5.0 | 107 (3%) |
| 10 and more | 366 | 99 (27%) | 8 (2%) | 4.9 | 5 (1%) |

## Suspicion

How suspect the human bots found the players who were hidden Cylons and those who were humans, once a turn each (`Suspicion`), by the round.

| Rounds | Hidden Cylons (mean) | Humans (mean) | Readings |
|---|---|---|---|
| 1 to 3 | 0.29 | 0.21 | 187894 |
| 4 to 6 | 0.51 | 0.20 | 53091 |
| 7 to 9 | 0.59 | 0.19 | 11423 |
| 10 on | 0.66 | 0.34 | 8939 |

## Cylons

The players who held a "You Are a Cylon" card (a Cylon Leader not counted): how many revealed, how many of them at their execution, and how many were sent to the "Brig" while hidden.

| Hidden Cylons | Revealed | At their execution | Never revealed | Sent to the "Brig" while hidden | Of those, revealed later |
|---|---|---|---|---|---|
| 1449 | 1355 (94%) | 11 (1%) | 94 (6%) | 337 (23%) | 321 (95%) |

The reveals by the reason of the bot's answer (its numbers left out; `executed` for the reveal an execution brings, `unrecorded` where no bot answered), with the round and the distance they came at, and how often the Cylons won in the turn of the reveal:

| Reason | Reveals | Round (mean) | Distance (mean) | Cylons won that turn |
|---|---|---|---|---|
| reveal: # revealed against # hidden | 823 | 2.9 | 3.4 | 0 (0%) |
| reveal: a turn in the Brig | 194 | 4.8 | 4.2 | 0 (0%) |
| reveal: exposed, # | 163 | 3.3 | 3.6 | 0 (0%) |
| reveal: accused into the Brig | 95 | 3.7 | 3.6 | 0 (0%) |
| reveal: no way out of the Brig, # | 69 | 3.6 | 4.2 | 0 (0%) |
| executed | 11 | 1.8 | 1.7 | 0 (0%) |

| Power | Reveals | Round (mean) | Distance (mean) | Cylons won that turn |
|---|---|---|---|---|
| CYLON_CAN_PLACE_CENTURION | 181 | 3.4 | 3.5 | 0 (0%) |
| CYLON_DECREASE_JUMP_TRACK | 191 | 3.4 | 3.9 | 0 (0%) |
| CYLON_DRAW_TREACHERY_CARDS | 194 | 3.4 | 3.7 | 0 (0%) |
| CYLON_SEND_TO_BRIG | 199 | 3.0 | 3.3 | 0 (0%) |
| CYLON_DAMAGE_GALACTICA | 194 | 2.8 | 3.2 | 0 (0%) |
| CYLON_REDUCE_MORALE | 202 | 3.6 | 3.8 | 0 (0%) |
| CYLON_SEND_TO_SICKBAY | 194 | 3.4 | 3.8 | 0 (0%) |

## Findings

None.

## Fallbacks

None.

## Decisions

448787 bot answers, 1751 (0%) of them by the default policy. The 40 most frequent kinds (D a decision on that action, C a choice among those events):

| Kind | Answers | By policy |
|---|---|---|
| D PlayCardsIntoSkillCheckEvent | 73710 | cylon_leader skill check 2724<br>hidden_cylon skill check 4962<br>human skill check 54550<br>revealed_cylon skill check 11474<br> |
| D PlayCardsBeforeSkillCheckEvent | 60626 | cylon_leader skill check 1114<br>hidden_cylon skill check 4962<br>human skill check 54550<br> |
| D DrawSkillCardsEvent | 37655 | cylon_leader cards 880<br>cylon_leader intent 1<br>cylon_leader motive 4<br>hidden_cylon cards 3384<br>hidden_cylon intent 1<br>human cards 29598<br>human intent 28<br>revealed_cylon cards 3759<br> |
| C ActionEvent/NoOpEvent | 37450 | cylon_leader accuse 6<br>cylon_leader motive 2<br>cylon_leader turn 711<br>hidden_cylon accuse 40<br>hidden_cylon reveal 2449<br>hidden_cylon turn 155<br>human accuse 3416<br>human turn 26913<br>revealed_cylon cylon turn 3758<br> |
| D ActionEvent | 37014 | cylon_leader intent 701<br>hidden_cylon intent 2064<br>human intent 30488<br>revealed_cylon intent 3761<br> |
| D PlayInterruptCardEvent | 27695 | cylon_leader interrupt 151<br>hidden_cylon interrupt 3329<br>human interrupt 24215<br> |
| C MoveEvent/NoOpEvent | 17478 | cylon_leader accuse 3<br>cylon_leader turn 403<br>hidden_cylon accuse 115<br>hidden_cylon turn 1488<br>human accuse 534<br>human turn 11177<br>revealed_cylon cylon turn 3758<br> |
| D MoveEvent | 16251 | cylon_leader intent 356<br>hidden_cylon intent 1872<br>human intent 11931<br>revealed_cylon intent 2092<br> |
| D DiscardSkillCardsEvent | 14160 | cylon_leader cards 113<br>hidden_cylon cards 770<br>human cards 11848<br>revealed_cylon cards 1429<br> |
| D ActivateViperEvent | 12457 | cylon_leader intent 47<br>hidden_cylon intent 46<br>human intent 12364<br> |
| C ActivateViperEvent/NoOpEvent | 12293 | cylon_leader turn 46<br>hidden_cylon turn 54<br>human turn 12193<br> |
| C ChooseCrisisSectionEvent | 10660 | cylon_leader crisis 124<br>cylon_leader motive 1<br>hidden_cylon crisis 935<br>human crisis 9122<br>revealed_cylon crisis 478<br> |
| D PlaceCivilianShipEvent | 5702 | hidden_cylon combat 512<br>human combat 5190<br> |
| C ResolveCrisisCardEvent/SecretDestinyEvent | 5375 | hidden_cylon ability 408<br>human ability 4967<br> |
| D SelectCharacterEvent | 5267 | human setup 5267<br> |
| C ActivateRaiderAreaEvent | 4580 | cylon_leader combat 221<br>cylon_leader motive 1<br>hidden_cylon combat 221<br>human combat 2371<br>revealed_cylon combat 1766<br> |
| D Discard1MutinyCardEvent | 4437 | cylon_leader cards 99<br>cylon_leader intent 3<br>hidden_cylon cards 199<br>hidden_cylon intent 3<br>human cards 4126<br>human intent 7<br> |
| C MoveEvent/MovementAbilityEvent/NoOpEvent | 3986 | cylon_leader turn 221<br>hidden_cylon accuse 41<br>hidden_cylon turn 534<br>human accuse 115<br>human turn 3075<br> |
| C ResolveSkillCheckAbilityEvent | 3716 | cylon_leader ability 145<br>hidden_cylon ability 109<br>human ability 2881<br>revealed_cylon ability 581<br> |
| C GrantEvent | 3281 | cylon_leader turn 1<br>hidden_cylon turn 102<br>human turn 3178<br> |
| C FastLearnerEvent/NoOpEvent | 3144 | hidden_cylon ability 316<br>human ability 2828<br> |
| C BlindDevotionEvent/NoOpEvent | 2931 | hidden_cylon ability 277<br>human ability 2654<br> |
| C ChooseDestinationEvent | 2876 | hidden_cylon jump 265<br>human jump 2611<br> |
| C MovementAbilityEvent/NoOpEvent | 2592 | cylon_leader turn 15<br>hidden_cylon turn 126<br>human turn 2451<br> |
| C DamageGalacticaEvent/DamagePegasusEvent | 2458 | cylon_leader combat 94<br>hidden_cylon combat 195<br>human combat 1539<br>revealed_cylon combat 630<br> |
| C PlaceCrisisCardsEvent | 2285 | cylon_leader jump 1<br>hidden_cylon jump 77<br>human jump 2207<br> |
| D MovementAbilityEvent | 2041 | cylon_leader intent 18<br>hidden_cylon intent 131<br>human intent 1892<br> |
| C NoOpEvent/ReconEvent | 1904 | hidden_cylon ability 131<br>human ability 1773<br> |
| C DestroyCivilianShipEvent | 1810 | cylon_leader combat 80<br>hidden_cylon combat 104<br>human combat 868<br>revealed_cylon combat 758<br> |
| C DiscardSkillCardsEvent | 1759 | hidden_cylon cards 81<br>human cards 1678<br> |
| C ResolveCapricaCrisisCardEvent | 1701 | cylon_leader crisis 248<br>revealed_cylon crisis 1453<br> |
| C MementoEvent/NoOpEvent | 1580 | hidden_cylon ability 139<br>human ability 1441<br> |
| D ExploitAWeaknessEvent | 1546 | cylon_leader ability 49<br>hidden_cylon ability 46<br>human ability 1218<br>revealed_cylon ability 233<br> |
| C MysteriousIntuitionEvent/NoOpEvent | 1392 | hidden_cylon ability 152<br>human ability 1240<br> |
| C CommandAuthorityEvent/NoOpEvent | 1322 | hidden_cylon ability 171<br>human ability 1151<br> |
| C GiveLoyaltyCardsEvent | 1204 | revealed_cylon target 1204<br> |
| C NecessaryStepsEvent | 1112 | hidden_cylon ability 65<br>human ability 1047<br> |
| D UseRollAbilityEvent | 1073 | hidden_cylon interrupt 52<br>human interrupt 1021<br> |
| D LeaveBrigEvent | 1040 | cylon_leader motive 1<br>cylon_leader turn 11<br>hidden_cylon intent 1<br>hidden_cylon turn 10<br>human intent 16<br>human turn 1001<br> |
| C ActionEvent/ActivateViperEvent/NoOpEvent | 922 | cylon_leader turn 5<br>hidden_cylon reveal 7<br>human turn 910<br> |

The kinds the default policy answered, with the share of the kind's answers it gave:

| Kind | By the default policy | Of the kind |
|---|---|---|
| C ChooseADifferentPathEvent/ChooseCrisisSectionEvent | 247 | 247 (100%) |
| C LoseResourceEvent/NoOpEvent | 221 | 221 (100%) |
| C PlaceInSetupLocationEvent | 165 | 165 (100%) |
| C TreatmentGiveEvent | 164 | 164 (100%) |
| D TiebreakCardsBeforeSkillCheckEvent | 145 | 145 (100%) |
| C OrganizedLocationEvent | 62 | 62 (100%) |
| C DrawSkillCardsEvent/NoOpEvent | 59 | 59 (100%) |
| C LoseResourceEvent | 55 | 55 (90%) |
| C NoOpEvent/UseChiefOfStaffEvent | 52 | 52 (100%) |
| C MoveFromBrigEvent/NoOpEvent | 51 | 51 (100%) |
| C NoOpEvent/UseProbationEvent | 50 | 50 (100%) |
| D ChooseCrisisTargetEvent | 45 | 45 (21%) |
| C SkilledPoliticianChoiceEvent | 40 | 40 (100%) |
| C ChooseCharacterForBrigEvent/NoOpEvent | 25 | 25 (100%) |
| C DiscardHeldQuorumCardEvent/ProbationEvent | 23 | 23 (100%) |
| C IntolerantEvent/SendToBrigEvent | 23 | 23 (100%) |
| C Discard1MutinyCardEvent/NoOpEvent | 20 | 20 (100%) |
| C DestroyCylonShipsEvent | 19 | 19 (100%) |
| C AbusePowerChoiceEvent | 16 | 16 (100%) |
| D ChooseCharacterForBrigEvent | 16 | 16 (7%) |
| C DiscardHeldQuorumCardEvent/EstablishDogsvilleEvent | 15 | 15 (100%) |
| C DiscardHeldQuorumCardEvent/ExecutePrisonerEvent | 15 | 15 (100%) |
| C DiscardHeldQuorumCardEvent/FoodRationingEvent | 15 | 15 (100%) |
| C ConsultTheOracleEvent/DiscardHeldQuorumCardEvent | 14 | 14 (100%) |
| C ArrestOrderEvent/DiscardHeldQuorumCardEvent | 13 | 13 (100%) |
| C DiscardHeldQuorumCardEvent/InspirationalSpeechEvent | 13 | 13 (100%) |
| C DiscardHeldQuorumCardEvent/UnsavoryConnectionsEvent | 13 | 13 (100%) |
| C DiscardHeldQuorumCardEvent/EnactProductionQuotasEvent | 12 | 12 (100%) |
| C DiscardHeldQuorumCardEvent/ResignationEvent | 12 | 12 (100%) |
| D ReorderTopQuorumCardsEvent | 12 | 12 (100%) |
| C DamageHumanFighterEvent | 11 | 11 (100%) |
| C DiscardHeldQuorumCardEvent/PresidentialPardonEvent | 10 | 10 (100%) |
| C NoOpEvent/UseArbitratorEvent | 9 | 9 (100%) |
| C QuarantineChoiceEvent | 9 | 9 (100%) |
| C AcceptProphecyEvent/DiscardHeldQuorumCardEvent | 8 | 8 (100%) |
| C AssignMissionSpecialistEvent/DiscardHeldQuorumCardEvent | 8 | 8 (100%) |
| C DrawQuorumCardEvent/NoOpEvent/QuorumCardEvent | 8 | 8 (100%) |
| D GlimpseTheFaceOfGodPlaceEvent | 8 | 8 (100%) |
| C DiscardFromDestinyDeckEvent/NoOpEvent | 7 | 7 (100%) |
| C DiscardHeldQuorumCardEvent/ReleaseCylonMugshotsEvent | 7 | 7 (100%) |
| C AssignArbitratorEvent/DiscardHeldQuorumCardEvent | 6 | 6 (100%) |
| C AssignVicePresidentEvent/DiscardHeldQuorumCardEvent | 5 | 5 (100%) |
| C DiscardHeldQuorumCardEvent/ResourcesForGalacticaEvent | 5 | 5 (100%) |
| C DiscardFromDestinyDeckEvent | 4 | 4 (100%) |
| C CivilianSelfDefenseEvent/DiscardHeldQuorumCardEvent | 3 | 3 (100%) |
| C DiscardHeldQuorumCardEvent/EncourageMutinyEvent | 3 | 3 (100%) |
| C DiscardHeldQuorumCardEvent/PresidentialOrderEvent | 3 | 3 (100%) |
| D SetTheAgendaChoiceEvent | 2 | 2 (100%) |
| C AuthorizationOfBrutalForceEvent/DiscardHeldQuorumCardEvent | 1 | 1 (100%) |
| C HereticDiscardEvent | 1 | 1 (100%) |
| C ResolveFinalFiveCardEvent | 1 | 1 (100%) |

## Time

| | Median | 99th percentile | Most |
|---|---|---|---|
| A bot's answer | 0.04 ms | 0.63 ms | 59.88 ms |
| Folding its log | 0.06 ms | 0.29 ms | 27.92 ms |

<!-- arena:end -->
