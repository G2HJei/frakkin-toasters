# Bot report

Written by `./gradlew :core:arena` (`agents/bots.md`, "Arena"): seeded games with a player per side, `default`
the default policy alone, `random` the fuzzer's answers. Notes go outside the markers.

<!-- arena:begin -->
## Run

2026-12-11 11:49 at `8f93e5cd`, 200 games per player count (3-7, seeds 1 to 200), KOBOL, humans `steady`, Cylons `steady`, a cap of 300 rounds, in 1 min 39 s.

## Results

| Players | Games | Humans won | Cylons won | No ending | "Brig" stalls | Rounds (mean) | Distance (mean) |
|---|---|---|---|---|---|---|---|
| 3 | 200 | 18 (9%) | 182 (91%) | 0 | 0 | 11.0 | 6.1 |
| 4 | 200 | 22 (11%) | 178 (89%) | 0 | 0 | 7.7 | 6.6 |
| 5 | 200 | 8 (4%) | 192 (96%) | 0 | 0 | 5.6 | 5.8 |
| 6 | 200 | 13 (7%) | 187 (94%) | 0 | 0 | 4.5 | 6.4 |
| 7 | 200 | 8 (4%) | 192 (96%) | 0 | 0 | 4.0 | 6.0 |

## Endings

| Ending | 3 | 4 | 5 | 6 | 7 |
|---|---|---|---|---|---|
| Fuel at 0 | 5 | 8 | 10 | 10 | 10 |
| Food at 0 | 3 | 1 | 2 | 2 | 4 |
| Morale at 0 | 31 | 24 | 26 | 22 | 36 |
| Population at 0 | 52 | 61 | 72 | 67 | 72 |
| 6 damaged Galactica locations | 19 | 6 | 8 | 5 | 8 |
| Centurions at the end of the Boarding Party track | 30 | 34 | 40 | 41 | 28 |
| Kobol, the humans win | 18 | 22 | 8 | 13 | 8 |
| Kobol, a resource at 0 after the Personal Goals | 42 | 44 | 34 | 40 | 34 |

## Losses

Per game, each resource lost, the Skill Cards that left and reached the hands, the Mutiny Cards drawn and the players sent to the "Brig", by the events they happened in (the closest first, `<` the event it ran in), the 8 largest of each.

| What | Per game | In |
|---|---|---|
| Food lost | 3.84 | LoseResource < ChooseCrisisSection < ResolveCrisisCard 2.15<br>LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 0.99<br>DamageGalactica < DamageBattlestar < AttackGalacticaResult 0.22<br>LoseResource < ResolveCrisisRoll < ChooseCrisisSection 0.15<br>LoseResource < ResolveCrisisSection < ChooseCrisisSection 0.14<br>ChooseGalacticaDamageTokens < CylonPowerDamageGalactica < RevealCylon 0.05<br>DamageGalactica < DamageBattlestar < ResolveSkillCheckResult 0.03<br>DamageGalactica < DamageBattlestar < ResolveConsequences 0.03<br> |
| Fuel lost | 5.96 | LoseResource < ResolveDestinationCard < ChooseDestination 3.68<br>LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 0.62<br>LoseResource < ChooseCrisisSection < ResolveCrisisCard 0.56<br>DestroyCivilianShip < ActivateRaider < ActivateRaiderArea 0.40<br>DamageGalactica < DamageBattlestar < AttackGalacticaResult 0.22<br>LoseResource < ResolveCrisisRoll < ChooseCrisisSection 0.12<br>LoseResource < ResolveDestinationCard < DrawDestinationCards 0.10<br>ChooseGalacticaDamageTokens < CylonPowerDamageGalactica < RevealCylon 0.06<br> |
| Morale lost | 7.56 | LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 3.97<br>LoseResource < ChooseCrisisSection < ResolveCrisisCard 2.04<br>DestroyCivilianShip < ActivateRaider < ActivateRaiderArea 0.40<br>LoseResource < ResolveDestinationCard < ChooseDestination 0.25<br>LoseResource < CylonPowerReduceMorale < RevealCylon 0.14<br>LoseResource < ResolveCrisisSection < ChooseCrisisSection 0.12<br>LoseResource < ResolveCrisisRoll < ChooseCrisisSection 0.11<br>IronWill < DetermineSkillCheckResult < TotalSkillCheckStrength 0.09<br> |
| Mutiny Cards drawn | 8.17 | PersonalVices < ResolveSkillCheckAbility < DetermineSkillCheckAbilitiesOrder 2.18<br>ExploitAWeakness < ResolveSkillCheckAbility < DetermineSkillCheckAbilitiesOrder 1.65<br>PrepareForJumpStep < StartTurn < EndTurn 1.03<br>ResolveSkillCheckResult < DetermineSkillCheckResult < TotalSkillCheckStrength 0.56<br>ChooseCrisisSection < ResolveCrisisCard < CrisisStep 0.47<br>Move < MovementStep < StartTurn 0.34<br>RevealMutineer < CreateLoyaltyDeck < StartGame 0.26<br>RevealMutineer < DealLoyaltyCards < SleeperAgentPhase 0.21<br> |
| Population lost | 10.13 | DestroyCivilianShip < ActivateRaider < ActivateRaiderArea 4.63<br>FTLControlResult < FTLControl < ActionStep 1.69<br>LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 1.31<br>LoseResource < ChooseCrisisSection < ResolveCrisisCard 0.71<br>DrawAndDestroyCivilianShips < ResolveSkillCheckResult < DetermineSkillCheckResult 0.23<br>DrawAndDestroyCivilianShips < ResolveDestinationCard < ChooseDestination 0.21<br>DrawAndDestroyCivilianShips < ChooseCrisisSection < ResolveCrisisCard 0.18<br>LoseResource < ResolveDestinationCard < ChooseDestination 0.14<br> |
| Sent to the "Brig" | 3.11 | ResolveSkillCheckResult < DetermineSkillCheckResult < TotalSkillCheckStrength 0.46<br>DrawMutinyCard < PrepareForJumpStep < StartTurn 0.39<br>DrawMutinyCard < PersonalVices < ResolveSkillCheckAbility 0.39<br>DrawMutinyCard < ExploitAWeakness < ResolveSkillCheckAbility 0.39<br>SleeperAgent < SleeperAgentPhase < ObjectiveInstructions 0.27<br>DrawMutinyCard < ChooseCrisisSection < ResolveCrisisCard 0.15<br>CylonPowerSendToBrig < RevealCylon < ActionStep 0.14<br>ChooseCharacterForBrig < ResolveCrisisSectionThen < ChooseCrisisSection 0.14<br> |
| Skill Cards gained | 176.62 | DrawSkillCards < ReceiveSkillsStep < StartTurn 127.74<br>DrawSkillCards < ReceiveStartingSkills < StartGame 11.84<br>PersonalVices < ResolveSkillCheckAbility < DetermineSkillCheckAbilitiesOrder 8.12<br>DrawSkillCardsOfColor < ChooseCrisisSection < ResolveCrisisCard 3.80<br>DrawSkillCards < ResolveCardsBeforeSkillCheck < RevealCardsBeforeSkillCheck 3.64<br>DrawSkillCards < CloseInterruptWindow < OpenInterruptWindow 2.08<br>DrawSkillCards < ConsolidatePower < ActionStep 1.98<br>Memento < OfferMemento < LoseResource 1.61<br> |
| Skill Cards lost | 151.22 | PlayCardsIntoSkillCheck < ResolveCardsBeforeSkillCheck < RevealCardsBeforeSkillCheck 69.34<br>DiscardSkillCards < DiscardStep < StartTurn 12.91<br>DiscardSkillCards < RevealCylon < ActionStep 6.50<br>Move < MovementStep < StartTurn 6.04<br>DiscardSkillCards < ChooseCrisisSection < ResolveCrisisCard 5.97<br>EngineRoom < ActionStep < StartTurn 5.52<br>ExecutiveOrder < ActionStep < StartTurn 4.10<br>PlayCardsBeforeSkillCheck < MakeSkillCheck < ResolveCrisisCard 3.44<br> |

The losses that emptied a resource, in the games that ended with it at 0:

| Resource and loss | Games |
|---|---|
| POPULATION DestroyCivilianShip < ActivateRaider < ActivateRaiderArea | 311 |
| MORALE LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult | 142 |
| POPULATION LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult | 49 |
| FUEL LoseResource < ResolveDestinationCard < ChooseDestination | 36 |
| MORALE LoseResource < ChooseCrisisSection < ResolveCrisisCard | 28 |
| FUEL DamageGalactica < DamageBattlestar < AttackGalacticaResult | 17 |
| MORALE DestroyCivilianShip < ActivateRaider < ActivateRaiderArea | 17 |
| FUEL DestroyCivilianShip < ActivateRaider < ActivateRaiderArea | 14 |
| FUEL LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult | 13 |
| FOOD DamageGalactica < DamageBattlestar < AttackGalacticaResult | 9 |
| POPULATION DrawAndDestroyCivilianShips < ResolveSkillCheckResult < DetermineSkillCheckResult | 9 |
| POPULATION LoseResource < ResolveCrisisRoll < ChooseCrisisSection | 6 |

## Actions

Per game, what the humans and the Cylons did with their actions (an action's decision, its option, a viper's activation by its kind), the 40 most frequent; `no action` where the bot let one go:

| Action | Humans | Cylons |
|---|---|---|
| EngineRoom | 4.52 | 0.01 |
| ExecutiveOrder | 4.35 | 0.15 |
| Brig | 3.47 | 0.11 |
| Command | 3.32 | 0.06 |
| ActivateViper: launch | 3.04 | 0.07 |
| ActivateViper: escort | 2.57 | 0.04 |
| CagPilotAction | 2.22 | 0.00 |
| CylonFleet | 0.00 | 2.19 |
| ActivateViper: move | 1.99 | 0.04 |
| HangarDeck | 1.96 | 0.02 |
| ActivateViper: attack | 1.92 | 0.01 |
| CapricaDrawAndResolveCrisisCards | 0.00 | 1.74 |
| LaunchNuke | 1.66 | 0.04 |
| FTLControl | 1.58 | 0.02 |
| ConsolidatePower | 1.42 | 0.06 |
| RevealCylon | 0.00 | 1.37 |
| no action | 0.45 | 0.73 |
| RevealPersonalGoal | 1.05 | 0.00 |
| CapricaPlaySuperCrisisCard | 0.00 | 0.97 |
| LaunchScout | 0.86 | 0.08 |
| Communications | 0.79 | 0.04 |
| UnorthodoxPlan | 0.77 | 0.02 |
| PresidentTitleAction | 0.64 | 0.04 |
| AdmiralsQuarters | 0.55 | 0.04 |
| WeaponsControl | 0.48 | 0.05 |
| MaximumFirepower | 0.49 | 0.00 |
| CombatVeteran | 0.38 | 0.01 |
| PresidentsOffice | 0.36 | 0.00 |
| ScoutForFuel | 0.33 | 0.01 |
| MainBatteries | 0.30 | 0.03 |
| ResearchLab | 0.25 | 0.03 |
| FullThrottle | 0.23 | 0.00 |
| PopularInfluence | 0.21 | 0.01 |
| WeaponsArmed | 0.21 | 0.01 |
| BuildNuke | 0.20 | 0.00 |
| Treatment | 0.18 | 0.01 |
| PassCagTitle | 0.14 | 0.05 |
| InspirationalSpeech | 0.16 | 0.01 |
| TheStrongSurvive | 0.14 | 0.00 |
| RaptorSpecialist | 0.13 | 0.01 |

## Events

Per game, the 60 most frequent:

| Event | Per game |
|---|---|
| OpenInterruptWindowEvent | 94.62 |
| PlayCardsIntoSkillCheckEvent | 83.63 |
| PlayCardsBeforeSkillCheckEvent | 68.40 |
| ActivateRaiderEvent | 49.48 |
| DrawSkillCardsEvent | 41.12 |
| RollDieEvent | 36.91 |
| MovementStepEvent | 31.24 |
| ReceiveSkillsStepEvent | 31.24 |
| StartTurnEvent | 31.24 |
| ActionStepEvent | 31.24 |
| CrisisStepEvent | 31.15 |
| ActivateCylonShipsStepEvent | 31.14 |
| PrepareForJumpStepEvent | 30.96 |
| DiscardStepEvent | 30.92 |
| EndTurnEvent | 30.92 |
| PlayInterruptCardEvent | 26.78 |
| DetermineSkillCheckAbilitiesOrderEvent | 25.38 |
| CloseInterruptWindowEvent | 23.24 |
| ResolveCrisisCardEvent | 21.78 |
| NoOpEvent | 20.12 |
| MoveEvent | 17.52 |
| MakeSkillCheckEvent | 17.17 |
| ResolveSkillCheckResultEvent | 17.17 |
| EndSkillCheckEvent | 17.16 |
| ResolveCardsBeforeSkillCheckEvent | 16.85 |
| RevealCardsBeforeSkillCheckEvent | 16.85 |
| ShuffleAndDivideCardsEvent | 16.85 |
| DetermineSkillCheckResultEvent | 16.85 |
| TotalSkillCheckStrengthEvent | 16.85 |
| PlayFromDestinyDeckEvent | 16.85 |
| IncreaseJumpPreparationEvent | 15.96 |
| ActivateRaiderAreaEvent | 15.79 |
| ActivateRaiderAreasEvent | 15.79 |
| LoseResourceEvent | 15.42 |
| DiscardSkillCardsEvent | 15.00 |
| ResolveSkillCheckAbilityEvent | 14.61 |
| GrantEvent | 14.22 |
| ChooseCrisisSectionEvent | 12.95 |
| ActivateRaidersEvent | 11.83 |
| AttackGalacticaEvent | 11.42 |
| AttackGalacticaResultEvent | 11.42 |
| ResolveConsequencesEvent | 11.33 |
| ActivateViperEvent | 9.67 |
| AdvancePursuitTrackEvent | 8.44 |
| DrawMutinyCardEvent | 8.17 |
| PlaceShipOnCylonFleetBoardEvent | 8.14 |
| PlaceShipOnCylonFleetBoardResultEvent | 6.77 |
| LaunchViperEvent | 6.66 |
| DealLoyaltyCardsEvent | 6.33 |
| PlaceCivilianShipEvent | 6.32 |
| SelectCharacterEvent | 5.32 |
| AttackViperEvent | 5.18 |
| AttackViperResultEvent | 5.18 |
| DestroyCivilianShipEvent | 5.00 |
| DrawSkillCardsOfColorEvent | 4.87 |
| EngineRoomEvent | 4.74 |
| ActivateHeavyRaidersAndCenturionsEvent | 4.71 |
| ExecutiveOrderEvent | 4.64 |
| AttackCylonShipEvent | 4.52 |
| AttackCylonShipResultEvent | 4.52 |

## Skill checks

By their stakes when their cards were first asked for: how much better a pass left the humans than a fail, in resources at 8 (`PositionValue`). A check is flipped where its result would have been another without the hidden Cylons' cards.

| Stakes | Checks | Passed | Partly passed | Cards in (mean) | Flipped by hidden Cylons |
|---|---|---|---|---|---|
| 0 to 1 | 2223 | 817 (37%) | 41 (2%) | 3.0 | 199 (9%) |
| 1 to 3 | 10038 | 4109 (41%) | 244 (2%) | 4.1 | 436 (4%) |
| 3 to 10 | 4172 | 1468 (35%) | 128 (3%) | 4.8 | 121 (3%) |
| 10 and more | 420 | 100 (24%) | 12 (3%) | 4.5 | 3 (1%) |

## Suspicion

How suspect the human bots found the players who were hidden Cylons and those who were humans, once a turn each (`Suspicion`), by the round.

| Rounds | Hidden Cylons (mean) | Humans (mean) | Readings |
|---|---|---|---|
| 1 to 3 | 0.25 | 0.18 | 191144 |
| 4 to 6 | 0.48 | 0.17 | 66401 |
| 7 to 9 | 0.56 | 0.10 | 15715 |
| 10 on | 0.40 | 0.13 | 6237 |

## Cylons

The players who held a "You Are a Cylon" card (a Cylon Leader not counted): how many revealed, how many of them at their execution, and how many were sent to the "Brig" while hidden.

| Hidden Cylons | Revealed | At their execution | Never revealed | Sent to the "Brig" while hidden | Of those, revealed later |
|---|---|---|---|---|---|
| 1484 | 1390 (94%) | 20 (1%) | 94 (6%) | 273 (18%) | 251 (92%) |

The reveals by the reason of the bot's answer (its numbers left out; `executed` for the reveal an execution brings, `unrecorded` where no bot answered), with the round and the distance they came at, and how often the Cylons won in the turn of the reveal:

| Reason | Reveals | Round (mean) | Distance (mean) | Cylons won that turn |
|---|---|---|---|---|
| reveal: # revealed against # hidden | 842 | 3.1 | 3.6 | 0 (0%) |
| reveal: exposed, # | 237 | 3.5 | 3.7 | 0 (0%) |
| reveal: a turn in the Brig | 140 | 4.2 | 4.3 | 0 (0%) |
| reveal: accused into the Brig | 87 | 3.8 | 3.9 | 0 (0%) |
| reveal: no way out of the Brig, # | 63 | 3.7 | 4.8 | 0 (0%) |
| executed | 20 | 2.7 | 3.0 | 0 (0%) |
| reveal: it wins now | 1 | 5.0 | 5.0 | 0 (0%) |

| Power | Reveals | Round (mean) | Distance (mean) | Cylons won that turn |
|---|---|---|---|---|
| CYLON_CAN_PLACE_CENTURION | 196 | 3.4 | 3.8 | 0 (0%) |
| CYLON_DECREASE_JUMP_TRACK | 192 | 3.3 | 3.8 | 0 (0%) |
| CYLON_DRAW_TREACHERY_CARDS | 211 | 3.6 | 4.0 | 0 (0%) |
| CYLON_SEND_TO_BRIG | 212 | 3.1 | 3.5 | 0 (0%) |
| CYLON_DAMAGE_GALACTICA | 185 | 2.9 | 3.2 | 0 (0%) |
| CYLON_REDUCE_MORALE | 198 | 3.5 | 3.9 | 0 (0%) |
| CYLON_SEND_TO_SICKBAY | 196 | 3.6 | 3.8 | 0 (0%) |

## Findings

None.

## Fallbacks

None.

## Decisions

495227 bot answers, 1795 (0%) of them by the default policy. The 40 most frequent kinds (D a decision on that action, C a choice among those events):

| Kind | Answers | By policy |
|---|---|---|
| D PlayCardsIntoSkillCheckEvent | 83630 | cylon_leader skill check 3142<br>hidden_cylon skill check 5729<br>human skill check 61414<br>revealed_cylon skill check 13345<br> |
| D PlayCardsBeforeSkillCheckEvent | 68399 | cylon_leader skill check 1256<br>hidden_cylon skill check 5729<br>human skill check 61414<br> |
| D ActionEvent | 42389 | cylon_leader intent 802<br>hidden_cylon intent 2260<br>human intent 34900<br>revealed_cylon intent 4427<br> |
| D DrawSkillCardsEvent | 41118 | cylon_leader cards 1004<br>cylon_leader motive 1<br>hidden_cylon cards 3709<br>human cards 31978<br>revealed_cylon cards 4426<br> |
| C ActionEvent/NoOpEvent | 37071 | cylon_leader accuse 8<br>cylon_leader motive 3<br>cylon_leader turn 793<br>hidden_cylon accuse 56<br>hidden_cylon reveal 2664<br>hidden_cylon turn 179<br>human accuse 3556<br>human turn 25389<br>revealed_cylon cylon turn 4423<br> |
| D PlayInterruptCardEvent | 26785 | cylon_leader interrupt 170<br>cylon_leader motive 1<br>hidden_cylon interrupt 2408<br>human interrupt 24206<br> |
| C MoveEvent/NoOpEvent | 20886 | cylon_leader accuse 9<br>cylon_leader turn 441<br>hidden_cylon accuse 175<br>hidden_cylon turn 1734<br>human accuse 497<br>human turn 13607<br>revealed_cylon cylon turn 4423<br> |
| D MoveEvent | 17516 | cylon_leader intent 447<br>hidden_cylon intent 2053<br>human intent 12514<br>revealed_cylon intent 2502<br> |
| D DiscardSkillCardsEvent | 13211 | cylon_leader cards 126<br>hidden_cylon cards 798<br>human cards 10829<br>revealed_cylon cards 1458<br> |
| C ChooseCrisisSectionEvent | 12478 | cylon_leader crisis 147<br>hidden_cylon crisis 1072<br>human crisis 10765<br>revealed_cylon crisis 494<br> |
| D ActivateViperEvent | 9666 | cylon_leader intent 41<br>hidden_cylon intent 114<br>human intent 9511<br> |
| C ActionEvent/ActivateViperEvent/NoOpEvent | 8175 | cylon_leader turn 12<br>hidden_cylon reveal 83<br>human turn 8080<br> |
| C ActivateViperEvent/NoOpEvent | 8061 | cylon_leader turn 40<br>hidden_cylon turn 115<br>human turn 7906<br> |
| C ActivateRaiderAreaEvent | 7479 | cylon_leader combat 362<br>cylon_leader motive 1<br>hidden_cylon combat 252<br>human combat 4050<br>revealed_cylon combat 2814<br> |
| C ResolveCrisisCardEvent/SecretDestinyEvent | 6502 | hidden_cylon ability 448<br>human ability 6054<br> |
| D PlaceCivilianShipEvent | 6316 | hidden_cylon combat 635<br>human combat 5681<br> |
| D SelectCharacterEvent | 5320 | human setup 5320<br> |
| C MoveEvent/MovementAbilityEvent/NoOpEvent | 4686 | cylon_leader accuse 3<br>cylon_leader turn 262<br>hidden_cylon accuse 43<br>hidden_cylon turn 562<br>human accuse 111<br>human turn 3705<br> |
| C ResolveSkillCheckAbilityEvent | 3983 | cylon_leader ability 113<br>hidden_cylon ability 129<br>human ability 3156<br>revealed_cylon ability 585<br> |
| C GrantEvent | 3929 | cylon_leader turn 2<br>hidden_cylon turn 227<br>human turn 3700<br> |
| C DamageGalacticaEvent/DamagePegasusEvent | 3336 | cylon_leader combat 84<br>cylon_leader motive 2<br>hidden_cylon combat 219<br>human combat 2148<br>revealed_cylon combat 883<br> |
| C FastLearnerEvent/NoOpEvent | 3188 | hidden_cylon ability 356<br>human ability 2832<br> |
| C ChooseDestinationEvent | 3076 | cylon_leader jump 1<br>hidden_cylon jump 300<br>human jump 2775<br> |
| C BlindDevotionEvent/NoOpEvent | 3011 | hidden_cylon ability 322<br>human ability 2689<br> |
| D Discard1MutinyCardEvent | 2834 | cylon_leader cards 102<br>cylon_leader intent 1<br>hidden_cylon cards 110<br>hidden_cylon intent 3<br>human cards 2613<br>human intent 5<br> |
| D MovementAbilityEvent | 2543 | cylon_leader intent 16<br>hidden_cylon intent 121<br>human intent 2406<br> |
| C GrantedViperActivationEvent/NoOpEvent | 2434 | cylon_leader turn 3<br>hidden_cylon turn 8<br>human turn 2423<br> |
| C MoveCivilianShipEvent/NoOpEvent | 2174 | cylon_leader combat 20<br>hidden_cylon combat 79<br>human combat 2075<br> |
| C PlaceCrisisCardsEvent | 2123 | cylon_leader jump 1<br>hidden_cylon jump 77<br>human jump 2045<br> |
| D LaunchViperEvent | 2031 | cylon_leader turn 12<br>hidden_cylon intent 8<br>hidden_cylon turn 5<br>human intent 5<br>human turn 2001<br> |
| C NoOpEvent/ReturnAssaultRaptorEvent | 2003 | cylon_leader jump 8<br>hidden_cylon jump 25<br>human jump 1946<br>revealed_cylon jump 24<br> |
| C NoOpEvent/ReconEvent | 1906 | hidden_cylon ability 120<br>human ability 1786<br> |
| C DestroyCivilianShipEvent | 1884 | cylon_leader combat 111<br>hidden_cylon combat 80<br>human combat 835<br>revealed_cylon combat 858<br> |
| C DrawSkillCardsEvent/NoOpEvent | 1878 | cylon_leader cards 29<br>hidden_cylon cards 147<br>human cards 1702<br> |
| C ResolveCapricaCrisisCardEvent | 1742 | cylon_leader crisis 270<br>revealed_cylon crisis 1472<br> |
| D ExploitAWeaknessEvent | 1711 | cylon_leader ability 50<br>hidden_cylon ability 61<br>human ability 1371<br>revealed_cylon ability 229<br> |
| C MovementAbilityEvent/NoOpEvent | 1673 | cylon_leader turn 6<br>hidden_cylon turn 92<br>human turn 1575<br> |
| C DiscardSkillCardsEvent | 1649 | hidden_cylon cards 67<br>human cards 1582<br> |
| C MysteriousIntuitionEvent/NoOpEvent | 1527 | hidden_cylon ability 167<br>human ability 1360<br> |
| C MementoEvent/NoOpEvent | 1500 | hidden_cylon ability 108<br>human ability 1392<br> |

The kinds the default policy answered, with the share of the kind's answers it gave:

| Kind | By the default policy | Of the kind |
|---|---|---|
| C ChooseADifferentPathEvent/ChooseCrisisSectionEvent | 272 | 272 (100%) |
| C LoseResourceEvent/NoOpEvent | 227 | 227 (100%) |
| C PlaceInSetupLocationEvent | 167 | 167 (100%) |
| C TreatmentGiveEvent | 163 | 163 (100%) |
| C NoOpEvent/UseChiefOfStaffEvent | 118 | 118 (100%) |
| C OrganizedLocationEvent | 118 | 118 (100%) |
| D SetTheAgendaChoiceEvent | 73 | 73 (100%) |
| D ChooseCrisisTargetEvent | 64 | 64 (23%) |
| C LoseResourceEvent | 57 | 57 (98%) |
| C MoveFromBrigEvent/NoOpEvent | 55 | 55 (100%) |
| C SkilledPoliticianChoiceEvent | 45 | 45 (100%) |
| C ChooseCharacterForBrigEvent/NoOpEvent | 43 | 43 (100%) |
| C AbusePowerChoiceEvent | 36 | 36 (100%) |
| D ReorderTopQuorumCardsEvent | 31 | 31 (100%) |
| C DestroyCylonShipsEvent | 29 | 29 (100%) |
| C Discard1MutinyCardEvent/NoOpEvent | 28 | 28 (100%) |
| C ArrestOrderEvent/DiscardHeldQuorumCardEvent | 23 | 23 (100%) |
| C IntolerantEvent/SendToBrigEvent | 18 | 18 (100%) |
| C DiscardHeldQuorumCardEvent/FoodRationingEvent | 16 | 16 (100%) |
| C DiscardHeldQuorumCardEvent/EstablishDogsvilleEvent | 15 | 15 (100%) |
| C DiscardHeldQuorumCardEvent/InspirationalSpeechEvent | 15 | 15 (100%) |
| D ChooseCharacterForBrigEvent | 15 | 15 (6%) |
| C NoOpEvent/UseProbationEvent | 12 | 12 (100%) |
| C DiscardHeldQuorumCardEvent/ProbationEvent | 11 | 11 (100%) |
| C DiscardHeldQuorumCardEvent/EnactProductionQuotasEvent | 10 | 10 (100%) |
| C ConsultTheOracleEvent/DiscardHeldQuorumCardEvent | 9 | 9 (100%) |
| C DiscardHeldQuorumCardEvent/PresidentialPardonEvent | 9 | 9 (100%) |
| C DrawQuorumCardEvent/NoOpEvent/QuorumCardEvent | 9 | 9 (100%) |
| C QuarantineChoiceEvent | 9 | 9 (100%) |
| C DiscardHeldQuorumCardEvent/ReleaseCylonMugshotsEvent | 8 | 8 (100%) |
| C DiscardHeldQuorumCardEvent/UnsavoryConnectionsEvent | 8 | 8 (100%) |
| C AcceptProphecyEvent/DiscardHeldQuorumCardEvent | 7 | 7 (100%) |
| C DiscardFromDestinyDeckEvent | 7 | 7 (100%) |
| C DiscardFromDestinyDeckEvent/NoOpEvent | 6 | 6 (100%) |
| C NoOpEvent/UseArbitratorEvent | 6 | 6 (100%) |
| D GlimpseTheFaceOfGodPlaceEvent | 6 | 6 (100%) |
| C AssignVicePresidentEvent/DiscardHeldQuorumCardEvent | 5 | 5 (100%) |
| C AuthorizationOfBrutalForceEvent/DiscardHeldQuorumCardEvent | 5 | 5 (100%) |
| C DamageHumanFighterEvent | 5 | 5 (100%) |
| C DiscardHeldQuorumCardEvent/EncourageMutinyEvent | 5 | 5 (100%) |
| C DiscardHeldQuorumCardEvent/ExecutePrisonerEvent | 5 | 5 (100%) |
| C DiscardHeldQuorumCardEvent/ResourcesForGalacticaEvent | 5 | 5 (100%) |
| C AssignArbitratorEvent/DiscardHeldQuorumCardEvent | 4 | 4 (100%) |
| C DiscardHeldQuorumCardEvent/PresidentialOrderEvent | 4 | 4 (100%) |
| C DiscardHeldQuorumCardEvent/ResignationEvent | 4 | 4 (100%) |
| C CivilianSelfDefenseEvent/DiscardHeldQuorumCardEvent | 3 | 3 (100%) |
| C AssignMissionSpecialistEvent/DiscardHeldQuorumCardEvent | 2 | 2 (100%) |
| C AssignChiefOfStaffEvent/DiscardHeldQuorumCardEvent | 1 | 1 (100%) |
| C HereticDiscardEvent | 1 | 1 (100%) |
| C ResolveFinalFiveCardEvent | 1 | 1 (100%) |

## Time

| | Median | 99th percentile | Most |
|---|---|---|---|
| A bot's answer | 0.04 ms | 0.75 ms | 35.97 ms |
| Folding its log | 0.06 ms | 0.28 ms | 26.79 ms |

<!-- arena:end -->
