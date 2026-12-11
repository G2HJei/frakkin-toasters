# Bot report

Written by `./gradlew :core:arena` (`agents/bots.md`, "Arena"): seeded games with a player per side, `default`
the default policy alone, `random` the fuzzer's answers. Notes go outside the markers.

<!-- arena:begin -->
## Run

2026-12-11 07:52 at `bb9da068`, 200 games per player count (3-7, seeds 1 to 200), KOBOL, humans `steady`, Cylons `steady`, a cap of 300 rounds, in 1 min 37 s.

## Results

| Players | Games | Humans won | Cylons won | No ending | "Brig" stalls | Rounds (mean) | Distance (mean) |
|---|---|---|---|---|---|---|---|
| 3 | 200 | 19 (10%) | 181 (91%) | 0 | 0 | 10.7 | 5.9 |
| 4 | 200 | 22 (11%) | 178 (89%) | 0 | 0 | 7.4 | 6.3 |
| 5 | 200 | 9 (5%) | 191 (96%) | 0 | 0 | 5.6 | 5.9 |
| 6 | 200 | 8 (4%) | 192 (96%) | 0 | 0 | 4.5 | 6.2 |
| 7 | 200 | 10 (5%) | 190 (95%) | 0 | 0 | 4.0 | 5.9 |

## Endings

| Ending | 3 | 4 | 5 | 6 | 7 |
|---|---|---|---|---|---|
| Fuel at 0 | 6 | 13 | 9 | 6 | 7 |
| Food at 0 | 9 | 2 | 2 | 4 | 3 |
| Morale at 0 | 35 | 21 | 39 | 24 | 30 |
| Population at 0 | 55 | 72 | 75 | 70 | 90 |
| 6 damaged Galactica locations | 20 | 4 | 9 | 6 | 9 |
| Centurions at the end of the Boarding Party track | 26 | 37 | 29 | 33 | 20 |
| Kobol, the humans win | 19 | 22 | 9 | 8 | 10 |
| Kobol, a resource at 0 after the Personal Goals | 30 | 29 | 28 | 49 | 31 |

## Losses

Per game, each resource lost, the Skill Cards that left and reached the hands, the Mutiny Cards drawn and the players sent to the "Brig", by the events they happened in (the closest first, `<` the event it ran in), the 8 largest of each.

| What | Per game | In |
|---|---|---|
| Food lost | 3.82 | LoseResource < ChooseCrisisSection < ResolveCrisisCard 2.17<br>LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 0.94<br>DamageGalactica < DamageBattlestar < AttackGalacticaResult 0.26<br>LoseResource < ResolveCrisisSection < ChooseCrisisSection 0.13<br>LoseResource < ResolveCrisisRoll < ChooseCrisisSection 0.12<br>ChooseGalacticaDamageTokens < CylonPowerDamageGalactica < RevealCylon 0.05<br>DamageGalactica < DamageBattlestar < ResolveSkillCheckResult 0.04<br>DamageGalactica < DamageBattlestar < ResolveConsequences 0.03<br> |
| Fuel lost | 5.88 | LoseResource < ResolveDestinationCard < ChooseDestination 3.62<br>LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 0.60<br>LoseResource < ChooseCrisisSection < ResolveCrisisCard 0.52<br>DestroyCivilianShip < ActivateRaider < ActivateRaiderArea 0.42<br>DamageGalactica < DamageBattlestar < AttackGalacticaResult 0.23<br>LoseResource < ResolveCrisisRoll < ChooseCrisisSection 0.12<br>LoseResource < ResolveDestinationCard < DrawDestinationCards 0.09<br>ChooseGalacticaDamageTokens < CylonPowerDamageGalactica < RevealCylon 0.06<br> |
| Morale lost | 7.40 | LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 3.83<br>LoseResource < ChooseCrisisSection < ResolveCrisisCard 2.02<br>DestroyCivilianShip < ActivateRaider < ActivateRaiderArea 0.43<br>LoseResource < ResolveDestinationCard < ChooseDestination 0.24<br>LoseResource < CylonPowerReduceMorale < RevealCylon 0.14<br>LoseResource < ResolveCrisisSection < ChooseCrisisSection 0.11<br>LoseResource < ResolveCrisisRoll < ChooseCrisisSection 0.11<br>IronWill < DetermineSkillCheckResult < TotalSkillCheckStrength 0.08<br> |
| Mutiny Cards drawn | 8.15 | PersonalVices < ResolveSkillCheckAbility < DetermineSkillCheckAbilitiesOrder 2.14<br>ExploitAWeakness < ResolveSkillCheckAbility < DetermineSkillCheckAbilitiesOrder 1.66<br>PrepareForJumpStep < StartTurn < EndTurn 1.02<br>ResolveSkillCheckResult < DetermineSkillCheckResult < TotalSkillCheckStrength 0.57<br>ChooseCrisisSection < ResolveCrisisCard < CrisisStep 0.44<br>Move < MovementStep < StartTurn 0.39<br>RevealMutineer < CreateLoyaltyDeck < StartGame 0.26<br>DiscardSkillCards < ChooseCrisisSection < ResolveCrisisCard 0.23<br> |
| Population lost | 10.51 | DestroyCivilianShip < ActivateRaider < ActivateRaiderArea 4.98<br>FTLControlResult < FTLControl < ActionStep 1.76<br>LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 1.26<br>LoseResource < ChooseCrisisSection < ResolveCrisisCard 0.66<br>DrawAndDestroyCivilianShips < ResolveSkillCheckResult < DetermineSkillCheckResult 0.22<br>DrawAndDestroyCivilianShips < ResolveDestinationCard < ChooseDestination 0.20<br>DrawAndDestroyCivilianShips < ChooseCrisisSection < ResolveCrisisCard 0.18<br>FTLControlResult < FTLControl < Grant 0.15<br> |
| Sent to the "Brig" | 3.16 | ResolveSkillCheckResult < DetermineSkillCheckResult < TotalSkillCheckStrength 0.46<br>DrawMutinyCard < PrepareForJumpStep < StartTurn 0.44<br>DrawMutinyCard < PersonalVices < ResolveSkillCheckAbility 0.41<br>DrawMutinyCard < ExploitAWeakness < ResolveSkillCheckAbility 0.37<br>SleeperAgent < SleeperAgentPhase < ObjectiveInstructions 0.26<br>ChooseCharacterForBrig < ResolveCrisisSectionThen < ChooseCrisisSection 0.14<br>CylonPowerSendToBrig < RevealCylon < ActionStep 0.14<br>DrawMutinyCard < ChooseCrisisSection < ResolveCrisisCard 0.14<br> |
| Skill Cards gained | 176.40 | DrawSkillCards < ReceiveSkillsStep < StartTurn 126.59<br>DrawSkillCards < ReceiveStartingSkills < StartGame 11.84<br>PersonalVices < ResolveSkillCheckAbility < DetermineSkillCheckAbilitiesOrder 8.05<br>DrawSkillCards < ResolveCardsBeforeSkillCheck < RevealCardsBeforeSkillCheck 3.72<br>DrawSkillCardsOfColor < ChooseCrisisSection < ResolveCrisisCard 3.58<br>DrawSkillCards < CloseInterruptWindow < OpenInterruptWindow 3.23<br>DrawSkillCards < ConsolidatePower < ActionStep 2.04<br>Memento < OfferMemento < LoseResource 1.55<br> |
| Skill Cards lost | 151.37 | PlayCardsIntoSkillCheck < ResolveCardsBeforeSkillCheck < RevealCardsBeforeSkillCheck 69.10<br>DiscardSkillCards < DiscardStep < StartTurn 13.13<br>Move < MovementStep < StartTurn 7.16<br>DiscardSkillCards < RevealCylon < ActionStep 6.50<br>DiscardSkillCards < ChooseCrisisSection < ResolveCrisisCard 5.87<br>EngineRoom < ActionStep < StartTurn 5.71<br>ExecutiveOrder < ActionStep < StartTurn 4.22<br>PlayCardsBeforeSkillCheck < MakeSkillCheck < ResolveCrisisCard 3.46<br> |

The losses that emptied a resource, in the games that ended with it at 0:

| Resource and loss | Games |
|---|---|
| POPULATION DestroyCivilianShip < ActivateRaider < ActivateRaiderArea | 344 |
| MORALE LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult | 132 |
| FUEL LoseResource < ResolveDestinationCard < ChooseDestination | 42 |
| POPULATION LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult | 41 |
| MORALE DestroyCivilianShip < ActivateRaider < ActivateRaiderArea | 24 |
| MORALE LoseResource < ChooseCrisisSection < ResolveCrisisCard | 23 |
| FUEL DamageGalactica < DamageBattlestar < AttackGalacticaResult | 19 |
| FUEL LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult | 18 |
| FOOD DamageGalactica < DamageBattlestar < AttackGalacticaResult | 9 |
| FOOD LoseResource < ChooseCrisisSection < ResolveCrisisCard | 9 |
| FUEL DestroyCivilianShip < ActivateRaider < ActivateRaiderArea | 8 |
| POPULATION DrawAndDestroyCivilianShips < ResolveSkillCheckResult < DetermineSkillCheckResult | 8 |

## Actions

Per game, what the humans and the Cylons did with their actions (an action's decision, its option, a viper's activation by its kind), the 40 most frequent; `no action` where the bot let one go:

| Action | Humans | Cylons |
|---|---|---|
| EngineRoom | 4.73 | 0.02 |
| ExecutiveOrder | 4.53 | 0.13 |
| Command | 4.00 | 0.08 |
| ActivateViper: launch | 3.79 | 0.08 |
| Brig | 3.47 | 0.12 |
| HangarDeck | 2.90 | 0.01 |
| ActivateViper: escort | 2.48 | 0.05 |
| ActivateViper: attack | 2.17 | 0.01 |
| CylonFleet | 0.00 | 2.15 |
| ActivateViper: move | 2.09 | 0.05 |
| CagPilotAction | 1.94 | 0.00 |
| LaunchNuke | 1.64 | 0.05 |
| CapricaDrawAndResolveCrisisCards | 0.00 | 1.68 |
| FTLControl | 1.64 | 0.02 |
| ConsolidatePower | 1.44 | 0.06 |
| RevealCylon | 0.00 | 1.38 |
| no action | 0.46 | 0.73 |
| RevealPersonalGoal | 0.99 | 0.00 |
| CapricaPlaySuperCrisisCard | 0.00 | 0.96 |
| UnorthodoxPlan | 0.77 | 0.02 |
| Communications | 0.76 | 0.03 |
| LaunchScout | 0.58 | 0.08 |
| PresidentTitleAction | 0.59 | 0.05 |
| AdmiralsQuarters | 0.56 | 0.03 |
| WeaponsControl | 0.44 | 0.05 |
| CombatVeteran | 0.35 | 0.01 |
| MainBatteries | 0.28 | 0.03 |
| ScoutForFuel | 0.29 | 0.01 |
| FullThrottle | 0.29 | 0.00 |
| PresidentsOffice | 0.27 | 0.00 |
| MaximumFirepower | 0.23 | 0.00 |
| BuildNuke | 0.21 | 0.00 |
| PopularInfluence | 0.20 | 0.01 |
| WeaponsArmed | 0.20 | 0.00 |
| Treatment | 0.19 | 0.01 |
| ResearchLab | 0.17 | 0.03 |
| InspirationalSpeech | 0.14 | 0.01 |
| PassCagTitle | 0.10 | 0.05 |
| TheStrongSurvive | 0.13 | 0.01 |
| RaptorSpecialist | 0.11 | 0.01 |

## Events

Per game, the 60 most frequent:

| Event | Per game |
|---|---|
| OpenInterruptWindowEvent | 92.49 |
| PlayCardsIntoSkillCheckEvent | 81.88 |
| PlayCardsBeforeSkillCheckEvent | 67.03 |
| ActivateRaiderEvent | 48.36 |
| DrawSkillCardsEvent | 41.33 |
| RollDieEvent | 35.79 |
| ActionStepEvent | 30.78 |
| MovementStepEvent | 30.78 |
| ReceiveSkillsStepEvent | 30.78 |
| StartTurnEvent | 30.78 |
| CrisisStepEvent | 30.69 |
| ActivateCylonShipsStepEvent | 30.69 |
| PrepareForJumpStepEvent | 30.52 |
| DiscardStepEvent | 30.49 |
| EndTurnEvent | 30.49 |
| DetermineSkillCheckAbilitiesOrderEvent | 24.79 |
| PlayInterruptCardEvent | 24.59 |
| CloseInterruptWindowEvent | 21.64 |
| ResolveCrisisCardEvent | 21.18 |
| NoOpEvent | 17.70 |
| MoveEvent | 17.47 |
| MakeSkillCheckEvent | 16.77 |
| ResolveSkillCheckResultEvent | 16.77 |
| EndSkillCheckEvent | 16.76 |
| DetermineSkillCheckResultEvent | 16.45 |
| ResolveCardsBeforeSkillCheckEvent | 16.45 |
| RevealCardsBeforeSkillCheckEvent | 16.45 |
| ShuffleAndDivideCardsEvent | 16.45 |
| TotalSkillCheckStrengthEvent | 16.45 |
| PlayFromDestinyDeckEvent | 16.44 |
| ActivateRaiderAreaEvent | 15.71 |
| ActivateRaiderAreasEvent | 15.71 |
| IncreaseJumpPreparationEvent | 15.65 |
| DiscardSkillCardsEvent | 15.01 |
| LoseResourceEvent | 14.94 |
| GrantEvent | 14.65 |
| ResolveSkillCheckAbilityEvent | 14.27 |
| ChooseCrisisSectionEvent | 12.60 |
| AttackGalacticaEvent | 12.53 |
| AttackGalacticaResultEvent | 12.53 |
| ActivateRaidersEvent | 11.49 |
| ResolveConsequencesEvent | 11.14 |
| ActivateViperEvent | 10.71 |
| LaunchViperEvent | 8.97 |
| AdvancePursuitTrackEvent | 8.35 |
| DrawMutinyCardEvent | 8.15 |
| PlaceShipOnCylonFleetBoardEvent | 8.06 |
| PlaceShipOnCylonFleetBoardResultEvent | 6.70 |
| PlaceCivilianShipEvent | 6.26 |
| DealLoyaltyCardsEvent | 6.23 |
| DestroyCivilianShipEvent | 5.39 |
| SelectCharacterEvent | 5.31 |
| EngineRoomEvent | 4.98 |
| OfferUnmannedViperActivationEvent | 4.96 |
| ExecutiveOrderEvent | 4.83 |
| CommandEvent | 4.81 |
| ResetActingPlayerEvent | 4.67 |
| DrawSkillCardsOfColorEvent | 4.67 |
| ActivateHeavyRaidersAndCenturionsEvent | 4.61 |
| AttackViperEvent | 4.30 |

## Skill checks

By their stakes when their cards were first asked for: how much better a pass left the humans than a fail, in resources at 8 (`PositionValue`). A check is flipped where its result would have been another without the hidden Cylons' cards.

| Stakes | Checks | Passed | Partly passed | Cards in (mean) | Flipped by hidden Cylons |
|---|---|---|---|---|---|
| 0 to 1 | 2160 | 819 (38%) | 40 (2%) | 3.1 | 190 (9%) |
| 1 to 3 | 9874 | 4191 (42%) | 239 (2%) | 4.2 | 465 (5%) |
| 3 to 10 | 3985 | 1443 (36%) | 105 (3%) | 4.9 | 114 (3%) |
| 10 and more | 426 | 110 (26%) | 17 (4%) | 4.6 | 2 (0%) |

## Suspicion

How suspect the human bots found the players who were hidden Cylons and those who were humans, once a turn each (`Suspicion`), by the round.

| Rounds | Hidden Cylons (mean) | Humans (mean) | Readings |
|---|---|---|---|
| 1 to 3 | 0.25 | 0.18 | 189027 |
| 4 to 6 | 0.45 | 0.17 | 66595 |
| 7 to 9 | 0.58 | 0.12 | 14631 |
| 10 on | 0.63 | 0.13 | 6178 |

## Cylons

The players who held a "You Are a Cylon" card (a Cylon Leader not counted): how many revealed, how many of them at their execution, and how many were sent to the "Brig" while hidden.

| Hidden Cylons | Revealed | At their execution | Never revealed | Sent to the "Brig" while hidden | Of those, revealed later |
|---|---|---|---|---|---|
| 1469 | 1397 (95%) | 19 (1%) | 72 (5%) | 299 (20%) | 285 (95%) |

The reveals by the reason of the bot's answer (its numbers left out; `executed` for the reveal an execution brings, `unrecorded` where no bot answered), with the round and the distance they came at, and how often the Cylons won in the turn of the reveal:

| Reason | Reveals | Round (mean) | Distance (mean) | Cylons won that turn |
|---|---|---|---|---|
| reveal: # revealed against # hidden | 811 | 3.0 | 3.6 | 1 (0%) |
| reveal: exposed, # | 239 | 3.5 | 3.8 | 0 (0%) |
| reveal: a turn in the Brig | 157 | 4.3 | 4.2 | 0 (0%) |
| reveal: accused into the Brig | 99 | 3.6 | 3.8 | 0 (0%) |
| reveal: no way out of the Brig, # | 71 | 3.9 | 4.3 | 0 (0%) |
| executed | 19 | 2.2 | 2.2 | 0 (0%) |
| reveal: it wins now | 1 | 3.0 | 4.0 | 1 (100%) |

| Power | Reveals | Round (mean) | Distance (mean) | Cylons won that turn |
|---|---|---|---|---|
| CYLON_CAN_PLACE_CENTURION | 193 | 3.4 | 3.7 | 0 (0%) |
| CYLON_DECREASE_JUMP_TRACK | 192 | 3.4 | 3.9 | 0 (0%) |
| CYLON_DRAW_TREACHERY_CARDS | 201 | 3.7 | 4.1 | 1 (0%) |
| CYLON_SEND_TO_BRIG | 216 | 3.1 | 3.5 | 0 (0%) |
| CYLON_DAMAGE_GALACTICA | 200 | 2.9 | 3.3 | 1 (1%) |
| CYLON_REDUCE_MORALE | 196 | 3.2 | 3.7 | 0 (0%) |
| CYLON_SEND_TO_SICKBAY | 199 | 3.5 | 3.9 | 0 (0%) |

## Findings

None.

## Fallbacks

None.

## Decisions

491070 bot answers, 1768 (0%) of them by the default policy. The 40 most frequent kinds (D a decision on that action, C a choice among those events):

| Kind | Answers | By policy |
|---|---|---|
| D PlayCardsIntoSkillCheckEvent | 81876 | cylon_leader skill check 3089<br>hidden_cylon skill check 5435<br>human skill check 60247<br>revealed_cylon skill check 13105<br> |
| D PlayCardsBeforeSkillCheckEvent | 67028 | cylon_leader motive 1<br>cylon_leader skill check 1345<br>hidden_cylon skill check 5435<br>human skill check 60247<br> |
| D ActionEvent | 42938 | cylon_leader intent 801<br>hidden_cylon intent 2224<br>human intent 35572<br>revealed_cylon intent 4341<br> |
| D DrawSkillCardsEvent | 41336 | cylon_leader cards 1026<br>cylon_leader motive 3<br>hidden_cylon cards 3693<br>human cards 32271<br>revealed_cylon cards 4343<br> |
| C ActionEvent/NoOpEvent | 39346 | cylon_leader accuse 8<br>cylon_leader motive 8<br>cylon_leader turn 802<br>hidden_cylon accuse 40<br>hidden_cylon reveal 2713<br>hidden_cylon turn 164<br>human accuse 3617<br>human turn 27655<br>revealed_cylon cylon turn 4339<br> |
| D PlayInterruptCardEvent | 24591 | cylon_leader interrupt 183<br>cylon_leader motive 1<br>hidden_cylon interrupt 2306<br>human interrupt 22101<br> |
| C MoveEvent/NoOpEvent | 20361 | cylon_leader accuse 8<br>cylon_leader turn 445<br>hidden_cylon accuse 164<br>hidden_cylon turn 1728<br>human accuse 505<br>human turn 13172<br>revealed_cylon cylon turn 4339<br> |
| D MoveEvent | 17474 | cylon_leader intent 450<br>hidden_cylon intent 2005<br>human intent 12541<br>revealed_cylon intent 2478<br> |
| D DiscardSkillCardsEvent | 13202 | cylon_leader cards 140<br>hidden_cylon cards 742<br>human cards 10868<br>revealed_cylon cards 1452<br> |
| C ChooseCrisisSectionEvent | 12160 | cylon_leader crisis 144<br>hidden_cylon crisis 1025<br>human crisis 10477<br>revealed_cylon crisis 514<br> |
| D ActivateViperEvent | 10709 | cylon_leader intent 66<br>hidden_cylon intent 118<br>human intent 10525<br> |
| C ActivateViperEvent/NoOpEvent | 9594 | cylon_leader turn 64<br>hidden_cylon turn 126<br>human turn 9404<br> |
| C ActivateRaiderAreaEvent | 7619 | cylon_leader combat 323<br>hidden_cylon combat 238<br>human combat 4162<br>revealed_cylon combat 2896<br> |
| D PlaceCivilianShipEvent | 6255 | hidden_cylon combat 637<br>human combat 5618<br> |
| C ResolveCrisisCardEvent/SecretDestinyEvent | 6157 | hidden_cylon ability 456<br>human ability 5701<br> |
| C ActionEvent/ActivateViperEvent/NoOpEvent | 5959 | cylon_leader turn 10<br>hidden_cylon reveal 10<br>human turn 5939<br> |
| D SelectCharacterEvent | 5314 | human setup 5314<br> |
| C MoveEvent/MovementAbilityEvent/NoOpEvent | 4534 | cylon_leader turn 253<br>hidden_cylon accuse 46<br>hidden_cylon turn 517<br>human accuse 110<br>human turn 3608<br> |
| C GrantEvent | 4093 | cylon_leader turn 3<br>hidden_cylon turn 231<br>human turn 3859<br> |
| C ResolveSkillCheckAbilityEvent | 3892 | cylon_leader ability 110<br>hidden_cylon ability 117<br>human ability 3088<br>revealed_cylon ability 577<br> |
| C DamageGalacticaEvent/DamagePegasusEvent | 3296 | cylon_leader combat 84<br>hidden_cylon combat 192<br>human combat 2105<br>revealed_cylon combat 915<br> |
| C FastLearnerEvent/NoOpEvent | 3162 | hidden_cylon ability 375<br>human ability 2787<br> |
| C ChooseDestinationEvent | 3050 | cylon_leader jump 2<br>hidden_cylon jump 289<br>human jump 2759<br> |
| D Discard1MutinyCardEvent | 2977 | cylon_leader cards 123<br>cylon_leader intent 3<br>hidden_cylon cards 111<br>hidden_cylon intent 3<br>human cards 2731<br>human intent 6<br> |
| D LaunchViperEvent | 2963 | cylon_leader turn 10<br>hidden_cylon intent 9<br>hidden_cylon turn 4<br>human intent 8<br>human turn 2932<br> |
| C BlindDevotionEvent/NoOpEvent | 2928 | hidden_cylon ability 330<br>human ability 2598<br> |
| D MovementAbilityEvent | 2361 | cylon_leader intent 29<br>hidden_cylon intent 128<br>human intent 2204<br> |
| C PlaceCrisisCardsEvent | 2087 | cylon_leader jump 1<br>hidden_cylon jump 92<br>human jump 1994<br> |
| C DestroyCivilianShipEvent | 2072 | cylon_leader combat 111<br>hidden_cylon combat 83<br>human combat 989<br>revealed_cylon combat 889<br> |
| C MoveCivilianShipEvent/NoOpEvent | 2003 | cylon_leader combat 18<br>hidden_cylon combat 59<br>human combat 1926<br> |
| C DrawSkillCardsEvent/NoOpEvent | 1920 | cylon_leader cards 35<br>hidden_cylon cards 136<br>human cards 1749<br> |
| C NoOpEvent/ReconEvent | 1865 | hidden_cylon ability 128<br>human ability 1737<br> |
| C MovementAbilityEvent/NoOpEvent | 1744 | cylon_leader turn 14<br>hidden_cylon turn 96<br>human turn 1634<br> |
| D ExploitAWeaknessEvent | 1720 | cylon_leader ability 48<br>hidden_cylon ability 56<br>human ability 1364<br>revealed_cylon ability 252<br> |
| C DiscardSkillCardsEvent | 1676 | hidden_cylon cards 58<br>human cards 1618<br> |
| C ResolveCapricaCrisisCardEvent | 1676 | cylon_leader crisis 250<br>revealed_cylon crisis 1426<br> |
| C NoOpEvent/ReturnAssaultRaptorEvent | 1547 | cylon_leader jump 16<br>hidden_cylon jump 21<br>human jump 1479<br>revealed_cylon jump 31<br> |
| C MementoEvent/NoOpEvent | 1506 | hidden_cylon ability 117<br>human ability 1389<br> |
| C GrantedViperActivationEvent/NoOpEvent | 1459 | cylon_leader turn 8<br>hidden_cylon turn 18<br>human turn 1433<br> |
| C MysteriousIntuitionEvent/NoOpEvent | 1425 | hidden_cylon ability 173<br>human ability 1252<br> |

The kinds the default policy answered, with the share of the kind's answers it gave:

| Kind | By the default policy | Of the kind |
|---|---|---|
| C ChooseADifferentPathEvent/ChooseCrisisSectionEvent | 264 | 264 (100%) |
| C LoseResourceEvent/NoOpEvent | 229 | 229 (100%) |
| C TreatmentGiveEvent | 167 | 167 (100%) |
| C PlaceInSetupLocationEvent | 165 | 165 (100%) |
| C OrganizedLocationEvent | 156 | 156 (100%) |
| C NoOpEvent/UseChiefOfStaffEvent | 79 | 79 (100%) |
| D SetTheAgendaChoiceEvent | 64 | 64 (100%) |
| C LoseResourceEvent | 62 | 62 (95%) |
| D ChooseCrisisTargetEvent | 61 | 61 (21%) |
| C MoveFromBrigEvent/NoOpEvent | 53 | 53 (100%) |
| C SkilledPoliticianChoiceEvent | 40 | 40 (100%) |
| C ChooseCharacterForBrigEvent/NoOpEvent | 36 | 36 (100%) |
| C AbusePowerChoiceEvent | 29 | 29 (100%) |
| C Discard1MutinyCardEvent/NoOpEvent | 29 | 29 (100%) |
| C NoOpEvent/UseProbationEvent | 27 | 27 (100%) |
| C DestroyCylonShipsEvent | 24 | 24 (100%) |
| D ReorderTopQuorumCardsEvent | 23 | 23 (100%) |
| C IntolerantEvent/SendToBrigEvent | 21 | 21 (100%) |
| C ArrestOrderEvent/DiscardHeldQuorumCardEvent | 20 | 20 (100%) |
| C QuarantineChoiceEvent | 20 | 20 (100%) |
| C DiscardHeldQuorumCardEvent/FoodRationingEvent | 17 | 17 (100%) |
| C DiscardHeldQuorumCardEvent/ProbationEvent | 15 | 15 (100%) |
| C DiscardHeldQuorumCardEvent/EstablishDogsvilleEvent | 13 | 13 (100%) |
| D ChooseCharacterForBrigEvent | 13 | 13 (5%) |
| C DiscardHeldQuorumCardEvent/InspirationalSpeechEvent | 12 | 12 (100%) |
| C DiscardHeldQuorumCardEvent/ReleaseCylonMugshotsEvent | 11 | 11 (100%) |
| C DiscardHeldQuorumCardEvent/ResignationEvent | 11 | 11 (100%) |
| C DrawQuorumCardEvent/NoOpEvent/QuorumCardEvent | 10 | 10 (100%) |
| C AuthorizationOfBrutalForceEvent/DiscardHeldQuorumCardEvent | 8 | 8 (100%) |
| C DiscardHeldQuorumCardEvent/EncourageMutinyEvent | 8 | 8 (100%) |
| C NoOpEvent/UseArbitratorEvent | 8 | 8 (100%) |
| D GlimpseTheFaceOfGodPlaceEvent | 8 | 8 (100%) |
| C DiscardHeldQuorumCardEvent/ResourcesForGalacticaEvent | 7 | 7 (100%) |
| C DiscardHeldQuorumCardEvent/UnsavoryConnectionsEvent | 7 | 7 (100%) |
| C AssignVicePresidentEvent/DiscardHeldQuorumCardEvent | 6 | 6 (100%) |
| C DiscardFromDestinyDeckEvent | 6 | 6 (100%) |
| C DiscardHeldQuorumCardEvent/ExecutePrisonerEvent | 6 | 6 (100%) |
| C DiscardHeldQuorumCardEvent/PresidentialPardonEvent | 6 | 6 (100%) |
| C ConsultTheOracleEvent/DiscardHeldQuorumCardEvent | 5 | 5 (100%) |
| C DiscardHeldQuorumCardEvent/EnactProductionQuotasEvent | 5 | 5 (100%) |
| C AcceptProphecyEvent/DiscardHeldQuorumCardEvent | 4 | 4 (100%) |
| C AssignArbitratorEvent/DiscardHeldQuorumCardEvent | 3 | 3 (100%) |
| C AssignMissionSpecialistEvent/DiscardHeldQuorumCardEvent | 3 | 3 (100%) |
| C DiscardFromDestinyDeckEvent/NoOpEvent | 3 | 3 (100%) |
| C DamageHumanFighterEvent | 2 | 2 (100%) |
| C AssignChiefOfStaffEvent/DiscardHeldQuorumCardEvent | 1 | 1 (100%) |
| C DiscardHeldQuorumCardEvent/PresidentialOrderEvent | 1 | 1 (100%) |

## Time

| | Median | 99th percentile | Most |
|---|---|---|---|
| A bot's answer | 0.04 ms | 0.76 ms | 48.18 ms |
| Folding its log | 0.06 ms | 0.31 ms | 21.19 ms |

<!-- arena:end -->
