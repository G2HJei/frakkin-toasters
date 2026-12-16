# Bot report

Written by `./gradlew :core:arena` (`agents/bots.md`, "Arena"): seeded games with a player per side, `default`
the default policy alone, `random` the fuzzer's answers. Notes go outside the markers.

<!-- arena:begin -->
## Run

2026-12-16 07:58 at `a7070eb6`, 300 games per player count (3-7, seeds 1 to 300), ALL, humans `steady`, Cylons `steady`, a cap of 300 rounds, in 4 min 41 s.

## Results

| Players | Games | Humans won | Cylons won | No ending | "Brig" stalls | Rounds (mean) | Distance (mean) |
|---|---|---|---|---|---|---|---|
| 3 | 300 | 22 (7%) | 278 (93%) | 0 | 0 | 10.5 | 6.4 |
| 4 | 300 | 32 (11%) | 268 (89%) | 0 | 0 | 7.5 | 6.9 |
| 5 | 300 | 14 (5%) | 286 (95%) | 0 | 0 | 6.0 | 6.5 |
| 6 | 300 | 19 (6%) | 281 (94%) | 0 | 0 | 4.8 | 6.9 |
| 7 | 300 | 14 (5%) | 286 (95%) | 0 | 0 | 4.1 | 6.5 |

## Objectives

| Objective | Games | Humans won | Cylons won | No ending | "Brig" stalls | Rounds (mean) | Distance (mean) |
|---|---|---|---|---|---|---|---|
| KOBOL | 500 | 45 (9%) | 455 (91%) | 0 | 0 | 6.7 | 6.5 |
| EARTH | 500 | 21 (4%) | 479 (96%) | 0 | 0 | 7.2 | 6.9 |
| IONIAN_NEBULA | 500 | 35 (7%) | 465 (93%) | 0 | 0 | 5.9 | 6.5 |

## Endings

| Ending | 3 | 4 | 5 | 6 | 7 |
|---|---|---|---|---|---|
| Fuel at 0 | 20 | 18 | 12 | 18 | 17 |
| Food at 0 | 4 | 1 | 1 | 3 | 3 |
| Morale at 0 | 68 | 42 | 45 | 31 | 52 |
| Population at 0 | 77 | 94 | 122 | 124 | 106 |
| 6 damaged Galactica locations | 33 | 25 | 27 | 19 | 27 |
| Centurions at the end of the Boarding Party track | 25 | 22 | 22 | 12 | 22 |
| Kobol, the humans win | 9 | 17 | 6 | 9 | 4 |
| Kobol, a resource at 0 after the Personal Goals | 21 | 21 | 22 | 25 | 17 |
| Earth, the humans win | 4 | 7 | 2 | 2 | 6 |
| Earth, a resource at 0 after the Personal Goals | 7 | 12 | 12 | 19 | 12 |
| Ionian Nebula, the humans win | 9 | 8 | 6 | 8 | 4 |
| Ionian Nebula, a resource at 0 after the Personal Goals | 23 | 33 | 23 | 30 | 30 |

## Losses

Per game, each resource lost, the Skill Cards that left and reached the hands, the Mutiny Cards drawn and the players sent to the "Brig", by the events they happened in (the closest first, `<` the event it ran in), the 8 largest of each.

| What | Per game | In |
|---|---|---|
| Food lost | 3.95 | LoseResource < ChooseCrisisSection < ResolveCrisisCard 2.37<br>LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 0.87<br>LoseResource < ResolveCrisisRoll < ChooseCrisisSection 0.21<br>DamageGalactica < DamageBattlestar < AttackGalacticaResult 0.16<br>LoseResource < ResolveCrisisSection < ChooseCrisisSection 0.16<br>DamageGalactica < DamageBattlestar < ResolveSkillCheckResult 0.02<br>EndGame < JumpingTheFleet < FTLControlResult 0.02<br>DamageGalactica < DamageBattlestar < ChooseCrisisSection 0.02<br> |
| Fuel lost | 6.18 | LoseResource < ResolveDestinationCard < ChooseDestination 3.89<br>LoseResource < ChooseCrisisSection < ResolveCrisisCard 0.63<br>LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 0.52<br>DestroyCivilianShip < ActivateRaider < ActivateRaiderArea 0.43<br>LoseResource < ResolveCrisisRoll < ChooseCrisisSection 0.17<br>DamageGalactica < DamageBattlestar < AttackGalacticaResult 0.17<br>LoseResource < ResolveDestinationCard < DrawDestinationCards 0.08<br>LoseResource < CrashLandingFail < ResolveSkillCheckResult 0.03<br> |
| Morale lost | 7.72 | LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 3.00<br>LoseResource < ChooseCrisisSection < ResolveCrisisCard 2.74<br>DestroyCivilianShip < ActivateRaider < ActivateRaiderArea 0.45<br>LoseResource < ResolveDestinationCard < ChooseDestination 0.27<br>Execute < TraumaDisaster < TakeLocationTrauma 0.18<br>LoseResource < ResolveCrisisRoll < ChooseCrisisSection 0.18<br>LoseResource < ResolveCrisisSection < ChooseCrisisSection 0.15<br>LoseResource < CylonPowerReduceMorale < RevealCylon 0.09<br> |
| Mutiny Cards drawn | 8.09 | PersonalVices < ResolveSkillCheckAbility < DetermineSkillCheckAbilitiesOrder 1.87<br>ExploitAWeakness < ResolveSkillCheckAbility < DetermineSkillCheckAbilitiesOrder 1.48<br>PrepareForJumpStep < StartTurn < EndTurn 1.21<br>DiscardSkillCards < ChooseCrisisSection < ResolveCrisisCard 0.49<br>ChooseCrisisSection < ResolveCrisisCard < CrisisStep 0.48<br>ResolveSkillCheckResult < DetermineSkillCheckResult < TotalSkillCheckStrength 0.39<br>RevealMutineer < CreateLoyaltyDeck < StartGame 0.26<br>DiscardSkillCards < DiscardStep < StartTurn 0.25<br> |
| Population lost | 10.61 | DestroyCivilianShip < ActivateRaider < ActivateRaiderArea 5.12<br>FTLControlResult < FTLControl < ActionStep 1.75<br>LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 0.93<br>LoseResource < ChooseCrisisSection < ResolveCrisisCard 0.87<br>DrawAndDestroyCivilianShips < ResolveDestinationCard < ChooseDestination 0.26<br>DrawAndDestroyCivilianShips < ChooseCrisisSection < ResolveCrisisCard 0.21<br>LoseResource < ResolveCrisisRoll < ChooseCrisisSection 0.19<br>DrawAndDestroyCivilianShips < ResolveSkillCheckResult < DetermineSkillCheckResult 0.17<br> |
| Sent to the "Brig" | 3.57 | ResolveSkillCheckResult < DetermineSkillCheckResult < TotalSkillCheckStrength 0.68<br>DrawMutinyCard < PrepareForJumpStep < StartTurn 0.58<br>DrawMutinyCard < PersonalVices < ResolveSkillCheckAbility 0.45<br>DrawMutinyCard < ExploitAWeakness < ResolveSkillCheckAbility 0.38<br>SleeperAgent < SleeperAgentPhase < ObjectiveInstructions 0.29<br>ChooseCharacterForBrig < ResolveCrisisSectionThen < ChooseCrisisSection 0.15<br>CylonPowerSendToBrig < RevealCylon < ActionStep 0.11<br>NecessarySteps < DrawMutinyCard < PrepareForJumpStep 0.09<br> |
| Skill Cards gained | 196.91 | DrawSkillCards < ReceiveSkillsStep < StartTurn 127.03<br>DrawSkillCards < ReceiveStartingSkills < StartGame 11.84<br>PersonalVices < ResolveSkillCheckAbility < DetermineSkillCheckAbilitiesOrder 7.46<br>DrawSkillCards < ReceiveSkillCards < ReceiveSkillsStep 6.72<br>CaptainsCabin < Grant < ExecutiveOrder 5.77<br>CaptainsCabin < ActionStep < StartTurn 4.88<br>DrawSkillCardsOfColor < ChooseCrisisSection < ResolveCrisisCard 4.46<br>DrawSkillCards < ResolveCardsBeforeSkillCheck < RevealCardsBeforeSkillCheck 3.71<br> |
| Skill Cards lost | 172.83 | PlayCardsIntoSkillCheck < ResolveCardsBeforeSkillCheck < RevealCardsBeforeSkillCheck 81.15<br>DiscardSkillCards < DiscardStep < StartTurn 12.92<br>DiscardSkillCards < ChooseCrisisSection < ResolveCrisisCard 11.67<br>Move < MovementStep < StartTurn 7.02<br>DiscardSkillCards < RevealCylon < ActionStep 6.41<br>PlayCardsBeforeSkillCheck < MakeSkillCheck < ResolveCrisisCard 5.84<br>EngineRoom < ActionStep < StartTurn 4.19<br>ExecutiveOrder < ActionStep < StartTurn 3.19<br> |

The losses that emptied a resource, in the games that ended with it at 0:

| Resource and loss | Games |
|---|---|
| POPULATION DestroyCivilianShip < ActivateRaider < ActivateRaiderArea | 507 |
| MORALE LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult | 202 |
| POPULATION LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult | 77 |
| FUEL LoseResource < ResolveDestinationCard < ChooseDestination | 64 |
| MORALE DestroyCivilianShip < ActivateRaider < ActivateRaiderArea | 34 |
| MORALE LoseResource < ChooseCrisisSection < ResolveCrisisCard | 31 |
| FUEL LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult | 29 |
| FUEL DestroyCivilianShip < ActivateRaider < ActivateRaiderArea | 27 |
| MORALE Execute < TraumaDisaster < TakeLocationTrauma | 22 |
| POPULATION DrawAndDestroyCivilianShips < ResolveSkillCheckResult < DetermineSkillCheckResult | 22 |
| MORALE EliminatePlayer < Trial < CrossroadsPhase | 13 |
| FUEL DamageGalactica < DamageBattlestar < AttackGalacticaResult | 12 |

## Actions

Per game, what the humans and the Cylons did with their actions (an action's decision, its option, a viper's activation by its kind), the 40 most frequent; `no action` where the bot let one go:

| Action | Humans | Cylons |
|---|---|---|
| ExecutiveOrder | 3.44 | 0.03 |
| Command | 3.40 | 0.02 |
| Brig | 3.20 | 0.16 |
| EngineRoom | 3.05 | 0.00 |
| ActivateViper: launch | 1.97 | 0.01 |
| CaptainsCabin | 1.82 | 0.04 |
| FTLControl | 1.72 | 0.01 |
| ActivateViper: move | 1.66 | 0.01 |
| ActivateViper: escort | 1.67 | 0.01 |
| HangarDeck | 1.66 | 0.00 |
| CylonFleet | 0.00 | 1.63 |
| LaunchNuke | 1.51 | 0.00 |
| ActivateUnmannedViper: escort | 1.48 | 0.02 |
| CagPilotAction | 1.44 | 0.00 |
| RevealCylon | 0.00 | 1.15 |
| CapricaDrawAndResolveCrisisCards | 0.00 | 1.13 |
| PresidentsOffice | 0.96 | 0.14 |
| LaunchScout | 0.15 | 0.94 |
| AdmiralsQuarters | 0.90 | 0.15 |
| Armory | 0.98 | 0.01 |
| ConsolidatePower | 0.59 | 0.40 |
| ActivateUnmannedViper: attack | 0.97 | 0.01 |
| RevealPersonalGoal | 0.97 | 0.00 |
| ActivateUnmannedViper: move | 0.92 | 0.01 |
| ResearchLab | 0.20 | 0.67 |
| Communications | 0.85 | 0.01 |
| PresidentTitleAction | 0.64 | 0.21 |
| ActivateViper: attack | 0.84 | 0.01 |
| ActivateUnmannedViper: launch | 0.74 | 0.03 |
| CapricaPlaySuperCrisisCard | 0.00 | 0.73 |
| UnorthodoxPlan | 0.60 | 0.01 |
| Bridge | 0.59 | 0.00 |
| MaximumFirepower | 0.43 | 0.00 |
| WeaponsControl | 0.32 | 0.01 |
| ScoutForFuel | 0.24 | 0.00 |
| MainBatteries | 0.22 | 0.00 |
| CombatVeteran | 0.18 | 0.00 |
| FullThrottle | 0.18 | 0.00 |
| PassCagTitle | 0.16 | 0.01 |
| no action | 0.12 | 0.03 |

## Events

Per game, the 60 most frequent:

| Event | Per game |
|---|---|
| OpenInterruptWindowEvent | 102.65 |
| PlayCardsIntoSkillCheckEvent | 79.16 |
| PlayCardsBeforeSkillCheckEvent | 66.04 |
| ActivateRaiderEvent | 53.98 |
| DrawSkillCardsEvent | 41.54 |
| RollDieEvent | 39.95 |
| CrisisStepEvent | 31.78 |
| ActivateCylonShipsStepEvent | 31.77 |
| MovementStepEvent | 31.76 |
| ReceiveSkillsStepEvent | 31.76 |
| StartTurnEvent | 31.76 |
| ActionStepEvent | 31.76 |
| PrepareForJumpStepEvent | 31.55 |
| DiscardStepEvent | 31.51 |
| EndTurnEvent | 31.51 |
| PlayInterruptCardEvent | 27.28 |
| CloseInterruptWindowEvent | 24.52 |
| ResolveCrisisCardEvent | 24.05 |
| DetermineSkillCheckAbilitiesOrderEvent | 22.18 |
| MoveEvent | 18.15 |
| DiscardSkillCardsEvent | 18.03 |
| NoOpEvent | 17.85 |
| IncreaseJumpPreparationEvent | 17.26 |
| ActivateRaiderAreaEvent | 17.20 |
| ActivateRaiderAreasEvent | 17.20 |
| MakeSkillCheckEvent | 16.54 |
| ResolveSkillCheckResultEvent | 16.54 |
| EndSkillCheckEvent | 16.53 |
| ResolveCardsBeforeSkillCheckEvent | 15.95 |
| RevealCardsBeforeSkillCheckEvent | 15.95 |
| ShuffleAndDivideCardsEvent | 15.95 |
| DetermineSkillCheckResultEvent | 15.95 |
| TotalSkillCheckStrengthEvent | 15.95 |
| PlayFromDestinyDeckEvent | 15.92 |
| LoseResourceEvent | 15.66 |
| ChooseCrisisSectionEvent | 14.46 |
| AttackGalacticaEvent | 13.07 |
| AttackGalacticaResultEvent | 13.07 |
| ActivateRaidersEvent | 13.06 |
| ResolveSkillCheckAbilityEvent | 12.75 |
| GrantEvent | 10.79 |
| EndOfMovementStepEvent | 10.67 |
| ResolveConsequencesEvent | 10.46 |
| OfferAllyEncounterEvent | 9.40 |
| AdvancePursuitTrackEvent | 9.04 |
| PlaceShipOnCylonFleetBoardEvent | 8.80 |
| DrawMutinyCardEvent | 8.09 |
| PlaceShipOnCylonFleetBoardResultEvent | 7.18 |
| PlaceCivilianShipEvent | 6.78 |
| DealLoyaltyCardsEvent | 6.60 |
| ActivateViperEvent | 6.17 |
| DestroyCivilianShipEvent | 5.62 |
| SelectCharacterEvent | 5.52 |
| ActivateHeavyRaidersAndCenturionsEvent | 5.09 |
| LaunchViperEvent | 4.88 |
| AttackViperEvent | 4.79 |
| AttackViperResultEvent | 4.79 |
| DamageBattlestarEvent | 4.71 |
| ActivateCylonBasestarsEvent | 4.70 |
| DrawSkillCardsOfColorEvent | 4.66 |

## Skill checks

By their stakes when their cards were first asked for: how much better a pass left the humans than a fail, in resources at 8 (`PositionValue`). A check is flipped where its result would have been another without the hidden Cylons' cards.

| Stakes | Checks | Passed | Partly passed | Cards in (mean) | Flipped by hidden Cylons |
|---|---|---|---|---|---|
| 0 to 1 | 3548 | 1667 (47%) | 61 (2%) | 4.1 | 517 (15%) |
| 1 to 3 | 13765 | 6793 (49%) | 319 (2%) | 5.0 | 1195 (9%) |
| 3 to 10 | 5856 | 2482 (42%) | 163 (3%) | 6.0 | 422 (7%) |
| 10 and more | 750 | 198 (26%) | 18 (2%) | 5.3 | 15 (2%) |

## Suspicion

How suspect the human bots found the players who were hidden Cylons and those who were humans, once a turn each (`Suspicion`), by the round.

| Rounds | Hidden Cylons (mean) | Humans (mean) | Readings |
|---|---|---|---|
| 1 to 3 | 0.26 | 0.18 | 290990 |
| 4 to 6 | 0.41 | 0.26 | 123422 |
| 7 to 9 | 0.56 | 0.18 | 26194 |
| 10 on | 0.54 | 0.22 | 7643 |

## Cylons

The players who held a "You Are a Cylon" card (a Cylon Leader not counted): how many revealed, how many of them at their execution, and how many were sent to the "Brig" while hidden.

| Hidden Cylons | Revealed | At their execution | Never revealed | Sent to the "Brig" while hidden | Of those, revealed later |
|---|---|---|---|---|---|
| 2188 | 1801 (82%) | 103 (5%) | 387 (18%) | 724 (33%) | 649 (90%) |

The reveals by the reason of the bot's answer (its numbers left out; `executed` for the reveal an execution brings, `unrecorded` where no bot answered), with the round and the distance they came at, and how often the Cylons won in the turn of the reveal:

| Reason | Reveals | Round (mean) | Distance (mean) | Cylons won that turn |
|---|---|---|---|---|
| reveal: exposed, # | 817 | 4.4 | 4.6 | 0 (0%) |
| reveal: a turn in the Brig | 294 | 4.7 | 5.0 | 0 (0%) |
| reveal: accused into the Brig | 258 | 4.2 | 4.6 | 0 (0%) |
| reveal: the power costs the humans # | 212 | 3.7 | 4.6 | 0 (0%) |
| reveal: no way out of the Brig, # | 134 | 4.3 | 4.8 | 0 (0%) |
| executed | 107 | 4.0 | 4.6 | 5 (5%) |
| reveal: it wins now | 10 | 4.9 | 5.8 | 7 (70%) |
| unrecorded | 7 | 6.0 | 8.6 | 3 (43%) |

| Power | Reveals | Round (mean) | Distance (mean) | Cylons won that turn |
|---|---|---|---|---|
| CYLON_CAN_PLACE_CENTURION | 252 | 4.5 | 4.9 | 0 (0%) |
| CYLON_DECREASE_JUMP_TRACK | 252 | 4.7 | 5.0 | 2 (1%) |
| CYLON_DRAW_TREACHERY_CARDS | 235 | 4.6 | 5.0 | 3 (1%) |
| CYLON_SEND_TO_BRIG | 290 | 4.0 | 4.4 | 1 (0%) |
| CYLON_DAMAGE_GALACTICA | 287 | 3.8 | 4.2 | 3 (1%) |
| CYLON_REDUCE_MORALE | 257 | 4.4 | 4.8 | 4 (2%) |
| CYLON_SEND_TO_SICKBAY | 266 | 4.3 | 4.8 | 2 (1%) |

## Findings

None.

## Fallbacks

None.

## Decisions

715941 bot answers, 4492 (1%) of them by the default policy. The 40 most frequent kinds (D a decision on that action, C a choice among those events):

| Kind | Answers | By policy |
|---|---|---|
| D PlayCardsIntoSkillCheckEvent | 118745 | cylon_leader skill check 4491<br>hidden_cylon skill check 14374<br>human skill check 86576<br>revealed_cylon skill check 13304<br> |
| D PlayCardsBeforeSkillCheckEvent | 99061 | cylon_leader motive 1<br>cylon_leader skill check 1812<br>hidden_cylon skill check 13872<br>human skill check 83376<br> |
| D DrawSkillCardsEvent | 62308 | cylon_leader cards 1521<br>cylon_leader motive 2<br>hidden_cylon cards 8649<br>human cards 47581<br>revealed_cylon cards 4555<br> |
| D ActionEvent | 60002 | cylon_leader intent 1228<br>hidden_cylon intent 6387<br>human intent 47773<br>revealed_cylon intent 4614<br> |
| C ActionEvent/NoOpEvent | 54407 | cylon_leader accuse 13<br>cylon_leader motive 4<br>cylon_leader turn 1231<br>hidden_cylon accuse 283<br>hidden_cylon reveal 5701<br>hidden_cylon turn 311<br>human accuse 3793<br>human turn 38459<br>revealed_cylon cylon turn 4612<br> |
| C MoveEvent/NoOpEvent | 30589 | cylon_leader accuse 3<br>cylon_leader turn 478<br>hidden_cylon accuse 538<br>hidden_cylon turn 3423<br>human accuse 1231<br>human turn 20304<br>revealed_cylon cylon turn 4612<br> |
| D MoveEvent | 27228 | cylon_leader intent 645<br>hidden_cylon intent 3513<br>human intent 20279<br>revealed_cylon intent 2791<br> |
| D DiscardSkillCardsEvent | 23650 | cylon_leader cards 452<br>hidden_cylon cards 2759<br>human cards 18656<br>human intent 18<br>revealed_cylon cards 1765<br> |
| C ChooseCrisisSectionEvent | 20932 | cylon_leader crisis 216<br>hidden_cylon crisis 2893<br>human crisis 17356<br>revealed_cylon crisis 467<br> |
| D PlayInterruptCardEvent | 20250 | cylon_leader interrupt 156<br>hidden_cylon interrupt 3981<br>human interrupt 16113<br> |
| C ActivateRaiderAreaEvent | 12188 | cylon_leader combat 486<br>cylon_leader motive 6<br>hidden_cylon combat 1146<br>human combat 7499<br>revealed_cylon combat 3051<br> |
| D PlaceCivilianShipEvent | 10166 | hidden_cylon combat 1567<br>human combat 8599<br> |
| C ResolveCrisisCardEvent/SecretDestinyEvent | 9874 | hidden_cylon ability 1286<br>human ability 8588<br> |
| D ActivateViperEvent | 9251 | cylon_leader intent 35<br>hidden_cylon intent 18<br>human intent 9198<br> |
| C ActionEvent/ActivateViperEvent/NoOpEvent | 9241 | cylon_leader turn 5<br>hidden_cylon reveal 124<br>human accuse 2<br>human turn 9110<br> |
| C MoveEvent/MovementAbilityEvent/NoOpEvent | 9178 | cylon_leader accuse 8<br>cylon_leader turn 553<br>hidden_cylon accuse 204<br>hidden_cylon turn 1371<br>human accuse 298<br>human turn 6744<br> |
| D SelectCharacterEvent | 8277 | human setup 8277<br> |
| C ActivateUnmannedViperEvent/NoOpEvent | 6354 | cylon_leader turn 39<br>hidden_cylon turn 27<br>human turn 6288<br> |
| D ActivateUnmannedViperEvent | 6259 | cylon_leader intent 38<br>hidden_cylon intent 20<br>hidden_cylon turn 38<br>human intent 6125<br>human turn 38<br> |
| C ActivateViperEvent/NoOpEvent | 5906 | cylon_leader turn 35<br>hidden_cylon turn 4<br>human turn 5867<br> |
| C ResolveSkillCheckAbilityEvent | 5158 | cylon_leader ability 148<br>hidden_cylon ability 364<br>human ability 4075<br>revealed_cylon ability 571<br> |
| C GrantEvent | 5069 | cylon_leader turn 8<br>hidden_cylon turn 170<br>human turn 4891<br> |
| C DamageGalacticaEvent/DamagePegasusEvent | 5061 | cylon_leader combat 123<br>cylon_leader motive 1<br>hidden_cylon combat 648<br>human combat 3521<br>revealed_cylon combat 768<br> |
| C ChooseDestinationEvent | 5039 | cylon_leader jump 1<br>hidden_cylon jump 691<br>human jump 4347<br> |
| D Discard1MutinyCardEvent | 4491 | cylon_leader cards 213<br>hidden_cylon cards 338<br>human cards 3935<br>human intent 5<br> |
| C BlindDevotionEvent/NoOpEvent | 4080 | hidden_cylon ability 689<br>human ability 3391<br> |
| C FastLearnerEvent/NoOpEvent | 4048 | hidden_cylon ability 540<br>human ability 3508<br> |
| D MovementAbilityEvent | 3547 | cylon_leader intent 37<br>hidden_cylon intent 103<br>human intent 3407<br> |
| C PlaceCrisisCardsEvent | 3415 | hidden_cylon jump 501<br>human jump 2914<br> |
| C MoveCivilianShipEvent/NoOpEvent | 3121 | cylon_leader combat 30<br>hidden_cylon combat 9<br>human combat 3031<br>human default 51<br> |
| C DestroyCivilianShipEvent | 2963 | cylon_leader combat 156<br>hidden_cylon combat 342<br>human combat 1537<br>revealed_cylon combat 928<br> |
| C NoOpEvent/ReconEvent | 2944 | hidden_cylon ability 325<br>human ability 2619<br> |
| C GrantedViperActivationEvent/NoOpEvent | 2898 | cylon_leader turn 4<br>hidden_cylon turn 13<br>human turn 2881<br> |
| C DrawSkillCardsEvent/NoOpEvent | 2887 | cylon_leader cards 33<br>hidden_cylon cards 293<br>human cards 2561<br> |
| C DiscardSkillCardsEvent | 2884 | hidden_cylon cards 303<br>human cards 2581<br> |
| C MementoEvent/NoOpEvent | 2702 | hidden_cylon ability 464<br>human ability 2238<br> |
| D LaunchViperEvent | 2551 | cylon_leader turn 4<br>hidden_cylon intent 14<br>human default 1<br>human intent 16<br>human turn 2516<br> |
| D ExploitAWeaknessEvent | 2328 | cylon_leader ability 71<br>hidden_cylon ability 179<br>human ability 1817<br>revealed_cylon ability 261<br> |
| C NoOpEvent/ReturnAssaultRaptorEvent | 2191 | cylon_leader jump 5<br>hidden_cylon jump 21<br>human jump 2162<br>revealed_cylon jump 3<br> |
| D LeaveBrigEvent | 2145 | cylon_leader turn 44<br>hidden_cylon intent 6<br>hidden_cylon turn 44<br>human intent 45<br>human turn 2006<br> |

The kinds the default policy answered, with the share of the kind's answers it gave:

| Kind | By the default policy | Of the kind |
|---|---|---|
| C ChooseADifferentPathEvent/ChooseCrisisSectionEvent | 475 | 475 (100%) |
| C ForLoveOnPaidDiscardEvent/PaidDiscardEvent | 419 | 419 (100%) |
| C LoseResourceEvent/NoOpEvent | 402 | 402 (100%) |
| C DrawSkillCardsOfColorEvent | 272 | 272 (100%) |
| C PlaceInSetupLocationEvent | 267 | 267 (100%) |
| C CrossroadsTargetEvent | 220 | 220 (96%) |
| C TreatmentGiveEvent | 198 | 198 (100%) |
| C CylonPowerDamagePilesEvent | 167 | 167 (100%) |
| C OrganizedLocationEvent | 164 | 164 (100%) |
| C ScanRaidersEvent | 154 | 154 (100%) |
| C MoveFromBrigEvent/NoOpEvent | 143 | 143 (100%) |
| C NoOpEvent/OneOf | 97 | 97 (100%) |
| C AllyTargetEvent/NoOpEvent | 96 | 96 (100%) |
| C IntolerantEvent/SendToBrigEvent | 95 | 95 (100%) |
| C LoseResourceEvent | 92 | 92 (95%) |
| C DamageChosenBasestarEvent | 90 | 90 (100%) |
| C NoOpEvent/UseChiefOfStaffEvent | 59 | 59 (100%) |
| C SkilledPoliticianChoiceEvent | 58 | 58 (100%) |
| D ChooseCrisisTargetEvent | 58 | 58 (15%) |
| C ChooseCharacterForBrigEvent/NoOpEvent | 57 | 57 (100%) |
| C DestroyCylonShipsEvent | 55 | 55 (100%) |
| D SetTheAgendaChoiceEvent | 55 | 55 (100%) |
| C MoveCivilianShipEvent/NoOpEvent | 51 | 51 (2%) |
| C CollateralDamageEvent | 44 | 44 (100%) |
| C DrawQuorumCardEvent/NoOpEvent/QuorumCardEvent | 44 | 44 (100%) |
| C LookAtAllLoyaltyCardsEvent | 42 | 42 (100%) |
| C AbusePowerChoiceEvent | 35 | 35 (100%) |
| D ReorderTopQuorumCardsEvent | 34 | 34 (100%) |
| C DiscardHeldQuorumCardEvent/InspirationalSpeechEvent | 32 | 32 (100%) |
| C NoOpEvent/UseProbationEvent | 30 | 30 (100%) |
| D NeedsOfThePeoplePassEvent | 30 | 30 (100%) |
| C DiscardSkillCardsEvent/DrawTraumaEvent | 28 | 28 (100%) |
| C NoOpEvent/UseArbitratorEvent | 24 | 24 (100%) |
| C ChooseAllyDrawerEvent | 22 | 22 (100%) |
| C DestroyShipsInAreaEvent | 22 | 22 (100%) |
| C LaunchViperEvent/ViperActivationRoundEvent | 20 | 20 (100%) |
| C MakeAdmiralEvent/MakePresidentEvent/NoOpEvent | 20 | 20 (100%) |
| C NoOpEvent/RepairDamagedVipersEvent | 20 | 20 (100%) |
| C PlaceMissionCardsEvent | 20 | 20 (100%) |
| C DiscardFromDestinyDeckEvent | 18 | 18 (100%) |
| C MoralCompassEvent/ResolveDifferentPathEvent | 18 | 18 (100%) |
| C ArrestOrderEvent/DiscardHeldQuorumCardEvent | 16 | 16 (100%) |
| C ReturnCivilianShipEvent | 16 | 16 (100%) |
| C AuthorizationOfBrutalForceEvent/DiscardHeldQuorumCardEvent | 15 | 15 (100%) |
| C DiscardFromDestinyDeckEvent/NoOpEvent | 14 | 14 (100%) |
| C DiscardHeldQuorumCardEvent/FoodRationingEvent | 14 | 14 (100%) |
| C ConsultTheOracleEvent/DiscardHeldQuorumCardEvent | 13 | 13 (100%) |
| C DiscardHeldQuorumCardEvent/EnactProductionQuotasEvent | 13 | 13 (100%) |
| D GlimpseTheFaceOfGodPlaceEvent | 12 | 12 (100%) |
| D ChooseCharacterForBrigEvent | 11 | 11 (4%) |
| C DiscardHeldQuorumCardEvent/EncourageMutinyEvent | 10 | 10 (100%) |
| C DiscardHeldQuorumCardEvent/ResourcesForGalacticaEvent | 9 | 9 (100%) |
| C Discard1MutinyCardEvent/NoOpEvent | 8 | 8 (100%) |
| C DiscardHeldQuorumCardEvent/ReleaseCylonMugshotsEvent | 8 | 8 (100%) |
| D MoveAnywhereEvent | 8 | 8 (100%) |
| C AssignMissionSpecialistEvent/DiscardHeldQuorumCardEvent | 7 | 7 (100%) |
| C DiscardHeldQuorumCardEvent/ExecutePrisonerEvent | 7 | 7 (100%) |
| C DiscardHeldQuorumCardEvent/ProbationEvent | 7 | 7 (100%) |
| C AssignChiefOfStaffEvent/DiscardHeldQuorumCardEvent | 6 | 6 (100%) |
| C QuarantineChoiceEvent | 6 | 6 (100%) |
| D LookAtLoyaltyCardEvent | 6 | 6 (4%) |
| C AcceptProphecyEvent/DiscardHeldQuorumCardEvent | 4 | 4 (100%) |
| C AssignVicePresidentEvent/DiscardHeldQuorumCardEvent | 4 | 4 (100%) |
| C DiscardHeldQuorumCardEvent/EstablishDogsvilleEvent | 4 | 4 (100%) |
| C DiscardHeldQuorumCardEvent/PresidentialPardonEvent | 4 | 4 (100%) |
| C DiscardHeldQuorumCardEvent/ResignationEvent | 4 | 4 (100%) |
| C DiscardHeldQuorumCardEvent/UnsavoryConnectionsEvent | 3 | 3 (100%) |
| C DrawQuorumCardEvent/NoOpEvent | 3 | 3 (100%) |
| C AssignArbitratorEvent/DiscardHeldQuorumCardEvent | 2 | 2 (100%) |
| C DiscardHeldQuorumCardEvent/PresidentialOrderEvent | 2 | 2 (100%) |
| C DrawTraumaEvent/ForcedDiscardEvent | 2 | 2 (100%) |
| C NoOpEvent/RepairDamagedVipersEvent/RepairLocationsEvent | 2 | 2 (100%) |
| C NoOpEvent/UnmannedVipersStrikeEvent | 1 | 1 (100%) |
| C TakeQuorumCardEvent | 1 | 1 (100%) |
| D ArrestOrderEvent | 1 | 1 (8%) |
| D LaunchViperEvent | 1 | 1 (0%) |
| D LocationEvent | 1 | 1 (0%) |

## Time

| | Median | 99th percentile | Most |
|---|---|---|---|
| A bot's answer | 0.05 ms | 0.95 ms | 42.75 ms |
| Folding its log | 0.07 ms | 0.31 ms | 29.06 ms |

<!-- arena:end -->
