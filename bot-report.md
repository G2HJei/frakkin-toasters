# Bot report

Written by `./gradlew :core:arena` (`agents/bots.md`, "Arena"): seeded games with a player per side, `default`
the default policy alone, `random` the fuzzer's answers. Notes go outside the markers.

<!-- arena:begin -->
## Run

2026-12-10 14:05 at `cffd08ca`, 200 games per player count (3-7, seeds 1 to 200), KOBOL, humans `steady`, Cylons `steady`, a cap of 300 rounds, in 1 min 22 s.

## Results

| Players | Games | Humans won | Cylons won | No ending | "Brig" stalls | Rounds (mean) | Distance (mean) |
|---|---|---|---|---|---|---|---|
| 3 | 200 | 12 (6%) | 188 (94%) | 0 | 0 | 10.8 | 6.0 |
| 4 | 200 | 12 (6%) | 188 (94%) | 0 | 0 | 6.6 | 5.9 |
| 5 | 200 | 6 (3%) | 194 (97%) | 0 | 0 | 5.3 | 5.7 |
| 6 | 200 | 8 (4%) | 192 (96%) | 0 | 0 | 4.2 | 5.9 |
| 7 | 200 | 5 (3%) | 195 (98%) | 0 | 0 | 3.7 | 5.8 |

## Endings

| Ending | 3 | 4 | 5 | 6 | 7 |
|---|---|---|---|---|---|
| Fuel at 0 | 5 | 5 | 3 | 2 | 9 |
| Food at 0 | 1 | 1 | 4 | 3 | 2 |
| Morale at 0 | 23 | 11 | 30 | 27 | 30 |
| Population at 0 | 100 | 108 | 99 | 100 | 96 |
| 6 damaged Galactica locations | 5 | 2 | 4 | 1 | 5 |
| Centurions at the end of the Boarding Party track | 19 | 24 | 25 | 27 | 18 |
| Kobol, the humans win | 12 | 12 | 6 | 8 | 5 |
| Kobol, a resource at 0 after the Personal Goals | 35 | 37 | 29 | 32 | 35 |

## Losses

Per game, each resource lost, the Skill Cards that left and reached the hands, the Mutiny Cards drawn and the players sent to the "Brig", by the events they happened in (the closest first, `<` the event it ran in), the 8 largest of each.

| What | Per game | In |
|---|---|---|
| Food lost | 3.58 | LoseResource < ChooseCrisisSection < ResolveCrisisCard 2.14<br>LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 0.87<br>LoseResource < ResolveCrisisRoll < ChooseCrisisSection 0.16<br>DamageGalactica < DamageBattlestar < AttackGalacticaResult 0.13<br>LoseResource < ResolveCrisisSection < ChooseCrisisSection 0.12<br>ChooseGalacticaDamageTokens < CylonPowerDamageGalactica < RevealCylon 0.04<br>DamageGalactica < DamageBattlestar < ResolveSkillCheckResult 0.03<br>DamageGalactica < DamageBattlestar < ResolveConsequences 0.03<br> |
| Fuel lost | 5.59 | LoseResource < ResolveDestinationCard < ChooseDestination 3.54<br>LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 0.51<br>LoseResource < ChooseCrisisSection < ResolveCrisisCard 0.50<br>DestroyCivilianShip < ActivateRaider < ActivateRaiderArea 0.47<br>LoseResource < ResolveCrisisRoll < ChooseCrisisSection 0.12<br>DamageGalactica < DamageBattlestar < AttackGalacticaResult 0.11<br>LoseResource < ResolveDestinationCard < DrawDestinationCards 0.09<br>ChooseGalacticaDamageTokens < CylonPowerDamageGalactica < RevealCylon 0.06<br> |
| Morale lost | 7.13 | LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 3.58<br>LoseResource < ChooseCrisisSection < ResolveCrisisCard 1.96<br>DestroyCivilianShip < ActivateRaider < ActivateRaiderArea 0.48<br>LoseResource < ResolveDestinationCard < ChooseDestination 0.22<br>LoseResource < CylonPowerReduceMorale < RevealCylon 0.15<br>LoseResource < ResolveCrisisSection < ChooseCrisisSection 0.11<br>LoseResource < ResolveCrisisRoll < ChooseCrisisSection 0.11<br>IronWill < DetermineSkillCheckResult < TotalSkillCheckStrength 0.09<br> |
| Mutiny Cards drawn | 7.63 | PersonalVices < ResolveSkillCheckAbility < DetermineSkillCheckAbilitiesOrder 1.99<br>ExploitAWeakness < ResolveSkillCheckAbility < DetermineSkillCheckAbilitiesOrder 1.63<br>PrepareForJumpStep < StartTurn < EndTurn 0.91<br>ResolveSkillCheckResult < DetermineSkillCheckResult < TotalSkillCheckStrength 0.48<br>ChooseCrisisSection < ResolveCrisisCard < CrisisStep 0.41<br>Move < MovementStep < StartTurn 0.36<br>RevealMutineer < CreateLoyaltyDeck < StartGame 0.26<br>RevealMutineer < DealLoyaltyCards < SleeperAgentPhase 0.22<br> |
| Population lost | 11.28 | DestroyCivilianShip < ActivateRaider < ActivateRaiderArea 5.70<br>FTLControlResult < FTLControl < ActionStep 2.05<br>LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 1.19<br>LoseResource < ChooseCrisisSection < ResolveCrisisCard 0.63<br>DrawAndDestroyCivilianShips < ResolveDestinationCard < ChooseDestination 0.20<br>DrawAndDestroyCivilianShips < ResolveSkillCheckResult < DetermineSkillCheckResult 0.17<br>DrawAndDestroyCivilianShips < ChooseCrisisSection < ResolveCrisisCard 0.16<br>LoseResource < ResolveDestinationCard < ChooseDestination 0.13<br> |
| Sent to the "Brig" | 2.90 | ResolveSkillCheckResult < DetermineSkillCheckResult < TotalSkillCheckStrength 0.54<br>DrawMutinyCard < PersonalVices < ResolveSkillCheckAbility 0.34<br>DrawMutinyCard < PrepareForJumpStep < StartTurn 0.34<br>DrawMutinyCard < ExploitAWeakness < ResolveSkillCheckAbility 0.32<br>SleeperAgent < SleeperAgentPhase < ObjectiveInstructions 0.26<br>ChooseCharacterForBrig < ResolveCrisisSectionThen < ChooseCrisisSection 0.16<br>CylonPowerSendToBrig < RevealCylon < ActionStep 0.14<br>DrawMutinyCard < ChooseCrisisSection < ResolveCrisisCard 0.13<br> |
| Skill Cards gained | 165.29 | DrawSkillCards < ReceiveSkillsStep < StartTurn 120.92<br>DrawSkillCards < ReceiveStartingSkills < StartGame 11.84<br>PersonalVices < ResolveSkillCheckAbility < DetermineSkillCheckAbilitiesOrder 7.53<br>DrawSkillCardsOfColor < ChooseCrisisSection < ResolveCrisisCard 3.30<br>DrawSkillCards < CloseInterruptWindow < OpenInterruptWindow 2.68<br>DrawSkillCards < ConsolidatePower < ActionStep 2.42<br>Memento < OfferMemento < DestroyCivilianShip 1.88<br>Memento < OfferMemento < LoseResource 1.46<br> |
| Skill Cards lost | 139.98 | PlayCardsIntoSkillCheck < ResolveCardsBeforeSkillCheck < RevealCardsBeforeSkillCheck 61.47<br>DiscardSkillCards < DiscardStep < StartTurn 15.45<br>EngineRoom < ActionStep < StartTurn 7.14<br>DiscardSkillCards < RevealCylon < ActionStep 7.12<br>Move < MovementStep < StartTurn 7.05<br>DiscardSkillCards < ChooseCrisisSection < ResolveCrisisCard 5.41<br>ExecutiveOrder < ActionStep < StartTurn 3.42<br>EngineRoom < Grant < ExecutiveOrder 3.18<br> |

The losses that emptied a resource, in the games that ended with it at 0:

| Resource and loss | Games |
|---|---|
| POPULATION DestroyCivilianShip < ActivateRaider < ActivateRaiderArea | 499 |
| MORALE LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult | 104 |
| POPULATION LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult | 48 |
| FUEL LoseResource < ResolveDestinationCard < ChooseDestination | 31 |
| MORALE DestroyCivilianShip < ActivateRaider < ActivateRaiderArea | 21 |
| MORALE LoseResource < ChooseCrisisSection < ResolveCrisisCard | 19 |
| FUEL DestroyCivilianShip < ActivateRaider < ActivateRaiderArea | 11 |
| POPULATION DestroyCivilianShip < DestroyCivilianShips < DrawAndDestroyCivilianShips | 11 |
| POPULATION DrawAndDestroyCivilianShips < ResolveDestinationCard < ChooseDestination | 8 |
| POPULATION DrawAndDestroyCivilianShips < ResolveSkillCheckResult < DetermineSkillCheckResult | 7 |
| FUEL LoseResource < ChooseCrisisSection < ResolveCrisisCard | 6 |
| FUEL LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult | 6 |

## Events

Per game, the 60 most frequent:

| Event | Per game |
|---|---|
| PlayCardsIntoSkillCheckEvent | 73.20 |
| OpenInterruptWindowEvent | 71.06 |
| PlayCardsBeforeSkillCheckEvent | 60.38 |
| ActivateRaiderEvent | 41.12 |
| DrawSkillCardsEvent | 37.48 |
| MovementStepEvent | 29.21 |
| ReceiveSkillsStepEvent | 29.21 |
| StartTurnEvent | 29.21 |
| ActionStepEvent | 29.21 |
| CrisisStepEvent | 29.18 |
| ActivateCylonShipsStepEvent | 29.18 |
| PrepareForJumpStepEvent | 29.04 |
| DiscardStepEvent | 29.03 |
| EndTurnEvent | 29.03 |
| RollDieEvent | 26.17 |
| DetermineSkillCheckAbilitiesOrderEvent | 23.86 |
| PlayInterruptCardEvent | 19.90 |
| ResolveCrisisCardEvent | 19.73 |
| NoOpEvent | 17.84 |
| CloseInterruptWindowEvent | 17.49 |
| MoveEvent | 16.52 |
| DiscardSkillCardsEvent | 15.19 |
| MakeSkillCheckEvent | 14.98 |
| ResolveSkillCheckResultEvent | 14.98 |
| EndSkillCheckEvent | 14.98 |
| IncreaseJumpPreparationEvent | 14.93 |
| PlayFromDestinyDeckEvent | 14.66 |
| ResolveCardsBeforeSkillCheckEvent | 14.66 |
| RevealCardsBeforeSkillCheckEvent | 14.66 |
| ShuffleAndDivideCardsEvent | 14.66 |
| DetermineSkillCheckResultEvent | 14.66 |
| TotalSkillCheckStrengthEvent | 14.66 |
| LoseResourceEvent | 14.28 |
| ActivateRaiderAreaEvent | 13.79 |
| ActivateRaiderAreasEvent | 13.79 |
| ResolveSkillCheckAbilityEvent | 13.73 |
| ChooseCrisisSectionEvent | 11.78 |
| ActivateRaidersEvent | 10.54 |
| GrantEvent | 10.37 |
| ResolveConsequencesEvent | 9.89 |
| AdvancePursuitTrackEvent | 8.02 |
| PlaceShipOnCylonFleetBoardEvent | 7.75 |
| DrawMutinyCardEvent | 7.63 |
| ActivateViperEvent | 6.47 |
| PlaceShipOnCylonFleetBoardResultEvent | 6.41 |
| DestroyCivilianShipEvent | 6.15 |
| LaunchViperEvent | 6.13 |
| DealLoyaltyCardsEvent | 5.97 |
| AttackGalacticaEvent | 5.95 |
| AttackGalacticaResultEvent | 5.95 |
| EngineRoomEvent | 5.85 |
| PlaceCivilianShipEvent | 5.80 |
| SelectCharacterEvent | 5.31 |
| DrawSkillCardsOfColorEvent | 4.40 |
| ActivateHeavyRaidersAndCenturionsEvent | 4.22 |
| ActivateCylonBasestarsEvent | 3.82 |
| ExecutiveOrderEvent | 3.81 |
| ResetActingPlayerEvent | 3.68 |
| ReturnVipersToReservesEvent | 3.42 |
| AttackCylonShipEvent | 3.23 |

## Skill checks

By their stakes when their cards were first asked for: how much better a pass left the humans than a fail, in resources at 8 (`PositionValue`). A check is flipped where its result would have been another without the hidden Cylons' cards.

| Stakes | Checks | Passed | Partly passed | Cards in (mean) | Flipped by hidden Cylons |
|---|---|---|---|---|---|
| 0 to 1 | 2118 | 799 (38%) | 35 (2%) | 2.9 | 114 (5%) |
| 1 to 3 | 8572 | 3703 (43%) | 221 (3%) | 4.3 | 285 (3%) |
| 3 to 10 | 3613 | 1227 (34%) | 93 (3%) | 4.7 | 127 (4%) |
| 10 and more | 358 | 87 (24%) | 10 (3%) | 4.4 | 3 (1%) |

## Suspicion

How suspect the human bots found the players who were hidden Cylons and those who were humans, once a turn each (`Suspicion`), by the round.

| Rounds | Hidden Cylons (mean) | Humans (mean) | Readings |
|---|---|---|---|
| 1 to 3 | 0.29 | 0.21 | 184509 |
| 4 to 6 | 0.53 | 0.22 | 59156 |
| 7 to 9 | 0.54 | 0.20 | 10860 |
| 10 on | 0.51 | 0.29 | 5319 |

## Cylons

The players who held a "You Are a Cylon" card (a Cylon Leader not counted): how many revealed, how many of them at their execution, and how many were sent to the "Brig" while hidden.

| Hidden Cylons | Revealed | At their execution | Never revealed | Sent to the "Brig" while hidden | Of those, revealed later |
|---|---|---|---|---|---|
| 1461 | 1358 (93%) | 16 (1%) | 103 (7%) | 244 (17%) | 227 (93%) |

The reveals by the reason of the bot's answer (its numbers left out; `executed` for the reveal an execution brings, `unrecorded` where no bot answered), with the round and the distance they came at, and how often the Cylons won in the turn of the reveal:

| Reason | Reveals | Round (mean) | Distance (mean) | Cylons won that turn |
|---|---|---|---|---|
| reveal: # revealed against # hidden | 878 | 2.8 | 3.5 | 1 (0%) |
| reveal: exposed, # | 168 | 3.7 | 3.8 | 0 (0%) |
| reveal: a turn in the Brig | 142 | 4.3 | 4.3 | 0 (0%) |
| reveal: accused into the Brig | 99 | 5.0 | 4.1 | 0 (0%) |
| reveal: no way out of the Brig, # | 54 | 3.8 | 4.4 | 0 (0%) |
| executed | 16 | 1.8 | 1.8 | 0 (0%) |
| reveal: nobody has revealed | 1 | 8.0 | 6.0 | 0 (0%) |

| Power | Reveals | Round (mean) | Distance (mean) | Cylons won that turn |
|---|---|---|---|---|
| CYLON_CAN_PLACE_CENTURION | 190 | 3.4 | 3.7 | 0 (0%) |
| CYLON_DECREASE_JUMP_TRACK | 182 | 3.3 | 3.9 | 1 (1%) |
| CYLON_DRAW_TREACHERY_CARDS | 205 | 3.6 | 3.8 | 0 (0%) |
| CYLON_SEND_TO_BRIG | 205 | 2.9 | 3.5 | 0 (0%) |
| CYLON_DAMAGE_GALACTICA | 190 | 2.9 | 3.3 | 0 (0%) |
| CYLON_REDUCE_MORALE | 196 | 3.5 | 3.8 | 0 (0%) |
| CYLON_SEND_TO_SICKBAY | 190 | 3.3 | 3.8 | 0 (0%) |

## Findings

None.

## Fallbacks

None.

## Decisions

435620 bot answers, 1847 (0%) of them by the default policy. The 40 most frequent kinds (D a decision on that action, C a choice among those events):

| Kind | Answers | By policy |
|---|---|---|
| D PlayCardsIntoSkillCheckEvent | 73196 | cylon_leader skill check 2821<br>hidden_cylon skill check 5305<br>human skill check 53905<br>revealed_cylon skill check 11165<br> |
| D PlayCardsBeforeSkillCheckEvent | 60376 | cylon_leader skill check 1166<br>hidden_cylon skill check 5305<br>human skill check 53905<br> |
| D ActionEvent | 37702 | cylon_leader intent 738<br>hidden_cylon intent 2192<br>human intent 30876<br>revealed_cylon intent 3896<br> |
| D DrawSkillCardsEvent | 37484 | cylon_leader cards 911<br>hidden_cylon cards 3487<br>hidden_cylon intent 1<br>human cards 29153<br>human intent 36<br>revealed_cylon cards 3896<br> |
| C ActionEvent/NoOpEvent | 36414 | cylon_leader accuse 7<br>cylon_leader motive 2<br>cylon_leader turn 740<br>hidden_cylon accuse 40<br>hidden_cylon reveal 2549<br>hidden_cylon turn 205<br>human accuse 2963<br>human turn 26012<br>revealed_cylon cylon turn 3896<br> |
| D PlayInterruptCardEvent | 19900 | cylon_leader interrupt 82<br>hidden_cylon interrupt 2363<br>human interrupt 17455<br> |
| C MoveEvent/NoOpEvent | 18866 | cylon_leader accuse 3<br>cylon_leader turn 404<br>hidden_cylon accuse 123<br>hidden_cylon turn 1618<br>human accuse 593<br>human turn 12229<br>revealed_cylon cylon turn 3896<br> |
| D MoveEvent | 16524 | cylon_leader intent 379<br>hidden_cylon intent 1933<br>human intent 11937<br>revealed_cylon intent 2275<br> |
| D DiscardSkillCardsEvent | 13290 | cylon_leader cards 120<br>hidden_cylon cards 784<br>human cards 10961<br>revealed_cylon cards 1425<br> |
| C ChooseCrisisSectionEvent | 11416 | cylon_leader crisis 130<br>hidden_cylon crisis 967<br>human crisis 9866<br>revealed_cylon crisis 453<br> |
| D ActivateViperEvent | 6468 | cylon_leader intent 42<br>hidden_cylon intent 67<br>human intent 6359<br> |
| C ActivateRaiderAreaEvent | 6403 | cylon_leader combat 268<br>hidden_cylon combat 233<br>human combat 3511<br>revealed_cylon combat 2391<br> |
| C ActivateViperEvent/NoOpEvent | 6043 | cylon_leader turn 44<br>hidden_cylon turn 74<br>human turn 5925<br> |
| C ResolveCrisisCardEvent/SecretDestinyEvent | 5832 | hidden_cylon ability 451<br>human ability 5381<br> |
| D PlaceCivilianShipEvent | 5798 | hidden_cylon combat 492<br>human combat 5306<br> |
| D SelectCharacterEvent | 5310 | human setup 5310<br> |
| C MoveEvent/MovementAbilityEvent/NoOpEvent | 4272 | cylon_leader accuse 2<br>cylon_leader turn 230<br>hidden_cylon accuse 37<br>hidden_cylon turn 587<br>human accuse 130<br>human turn 3286<br> |
| C MoveCivilianShipEvent/NoOpEvent | 3794 | cylon_leader combat 26<br>hidden_cylon combat 42<br>human combat 3726<br> |
| C ResolveSkillCheckAbilityEvent | 3760 | cylon_leader ability 136<br>hidden_cylon ability 111<br>human ability 2889<br>revealed_cylon ability 624<br> |
| C GrantEvent | 3129 | cylon_leader turn 2<br>hidden_cylon turn 136<br>human turn 2991<br> |
| C ActionEvent/ActivateViperEvent/NoOpEvent | 3098 | cylon_leader turn 1<br>hidden_cylon reveal 13<br>human turn 3084<br> |
| C ChooseDestinationEvent | 2991 | hidden_cylon jump 285<br>human jump 2706<br> |
| C FastLearnerEvent/NoOpEvent | 2990 | hidden_cylon ability 341<br>human ability 2649<br> |
| C BlindDevotionEvent/NoOpEvent | 2760 | hidden_cylon ability 323<br>human ability 2437<br> |
| C DamageGalacticaEvent/DamagePegasusEvent | 2719 | cylon_leader combat 78<br>cylon_leader motive 1<br>hidden_cylon combat 221<br>human combat 1776<br>revealed_cylon combat 643<br> |
| D Discard1MutinyCardEvent | 2569 | cylon_leader cards 92<br>cylon_leader intent 2<br>hidden_cylon cards 86<br>human cards 2386<br>human intent 3<br> |
| C PlaceCrisisCardsEvent | 2244 | hidden_cylon jump 86<br>human jump 2158<br> |
| D MovementAbilityEvent | 2118 | cylon_leader intent 23<br>hidden_cylon intent 168<br>human intent 1927<br> |
| C DestroyCivilianShipEvent | 2083 | cylon_leader combat 110<br>hidden_cylon combat 107<br>human combat 971<br>revealed_cylon combat 895<br> |
| C MovementAbilityEvent/NoOpEvent | 1920 | cylon_leader turn 14<br>hidden_cylon turn 103<br>human turn 1803<br> |
| C NoOpEvent/ReconEvent | 1833 | hidden_cylon ability 133<br>human ability 1700<br> |
| C DiscardSkillCardsEvent | 1758 | hidden_cylon cards 66<br>human cards 1692<br> |
| D ExploitAWeaknessEvent | 1660 | cylon_leader ability 40<br>cylon_leader motive 1<br>hidden_cylon ability 50<br>human ability 1311<br>revealed_cylon ability 258<br> |
| C MementoEvent/NoOpEvent | 1630 | hidden_cylon ability 116<br>human ability 1514<br> |
| C ResolveCapricaCrisisCardEvent | 1605 | cylon_leader crisis 245<br>revealed_cylon crisis 1360<br> |
| D LaunchViperEvent | 1546 | cylon_leader turn 1<br>hidden_cylon intent 6<br>hidden_cylon turn 13<br>human intent 9<br>human turn 1517<br> |
| C MysteriousIntuitionEvent/NoOpEvent | 1299 | hidden_cylon ability 160<br>human ability 1139<br> |
| C GiveLoyaltyCardsEvent | 1253 | revealed_cylon target 1253<br> |
| C CommandAuthorityEvent/NoOpEvent | 1213 | hidden_cylon ability 163<br>human ability 1050<br> |
| C NoOpEvent/ReturnAssaultRaptorEvent | 1020 | cylon_leader jump 11<br>hidden_cylon jump 19<br>human jump 961<br>revealed_cylon jump 29<br> |

The kinds the default policy answered, with the share of the kind's answers it gave:

| Kind | By the default policy | Of the kind |
|---|---|---|
| C ChooseADifferentPathEvent/ChooseCrisisSectionEvent | 256 | 256 (100%) |
| C LoseResourceEvent/NoOpEvent | 215 | 215 (100%) |
| C TreatmentGiveEvent | 175 | 175 (100%) |
| C PlaceInSetupLocationEvent | 167 | 167 (100%) |
| D TiebreakCardsBeforeSkillCheckEvent | 122 | 122 (100%) |
| C OrganizedLocationEvent | 76 | 76 (100%) |
| C DrawSkillCardsEvent/NoOpEvent | 70 | 70 (100%) |
| C NoOpEvent/UseChiefOfStaffEvent | 65 | 65 (100%) |
| C MoveFromBrigEvent/NoOpEvent | 64 | 64 (100%) |
| C LoseResourceEvent | 59 | 59 (89%) |
| D SetTheAgendaChoiceEvent | 56 | 56 (100%) |
| D ChooseCrisisTargetEvent | 46 | 46 (21%) |
| C DestroyCylonShipsEvent | 36 | 36 (100%) |
| C IntolerantEvent/SendToBrigEvent | 32 | 32 (100%) |
| C ChooseCharacterForBrigEvent/NoOpEvent | 30 | 30 (100%) |
| C NoOpEvent/UseProbationEvent | 28 | 28 (100%) |
| C AbusePowerChoiceEvent | 26 | 26 (100%) |
| C SkilledPoliticianChoiceEvent | 25 | 25 (100%) |
| C ArrestOrderEvent/DiscardHeldQuorumCardEvent | 21 | 21 (100%) |
| C DrawQuorumCardEvent/NoOpEvent/QuorumCardEvent | 20 | 20 (100%) |
| C QuarantineChoiceEvent | 19 | 19 (100%) |
| C DiscardHeldQuorumCardEvent/FoodRationingEvent | 17 | 17 (100%) |
| C Discard1MutinyCardEvent/NoOpEvent | 16 | 16 (100%) |
| D ReorderTopQuorumCardsEvent | 16 | 16 (100%) |
| C NoOpEvent/UseArbitratorEvent | 15 | 15 (100%) |
| C DiscardHeldQuorumCardEvent/ProbationEvent | 13 | 13 (100%) |
| C DiscardHeldQuorumCardEvent/ReleaseCylonMugshotsEvent | 13 | 13 (100%) |
| C DiscardHeldQuorumCardEvent/InspirationalSpeechEvent | 12 | 12 (100%) |
| C DiscardHeldQuorumCardEvent/UnsavoryConnectionsEvent | 12 | 12 (100%) |
| C AcceptProphecyEvent/DiscardHeldQuorumCardEvent | 11 | 11 (100%) |
| C DiscardHeldQuorumCardEvent/EnactProductionQuotasEvent | 11 | 11 (100%) |
| C DiscardHeldQuorumCardEvent/EstablishDogsvilleEvent | 11 | 11 (100%) |
| D ChooseCharacterForBrigEvent | 11 | 11 (4%) |
| C ConsultTheOracleEvent/DiscardHeldQuorumCardEvent | 10 | 10 (100%) |
| C DiscardHeldQuorumCardEvent/ExecutePrisonerEvent | 8 | 8 (100%) |
| C AuthorizationOfBrutalForceEvent/DiscardHeldQuorumCardEvent | 7 | 7 (100%) |
| C DiscardFromDestinyDeckEvent | 7 | 7 (100%) |
| C DiscardHeldQuorumCardEvent/ResourcesForGalacticaEvent | 7 | 7 (100%) |
| C DiscardFromDestinyDeckEvent/NoOpEvent | 6 | 6 (100%) |
| D GlimpseTheFaceOfGodPlaceEvent | 6 | 6 (100%) |
| C AssignArbitratorEvent/DiscardHeldQuorumCardEvent | 5 | 5 (100%) |
| C DiscardHeldQuorumCardEvent/EncourageMutinyEvent | 5 | 5 (100%) |
| C AssignMissionSpecialistEvent/DiscardHeldQuorumCardEvent | 4 | 4 (100%) |
| C DiscardHeldQuorumCardEvent/ResignationEvent | 4 | 4 (100%) |
| C AssignVicePresidentEvent/DiscardHeldQuorumCardEvent | 3 | 3 (100%) |
| C CivilianSelfDefenseEvent/DiscardHeldQuorumCardEvent | 3 | 3 (100%) |
| C DiscardHeldQuorumCardEvent/PresidentialPardonEvent | 3 | 3 (100%) |
| C DiscardHeldQuorumCardEvent/PresidentialOrderEvent | 2 | 2 (100%) |
| C HereticDiscardEvent | 1 | 1 (100%) |

## Time

| | Median | 99th percentile | Most |
|---|---|---|---|
| A bot's answer | 0.04 ms | 0.64 ms | 35.21 ms |
| Folding its log | 0.06 ms | 0.27 ms | 26.59 ms |

<!-- arena:end -->
