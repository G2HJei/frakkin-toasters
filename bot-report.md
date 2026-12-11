# Bot report

Written by `./gradlew :core:arena` (`agents/bots.md`, "Arena"): seeded games with a player per side, `default`
the default policy alone, `random` the fuzzer's answers. Notes go outside the markers.

<!-- arena:begin -->
## Run

2026-12-11 02:10 at `0ddd0106`, 200 games per player count (3-7, seeds 1 to 200), KOBOL, humans `steady`, Cylons `steady`, a cap of 300 rounds, in 1 min 38 s.

## Results

| Players | Games | Humans won | Cylons won | No ending | "Brig" stalls | Rounds (mean) | Distance (mean) |
|---|---|---|---|---|---|---|---|
| 3 | 200 | 15 (8%) | 185 (93%) | 0 | 0 | 11.1 | 5.9 |
| 4 | 200 | 12 (6%) | 188 (94%) | 0 | 0 | 7.3 | 6.4 |
| 5 | 200 | 4 (2%) | 196 (98%) | 0 | 0 | 5.9 | 6.0 |
| 6 | 200 | 9 (5%) | 191 (96%) | 0 | 0 | 4.6 | 6.2 |
| 7 | 200 | 11 (6%) | 189 (95%) | 0 | 0 | 3.8 | 5.9 |

## Endings

| Ending | 3 | 4 | 5 | 6 | 7 |
|---|---|---|---|---|---|
| Fuel at 0 | 10 | 10 | 12 | 7 | 7 |
| Food at 0 | 6 | 1 | 6 | 0 | 5 |
| Morale at 0 | 34 | 15 | 39 | 21 | 39 |
| Population at 0 | 60 | 76 | 72 | 74 | 73 |
| 6 damaged Galactica locations | 19 | 2 | 8 | 5 | 5 |
| Centurions at the end of the Boarding Party track | 22 | 40 | 30 | 39 | 27 |
| Kobol, the humans win | 15 | 12 | 4 | 9 | 11 |
| Kobol, a resource at 0 after the Personal Goals | 34 | 44 | 29 | 45 | 33 |

## Losses

Per game, each resource lost, the Skill Cards that left and reached the hands, the Mutiny Cards drawn and the players sent to the "Brig", by the events they happened in (the closest first, `<` the event it ran in), the 8 largest of each.

| What | Per game | In |
|---|---|---|
| Food lost | 3.80 | LoseResource < ChooseCrisisSection < ResolveCrisisCard 2.14<br>LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 0.95<br>DamageGalactica < DamageBattlestar < AttackGalacticaResult 0.23<br>LoseResource < ResolveCrisisSection < ChooseCrisisSection 0.15<br>LoseResource < ResolveCrisisRoll < ChooseCrisisSection 0.14<br>ChooseGalacticaDamageTokens < CylonPowerDamageGalactica < RevealCylon 0.06<br>DamageGalactica < DamageBattlestar < ResolveConsequences 0.03<br>DamageGalactica < DamageBattlestar < ResolveSkillCheckResult 0.02<br> |
| Fuel lost | 5.86 | LoseResource < ResolveDestinationCard < ChooseDestination 3.63<br>LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 0.60<br>LoseResource < ChooseCrisisSection < ResolveCrisisCard 0.52<br>DestroyCivilianShip < ActivateRaider < ActivateRaiderArea 0.40<br>DamageGalactica < DamageBattlestar < AttackGalacticaResult 0.22<br>LoseResource < ResolveCrisisRoll < ChooseCrisisSection 0.12<br>LoseResource < ResolveDestinationCard < DrawDestinationCards 0.08<br>ChooseGalacticaDamageTokens < CylonPowerDamageGalactica < RevealCylon 0.07<br> |
| Morale lost | 7.45 | LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 3.84<br>LoseResource < ChooseCrisisSection < ResolveCrisisCard 2.05<br>DestroyCivilianShip < ActivateRaider < ActivateRaiderArea 0.44<br>LoseResource < ResolveDestinationCard < ChooseDestination 0.25<br>LoseResource < CylonPowerReduceMorale < RevealCylon 0.14<br>LoseResource < ResolveCrisisSection < ChooseCrisisSection 0.11<br>LoseResource < ResolveCrisisRoll < ChooseCrisisSection 0.09<br>IronWill < DetermineSkillCheckResult < TotalSkillCheckStrength 0.08<br> |
| Mutiny Cards drawn | 7.97 | PersonalVices < ResolveSkillCheckAbility < DetermineSkillCheckAbilitiesOrder 2.08<br>ExploitAWeakness < ResolveSkillCheckAbility < DetermineSkillCheckAbilitiesOrder 1.66<br>PrepareForJumpStep < StartTurn < EndTurn 0.99<br>ResolveSkillCheckResult < DetermineSkillCheckResult < TotalSkillCheckStrength 0.56<br>ChooseCrisisSection < ResolveCrisisCard < CrisisStep 0.42<br>Move < MovementStep < StartTurn 0.36<br>RevealMutineer < CreateLoyaltyDeck < StartGame 0.26<br>DiscardSkillCards < ChooseCrisisSection < ResolveCrisisCard 0.21<br> |
| Population lost | 10.56 | DestroyCivilianShip < ActivateRaider < ActivateRaiderArea 5.05<br>FTLControlResult < FTLControl < ActionStep 1.73<br>LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 1.29<br>LoseResource < ChooseCrisisSection < ResolveCrisisCard 0.66<br>DrawAndDestroyCivilianShips < ResolveSkillCheckResult < DetermineSkillCheckResult 0.21<br>DrawAndDestroyCivilianShips < ResolveDestinationCard < ChooseDestination 0.20<br>DrawAndDestroyCivilianShips < ChooseCrisisSection < ResolveCrisisCard 0.18<br>LoseResource < ResolveDestinationCard < ChooseDestination 0.14<br> |
| Sent to the "Brig" | 3.08 | ResolveSkillCheckResult < DetermineSkillCheckResult < TotalSkillCheckStrength 0.51<br>DrawMutinyCard < PrepareForJumpStep < StartTurn 0.39<br>DrawMutinyCard < PersonalVices < ResolveSkillCheckAbility 0.37<br>DrawMutinyCard < ExploitAWeakness < ResolveSkillCheckAbility 0.37<br>SleeperAgent < SleeperAgentPhase < ObjectiveInstructions 0.27<br>ChooseCharacterForBrig < ResolveCrisisSectionThen < ChooseCrisisSection 0.14<br>CylonPowerSendToBrig < RevealCylon < ActionStep 0.14<br>DrawMutinyCard < ChooseCrisisSection < ResolveCrisisCard 0.13<br> |
| Skill Cards gained | 177.52 | DrawSkillCards < ReceiveSkillsStep < StartTurn 128.28<br>DrawSkillCards < ReceiveStartingSkills < StartGame 11.84<br>PersonalVices < ResolveSkillCheckAbility < DetermineSkillCheckAbilitiesOrder 7.81<br>DrawSkillCards < ResolveCardsBeforeSkillCheck < RevealCardsBeforeSkillCheck 3.65<br>DrawSkillCardsOfColor < ChooseCrisisSection < ResolveCrisisCard 3.62<br>DrawSkillCards < CloseInterruptWindow < OpenInterruptWindow 3.05<br>DrawSkillCards < ConsolidatePower < ActionStep 2.17<br>Memento < OfferMemento < LoseResource 1.61<br> |
| Skill Cards lost | 152.47 | PlayCardsIntoSkillCheck < ResolveCardsBeforeSkillCheck < RevealCardsBeforeSkillCheck 68.47<br>DiscardSkillCards < DiscardStep < StartTurn 13.64<br>DiscardSkillCards < RevealCylon < ActionStep 7.19<br>Move < MovementStep < StartTurn 7.09<br>DiscardSkillCards < ChooseCrisisSection < ResolveCrisisCard 6.04<br>EngineRoom < ActionStep < StartTurn 5.75<br>ExecutiveOrder < ActionStep < StartTurn 4.22<br>PlayCardsBeforeSkillCheck < MakeSkillCheck < ResolveCrisisCard 3.48<br> |

The losses that emptied a resource, in the games that ended with it at 0:

| Resource and loss | Games |
|---|---|
| POPULATION DestroyCivilianShip < ActivateRaider < ActivateRaiderArea | 345 |
| MORALE LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult | 137 |
| POPULATION LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult | 50 |
| FUEL LoseResource < ResolveDestinationCard < ChooseDestination | 36 |
| MORALE LoseResource < ChooseCrisisSection < ResolveCrisisCard | 26 |
| MORALE DestroyCivilianShip < ActivateRaider < ActivateRaiderArea | 20 |
| FUEL LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult | 19 |
| FUEL DamageGalactica < DamageBattlestar < AttackGalacticaResult | 17 |
| POPULATION DrawAndDestroyCivilianShips < ResolveSkillCheckResult < DetermineSkillCheckResult | 16 |
| FOOD LoseResource < ChooseCrisisSection < ResolveCrisisCard | 13 |
| FUEL DestroyCivilianShip < ActivateRaider < ActivateRaiderArea | 7 |
| FOOD DamageGalactica < DamageBattlestar < AttackGalacticaResult | 6 |

## Actions

Per game, what the humans and the Cylons did with their actions (an action's decision, its option, a viper's activation by its kind), the 40 most frequent; `no action` where the bot let one go:

| Action | Humans | Cylons |
|---|---|---|
| EngineRoom | 4.70 | 0.02 |
| ExecutiveOrder | 4.55 | 0.15 |
| ActivateViper: launch | 3.97 | 0.10 |
| Command | 3.97 | 0.08 |
| Brig | 3.46 | 0.11 |
| HangarDeck | 2.86 | 0.02 |
| ActivateViper: escort | 2.45 | 0.05 |
| CylonFleet | 0.00 | 2.20 |
| ActivateViper: move | 2.11 | 0.05 |
| ActivateViper: attack | 2.01 | 0.01 |
| CagPilotAction | 1.93 | 0.00 |
| CapricaDrawAndResolveCrisisCards | 0.00 | 1.72 |
| LaunchNuke | 1.65 | 0.04 |
| FTLControl | 1.61 | 0.02 |
| ConsolidatePower | 1.49 | 0.08 |
| RevealCylon | 0.00 | 1.38 |
| no action | 0.43 | 0.76 |
| RevealPersonalGoal | 0.99 | 0.00 |
| CapricaPlaySuperCrisisCard | 0.00 | 0.96 |
| Communications | 0.86 | 0.05 |
| UnorthodoxPlan | 0.84 | 0.03 |
| PresidentTitleAction | 0.63 | 0.06 |
| LaunchScout | 0.58 | 0.10 |
| AdmiralsQuarters | 0.62 | 0.03 |
| WeaponsControl | 0.41 | 0.05 |
| CombatVeteran | 0.39 | 0.01 |
| ScoutForFuel | 0.34 | 0.01 |
| MainBatteries | 0.29 | 0.02 |
| FullThrottle | 0.27 | 0.00 |
| PresidentsOffice | 0.26 | 0.01 |
| MaximumFirepower | 0.23 | 0.00 |
| BuildNuke | 0.23 | 0.01 |
| Treatment | 0.20 | 0.01 |
| ResearchLab | 0.18 | 0.03 |
| WeaponsArmed | 0.20 | 0.00 |
| PopularInfluence | 0.19 | 0.01 |
| InspirationalSpeech | 0.16 | 0.01 |
| PassCagTitle | 0.10 | 0.06 |
| TheStrongSurvive | 0.13 | 0.01 |
| RaptorSpecialist | 0.11 | 0.01 |

## Events

Per game, the 60 most frequent:

| Event | Per game |
|---|---|
| OpenInterruptWindowEvent | 92.64 |
| PlayCardsIntoSkillCheckEvent | 82.36 |
| PlayCardsBeforeSkillCheckEvent | 67.61 |
| ActivateRaiderEvent | 49.30 |
| DrawSkillCardsEvent | 41.74 |
| RollDieEvent | 35.78 |
| ActionStepEvent | 31.24 |
| MovementStepEvent | 31.24 |
| ReceiveSkillsStepEvent | 31.24 |
| StartTurnEvent | 31.24 |
| CrisisStepEvent | 31.16 |
| ActivateCylonShipsStepEvent | 31.16 |
| PrepareForJumpStepEvent | 31.00 |
| DiscardStepEvent | 30.96 |
| EndTurnEvent | 30.96 |
| PlayInterruptCardEvent | 25.82 |
| DetermineSkillCheckAbilitiesOrderEvent | 24.93 |
| CloseInterruptWindowEvent | 22.23 |
| ResolveCrisisCardEvent | 21.36 |
| NoOpEvent | 18.14 |
| MoveEvent | 17.61 |
| MakeSkillCheckEvent | 16.89 |
| ResolveSkillCheckResultEvent | 16.89 |
| EndSkillCheckEvent | 16.88 |
| DetermineSkillCheckResultEvent | 16.56 |
| ResolveCardsBeforeSkillCheckEvent | 16.56 |
| RevealCardsBeforeSkillCheckEvent | 16.56 |
| ShuffleAndDivideCardsEvent | 16.56 |
| TotalSkillCheckStrengthEvent | 16.56 |
| PlayFromDestinyDeckEvent | 16.56 |
| ActivateRaiderAreaEvent | 16.02 |
| ActivateRaiderAreasEvent | 16.02 |
| IncreaseJumpPreparationEvent | 15.76 |
| DiscardSkillCardsEvent | 15.16 |
| LoseResourceEvent | 15.10 |
| GrantEvent | 14.72 |
| ResolveSkillCheckAbilityEvent | 14.32 |
| AttackGalacticaEvent | 12.90 |
| AttackGalacticaResultEvent | 12.90 |
| ChooseCrisisSectionEvent | 12.72 |
| ActivateRaidersEvent | 11.63 |
| ResolveConsequencesEvent | 11.22 |
| ActivateViperEvent | 10.76 |
| LaunchViperEvent | 9.14 |
| AdvancePursuitTrackEvent | 8.35 |
| PlaceShipOnCylonFleetBoardEvent | 8.05 |
| DrawMutinyCardEvent | 7.97 |
| PlaceShipOnCylonFleetBoardResultEvent | 6.65 |
| PlaceCivilianShipEvent | 6.27 |
| DealLoyaltyCardsEvent | 6.25 |
| DestroyCivilianShipEvent | 5.47 |
| SelectCharacterEvent | 5.31 |
| OfferUnmannedViperActivationEvent | 4.99 |
| EngineRoomEvent | 4.96 |
| ExecutiveOrderEvent | 4.86 |
| CommandEvent | 4.85 |
| ResetActingPlayerEvent | 4.71 |
| ActivateHeavyRaidersAndCenturionsEvent | 4.64 |
| DrawSkillCardsOfColorEvent | 4.62 |
| AttackViperEvent | 4.17 |

## Skill checks

By their stakes when their cards were first asked for: how much better a pass left the humans than a fail, in resources at 8 (`PositionValue`). A check is flipped where its result would have been another without the hidden Cylons' cards.

| Stakes | Checks | Passed | Partly passed | Cards in (mean) | Flipped by hidden Cylons |
|---|---|---|---|---|---|
| 0 to 1 | 2224 | 786 (35%) | 44 (2%) | 2.9 | 136 (6%) |
| 1 to 3 | 9847 | 4046 (41%) | 228 (2%) | 4.1 | 412 (4%) |
| 3 to 10 | 4024 | 1504 (37%) | 107 (3%) | 4.9 | 133 (3%) |
| 10 and more | 469 | 129 (28%) | 11 (2%) | 4.6 | 3 (1%) |

## Suspicion

How suspect the human bots found the players who were hidden Cylons and those who were humans, once a turn each (`Suspicion`), by the round.

| Rounds | Hidden Cylons (mean) | Humans (mean) | Readings |
|---|---|---|---|
| 1 to 3 | 0.25 | 0.19 | 189859 |
| 4 to 6 | 0.43 | 0.19 | 67270 |
| 7 to 9 | 0.59 | 0.14 | 16099 |
| 10 on | 0.75 | 0.13 | 6235 |

## Cylons

The players who held a "You Are a Cylon" card (a Cylon Leader not counted): how many revealed, how many of them at their execution, and how many were sent to the "Brig" while hidden.

| Hidden Cylons | Revealed | At their execution | Never revealed | Sent to the "Brig" while hidden | Of those, revealed later |
|---|---|---|---|---|---|
| 1486 | 1399 (94%) | 17 (1%) | 87 (6%) | 297 (20%) | 282 (95%) |

The reveals by the reason of the bot's answer (its numbers left out; `executed` for the reveal an execution brings, `unrecorded` where no bot answered), with the round and the distance they came at, and how often the Cylons won in the turn of the reveal:

| Reason | Reveals | Round (mean) | Distance (mean) | Cylons won that turn |
|---|---|---|---|---|
| reveal: # revealed against # hidden | 907 | 3.1 | 3.7 | 1 (0%) |
| reveal: exposed, # | 166 | 3.6 | 3.8 | 0 (0%) |
| reveal: a turn in the Brig | 160 | 4.4 | 4.2 | 0 (0%) |
| reveal: accused into the Brig | 98 | 4.1 | 4.0 | 0 (0%) |
| reveal: no way out of the Brig, # | 51 | 4.2 | 4.5 | 0 (0%) |
| executed | 17 | 2.5 | 3.2 | 0 (0%) |

| Power | Reveals | Round (mean) | Distance (mean) | Cylons won that turn |
|---|---|---|---|---|
| CYLON_CAN_PLACE_CENTURION | 196 | 3.4 | 3.8 | 0 (0%) |
| CYLON_DECREASE_JUMP_TRACK | 192 | 3.4 | 3.9 | 0 (0%) |
| CYLON_DRAW_TREACHERY_CARDS | 205 | 3.7 | 4.2 | 0 (0%) |
| CYLON_SEND_TO_BRIG | 212 | 3.2 | 3.5 | 0 (0%) |
| CYLON_DAMAGE_GALACTICA | 195 | 2.8 | 3.3 | 0 (0%) |
| CYLON_REDUCE_MORALE | 201 | 3.6 | 3.9 | 0 (0%) |
| CYLON_SEND_TO_SICKBAY | 198 | 3.5 | 4.0 | 1 (1%) |

## Findings

None.

## Fallbacks

None.

## Decisions

496002 bot answers, 1768 (0%) of them by the default policy. The 40 most frequent kinds (D a decision on that action, C a choice among those events):

| Kind | Answers | By policy |
|---|---|---|
| D PlayCardsIntoSkillCheckEvent | 82363 | cylon_leader skill check 2979<br>hidden_cylon skill check 5769<br>human skill check 60598<br>revealed_cylon skill check 13017<br> |
| D PlayCardsBeforeSkillCheckEvent | 67616 | cylon_leader motive 3<br>cylon_leader skill check 1246<br>hidden_cylon skill check 5769<br>human skill check 60598<br> |
| D ActionEvent | 43422 | cylon_leader intent 773<br>hidden_cylon intent 2352<br>human intent 35848<br>revealed_cylon intent 4449<br> |
| D DrawSkillCardsEvent | 41740 | cylon_leader cards 972<br>hidden_cylon cards 3831<br>human cards 32487<br>revealed_cylon cards 4450<br> |
| C ActionEvent/NoOpEvent | 39873 | cylon_leader accuse 7<br>cylon_leader motive 4<br>cylon_leader turn 774<br>hidden_cylon accuse 44<br>hidden_cylon reveal 2796<br>hidden_cylon turn 235<br>human accuse 3572<br>human turn 27994<br>revealed_cylon cylon turn 4447<br> |
| D PlayInterruptCardEvent | 25821 | cylon_leader interrupt 118<br>hidden_cylon interrupt 2914<br>human interrupt 22789<br> |
| C MoveEvent/NoOpEvent | 20617 | cylon_leader accuse 7<br>cylon_leader turn 435<br>hidden_cylon accuse 131<br>hidden_cylon turn 1829<br>human accuse 560<br>human turn 13208<br>revealed_cylon cylon turn 4447<br> |
| D MoveEvent | 17614 | cylon_leader intent 426<br>hidden_cylon intent 2079<br>human intent 12640<br>revealed_cylon intent 2469<br> |
| D DiscardSkillCardsEvent | 13318 | cylon_leader cards 122<br>hidden_cylon cards 859<br>human cards 10844<br>revealed_cylon cards 1493<br> |
| C ChooseCrisisSectionEvent | 12291 | cylon_leader crisis 131<br>hidden_cylon crisis 1123<br>human crisis 10528<br>revealed_cylon crisis 509<br> |
| D ActivateViperEvent | 10764 | cylon_leader intent 65<br>hidden_cylon intent 144<br>human intent 10555<br> |
| C ActivateViperEvent/NoOpEvent | 9682 | cylon_leader turn 61<br>hidden_cylon turn 156<br>human turn 9465<br> |
| C ActivateRaiderAreaEvent | 7734 | cylon_leader combat 301<br>cylon_leader motive 1<br>hidden_cylon combat 303<br>human combat 4153<br>revealed_cylon combat 2976<br> |
| D PlaceCivilianShipEvent | 6265 | hidden_cylon combat 610<br>human combat 5655<br> |
| C ResolveCrisisCardEvent/SecretDestinyEvent | 6229 | hidden_cylon ability 465<br>human ability 5764<br> |
| C ActionEvent/ActivateViperEvent/NoOpEvent | 5867 | cylon_leader turn 13<br>hidden_cylon reveal 5<br>human turn 5849<br> |
| D SelectCharacterEvent | 5313 | human setup 5313<br> |
| C MoveEvent/MovementAbilityEvent/NoOpEvent | 4577 | cylon_leader accuse 2<br>cylon_leader turn 233<br>hidden_cylon accuse 38<br>hidden_cylon turn 587<br>human accuse 124<br>human turn 3593<br> |
| C GrantEvent | 4086 | cylon_leader turn 2<br>hidden_cylon turn 263<br>human turn 3821<br> |
| C ResolveSkillCheckAbilityEvent | 3846 | cylon_leader ability 130<br>hidden_cylon ability 121<br>human ability 3053<br>revealed_cylon ability 542<br> |
| C DamageGalacticaEvent/DamagePegasusEvent | 3232 | cylon_leader combat 89<br>cylon_leader motive 2<br>hidden_cylon combat 227<br>human combat 2055<br>revealed_cylon combat 859<br> |
| C FastLearnerEvent/NoOpEvent | 3204 | hidden_cylon ability 360<br>human ability 2844<br> |
| C ChooseDestinationEvent | 3059 | cylon_leader jump 2<br>hidden_cylon jump 297<br>human jump 2760<br> |
| C BlindDevotionEvent/NoOpEvent | 2969 | hidden_cylon ability 325<br>human ability 2644<br> |
| D LaunchViperEvent | 2926 | cylon_leader turn 12<br>hidden_cylon intent 6<br>hidden_cylon turn 3<br>human intent 12<br>human turn 2893<br> |
| D Discard1MutinyCardEvent | 2836 | cylon_leader cards 93<br>cylon_leader intent 5<br>hidden_cylon cards 103<br>hidden_cylon intent 1<br>human cards 2630<br>human intent 4<br> |
| C MoveCivilianShipEvent/NoOpEvent | 2431 | cylon_leader combat 27<br>hidden_cylon combat 85<br>human combat 2319<br> |
| D MovementAbilityEvent | 2344 | cylon_leader intent 25<br>hidden_cylon intent 139<br>human intent 2180<br> |
| C PlaceCrisisCardsEvent | 2076 | cylon_leader jump 1<br>hidden_cylon jump 107<br>human jump 1968<br> |
| C DestroyCivilianShipEvent | 1990 | cylon_leader combat 114<br>hidden_cylon combat 96<br>human combat 918<br>revealed_cylon combat 862<br> |
| C DrawSkillCardsEvent/NoOpEvent | 1875 | cylon_leader cards 34<br>hidden_cylon cards 143<br>human cards 1698<br> |
| C NoOpEvent/ReconEvent | 1859 | hidden_cylon ability 139<br>human ability 1720<br> |
| C MovementAbilityEvent/NoOpEvent | 1758 | cylon_leader turn 17<br>hidden_cylon turn 96<br>human turn 1645<br> |
| C ResolveCapricaCrisisCardEvent | 1720 | cylon_leader crisis 245<br>revealed_cylon crisis 1475<br> |
| D ExploitAWeaknessEvent | 1713 | cylon_leader ability 42<br>hidden_cylon ability 59<br>human ability 1373<br>revealed_cylon ability 239<br> |
| C DiscardSkillCardsEvent | 1672 | hidden_cylon cards 77<br>human cards 1595<br> |
| C GrantedViperActivationEvent/NoOpEvent | 1602 | cylon_leader turn 4<br>hidden_cylon turn 16<br>human turn 1582<br> |
| C MementoEvent/NoOpEvent | 1509 | hidden_cylon ability 140<br>human ability 1369<br> |
| C NoOpEvent/ReturnAssaultRaptorEvent | 1501 | cylon_leader jump 13<br>hidden_cylon jump 12<br>human jump 1439<br>revealed_cylon jump 37<br> |
| C MysteriousIntuitionEvent/NoOpEvent | 1455 | hidden_cylon ability 171<br>human ability 1284<br> |

The kinds the default policy answered, with the share of the kind's answers it gave:

| Kind | By the default policy | Of the kind |
|---|---|---|
| C ChooseADifferentPathEvent/ChooseCrisisSectionEvent | 253 | 253 (100%) |
| C LoseResourceEvent/NoOpEvent | 235 | 235 (100%) |
| C TreatmentGiveEvent | 183 | 183 (100%) |
| C PlaceInSetupLocationEvent | 168 | 168 (100%) |
| C OrganizedLocationEvent | 152 | 152 (100%) |
| D SetTheAgendaChoiceEvent | 73 | 73 (100%) |
| C LoseResourceEvent | 71 | 71 (92%) |
| C MoveFromBrigEvent/NoOpEvent | 66 | 66 (100%) |
| D ChooseCrisisTargetEvent | 57 | 57 (21%) |
| C NoOpEvent/UseChiefOfStaffEvent | 53 | 53 (100%) |
| C SkilledPoliticianChoiceEvent | 44 | 44 (100%) |
| C ChooseCharacterForBrigEvent/NoOpEvent | 37 | 37 (100%) |
| C DestroyCylonShipsEvent | 31 | 31 (100%) |
| C AbusePowerChoiceEvent | 29 | 29 (100%) |
| C IntolerantEvent/SendToBrigEvent | 28 | 28 (100%) |
| C Discard1MutinyCardEvent/NoOpEvent | 20 | 20 (100%) |
| D ReorderTopQuorumCardsEvent | 20 | 20 (100%) |
| C NoOpEvent/UseProbationEvent | 17 | 17 (100%) |
| C ArrestOrderEvent/DiscardHeldQuorumCardEvent | 15 | 15 (100%) |
| C DiscardHeldQuorumCardEvent/FoodRationingEvent | 14 | 14 (100%) |
| C DiscardHeldQuorumCardEvent/EncourageMutinyEvent | 13 | 13 (100%) |
| C DiscardHeldQuorumCardEvent/EstablishDogsvilleEvent | 13 | 13 (100%) |
| C DiscardHeldQuorumCardEvent/InspirationalSpeechEvent | 13 | 13 (100%) |
| C NoOpEvent/UseArbitratorEvent | 13 | 13 (100%) |
| C QuarantineChoiceEvent | 13 | 13 (100%) |
| C DrawQuorumCardEvent/NoOpEvent/QuorumCardEvent | 12 | 12 (100%) |
| D ChooseCharacterForBrigEvent | 11 | 11 (4%) |
| C AcceptProphecyEvent/DiscardHeldQuorumCardEvent | 9 | 9 (100%) |
| C DiscardHeldQuorumCardEvent/EnactProductionQuotasEvent | 9 | 9 (100%) |
| D GlimpseTheFaceOfGodPlaceEvent | 9 | 9 (100%) |
| C DiscardHeldQuorumCardEvent/ProbationEvent | 8 | 8 (100%) |
| C DiscardHeldQuorumCardEvent/ResignationEvent | 8 | 8 (100%) |
| C DiscardHeldQuorumCardEvent/UnsavoryConnectionsEvent | 8 | 8 (100%) |
| C DiscardHeldQuorumCardEvent/ReleaseCylonMugshotsEvent | 7 | 7 (100%) |
| C DiscardHeldQuorumCardEvent/ResourcesForGalacticaEvent | 7 | 7 (100%) |
| C AssignVicePresidentEvent/DiscardHeldQuorumCardEvent | 6 | 6 (100%) |
| C AuthorizationOfBrutalForceEvent/DiscardHeldQuorumCardEvent | 5 | 5 (100%) |
| C DiscardFromDestinyDeckEvent | 5 | 5 (100%) |
| C DiscardHeldQuorumCardEvent/ExecutePrisonerEvent | 5 | 5 (100%) |
| C ConsultTheOracleEvent/DiscardHeldQuorumCardEvent | 4 | 4 (100%) |
| C DiscardFromDestinyDeckEvent/NoOpEvent | 4 | 4 (100%) |
| C DiscardHeldQuorumCardEvent/PresidentialPardonEvent | 4 | 4 (100%) |
| C AssignArbitratorEvent/DiscardHeldQuorumCardEvent | 3 | 3 (100%) |
| C AssignChiefOfStaffEvent/DiscardHeldQuorumCardEvent | 3 | 3 (100%) |
| C DamageHumanFighterEvent | 3 | 3 (100%) |
| C DiscardHeldQuorumCardEvent/PresidentialOrderEvent | 3 | 3 (100%) |
| D LocationEvent | 2 | 2 (1%) |
| C BasestarBridgeAbilityEvent | 1 | 1 (100%) |
| D BasestarBridgeShipsEvent | 1 | 1 (100%) |

## Time

| | Median | 99th percentile | Most |
|---|---|---|---|
| A bot's answer | 0.04 ms | 0.74 ms | 35.20 ms |
| Folding its log | 0.06 ms | 0.30 ms | 33.34 ms |

<!-- arena:end -->
