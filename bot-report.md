# Bot report

Written by `./gradlew :core:arena` (`agents/bots.md`, "Arena"): seeded games with a player per side, `default`
the default policy alone, `random` the fuzzer's answers. Notes go outside the markers.

<!-- arena:begin -->
## Run

2026-12-10 17:25 at `bf3d05b4`, 200 games per player count (3-7, seeds 1 to 200), KOBOL, humans `steady`, Cylons `steady`, a cap of 300 rounds, in 1 min 34 s.

## Results

| Players | Games | Humans won | Cylons won | No ending | "Brig" stalls | Rounds (mean) | Distance (mean) |
|---|---|---|---|---|---|---|---|
| 3 | 200 | 13 (7%) | 187 (94%) | 0 | 0 | 11.5 | 6.1 |
| 4 | 200 | 20 (10%) | 180 (90%) | 0 | 0 | 7.3 | 6.3 |
| 5 | 200 | 8 (4%) | 192 (96%) | 0 | 0 | 5.9 | 5.8 |
| 6 | 200 | 11 (6%) | 189 (95%) | 0 | 0 | 4.5 | 6.2 |
| 7 | 200 | 6 (3%) | 194 (97%) | 0 | 0 | 3.9 | 5.8 |

## Endings

| Ending | 3 | 4 | 5 | 6 | 7 |
|---|---|---|---|---|---|
| Fuel at 0 | 9 | 3 | 7 | 7 | 9 |
| Food at 0 | 1 | 1 | 3 | 3 | 6 |
| Morale at 0 | 33 | 18 | 42 | 26 | 43 |
| Population at 0 | 56 | 71 | 81 | 65 | 71 |
| 6 damaged Galactica locations | 22 | 3 | 7 | 6 | 5 |
| Centurions at the end of the Boarding Party track | 20 | 45 | 27 | 41 | 21 |
| Kobol, the humans win | 13 | 20 | 8 | 11 | 6 |
| Kobol, a resource at 0 after the Personal Goals | 46 | 39 | 25 | 41 | 39 |

## Losses

Per game, each resource lost, the Skill Cards that left and reached the hands, the Mutiny Cards drawn and the players sent to the "Brig", by the events they happened in (the closest first, `<` the event it ran in), the 8 largest of each.

| What | Per game | In |
|---|---|---|
| Food lost | 3.79 | LoseResource < ChooseCrisisSection < ResolveCrisisCard 2.11<br>LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 0.97<br>DamageGalactica < DamageBattlestar < AttackGalacticaResult 0.23<br>LoseResource < ResolveCrisisRoll < ChooseCrisisSection 0.15<br>LoseResource < ResolveCrisisSection < ChooseCrisisSection 0.13<br>ChooseGalacticaDamageTokens < CylonPowerDamageGalactica < RevealCylon 0.04<br>DamageGalactica < DamageBattlestar < ResolveConsequences 0.03<br>DamageGalactica < DamageBattlestar < ResolveSkillCheckResult 0.03<br> |
| Fuel lost | 5.78 | LoseResource < ResolveDestinationCard < ChooseDestination 3.59<br>LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 0.55<br>LoseResource < ChooseCrisisSection < ResolveCrisisCard 0.49<br>DestroyCivilianShip < ActivateRaider < ActivateRaiderArea 0.40<br>DamageGalactica < DamageBattlestar < AttackGalacticaResult 0.22<br>LoseResource < ResolveCrisisRoll < ChooseCrisisSection 0.13<br>LoseResource < ResolveDestinationCard < DrawDestinationCards 0.10<br>ChooseGalacticaDamageTokens < CylonPowerDamageGalactica < RevealCylon 0.06<br> |
| Morale lost | 7.48 | LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 3.90<br>LoseResource < ChooseCrisisSection < ResolveCrisisCard 2.01<br>DestroyCivilianShip < ActivateRaider < ActivateRaiderArea 0.43<br>LoseResource < ResolveDestinationCard < ChooseDestination 0.22<br>LoseResource < CylonPowerReduceMorale < RevealCylon 0.14<br>LoseResource < ResolveCrisisSection < ChooseCrisisSection 0.11<br>LoseResource < ResolveCrisisRoll < ChooseCrisisSection 0.10<br>IronWill < DetermineSkillCheckResult < TotalSkillCheckStrength 0.09<br> |
| Mutiny Cards drawn | 8.25 | PersonalVices < ResolveSkillCheckAbility < DetermineSkillCheckAbilitiesOrder 2.27<br>ExploitAWeakness < ResolveSkillCheckAbility < DetermineSkillCheckAbilitiesOrder 1.80<br>PrepareForJumpStep < StartTurn < EndTurn 0.96<br>ResolveSkillCheckResult < DetermineSkillCheckResult < TotalSkillCheckStrength 0.55<br>ChooseCrisisSection < ResolveCrisisCard < CrisisStep 0.43<br>Move < MovementStep < StartTurn 0.37<br>RevealMutineer < CreateLoyaltyDeck < StartGame 0.26<br>RevealMutineer < DealLoyaltyCards < SleeperAgentPhase 0.21<br> |
| Population lost | 10.49 | DestroyCivilianShip < ActivateRaider < ActivateRaiderArea 4.99<br>FTLControlResult < FTLControl < ActionStep 1.85<br>LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 1.26<br>LoseResource < ChooseCrisisSection < ResolveCrisisCard 0.63<br>DrawAndDestroyCivilianShips < ResolveDestinationCard < ChooseDestination 0.19<br>DrawAndDestroyCivilianShips < ResolveSkillCheckResult < DetermineSkillCheckResult 0.18<br>DrawAndDestroyCivilianShips < ChooseCrisisSection < ResolveCrisisCard 0.17<br>LoseResource < ResolveDestinationCard < ChooseDestination 0.13<br> |
| Sent to the "Brig" | 3.13 | ResolveSkillCheckResult < DetermineSkillCheckResult < TotalSkillCheckStrength 0.55<br>DrawMutinyCard < PersonalVices < ResolveSkillCheckAbility 0.44<br>DrawMutinyCard < PrepareForJumpStep < StartTurn 0.38<br>DrawMutinyCard < ExploitAWeakness < ResolveSkillCheckAbility 0.36<br>SleeperAgent < SleeperAgentPhase < ObjectiveInstructions 0.26<br>ChooseCharacterForBrig < ResolveCrisisSectionThen < ChooseCrisisSection 0.15<br>CylonPowerSendToBrig < RevealCylon < ActionStep 0.13<br>DrawMutinyCard < ChooseCrisisSection < ResolveCrisisCard 0.13<br> |
| Skill Cards gained | 175.03 | DrawSkillCards < ReceiveSkillsStep < StartTurn 129.26<br>DrawSkillCards < ReceiveStartingSkills < StartGame 11.84<br>PersonalVices < ResolveSkillCheckAbility < DetermineSkillCheckAbilitiesOrder 8.53<br>DrawSkillCardsOfColor < ChooseCrisisSection < ResolveCrisisCard 3.57<br>DrawSkillCards < CloseInterruptWindow < OpenInterruptWindow 2.75<br>DrawSkillCards < ConsolidatePower < ActionStep 2.60<br>Memento < OfferMemento < LoseResource 1.50<br>Memento < OfferMemento < DestroyCivilianShip 1.42<br> |
| Skill Cards lost | 149.10 | PlayCardsIntoSkillCheck < ResolveCardsBeforeSkillCheck < RevealCardsBeforeSkillCheck 67.11<br>DiscardSkillCards < DiscardStep < StartTurn 16.89<br>DiscardSkillCards < RevealCylon < ActionStep 7.39<br>Move < MovementStep < StartTurn 6.98<br>EngineRoom < ActionStep < StartTurn 6.59<br>DiscardSkillCards < ChooseCrisisSection < ResolveCrisisCard 5.67<br>ExecutiveOrder < ActionStep < StartTurn 3.96<br>EngineRoom < Grant < ExecutiveOrder 2.92<br> |

The losses that emptied a resource, in the games that ended with it at 0:

| Resource and loss | Games |
|---|---|
| POPULATION DestroyCivilianShip < ActivateRaider < ActivateRaiderArea | 339 |
| MORALE LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult | 160 |
| POPULATION LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult | 47 |
| FUEL LoseResource < ResolveDestinationCard < ChooseDestination | 41 |
| MORALE DestroyCivilianShip < ActivateRaider < ActivateRaiderArea | 25 |
| MORALE LoseResource < ChooseCrisisSection < ResolveCrisisCard | 21 |
| FUEL DamageGalactica < DamageBattlestar < AttackGalacticaResult | 17 |
| FUEL LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult | 11 |
| FOOD DamageGalactica < DamageBattlestar < AttackGalacticaResult | 7 |
| FUEL DestroyCivilianShip < ActivateRaider < ActivateRaiderArea | 7 |
| POPULATION DestroyCivilianShip < DestroyCivilianShips < DrawAndDestroyCivilianShips | 7 |
| POPULATION DrawAndDestroyCivilianShips < ResolveSkillCheckResult < DetermineSkillCheckResult | 7 |

## Actions

Per game, what the humans and the Cylons did with their actions (an action's decision, its option, a viper's activation by its kind), the 40 most frequent; `no action` where the bot let one go:

| Action | Humans | Cylons |
|---|---|---|
| EngineRoom | 5.18 | 0.02 |
| ExecutiveOrder | 4.11 | 0.14 |
| ActivateViper: launch | 4.04 | 0.07 |
| Command | 4.02 | 0.08 |
| Brig | 3.28 | 0.12 |
| ActivateViper: escort | 2.31 | 0.06 |
| CylonFleet | 0.00 | 2.20 |
| ActivateViper: attack | 1.99 | 0.01 |
| HangarDeck | 1.97 | 0.02 |
| ActivateViper: move | 1.86 | 0.07 |
| CapricaDrawAndResolveCrisisCards | 0.00 | 1.73 |
| ConsolidatePower | 1.66 | 0.06 |
| LaunchNuke | 1.63 | 0.04 |
| FTLControl | 1.63 | 0.02 |
| CagPilotAction | 1.45 | 0.00 |
| RevealCylon | 0.00 | 1.35 |
| no action | 0.36 | 0.63 |
| CapricaPlaySuperCrisisCard | 0.00 | 0.97 |
| Communications | 0.89 | 0.05 |
| RevealPersonalGoal | 0.85 | 0.00 |
| UnorthodoxPlan | 0.82 | 0.02 |
| AdmiralsQuarters | 0.69 | 0.04 |
| PresidentTitleAction | 0.65 | 0.04 |
| LaunchScout | 0.53 | 0.09 |
| WeaponsControl | 0.46 | 0.02 |
| MainBatteries | 0.37 | 0.02 |
| CombatVeteran | 0.35 | 0.01 |
| ScoutForFuel | 0.33 | 0.01 |
| PresidentsOffice | 0.27 | 0.00 |
| PopularInfluence | 0.24 | 0.01 |
| BuildNuke | 0.23 | 0.01 |
| WeaponsArmed | 0.21 | 0.00 |
| ResearchLab | 0.18 | 0.02 |
| Treatment | 0.19 | 0.00 |
| InspirationalSpeech | 0.16 | 0.01 |
| TheStrongSurvive | 0.14 | 0.01 |
| RaptorSpecialist | 0.13 | 0.01 |
| FullThrottle | 0.12 | 0.00 |
| PassCagTitle | 0.07 | 0.05 |
| MaximumFirepower | 0.11 | 0.00 |

## Events

Per game, the 60 most frequent:

| Event | Per game |
|---|---|
| OpenInterruptWindowEvent | 88.73 |
| PlayCardsIntoSkillCheckEvent | 80.27 |
| PlayCardsBeforeSkillCheckEvent | 65.57 |
| ActivateRaiderEvent | 47.61 |
| DrawSkillCardsEvent | 40.00 |
| RollDieEvent | 33.92 |
| ActionStepEvent | 31.38 |
| MovementStepEvent | 31.38 |
| ReceiveSkillsStepEvent | 31.38 |
| StartTurnEvent | 31.38 |
| CrisisStepEvent | 31.29 |
| ActivateCylonShipsStepEvent | 31.29 |
| PrepareForJumpStepEvent | 31.12 |
| DiscardStepEvent | 31.10 |
| EndTurnEvent | 31.10 |
| DetermineSkillCheckAbilitiesOrderEvent | 26.71 |
| PlayInterruptCardEvent | 25.07 |
| CloseInterruptWindowEvent | 21.22 |
| ResolveCrisisCardEvent | 20.85 |
| NoOpEvent | 17.75 |
| MoveEvent | 17.29 |
| MakeSkillCheckEvent | 16.47 |
| ResolveSkillCheckResultEvent | 16.47 |
| EndSkillCheckEvent | 16.46 |
| PlayFromDestinyDeckEvent | 16.16 |
| ResolveCardsBeforeSkillCheckEvent | 16.16 |
| RevealCardsBeforeSkillCheckEvent | 16.16 |
| ShuffleAndDivideCardsEvent | 16.16 |
| DetermineSkillCheckResultEvent | 16.15 |
| TotalSkillCheckStrengthEvent | 16.15 |
| DiscardSkillCardsEvent | 16.00 |
| IncreaseJumpPreparationEvent | 15.58 |
| ActivateRaiderAreaEvent | 15.56 |
| ActivateRaiderAreasEvent | 15.56 |
| ResolveSkillCheckAbilityEvent | 15.41 |
| LoseResourceEvent | 14.88 |
| ChooseCrisisSectionEvent | 12.38 |
| AttackGalacticaEvent | 12.37 |
| AttackGalacticaResultEvent | 12.37 |
| GrantEvent | 12.30 |
| ActivateRaidersEvent | 11.35 |
| ResolveConsequencesEvent | 11.03 |
| ActivateViperEvent | 10.41 |
| DrawMutinyCardEvent | 8.25 |
| AdvancePursuitTrackEvent | 8.11 |
| LaunchViperEvent | 7.90 |
| PlaceShipOnCylonFleetBoardEvent | 7.83 |
| PlaceShipOnCylonFleetBoardResultEvent | 6.45 |
| DealLoyaltyCardsEvent | 6.07 |
| PlaceCivilianShipEvent | 6.06 |
| EngineRoomEvent | 5.45 |
| DestroyCivilianShipEvent | 5.38 |
| SelectCharacterEvent | 5.33 |
| OfferUnmannedViperActivationEvent | 4.98 |
| CommandEvent | 4.85 |
| DrawSkillCardsOfColorEvent | 4.61 |
| ActivateHeavyRaidersAndCenturionsEvent | 4.56 |
| ExecutiveOrderEvent | 4.43 |
| ResetActingPlayerEvent | 4.26 |
| ActivateCylonBasestarsEvent | 4.04 |

## Skill checks

By their stakes when their cards were first asked for: how much better a pass left the humans than a fail, in resources at 8 (`PositionValue`). A check is flipped where its result would have been another without the hidden Cylons' cards.

| Stakes | Checks | Passed | Partly passed | Cards in (mean) | Flipped by hidden Cylons |
|---|---|---|---|---|---|
| 0 to 1 | 2270 | 864 (38%) | 38 (2%) | 2.9 | 124 (5%) |
| 1 to 3 | 9496 | 3988 (42%) | 224 (2%) | 4.3 | 272 (3%) |
| 3 to 10 | 3940 | 1331 (34%) | 127 (3%) | 4.7 | 90 (2%) |
| 10 and more | 448 | 124 (28%) | 10 (2%) | 4.9 | 4 (1%) |

## Suspicion

How suspect the human bots found the players who were hidden Cylons and those who were humans, once a turn each (`Suspicion`), by the round.

| Rounds | Hidden Cylons (mean) | Humans (mean) | Readings |
|---|---|---|---|
| 1 to 3 | 0.28 | 0.21 | 186956 |
| 4 to 6 | 0.53 | 0.22 | 65131 |
| 7 to 9 | 0.72 | 0.20 | 15673 |
| 10 on | 0.52 | 0.32 | 8173 |

## Cylons

The players who held a "You Are a Cylon" card (a Cylon Leader not counted): how many revealed, how many of them at their execution, and how many were sent to the "Brig" while hidden.

| Hidden Cylons | Revealed | At their execution | Never revealed | Sent to the "Brig" while hidden | Of those, revealed later |
|---|---|---|---|---|---|
| 1460 | 1367 (94%) | 14 (1%) | 93 (6%) | 245 (17%) | 232 (95%) |

The reveals by the reason of the bot's answer (its numbers left out; `executed` for the reveal an execution brings, `unrecorded` where no bot answered), with the round and the distance they came at, and how often the Cylons won in the turn of the reveal:

| Reason | Reveals | Round (mean) | Distance (mean) | Cylons won that turn |
|---|---|---|---|---|
| reveal: # revealed against # hidden | 890 | 2.9 | 3.4 | 0 (0%) |
| reveal: exposed, # | 173 | 3.5 | 3.8 | 0 (0%) |
| reveal: a turn in the Brig | 133 | 4.9 | 4.2 | 0 (0%) |
| reveal: accused into the Brig | 100 | 4.2 | 3.9 | 0 (0%) |
| reveal: no way out of the Brig, # | 57 | 3.7 | 4.5 | 0 (0%) |
| executed | 14 | 1.6 | 2.1 | 0 (0%) |

| Power | Reveals | Round (mean) | Distance (mean) | Cylons won that turn |
|---|---|---|---|---|
| CYLON_CAN_PLACE_CENTURION | 192 | 3.3 | 3.6 | 0 (0%) |
| CYLON_DECREASE_JUMP_TRACK | 187 | 3.4 | 3.9 | 0 (0%) |
| CYLON_DRAW_TREACHERY_CARDS | 197 | 3.6 | 3.9 | 0 (0%) |
| CYLON_SEND_TO_BRIG | 207 | 3.0 | 3.5 | 0 (0%) |
| CYLON_DAMAGE_GALACTICA | 190 | 2.9 | 3.2 | 0 (0%) |
| CYLON_REDUCE_MORALE | 198 | 3.7 | 3.7 | 0 (0%) |
| CYLON_SEND_TO_SICKBAY | 196 | 3.3 | 3.6 | 0 (0%) |

## Findings

None.

## Fallbacks

None.

## Decisions

480520 bot answers, 1924 (0%) of them by the default policy. The 40 most frequent kinds (D a decision on that action, C a choice among those events):

| Kind | Answers | By policy |
|---|---|---|
| D PlayCardsIntoSkillCheckEvent | 80268 | cylon_leader skill check 2997<br>hidden_cylon skill check 5184<br>human skill check 59128<br>revealed_cylon skill check 12959<br> |
| D PlayCardsBeforeSkillCheckEvent | 65574 | cylon_leader motive 1<br>cylon_leader skill check 1261<br>hidden_cylon skill check 5184<br>human skill check 59128<br> |
| D ActionEvent | 41782 | cylon_leader intent 782<br>hidden_cylon intent 2203<br>human intent 34348<br>revealed_cylon intent 4449<br> |
| D DrawSkillCardsEvent | 39996 | cylon_leader cards 964<br>cylon_leader motive 1<br>hidden_cylon cards 3426<br>hidden_cylon intent 1<br>human cards 31131<br>human intent 26<br>revealed_cylon cards 4447<br> |
| C ActionEvent/NoOpEvent | 39654 | cylon_leader accuse 7<br>cylon_leader motive 2<br>cylon_leader turn 784<br>hidden_cylon accuse 43<br>hidden_cylon reveal 2540<br>hidden_cylon turn 211<br>human accuse 3462<br>human turn 28161<br>revealed_cylon cylon turn 4444<br> |
| D PlayInterruptCardEvent | 25071 | cylon_leader interrupt 133<br>cylon_leader motive 2<br>hidden_cylon interrupt 2494<br>human interrupt 22442<br> |
| C MoveEvent/NoOpEvent | 20277 | cylon_leader accuse 5<br>cylon_leader turn 444<br>hidden_cylon accuse 154<br>hidden_cylon turn 1611<br>human accuse 630<br>human turn 12989<br>revealed_cylon cylon turn 4444<br> |
| D MoveEvent | 17290 | cylon_leader intent 405<br>hidden_cylon intent 1879<br>human intent 12530<br>revealed_cylon intent 2476<br> |
| D DiscardSkillCardsEvent | 14213 | cylon_leader cards 132<br>hidden_cylon cards 790<br>human cards 11795<br>revealed_cylon cards 1496<br> |
| C ChooseCrisisSectionEvent | 11952 | cylon_leader crisis 130<br>hidden_cylon crisis 931<br>human crisis 10359<br>revealed_cylon crisis 532<br> |
| D ActivateViperEvent | 10406 | cylon_leader intent 45<br>hidden_cylon intent 156<br>human intent 10205<br> |
| C ActivateViperEvent/NoOpEvent | 9646 | cylon_leader turn 44<br>hidden_cylon turn 158<br>human turn 9444<br> |
| C ActivateRaiderAreaEvent | 7357 | cylon_leader combat 310<br>hidden_cylon combat 246<br>human combat 3950<br>revealed_cylon combat 2851<br> |
| C ResolveCrisisCardEvent/SecretDestinyEvent | 6175 | hidden_cylon ability 438<br>human ability 5737<br> |
| D PlaceCivilianShipEvent | 6061 | hidden_cylon combat 489<br>human combat 5572<br> |
| D SelectCharacterEvent | 5329 | human setup 5329<br> |
| C MoveEvent/MovementAbilityEvent/NoOpEvent | 4370 | cylon_leader accuse 2<br>cylon_leader turn 225<br>hidden_cylon accuse 41<br>hidden_cylon turn 558<br>human accuse 137<br>human turn 3407<br> |
| C ResolveSkillCheckAbilityEvent | 4253 | cylon_leader ability 126<br>hidden_cylon ability 123<br>human ability 3364<br>revealed_cylon ability 640<br> |
| C ActionEvent/ActivateViperEvent/NoOpEvent | 3882 | cylon_leader turn 6<br>hidden_cylon reveal 11<br>human accuse 1<br>human turn 3864<br> |
| C GrantEvent | 3577 | cylon_leader turn 2<br>hidden_cylon turn 182<br>human turn 3393<br> |
| C DamageGalacticaEvent/DamagePegasusEvent | 3243 | cylon_leader combat 94<br>cylon_leader motive 1<br>hidden_cylon combat 219<br>human combat 1972<br>revealed_cylon combat 957<br> |
| C FastLearnerEvent/NoOpEvent | 3102 | hidden_cylon ability 318<br>human ability 2784<br> |
| C ChooseDestinationEvent | 3050 | hidden_cylon jump 272<br>human jump 2778<br> |
| D Discard1MutinyCardEvent | 2990 | cylon_leader cards 105<br>cylon_leader intent 4<br>hidden_cylon cards 85<br>hidden_cylon intent 3<br>human cards 2788<br>human intent 5<br> |
| C BlindDevotionEvent/NoOpEvent | 2897 | hidden_cylon ability 306<br>human ability 2591<br> |
| C MoveCivilianShipEvent/NoOpEvent | 2363 | cylon_leader combat 24<br>hidden_cylon combat 88<br>human combat 2251<br> |
| D MovementAbilityEvent | 2291 | cylon_leader intent 27<br>hidden_cylon intent 138<br>human intent 2126<br> |
| C PlaceCrisisCardsEvent | 2174 | hidden_cylon jump 98<br>human jump 2076<br> |
| C MovementAbilityEvent/NoOpEvent | 2090 | cylon_leader turn 17<br>hidden_cylon turn 89<br>human turn 1984<br> |
| D LaunchViperEvent | 2019 | cylon_leader turn 6<br>hidden_cylon intent 6<br>hidden_cylon turn 9<br>human intent 11<br>human turn 1987<br> |
| C DestroyCivilianShipEvent | 1968 | cylon_leader combat 117<br>hidden_cylon combat 97<br>human combat 838<br>revealed_cylon combat 916<br> |
| C NoOpEvent/ReconEvent | 1954 | hidden_cylon ability 131<br>human ability 1823<br> |
| D ExploitAWeaknessEvent | 1838 | cylon_leader ability 59<br>cylon_leader motive 1<br>hidden_cylon ability 50<br>human ability 1464<br>revealed_cylon ability 264<br> |
| C ResolveCapricaCrisisCardEvent | 1734 | cylon_leader crisis 238<br>revealed_cylon crisis 1496<br> |
| C DiscardSkillCardsEvent | 1648 | hidden_cylon cards 67<br>human cards 1581<br> |
| C MementoEvent/NoOpEvent | 1461 | hidden_cylon ability 122<br>human ability 1339<br> |
| C MysteriousIntuitionEvent/NoOpEvent | 1341 | hidden_cylon ability 149<br>human ability 1192<br> |
| C GiveLoyaltyCardsEvent | 1274 | revealed_cylon target 1274<br> |
| C NoOpEvent/ReturnAssaultRaptorEvent | 1268 | cylon_leader jump 16<br>hidden_cylon jump 28<br>human jump 1182<br>revealed_cylon jump 42<br> |
| C CommandAuthorityEvent/NoOpEvent | 1260 | hidden_cylon ability 167<br>human ability 1093<br> |

The kinds the default policy answered, with the share of the kind's answers it gave:

| Kind | By the default policy | Of the kind |
|---|---|---|
| C ChooseADifferentPathEvent/ChooseCrisisSectionEvent | 261 | 261 (100%) |
| C LoseResourceEvent/NoOpEvent | 224 | 224 (100%) |
| C PlaceInSetupLocationEvent | 162 | 162 (100%) |
| C TreatmentGiveEvent | 160 | 160 (100%) |
| D TiebreakCardsBeforeSkillCheckEvent | 147 | 147 (100%) |
| C OrganizedLocationEvent | 84 | 84 (100%) |
| D SetTheAgendaChoiceEvent | 70 | 70 (100%) |
| C DrawSkillCardsEvent/NoOpEvent | 67 | 67 (100%) |
| D ChooseCrisisTargetEvent | 63 | 63 (25%) |
| C LoseResourceEvent | 62 | 62 (95%) |
| C NoOpEvent/UseChiefOfStaffEvent | 62 | 62 (100%) |
| C MoveFromBrigEvent/NoOpEvent | 54 | 54 (100%) |
| C ChooseCharacterForBrigEvent/NoOpEvent | 37 | 37 (100%) |
| C AbusePowerChoiceEvent | 36 | 36 (100%) |
| C DestroyCylonShipsEvent | 36 | 36 (100%) |
| C SkilledPoliticianChoiceEvent | 36 | 36 (100%) |
| C NoOpEvent/UseProbationEvent | 33 | 33 (100%) |
| C Discard1MutinyCardEvent/NoOpEvent | 25 | 25 (100%) |
| C ArrestOrderEvent/DiscardHeldQuorumCardEvent | 23 | 23 (100%) |
| C IntolerantEvent/SendToBrigEvent | 19 | 19 (100%) |
| C DiscardHeldQuorumCardEvent/EstablishDogsvilleEvent | 18 | 18 (100%) |
| D ReorderTopQuorumCardsEvent | 17 | 17 (100%) |
| C DiscardHeldQuorumCardEvent/FoodRationingEvent | 15 | 15 (100%) |
| C DrawQuorumCardEvent/NoOpEvent/QuorumCardEvent | 14 | 14 (100%) |
| C QuarantineChoiceEvent | 14 | 14 (100%) |
| C DiscardHeldQuorumCardEvent/UnsavoryConnectionsEvent | 13 | 13 (100%) |
| C DiscardHeldQuorumCardEvent/ExecutePrisonerEvent | 12 | 12 (100%) |
| C DiscardHeldQuorumCardEvent/InspirationalSpeechEvent | 12 | 12 (100%) |
| D ChooseCharacterForBrigEvent | 12 | 12 (5%) |
| C DiscardHeldQuorumCardEvent/PresidentialPardonEvent | 11 | 11 (100%) |
| C DiscardHeldQuorumCardEvent/ProbationEvent | 11 | 11 (100%) |
| C DiscardHeldQuorumCardEvent/EnactProductionQuotasEvent | 10 | 10 (100%) |
| C AcceptProphecyEvent/DiscardHeldQuorumCardEvent | 9 | 9 (100%) |
| D GlimpseTheFaceOfGodPlaceEvent | 9 | 9 (100%) |
| C ConsultTheOracleEvent/DiscardHeldQuorumCardEvent | 8 | 8 (100%) |
| C DiscardHeldQuorumCardEvent/EncourageMutinyEvent | 8 | 8 (100%) |
| C AssignMissionSpecialistEvent/DiscardHeldQuorumCardEvent | 7 | 7 (100%) |
| C AuthorizationOfBrutalForceEvent/DiscardHeldQuorumCardEvent | 7 | 7 (100%) |
| C DiscardHeldQuorumCardEvent/ReleaseCylonMugshotsEvent | 7 | 7 (100%) |
| C DiscardHeldQuorumCardEvent/ResignationEvent | 7 | 7 (100%) |
| C NoOpEvent/UseArbitratorEvent | 7 | 7 (100%) |
| C AssignVicePresidentEvent/DiscardHeldQuorumCardEvent | 6 | 6 (100%) |
| C DiscardFromDestinyDeckEvent | 6 | 6 (100%) |
| C DiscardFromDestinyDeckEvent/NoOpEvent | 6 | 6 (100%) |
| C DiscardHeldQuorumCardEvent/ResourcesForGalacticaEvent | 5 | 5 (100%) |
| C DiscardHeldQuorumCardEvent/PresidentialOrderEvent | 4 | 4 (100%) |
| C AssignChiefOfStaffEvent/DiscardHeldQuorumCardEvent | 3 | 3 (100%) |
| C DamageHumanFighterEvent | 3 | 3 (100%) |
| C CivilianSelfDefenseEvent/DiscardHeldQuorumCardEvent | 2 | 2 (100%) |

## Time

| | Median | 99th percentile | Most |
|---|---|---|---|
| A bot's answer | 0.04 ms | 0.72 ms | 27.05 ms |
| Folding its log | 0.06 ms | 0.30 ms | 21.91 ms |

<!-- arena:end -->
