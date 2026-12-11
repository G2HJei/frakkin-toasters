# Bot report

Written by `./gradlew :core:arena` (`agents/bots.md`, "Arena"): seeded games with a player per side, `default`
the default policy alone, `random` the fuzzer's answers. Notes go outside the markers.

<!-- arena:begin -->
## Run

2026-12-11 15:48 at `2c689214`, 200 games per player count (3-7, seeds 1 to 200), KOBOL, humans `steady`, Cylons `steady`, a cap of 300 rounds, in 1 min 43 s.

## Results

| Players | Games | Humans won | Cylons won | No ending | "Brig" stalls | Rounds (mean) | Distance (mean) |
|---|---|---|---|---|---|---|---|
| 3 | 200 | 15 (8%) | 185 (93%) | 0 | 0 | 11.6 | 6.2 |
| 4 | 200 | 24 (12%) | 176 (88%) | 0 | 0 | 7.6 | 6.4 |
| 5 | 200 | 10 (5%) | 190 (95%) | 0 | 0 | 5.8 | 6.0 |
| 6 | 200 | 9 (5%) | 191 (96%) | 0 | 0 | 4.6 | 6.3 |
| 7 | 200 | 10 (5%) | 190 (95%) | 0 | 0 | 4.0 | 6.0 |

## Endings

| Ending | 3 | 4 | 5 | 6 | 7 |
|---|---|---|---|---|---|
| Fuel at 0 | 7 | 5 | 8 | 12 | 9 |
| Food at 0 | 4 | 2 | 3 | 1 | 6 |
| Morale at 0 | 36 | 28 | 29 | 19 | 29 |
| Population at 0 | 58 | 64 | 71 | 67 | 73 |
| 6 damaged Galactica locations | 17 | 3 | 11 | 7 | 6 |
| Centurions at the end of the Boarding Party track | 28 | 48 | 34 | 40 | 32 |
| Kobol, the humans win | 15 | 24 | 10 | 9 | 10 |
| Kobol, a resource at 0 after the Personal Goals | 35 | 26 | 34 | 45 | 35 |

## Losses

Per game, each resource lost, the Skill Cards that left and reached the hands, the Mutiny Cards drawn and the players sent to the "Brig", by the events they happened in (the closest first, `<` the event it ran in), the 8 largest of each.

| What | Per game | In |
|---|---|---|
| Food lost | 3.86 | LoseResource < ChooseCrisisSection < ResolveCrisisCard 2.16<br>LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 1.00<br>DamageGalactica < DamageBattlestar < AttackGalacticaResult 0.21<br>LoseResource < ResolveCrisisRoll < ChooseCrisisSection 0.14<br>LoseResource < ResolveCrisisSection < ChooseCrisisSection 0.14<br>ChooseGalacticaDamageTokens < CylonPowerDamageGalactica < RevealCylon 0.05<br>DamageGalactica < DamageBattlestar < ResolveSkillCheckResult 0.04<br>DamageGalactica < DamageBattlestar < ResolveConsequences 0.03<br> |
| Fuel lost | 5.92 | LoseResource < ResolveDestinationCard < ChooseDestination 3.69<br>LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 0.63<br>LoseResource < ChooseCrisisSection < ResolveCrisisCard 0.58<br>DestroyCivilianShip < ActivateRaider < ActivateRaiderArea 0.37<br>DamageGalactica < DamageBattlestar < AttackGalacticaResult 0.21<br>LoseResource < ResolveDestinationCard < DrawDestinationCards 0.10<br>LoseResource < ResolveCrisisRoll < ChooseCrisisSection 0.09<br>ChooseGalacticaDamageTokens < CylonPowerDamageGalactica < RevealCylon 0.06<br> |
| Morale lost | 7.56 | LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 3.99<br>LoseResource < ChooseCrisisSection < ResolveCrisisCard 2.07<br>DestroyCivilianShip < ActivateRaider < ActivateRaiderArea 0.35<br>LoseResource < ResolveDestinationCard < ChooseDestination 0.24<br>LoseResource < CylonPowerReduceMorale < RevealCylon 0.14<br>LoseResource < ResolveCrisisSection < ChooseCrisisSection 0.12<br>IronWill < DetermineSkillCheckResult < TotalSkillCheckStrength 0.11<br>LoseResource < ResolveCrisisRoll < ChooseCrisisSection 0.08<br> |
| Mutiny Cards drawn | 8.16 | PersonalVices < ResolveSkillCheckAbility < DetermineSkillCheckAbilitiesOrder 2.14<br>ExploitAWeakness < ResolveSkillCheckAbility < DetermineSkillCheckAbilitiesOrder 1.71<br>PrepareForJumpStep < StartTurn < EndTurn 1.01<br>ResolveSkillCheckResult < DetermineSkillCheckResult < TotalSkillCheckStrength 0.56<br>ChooseCrisisSection < ResolveCrisisCard < CrisisStep 0.47<br>Move < MovementStep < StartTurn 0.33<br>RevealMutineer < CreateLoyaltyDeck < StartGame 0.26<br>RevealMutineer < DealLoyaltyCards < SleeperAgentPhase 0.22<br> |
| Population lost | 10.22 | DestroyCivilianShip < ActivateRaider < ActivateRaiderArea 4.50<br>FTLControlResult < FTLControl < ActionStep 1.74<br>LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 1.33<br>LoseResource < ChooseCrisisSection < ResolveCrisisCard 0.71<br>DrawAndDestroyCivilianShips < ResolveSkillCheckResult < DetermineSkillCheckResult 0.23<br>DrawAndDestroyCivilianShips < ResolveDestinationCard < ChooseDestination 0.21<br>DrawAndDestroyCivilianShips < ChooseCrisisSection < ResolveCrisisCard 0.20<br>LoseResource < ResolveDestinationCard < ChooseDestination 0.13<br> |
| Sent to the "Brig" | 3.12 | ResolveSkillCheckResult < DetermineSkillCheckResult < TotalSkillCheckStrength 0.50<br>DrawMutinyCard < PrepareForJumpStep < StartTurn 0.40<br>DrawMutinyCard < PersonalVices < ResolveSkillCheckAbility 0.39<br>DrawMutinyCard < ExploitAWeakness < ResolveSkillCheckAbility 0.37<br>SleeperAgent < SleeperAgentPhase < ObjectiveInstructions 0.26<br>ChooseCharacterForBrig < ResolveCrisisSectionThen < ChooseCrisisSection 0.14<br>DrawMutinyCard < ChooseCrisisSection < ResolveCrisisCard 0.14<br>CylonPowerSendToBrig < RevealCylon < ActionStep 0.13<br> |
| Skill Cards gained | 179.96 | DrawSkillCards < ReceiveSkillsStep < StartTurn 130.39<br>DrawSkillCards < ReceiveStartingSkills < StartGame 11.84<br>PersonalVices < ResolveSkillCheckAbility < DetermineSkillCheckAbilitiesOrder 7.89<br>DrawSkillCardsOfColor < ChooseCrisisSection < ResolveCrisisCard 3.83<br>DrawSkillCards < ResolveCardsBeforeSkillCheck < RevealCardsBeforeSkillCheck 3.74<br>DrawSkillCards < ConsolidatePower < ActionStep 2.30<br>DrawSkillCards < CloseInterruptWindow < OpenInterruptWindow 2.01<br>Memento < OfferMemento < LoseResource 1.71<br> |
| Skill Cards lost | 154.93 | PlayCardsIntoSkillCheck < ResolveCardsBeforeSkillCheck < RevealCardsBeforeSkillCheck 68.47<br>DiscardSkillCards < DiscardStep < StartTurn 14.31<br>DiscardSkillCards < RevealCylon < ActionStep 6.32<br>Move < MovementStep < StartTurn 6.17<br>DiscardSkillCards < ChooseCrisisSection < ResolveCrisisCard 6.08<br>EngineRoom < ActionStep < StartTurn 5.54<br>ExecutiveOrder < ActionStep < StartTurn 4.26<br>PlayCardsBeforeSkillCheck < MakeSkillCheck < ResolveCrisisCard 3.47<br> |

The losses that emptied a resource, in the games that ended with it at 0:

| Resource and loss | Games |
|---|---|
| POPULATION DestroyCivilianShip < ActivateRaider < ActivateRaiderArea | 324 |
| MORALE LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult | 139 |
| POPULATION LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult | 43 |
| MORALE LoseResource < ChooseCrisisSection < ResolveCrisisCard | 28 |
| FUEL LoseResource < ResolveDestinationCard < ChooseDestination | 27 |
| FUEL DamageGalactica < DamageBattlestar < AttackGalacticaResult | 16 |
| MORALE DestroyCivilianShip < ActivateRaider < ActivateRaiderArea | 16 |
| POPULATION DrawAndDestroyCivilianShips < ResolveSkillCheckResult < DetermineSkillCheckResult | 15 |
| FUEL LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult | 14 |
| FUEL DestroyCivilianShip < ActivateRaider < ActivateRaiderArea | 13 |
| FOOD DamageGalactica < DamageBattlestar < AttackGalacticaResult | 10 |
| POPULATION DestroyCivilianShip < DestroyCivilianShips < DrawAndDestroyCivilianShips | 6 |

## Actions

Per game, what the humans and the Cylons did with their actions (an action's decision, its option, a viper's activation by its kind), the 40 most frequent; `no action` where the bot let one go:

| Action | Humans | Cylons |
|---|---|---|
| EngineRoom | 4.62 | 0.02 |
| ExecutiveOrder | 4.49 | 0.14 |
| Command | 3.45 | 0.07 |
| Brig | 3.39 | 0.12 |
| ActivateViper: launch | 3.32 | 0.08 |
| ActivateViper: escort | 2.68 | 0.03 |
| CagPilotAction | 2.16 | 0.00 |
| CylonFleet | 0.00 | 2.16 |
| ActivateViper: move | 2.05 | 0.04 |
| ActivateViper: attack | 1.85 | 0.01 |
| CapricaDrawAndResolveCrisisCards | 0.00 | 1.83 |
| HangarDeck | 1.75 | 0.01 |
| LaunchNuke | 1.67 | 0.05 |
| ConsolidatePower | 1.61 | 0.07 |
| FTLControl | 1.56 | 0.03 |
| RevealCylon | 0.00 | 1.36 |
| no action | 0.34 | 0.77 |
| RevealPersonalGoal | 1.08 | 0.00 |
| CapricaPlaySuperCrisisCard | 0.00 | 0.95 |
| LaunchScout | 0.86 | 0.08 |
| Communications | 0.81 | 0.04 |
| UnorthodoxPlan | 0.83 | 0.02 |
| PresidentTitleAction | 0.72 | 0.05 |
| AdmiralsQuarters | 0.55 | 0.04 |
| WeaponsControl | 0.49 | 0.04 |
| MaximumFirepower | 0.45 | 0.00 |
| ScoutForFuel | 0.39 | 0.01 |
| CombatVeteran | 0.39 | 0.01 |
| PresidentsOffice | 0.38 | 0.00 |
| MainBatteries | 0.31 | 0.03 |
| ResearchLab | 0.25 | 0.04 |
| PopularInfluence | 0.22 | 0.01 |
| BuildNuke | 0.23 | 0.00 |
| WeaponsArmed | 0.21 | 0.01 |
| Treatment | 0.21 | 0.00 |
| FullThrottle | 0.21 | 0.00 |
| InspirationalSpeech | 0.17 | 0.00 |
| RaptorSpecialist | 0.16 | 0.01 |
| PassCagTitle | 0.11 | 0.06 |
| TheStrongSurvive | 0.14 | 0.00 |

## Events

Per game, the 60 most frequent:

| Event | Per game |
|---|---|
| OpenInterruptWindowEvent | 96.11 |
| PlayCardsIntoSkillCheckEvent | 83.41 |
| PlayCardsBeforeSkillCheckEvent | 68.24 |
| ActivateRaiderEvent | 48.45 |
| DrawSkillCardsEvent | 41.98 |
| RollDieEvent | 37.66 |
| ActionStepEvent | 31.85 |
| MovementStepEvent | 31.85 |
| ReceiveSkillsStepEvent | 31.85 |
| StartTurnEvent | 31.85 |
| CrisisStepEvent | 31.76 |
| ActivateCylonShipsStepEvent | 31.75 |
| PrepareForJumpStepEvent | 31.56 |
| DiscardStepEvent | 31.53 |
| EndTurnEvent | 31.53 |
| DetermineSkillCheckAbilitiesOrderEvent | 25.45 |
| ResolveCrisisCardEvent | 21.94 |
| PlayInterruptCardEvent | 20.85 |
| NoOpEvent | 20.03 |
| CloseInterruptWindowEvent | 19.49 |
| MoveEvent | 17.53 |
| MakeSkillCheckEvent | 17.12 |
| ResolveSkillCheckResultEvent | 17.12 |
| EndSkillCheckEvent | 17.11 |
| ResolveCardsBeforeSkillCheckEvent | 16.79 |
| RevealCardsBeforeSkillCheckEvent | 16.79 |
| ShuffleAndDivideCardsEvent | 16.79 |
| DetermineSkillCheckResultEvent | 16.79 |
| TotalSkillCheckStrengthEvent | 16.79 |
| PlayFromDestinyDeckEvent | 16.79 |
| IncreaseJumpPreparationEvent | 16.13 |
| ActivateRaiderAreaEvent | 15.85 |
| ActivateRaiderAreasEvent | 15.85 |
| DiscardSkillCardsEvent | 15.61 |
| LoseResourceEvent | 15.45 |
| ResolveSkillCheckAbilityEvent | 14.66 |
| GrantEvent | 14.12 |
| ChooseCrisisSectionEvent | 13.09 |
| AttackGalacticaEvent | 12.18 |
| AttackGalacticaResultEvent | 12.18 |
| ActivateRaidersEvent | 11.86 |
| ResolveConsequencesEvent | 11.36 |
| ActivateViperEvent | 10.06 |
| AdvancePursuitTrackEvent | 8.59 |
| PlaceShipOnCylonFleetBoardEvent | 8.28 |
| DrawMutinyCardEvent | 8.16 |
| PlaceShipOnCylonFleetBoardResultEvent | 6.91 |
| LaunchViperEvent | 6.65 |
| PlaceCivilianShipEvent | 6.42 |
| DealLoyaltyCardsEvent | 6.36 |
| SelectCharacterEvent | 5.33 |
| AttackViperEvent | 5.12 |
| AttackViperResultEvent | 5.12 |
| DestroyCivilianShipEvent | 4.91 |
| DrawSkillCardsOfColorEvent | 4.89 |
| EngineRoomEvent | 4.87 |
| ExecutiveOrderEvent | 4.79 |
| ActivateHeavyRaidersAndCenturionsEvent | 4.73 |
| ResetActingPlayerEvent | 4.64 |
| OfferUnmannedViperActivationEvent | 4.43 |

## Skill checks

By their stakes when their cards were first asked for: how much better a pass left the humans than a fail, in resources at 8 (`PositionValue`). A check is flipped where its result would have been another without the hidden Cylons' cards.

| Stakes | Checks | Passed | Partly passed | Cards in (mean) | Flipped by hidden Cylons |
|---|---|---|---|---|---|
| 0 to 1 | 2227 | 801 (36%) | 40 (2%) | 2.9 | 175 (8%) |
| 1 to 3 | 9955 | 3998 (40%) | 248 (2%) | 4.1 | 425 (4%) |
| 3 to 10 | 4187 | 1459 (35%) | 99 (2%) | 4.8 | 109 (3%) |
| 10 and more | 422 | 110 (26%) | 9 (2%) | 4.5 | 2 (0%) |

## Suspicion

How suspect the human bots found the players who were hidden Cylons and those who were humans, once a turn each (`Suspicion`), by the round.

| Rounds | Hidden Cylons (mean) | Humans (mean) | Readings |
|---|---|---|---|
| 1 to 3 | 0.25 | 0.19 | 190181 |
| 4 to 6 | 0.46 | 0.18 | 66735 |
| 7 to 9 | 0.54 | 0.13 | 16495 |
| 10 on | 0.45 | 0.24 | 7680 |

## Cylons

The players who held a "You Are a Cylon" card (a Cylon Leader not counted): how many revealed, how many of them at their execution, and how many were sent to the "Brig" while hidden.

| Hidden Cylons | Revealed | At their execution | Never revealed | Sent to the "Brig" while hidden | Of those, revealed later |
|---|---|---|---|---|---|
| 1472 | 1380 (94%) | 18 (1%) | 92 (6%) | 281 (19%) | 267 (95%) |

The reveals by the reason of the bot's answer (its numbers left out; `executed` for the reveal an execution brings, `unrecorded` where no bot answered), with the round and the distance they came at, and how often the Cylons won in the turn of the reveal:

| Reason | Reveals | Round (mean) | Distance (mean) | Cylons won that turn |
|---|---|---|---|---|
| reveal: # revealed against # hidden | 816 | 3.0 | 3.6 | 1 (0%) |
| reveal: exposed, # | 251 | 3.7 | 3.7 | 0 (0%) |
| reveal: a turn in the Brig | 136 | 4.3 | 4.0 | 0 (0%) |
| reveal: accused into the Brig | 94 | 3.9 | 3.8 | 0 (0%) |
| reveal: no way out of the Brig, # | 62 | 3.9 | 4.5 | 0 (0%) |
| executed | 18 | 2.7 | 3.4 | 0 (0%) |
| reveal: nobody has revealed | 2 | 9.5 | 5.0 | 0 (0%) |
| reveal: it wins now | 1 | 3.0 | 4.0 | 1 (100%) |

| Power | Reveals | Round (mean) | Distance (mean) | Cylons won that turn |
|---|---|---|---|---|
| CYLON_CAN_PLACE_CENTURION | 197 | 3.7 | 3.9 | 0 (0%) |
| CYLON_DECREASE_JUMP_TRACK | 187 | 3.3 | 3.8 | 1 (1%) |
| CYLON_DRAW_TREACHERY_CARDS | 205 | 3.5 | 3.9 | 0 (0%) |
| CYLON_SEND_TO_BRIG | 212 | 3.1 | 3.6 | 0 (0%) |
| CYLON_DAMAGE_GALACTICA | 194 | 3.0 | 3.2 | 0 (0%) |
| CYLON_REDUCE_MORALE | 188 | 3.5 | 3.9 | 1 (1%) |
| CYLON_SEND_TO_SICKBAY | 197 | 3.4 | 3.8 | 0 (0%) |

## Findings

None.

## Fallbacks

None.

## Decisions

493016 bot answers, 1900 (0%) of them by the default policy. The 40 most frequent kinds (D a decision on that action, C a choice among those events):

| Kind | Answers | By policy |
|---|---|---|
| D PlayCardsIntoSkillCheckEvent | 83410 | cylon_leader skill check 3175<br>hidden_cylon skill check 5671<br>human skill check 61216<br>revealed_cylon skill check 13348<br> |
| D PlayCardsBeforeSkillCheckEvent | 68245 | cylon_leader motive 1<br>cylon_leader skill check 1357<br>hidden_cylon skill check 5671<br>human skill check 61216<br> |
| D ActionEvent | 42994 | cylon_leader intent 817<br>hidden_cylon intent 2246<br>human intent 35447<br>revealed_cylon intent 4484<br> |
| D DrawSkillCardsEvent | 41982 | cylon_leader cards 1010<br>cylon_leader motive 4<br>hidden_cylon cards 3722<br>human cards 32759<br>revealed_cylon cards 4487<br> |
| C ActionEvent/NoOpEvent | 38144 | cylon_leader accuse 9<br>cylon_leader motive 4<br>cylon_leader turn 813<br>hidden_cylon accuse 45<br>hidden_cylon reveal 2691<br>hidden_cylon turn 196<br>human accuse 3487<br>human turn 26415<br>revealed_cylon cylon turn 4484<br> |
| C MoveEvent/NoOpEvent | 20983 | cylon_leader accuse 8<br>cylon_leader turn 442<br>hidden_cylon accuse 173<br>hidden_cylon turn 1764<br>human accuse 517<br>human turn 13595<br>revealed_cylon cylon turn 4484<br> |
| D PlayInterruptCardEvent | 20852 | cylon_leader interrupt 163<br>hidden_cylon interrupt 2454<br>human interrupt 18235<br> |
| D MoveEvent | 17534 | cylon_leader intent 428<br>hidden_cylon intent 2072<br>human intent 12544<br>revealed_cylon intent 2490<br> |
| D DiscardSkillCardsEvent | 13766 | cylon_leader cards 144<br>hidden_cylon cards 784<br>human cards 11370<br>revealed_cylon cards 1468<br> |
| C ChooseCrisisSectionEvent | 12645 | cylon_leader crisis 155<br>hidden_cylon crisis 1053<br>human crisis 10893<br>revealed_cylon crisis 544<br> |
| D ActivateViperEvent | 10058 | cylon_leader intent 49<br>hidden_cylon intent 104<br>human intent 9905<br> |
| C ActivateViperEvent/NoOpEvent | 8416 | cylon_leader turn 48<br>hidden_cylon turn 117<br>human turn 8251<br> |
| C ActionEvent/ActivateViperEvent/NoOpEvent | 7679 | cylon_leader turn 7<br>hidden_cylon reveal 68<br>human turn 7604<br> |
| C ActivateRaiderAreaEvent | 7481 | cylon_leader combat 336<br>hidden_cylon combat 278<br>human combat 4136<br>revealed_cylon combat 2731<br> |
| C ResolveCrisisCardEvent/SecretDestinyEvent | 6511 | hidden_cylon ability 392<br>human ability 6119<br> |
| D PlaceCivilianShipEvent | 6417 | hidden_cylon combat 598<br>human combat 5819<br> |
| D SelectCharacterEvent | 5329 | human setup 5329<br> |
| C MoveEvent/MovementAbilityEvent/NoOpEvent | 4724 | cylon_leader accuse 1<br>cylon_leader turn 260<br>hidden_cylon accuse 44<br>hidden_cylon turn 550<br>human accuse 98<br>human turn 3771<br> |
| C GrantEvent | 4026 | cylon_leader turn 3<br>hidden_cylon turn 256<br>human turn 3767<br> |
| C ResolveSkillCheckAbilityEvent | 4020 | cylon_leader ability 148<br>hidden_cylon ability 124<br>human ability 3114<br>revealed_cylon ability 634<br> |
| C FastLearnerEvent/NoOpEvent | 3211 | hidden_cylon ability 371<br>human ability 2840<br> |
| C DamageGalacticaEvent/DamagePegasusEvent | 3207 | cylon_leader combat 73<br>hidden_cylon combat 225<br>human combat 2152<br>revealed_cylon combat 757<br> |
| C ChooseDestinationEvent | 3082 | cylon_leader jump 1<br>hidden_cylon jump 304<br>human jump 2777<br> |
| C BlindDevotionEvent/NoOpEvent | 2986 | hidden_cylon ability 321<br>human ability 2665<br> |
| D Discard1MutinyCardEvent | 2865 | cylon_leader cards 120<br>cylon_leader intent 6<br>hidden_cylon cards 101<br>human cards 2628<br>human intent 10<br> |
| D MovementAbilityEvent | 2645 | cylon_leader intent 26<br>hidden_cylon intent 136<br>human intent 2483<br> |
| C GrantedViperActivationEvent/NoOpEvent | 2309 | cylon_leader turn 4<br>hidden_cylon turn 5<br>human turn 2300<br> |
| C PlaceCrisisCardsEvent | 2260 | cylon_leader jump 1<br>hidden_cylon jump 88<br>human jump 2171<br> |
| C MoveCivilianShipEvent/NoOpEvent | 2173 | cylon_leader combat 16<br>hidden_cylon combat 70<br>human combat 2087<br> |
| C NoOpEvent/ReturnAssaultRaptorEvent | 1974 | cylon_leader jump 11<br>hidden_cylon jump 21<br>human jump 1900<br>revealed_cylon jump 42<br> |
| C NoOpEvent/ReconEvent | 1972 | hidden_cylon ability 134<br>human ability 1838<br> |
| C DrawSkillCardsEvent/NoOpEvent | 1935 | cylon_leader cards 32<br>hidden_cylon cards 152<br>human cards 1751<br> |
| C MovementAbilityEvent/NoOpEvent | 1877 | cylon_leader turn 17<br>hidden_cylon turn 99<br>human turn 1761<br> |
| C ResolveCapricaCrisisCardEvent | 1833 | cylon_leader crisis 260<br>revealed_cylon crisis 1573<br> |
| C DestroyCivilianShipEvent | 1783 | cylon_leader combat 86<br>hidden_cylon combat 69<br>human combat 806<br>revealed_cylon combat 822<br> |
| D LaunchViperEvent | 1783 | cylon_leader turn 6<br>hidden_cylon intent 8<br>hidden_cylon turn 4<br>human default 3<br>human intent 6<br>human turn 1756<br> |
| D ExploitAWeaknessEvent | 1757 | cylon_leader ability 52<br>hidden_cylon ability 46<br>human ability 1405<br>revealed_cylon ability 254<br> |
| C DiscardSkillCardsEvent | 1706 | hidden_cylon cards 60<br>human cards 1646<br> |
| C MementoEvent/NoOpEvent | 1521 | hidden_cylon ability 109<br>human ability 1412<br> |
| C MysteriousIntuitionEvent/NoOpEvent | 1457 | hidden_cylon ability 185<br>human ability 1272<br> |

The kinds the default policy answered, with the share of the kind's answers it gave:

| Kind | By the default policy | Of the kind |
|---|---|---|
| C ChooseADifferentPathEvent/ChooseCrisisSectionEvent | 256 | 256 (100%) |
| C LoseResourceEvent/NoOpEvent | 225 | 225 (100%) |
| C TreatmentGiveEvent | 176 | 176 (100%) |
| C PlaceInSetupLocationEvent | 168 | 168 (100%) |
| C OrganizedLocationEvent | 130 | 130 (100%) |
| C NoOpEvent/UseChiefOfStaffEvent | 105 | 105 (100%) |
| C NoOpEvent/UseProbationEvent | 77 | 77 (100%) |
| D SetTheAgendaChoiceEvent | 76 | 76 (100%) |
| C LoseResourceEvent | 62 | 62 (95%) |
| D ChooseCrisisTargetEvent | 58 | 58 (21%) |
| C MoveFromBrigEvent/NoOpEvent | 53 | 53 (100%) |
| C ChooseCharacterForBrigEvent/NoOpEvent | 43 | 43 (100%) |
| C SkilledPoliticianChoiceEvent | 41 | 41 (100%) |
| C DestroyCylonShipsEvent | 36 | 36 (100%) |
| C Discard1MutinyCardEvent/NoOpEvent | 36 | 36 (100%) |
| C AbusePowerChoiceEvent | 34 | 34 (100%) |
| D ReorderTopQuorumCardsEvent | 33 | 33 (100%) |
| C DrawQuorumCardEvent/NoOpEvent/QuorumCardEvent | 19 | 19 (100%) |
| D ChooseCharacterForBrigEvent | 17 | 17 (7%) |
| C ArrestOrderEvent/DiscardHeldQuorumCardEvent | 16 | 16 (100%) |
| C DiscardHeldQuorumCardEvent/FoodRationingEvent | 16 | 16 (100%) |
| C IntolerantEvent/SendToBrigEvent | 15 | 15 (100%) |
| C DiscardHeldQuorumCardEvent/ProbationEvent | 14 | 14 (100%) |
| C AcceptProphecyEvent/DiscardHeldQuorumCardEvent | 13 | 13 (100%) |
| C DiscardHeldQuorumCardEvent/EstablishDogsvilleEvent | 13 | 13 (100%) |
| C DiscardHeldQuorumCardEvent/EnactProductionQuotasEvent | 12 | 12 (100%) |
| C DiscardHeldQuorumCardEvent/InspirationalSpeechEvent | 12 | 12 (100%) |
| C DiscardHeldQuorumCardEvent/PresidentialPardonEvent | 10 | 10 (100%) |
| C ConsultTheOracleEvent/DiscardHeldQuorumCardEvent | 9 | 9 (100%) |
| C DiscardFromDestinyDeckEvent/NoOpEvent | 9 | 9 (100%) |
| C DiscardHeldQuorumCardEvent/ResourcesForGalacticaEvent | 9 | 9 (100%) |
| C NoOpEvent/UseArbitratorEvent | 9 | 9 (100%) |
| C QuarantineChoiceEvent | 9 | 9 (100%) |
| D GlimpseTheFaceOfGodPlaceEvent | 9 | 9 (100%) |
| C DiscardFromDestinyDeckEvent | 8 | 8 (100%) |
| C DiscardHeldQuorumCardEvent/ExecutePrisonerEvent | 8 | 8 (100%) |
| C DiscardHeldQuorumCardEvent/UnsavoryConnectionsEvent | 8 | 8 (100%) |
| C AssignMissionSpecialistEvent/DiscardHeldQuorumCardEvent | 6 | 6 (100%) |
| C AssignVicePresidentEvent/DiscardHeldQuorumCardEvent | 6 | 6 (100%) |
| C DiscardHeldQuorumCardEvent/EncourageMutinyEvent | 6 | 6 (100%) |
| C DiscardHeldQuorumCardEvent/ResignationEvent | 6 | 6 (100%) |
| C AssignArbitratorEvent/DiscardHeldQuorumCardEvent | 5 | 5 (100%) |
| C AuthorizationOfBrutalForceEvent/DiscardHeldQuorumCardEvent | 5 | 5 (100%) |
| C DiscardHeldQuorumCardEvent/ReleaseCylonMugshotsEvent | 5 | 5 (100%) |
| C DiscardHeldQuorumCardEvent/PresidentialOrderEvent | 4 | 4 (100%) |
| D LaunchViperEvent | 3 | 3 (0%) |
| D LocationEvent | 3 | 3 (1%) |
| C DamageHumanFighterEvent | 2 | 2 (100%) |
| C AssignChiefOfStaffEvent/DiscardHeldQuorumCardEvent | 1 | 1 (100%) |
| C BasestarBridgeAbilityEvent | 1 | 1 (100%) |
| C DefendPresidencyEvent | 1 | 1 (100%) |
| C DrawQuorumCardEvent/NoOpEvent | 1 | 1 (100%) |
| D BasestarBridgeShipsEvent | 1 | 1 (100%) |

## Time

| | Median | 99th percentile | Most |
|---|---|---|---|
| A bot's answer | 0.05 ms | 0.76 ms | 41.31 ms |
| Folding its log | 0.06 ms | 0.31 ms | 35.12 ms |

<!-- arena:end -->
