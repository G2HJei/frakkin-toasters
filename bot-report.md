# Bot report

Written by `./gradlew :core:arena` (`agents/bots.md`, "Arena"): seeded games with a player per side, `default`
the default policy alone, `random` the fuzzer's answers. Notes go outside the markers.

<!-- arena:begin -->
## Run

2026-12-16 07:02 at `e3bb75ef`, 300 games per player count (3-7, seeds 1 to 300), ALL, humans `steady`, Cylons `steady`, a cap of 300 rounds, in 4 min 42 s.

## Results

| Players | Games | Humans won | Cylons won | No ending | "Brig" stalls | Rounds (mean) | Distance (mean) |
|---|---|---|---|---|---|---|---|
| 3 | 300 | 21 (7%) | 279 (93%) | 0 | 0 | 10.6 | 6.4 |
| 4 | 300 | 27 (9%) | 273 (91%) | 0 | 0 | 7.4 | 6.9 |
| 5 | 300 | 15 (5%) | 285 (95%) | 0 | 0 | 6.0 | 6.5 |
| 6 | 300 | 21 (7%) | 279 (93%) | 0 | 0 | 4.8 | 6.9 |
| 7 | 300 | 12 (4%) | 288 (96%) | 0 | 0 | 4.1 | 6.5 |

## Objectives

| Objective | Games | Humans won | Cylons won | No ending | "Brig" stalls | Rounds (mean) | Distance (mean) |
|---|---|---|---|---|---|---|---|
| KOBOL | 500 | 45 (9%) | 455 (91%) | 0 | 0 | 6.6 | 6.5 |
| EARTH | 500 | 17 (3%) | 483 (97%) | 0 | 0 | 7.2 | 6.9 |
| IONIAN_NEBULA | 500 | 34 (7%) | 466 (93%) | 0 | 0 | 5.9 | 6.5 |

## Endings

| Ending | 3 | 4 | 5 | 6 | 7 |
|---|---|---|---|---|---|
| Fuel at 0 | 17 | 12 | 15 | 17 | 15 |
| Food at 0 | 3 | 1 | 2 | 2 | 5 |
| Morale at 0 | 64 | 38 | 54 | 34 | 56 |
| Population at 0 | 81 | 97 | 118 | 116 | 106 |
| 6 damaged Galactica locations | 37 | 27 | 26 | 16 | 25 |
| Centurions at the end of the Boarding Party track | 24 | 23 | 19 | 16 | 20 |
| Kobol, the humans win | 10 | 14 | 7 | 10 | 4 |
| Kobol, a resource at 0 after the Personal Goals | 19 | 27 | 21 | 27 | 18 |
| Earth, the humans win | 3 | 6 | 2 | 2 | 4 |
| Earth, a resource at 0 after the Personal Goals | 6 | 14 | 11 | 17 | 11 |
| Ionian Nebula, the humans win | 8 | 7 | 6 | 9 | 4 |
| Ionian Nebula, a resource at 0 after the Personal Goals | 28 | 34 | 19 | 34 | 32 |

## Losses

Per game, each resource lost, the Skill Cards that left and reached the hands, the Mutiny Cards drawn and the players sent to the "Brig", by the events they happened in (the closest first, `<` the event it ran in), the 8 largest of each.

| What | Per game | In |
|---|---|---|
| Food lost | 3.91 | LoseResource < ChooseCrisisSection < ResolveCrisisCard 2.36<br>LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 0.86<br>LoseResource < ResolveCrisisRoll < ChooseCrisisSection 0.20<br>DamageGalactica < DamageBattlestar < AttackGalacticaResult 0.17<br>LoseResource < ResolveCrisisSection < ChooseCrisisSection 0.16<br>ChooseBattlestarDamageTokens < CylonPowerDamagePiles < CylonPowerDamageGalactica 0.02<br>DamageGalactica < DamageBattlestar < ResolveSkillCheckResult 0.02<br>EndGame < JumpingTheFleet < FTLControlResult 0.02<br> |
| Fuel lost | 6.18 | LoseResource < ResolveDestinationCard < ChooseDestination 3.89<br>LoseResource < ChooseCrisisSection < ResolveCrisisCard 0.64<br>LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 0.52<br>DestroyCivilianShip < ActivateRaider < ActivateRaiderArea 0.44<br>LoseResource < ResolveCrisisRoll < ChooseCrisisSection 0.18<br>DamageGalactica < DamageBattlestar < AttackGalacticaResult 0.16<br>LoseResource < ResolveDestinationCard < DrawDestinationCards 0.08<br>LoseResource < CrashLandingFail < ResolveSkillCheckResult 0.04<br> |
| Morale lost | 7.74 | LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 2.99<br>LoseResource < ChooseCrisisSection < ResolveCrisisCard 2.75<br>DestroyCivilianShip < ActivateRaider < ActivateRaiderArea 0.44<br>LoseResource < ResolveDestinationCard < ChooseDestination 0.27<br>Execute < TraumaDisaster < TakeLocationTrauma 0.19<br>LoseResource < ResolveCrisisRoll < ChooseCrisisSection 0.18<br>LoseResource < ResolveCrisisSection < ChooseCrisisSection 0.15<br>LoseResource < RevealCrossroadsCard < CrossroadsPhase 0.09<br> |
| Mutiny Cards drawn | 8.01 | PersonalVices < ResolveSkillCheckAbility < DetermineSkillCheckAbilitiesOrder 1.85<br>ExploitAWeakness < ResolveSkillCheckAbility < DetermineSkillCheckAbilitiesOrder 1.46<br>PrepareForJumpStep < StartTurn < EndTurn 1.18<br>DiscardSkillCards < ChooseCrisisSection < ResolveCrisisCard 0.49<br>ChooseCrisisSection < ResolveCrisisCard < CrisisStep 0.47<br>ResolveSkillCheckResult < DetermineSkillCheckResult < TotalSkillCheckStrength 0.40<br>RevealMutineer < CreateLoyaltyDeck < StartGame 0.26<br>DiscardSkillCards < DiscardStep < StartTurn 0.25<br> |
| Population lost | 10.61 | DestroyCivilianShip < ActivateRaider < ActivateRaiderArea 5.16<br>FTLControlResult < FTLControl < ActionStep 1.74<br>LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 0.93<br>LoseResource < ChooseCrisisSection < ResolveCrisisCard 0.87<br>DrawAndDestroyCivilianShips < ResolveDestinationCard < ChooseDestination 0.24<br>DrawAndDestroyCivilianShips < ChooseCrisisSection < ResolveCrisisCard 0.21<br>LoseResource < ResolveCrisisRoll < ChooseCrisisSection 0.19<br>DrawAndDestroyCivilianShips < ResolveSkillCheckResult < DetermineSkillCheckResult 0.16<br> |
| Sent to the "Brig" | 3.53 | ResolveSkillCheckResult < DetermineSkillCheckResult < TotalSkillCheckStrength 0.68<br>DrawMutinyCard < PrepareForJumpStep < StartTurn 0.57<br>DrawMutinyCard < PersonalVices < ResolveSkillCheckAbility 0.43<br>DrawMutinyCard < ExploitAWeakness < ResolveSkillCheckAbility 0.38<br>SleeperAgent < SleeperAgentPhase < ObjectiveInstructions 0.29<br>ChooseCharacterForBrig < ResolveCrisisSectionThen < ChooseCrisisSection 0.16<br>CylonPowerSendToBrig < RevealCylon < ActionStep 0.11<br>NecessarySteps < DrawMutinyCard < PrepareForJumpStep 0.09<br> |
| Skill Cards gained | 196.07 | DrawSkillCards < ReceiveSkillsStep < StartTurn 126.92<br>DrawSkillCards < ReceiveStartingSkills < StartGame 11.84<br>PersonalVices < ResolveSkillCheckAbility < DetermineSkillCheckAbilitiesOrder 7.39<br>DrawSkillCards < ReceiveSkillCards < ReceiveSkillsStep 6.59<br>CaptainsCabin < Grant < ExecutiveOrder 5.64<br>CaptainsCabin < ActionStep < StartTurn 4.83<br>DrawSkillCardsOfColor < ChooseCrisisSection < ResolveCrisisCard 4.38<br>DrawSkillCards < ResolveCardsBeforeSkillCheck < RevealCardsBeforeSkillCheck 3.73<br> |
| Skill Cards lost | 172.26 | PlayCardsIntoSkillCheck < ResolveCardsBeforeSkillCheck < RevealCardsBeforeSkillCheck 81.10<br>DiscardSkillCards < DiscardStep < StartTurn 12.58<br>DiscardSkillCards < ChooseCrisisSection < ResolveCrisisCard 11.62<br>Move < MovementStep < StartTurn 7.03<br>DiscardSkillCards < RevealCylon < ActionStep 6.40<br>PlayCardsBeforeSkillCheck < MakeSkillCheck < ResolveCrisisCard 5.83<br>EngineRoom < ActionStep < StartTurn 4.21<br>ExecutiveOrder < ActionStep < StartTurn 3.16<br> |

The losses that emptied a resource, in the games that ended with it at 0:

| Resource and loss | Games |
|---|---|
| POPULATION DestroyCivilianShip < ActivateRaider < ActivateRaiderArea | 504 |
| MORALE LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult | 206 |
| POPULATION LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult | 80 |
| FUEL LoseResource < ResolveDestinationCard < ChooseDestination | 62 |
| MORALE DestroyCivilianShip < ActivateRaider < ActivateRaiderArea | 38 |
| MORALE LoseResource < ChooseCrisisSection < ResolveCrisisCard | 36 |
| FUEL LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult | 29 |
| FUEL DestroyCivilianShip < ActivateRaider < ActivateRaiderArea | 25 |
| MORALE Execute < TraumaDisaster < TakeLocationTrauma | 20 |
| POPULATION DrawAndDestroyCivilianShips < ResolveSkillCheckResult < DetermineSkillCheckResult | 18 |
| MORALE EliminatePlayer < Trial < CrossroadsPhase | 12 |
| MORALE LoseResource < RevealCrossroadsCard < CrossroadsPhase | 12 |

## Actions

Per game, what the humans and the Cylons did with their actions (an action's decision, its option, a viper's activation by its kind), the 40 most frequent; `no action` where the bot let one go:

| Action | Humans | Cylons |
|---|---|---|
| Command | 3.44 | 0.02 |
| ExecutiveOrder | 3.42 | 0.03 |
| Brig | 3.16 | 0.16 |
| EngineRoom | 3.05 | 0.00 |
| ActivateViper: launch | 1.99 | 0.01 |
| CaptainsCabin | 1.80 | 0.03 |
| FTLControl | 1.72 | 0.01 |
| HangarDeck | 1.67 | 0.00 |
| CylonFleet | 0.00 | 1.68 |
| ActivateViper: escort | 1.67 | 0.00 |
| ActivateViper: move | 1.66 | 0.01 |
| ActivateUnmannedViper: escort | 1.51 | 0.02 |
| LaunchNuke | 1.50 | 0.00 |
| CagPilotAction | 1.44 | 0.00 |
| RevealCylon | 0.00 | 1.15 |
| CapricaDrawAndResolveCrisisCards | 0.00 | 1.12 |
| PresidentsOffice | 0.95 | 0.14 |
| LaunchScout | 0.13 | 0.93 |
| AdmiralsQuarters | 0.90 | 0.16 |
| ActivateUnmannedViper: attack | 1.01 | 0.01 |
| Armory | 0.99 | 0.01 |
| ConsolidatePower | 0.57 | 0.40 |
| RevealPersonalGoal | 0.97 | 0.00 |
| Communications | 0.88 | 0.01 |
| ActivateUnmannedViper: move | 0.88 | 0.01 |
| ActivateViper: attack | 0.86 | 0.01 |
| ResearchLab | 0.21 | 0.65 |
| PresidentTitleAction | 0.63 | 0.22 |
| ActivateUnmannedViper: launch | 0.75 | 0.03 |
| CapricaPlaySuperCrisisCard | 0.00 | 0.73 |
| UnorthodoxPlan | 0.61 | 0.01 |
| Bridge | 0.58 | 0.00 |
| MaximumFirepower | 0.42 | 0.00 |
| WeaponsControl | 0.33 | 0.00 |
| ScoutForFuel | 0.24 | 0.00 |
| MainBatteries | 0.22 | 0.00 |
| CombatVeteran | 0.18 | 0.00 |
| FullThrottle | 0.18 | 0.00 |
| PassCagTitle | 0.15 | 0.01 |
| PopularInfluence | 0.08 | 0.07 |

## Events

Per game, the 60 most frequent:

| Event | Per game |
|---|---|
| OpenInterruptWindowEvent | 103.06 |
| PlayCardsIntoSkillCheckEvent | 78.92 |
| PlayCardsBeforeSkillCheckEvent | 65.93 |
| ActivateRaiderEvent | 54.48 |
| DrawSkillCardsEvent | 41.53 |
| RollDieEvent | 40.15 |
| CrisisStepEvent | 31.76 |
| MovementStepEvent | 31.75 |
| ReceiveSkillsStepEvent | 31.75 |
| StartTurnEvent | 31.75 |
| ActivateCylonShipsStepEvent | 31.75 |
| ActionStepEvent | 31.75 |
| PrepareForJumpStepEvent | 31.54 |
| DiscardStepEvent | 31.50 |
| EndTurnEvent | 31.50 |
| PlayInterruptCardEvent | 27.58 |
| CloseInterruptWindowEvent | 24.63 |
| ResolveCrisisCardEvent | 24.03 |
| DetermineSkillCheckAbilitiesOrderEvent | 22.08 |
| MoveEvent | 18.19 |
| DiscardSkillCardsEvent | 17.85 |
| NoOpEvent | 17.83 |
| ActivateRaiderAreaEvent | 17.26 |
| ActivateRaiderAreasEvent | 17.26 |
| IncreaseJumpPreparationEvent | 17.25 |
| MakeSkillCheckEvent | 16.51 |
| ResolveSkillCheckResultEvent | 16.51 |
| EndSkillCheckEvent | 16.50 |
| ResolveCardsBeforeSkillCheckEvent | 15.92 |
| RevealCardsBeforeSkillCheckEvent | 15.92 |
| ShuffleAndDivideCardsEvent | 15.92 |
| DetermineSkillCheckResultEvent | 15.92 |
| TotalSkillCheckStrengthEvent | 15.92 |
| PlayFromDestinyDeckEvent | 15.89 |
| LoseResourceEvent | 15.63 |
| ChooseCrisisSectionEvent | 14.44 |
| AttackGalacticaEvent | 13.29 |
| AttackGalacticaResultEvent | 13.29 |
| ActivateRaidersEvent | 13.09 |
| ResolveSkillCheckAbilityEvent | 12.69 |
| GrantEvent | 10.76 |
| EndOfMovementStepEvent | 10.67 |
| ResolveConsequencesEvent | 10.44 |
| OfferAllyEncounterEvent | 9.39 |
| AdvancePursuitTrackEvent | 9.02 |
| PlaceShipOnCylonFleetBoardEvent | 8.77 |
| DrawMutinyCardEvent | 8.01 |
| PlaceShipOnCylonFleetBoardResultEvent | 7.15 |
| PlaceCivilianShipEvent | 6.76 |
| DealLoyaltyCardsEvent | 6.60 |
| ActivateViperEvent | 6.21 |
| DestroyCivilianShipEvent | 5.67 |
| SelectCharacterEvent | 5.52 |
| ActivateHeavyRaidersAndCenturionsEvent | 5.10 |
| LaunchViperEvent | 4.92 |
| AttackViperEvent | 4.85 |
| AttackViperResultEvent | 4.85 |
| DamageBattlestarEvent | 4.74 |
| ActivateCylonBasestarsEvent | 4.69 |
| DrawSkillCardsOfColorEvent | 4.55 |

## Skill checks

By their stakes when their cards were first asked for: how much better a pass left the humans than a fail, in resources at 8 (`PositionValue`). A check is flipped where its result would have been another without the hidden Cylons' cards.

| Stakes | Checks | Passed | Partly passed | Cards in (mean) | Flipped by hidden Cylons |
|---|---|---|---|---|---|
| 0 to 1 | 3558 | 1681 (47%) | 59 (2%) | 4.2 | 537 (15%) |
| 1 to 3 | 13685 | 6759 (49%) | 335 (2%) | 5.0 | 1175 (9%) |
| 3 to 10 | 5880 | 2497 (42%) | 155 (3%) | 6.0 | 417 (7%) |
| 10 and more | 752 | 204 (27%) | 17 (2%) | 5.2 | 13 (2%) |

## Suspicion

How suspect the human bots found the players who were hidden Cylons and those who were humans, once a turn each (`Suspicion`), by the round.

| Rounds | Hidden Cylons (mean) | Humans (mean) | Readings |
|---|---|---|---|
| 1 to 3 | 0.26 | 0.18 | 291042 |
| 4 to 6 | 0.41 | 0.26 | 122606 |
| 7 to 9 | 0.57 | 0.18 | 25956 |
| 10 on | 0.53 | 0.19 | 7128 |

## Cylons

The players who held a "You Are a Cylon" card (a Cylon Leader not counted): how many revealed, how many of them at their execution, and how many were sent to the "Brig" while hidden.

| Hidden Cylons | Revealed | At their execution | Never revealed | Sent to the "Brig" while hidden | Of those, revealed later |
|---|---|---|---|---|---|
| 2188 | 1791 (82%) | 102 (5%) | 397 (18%) | 717 (33%) | 637 (89%) |

The reveals by the reason of the bot's answer (its numbers left out; `executed` for the reveal an execution brings, `unrecorded` where no bot answered), with the round and the distance they came at, and how often the Cylons won in the turn of the reveal:

| Reason | Reveals | Round (mean) | Distance (mean) | Cylons won that turn |
|---|---|---|---|---|
| reveal: exposed, # | 807 | 4.3 | 4.6 | 0 (0%) |
| reveal: a turn in the Brig | 304 | 4.8 | 4.9 | 0 (0%) |
| reveal: accused into the Brig | 252 | 4.2 | 4.5 | 0 (0%) |
| reveal: the power costs the humans # | 223 | 3.7 | 4.5 | 0 (0%) |
| reveal: no way out of the Brig, # | 127 | 4.4 | 4.8 | 0 (0%) |
| executed | 106 | 3.9 | 4.7 | 4 (4%) |
| reveal: it wins now | 10 | 4.9 | 5.8 | 8 (80%) |
| unrecorded | 6 | 6.2 | 8.5 | 3 (50%) |

| Power | Reveals | Round (mean) | Distance (mean) | Cylons won that turn |
|---|---|---|---|---|
| CYLON_CAN_PLACE_CENTURION | 248 | 4.4 | 4.8 | 0 (0%) |
| CYLON_DECREASE_JUMP_TRACK | 255 | 4.7 | 5.0 | 2 (1%) |
| CYLON_DRAW_TREACHERY_CARDS | 235 | 4.6 | 4.9 | 3 (1%) |
| CYLON_SEND_TO_BRIG | 290 | 4.0 | 4.4 | 1 (0%) |
| CYLON_DAMAGE_GALACTICA | 289 | 3.8 | 4.2 | 4 (1%) |
| CYLON_REDUCE_MORALE | 257 | 4.5 | 4.8 | 4 (2%) |
| CYLON_SEND_TO_SICKBAY | 261 | 4.3 | 4.8 | 1 (0%) |

## Findings

None.

## Fallbacks

None.

## Decisions

715210 bot answers, 4446 (1%) of them by the default policy. The 40 most frequent kinds (D a decision on that action, C a choice among those events):

| Kind | Answers | By policy |
|---|---|---|
| D PlayCardsIntoSkillCheckEvent | 118378 | cylon_leader skill check 4454<br>hidden_cylon skill check 14415<br>human skill check 86324<br>revealed_cylon skill check 13185<br> |
| D PlayCardsBeforeSkillCheckEvent | 98890 | cylon_leader motive 2<br>cylon_leader skill check 1802<br>hidden_cylon skill check 13908<br>human skill check 83178<br> |
| D DrawSkillCardsEvent | 62300 | cylon_leader cards 1516<br>cylon_leader motive 2<br>hidden_cylon cards 8672<br>human cards 47506<br>revealed_cylon cards 4604<br> |
| D ActionEvent | 59923 | cylon_leader intent 1221<br>hidden_cylon intent 6399<br>human intent 47634<br>revealed_cylon intent 4669<br> |
| C ActionEvent/NoOpEvent | 54367 | cylon_leader accuse 13<br>cylon_leader motive 4<br>cylon_leader turn 1223<br>hidden_cylon accuse 292<br>hidden_cylon reveal 5695<br>hidden_cylon turn 313<br>human accuse 3763<br>human turn 38398<br>revealed_cylon cylon turn 4666<br> |
| C MoveEvent/NoOpEvent | 30620 | cylon_leader accuse 1<br>cylon_leader turn 478<br>hidden_cylon accuse 546<br>hidden_cylon turn 3437<br>human accuse 1220<br>human turn 20272<br>revealed_cylon cylon turn 4666<br> |
| D MoveEvent | 27292 | cylon_leader intent 652<br>hidden_cylon intent 3539<br>human intent 20278<br>revealed_cylon intent 2823<br> |
| D DiscardSkillCardsEvent | 23400 | cylon_leader cards 451<br>hidden_cylon cards 2753<br>human cards 18414<br>human intent 18<br>revealed_cylon cards 1764<br> |
| C ChooseCrisisSectionEvent | 20904 | cylon_leader crisis 223<br>hidden_cylon crisis 2914<br>human crisis 17289<br>revealed_cylon crisis 478<br> |
| D PlayInterruptCardEvent | 20127 | cylon_leader interrupt 162<br>hidden_cylon interrupt 3966<br>human interrupt 15999<br> |
| C ActivateRaiderAreaEvent | 12221 | cylon_leader combat 501<br>cylon_leader motive 5<br>hidden_cylon combat 1160<br>human combat 7386<br>revealed_cylon combat 3169<br> |
| D PlaceCivilianShipEvent | 10147 | hidden_cylon combat 1584<br>human combat 8563<br> |
| C ResolveCrisisCardEvent/SecretDestinyEvent | 9865 | hidden_cylon ability 1290<br>human ability 8575<br> |
| D ActivateViperEvent | 9312 | cylon_leader intent 33<br>hidden_cylon intent 20<br>human intent 9259<br> |
| C MoveEvent/MovementAbilityEvent/NoOpEvent | 9218 | cylon_leader accuse 8<br>cylon_leader turn 553<br>hidden_cylon accuse 203<br>hidden_cylon turn 1365<br>human accuse 307<br>human turn 6782<br> |
| C ActionEvent/ActivateViperEvent/NoOpEvent | 9196 | cylon_leader turn 6<br>hidden_cylon reveal 136<br>human accuse 2<br>human turn 9052<br> |
| D SelectCharacterEvent | 8278 | human setup 8278<br> |
| C ActivateUnmannedViperEvent/NoOpEvent | 6424 | cylon_leader turn 37<br>hidden_cylon turn 27<br>human turn 6360<br> |
| D ActivateUnmannedViperEvent | 6313 | cylon_leader intent 36<br>hidden_cylon intent 19<br>hidden_cylon turn 39<br>human intent 6186<br>human turn 33<br> |
| C ActivateViperEvent/NoOpEvent | 5965 | cylon_leader turn 33<br>hidden_cylon turn 3<br>human turn 5929<br> |
| C ResolveSkillCheckAbilityEvent | 5120 | cylon_leader ability 130<br>hidden_cylon ability 361<br>human ability 4091<br>revealed_cylon ability 538<br> |
| C DamageGalacticaEvent/DamagePegasusEvent | 5076 | cylon_leader combat 129<br>hidden_cylon combat 651<br>human combat 3542<br>revealed_cylon combat 754<br> |
| C GrantEvent | 5044 | cylon_leader turn 3<br>hidden_cylon turn 175<br>human turn 4866<br> |
| C ChooseDestinationEvent | 5039 | cylon_leader jump 1<br>hidden_cylon jump 703<br>human jump 4335<br> |
| D Discard1MutinyCardEvent | 4396 | cylon_leader cards 220<br>hidden_cylon cards 326<br>human cards 3845<br>human intent 5<br> |
| C BlindDevotionEvent/NoOpEvent | 4100 | hidden_cylon ability 680<br>human ability 3420<br> |
| C FastLearnerEvent/NoOpEvent | 4035 | hidden_cylon ability 540<br>human ability 3495<br> |
| D MovementAbilityEvent | 3553 | cylon_leader intent 37<br>hidden_cylon intent 95<br>human intent 3421<br> |
| C PlaceCrisisCardsEvent | 3384 | hidden_cylon jump 504<br>human jump 2880<br> |
| C MoveCivilianShipEvent/NoOpEvent | 3220 | cylon_leader combat 35<br>hidden_cylon combat 9<br>human combat 3136<br>human default 40<br> |
| C DestroyCivilianShipEvent | 2952 | cylon_leader combat 143<br>hidden_cylon combat 343<br>human combat 1529<br>revealed_cylon combat 937<br> |
| C NoOpEvent/ReconEvent | 2908 | hidden_cylon ability 327<br>human ability 2581<br> |
| C DrawSkillCardsEvent/NoOpEvent | 2905 | cylon_leader cards 36<br>hidden_cylon cards 289<br>human cards 2580<br> |
| C DiscardSkillCardsEvent | 2856 | hidden_cylon cards 286<br>human cards 2570<br> |
| C GrantedViperActivationEvent/NoOpEvent | 2835 | cylon_leader turn 4<br>hidden_cylon turn 9<br>human turn 2822<br> |
| C MementoEvent/NoOpEvent | 2693 | hidden_cylon ability 455<br>human ability 2238<br> |
| D LaunchViperEvent | 2571 | cylon_leader turn 5<br>hidden_cylon intent 13<br>human default 1<br>human intent 15<br>human turn 2537<br> |
| C NoOpEvent/ReturnAssaultRaptorEvent | 2550 | cylon_leader jump 13<br>hidden_cylon jump 47<br>human jump 2469<br>revealed_cylon jump 21<br> |
| D ExploitAWeaknessEvent | 2296 | cylon_leader ability 61<br>hidden_cylon ability 175<br>human ability 1813<br>revealed_cylon ability 247<br> |
| C MysteriousIntuitionEvent/NoOpEvent | 2128 | hidden_cylon ability 361<br>human ability 1767<br> |

The kinds the default policy answered, with the share of the kind's answers it gave:

| Kind | By the default policy | Of the kind |
|---|---|---|
| C ChooseADifferentPathEvent/ChooseCrisisSectionEvent | 475 | 475 (100%) |
| C ForLoveOnPaidDiscardEvent/PaidDiscardEvent | 424 | 424 (100%) |
| C LoseResourceEvent/NoOpEvent | 399 | 399 (100%) |
| C PlaceInSetupLocationEvent | 267 | 267 (100%) |
| C DrawSkillCardsOfColorEvent | 260 | 260 (100%) |
| C CrossroadsTargetEvent | 227 | 227 (96%) |
| C CylonPowerDamagePilesEvent | 172 | 172 (100%) |
| C OrganizedLocationEvent | 170 | 170 (100%) |
| C TreatmentGiveEvent | 170 | 170 (100%) |
| C ScanRaidersEvent | 162 | 162 (100%) |
| C MoveFromBrigEvent/NoOpEvent | 142 | 142 (100%) |
| C AllyTargetEvent/NoOpEvent | 97 | 97 (100%) |
| C DamageChosenBasestarEvent | 97 | 97 (100%) |
| C LoseResourceEvent | 95 | 95 (95%) |
| C NoOpEvent/OneOf | 93 | 93 (100%) |
| C IntolerantEvent/SendToBrigEvent | 92 | 92 (100%) |
| C SkilledPoliticianChoiceEvent | 58 | 58 (100%) |
| D ChooseCrisisTargetEvent | 58 | 58 (15%) |
| C DestroyCylonShipsEvent | 56 | 56 (100%) |
| C ChooseCharacterForBrigEvent/NoOpEvent | 55 | 55 (100%) |
| C NoOpEvent/UseChiefOfStaffEvent | 54 | 54 (100%) |
| D SetTheAgendaChoiceEvent | 52 | 52 (100%) |
| C CollateralDamageEvent | 44 | 44 (100%) |
| C MoveCivilianShipEvent/NoOpEvent | 40 | 40 (1%) |
| C DrawQuorumCardEvent/NoOpEvent/QuorumCardEvent | 39 | 39 (100%) |
| C LookAtAllLoyaltyCardsEvent | 37 | 37 (100%) |
| C AbusePowerChoiceEvent | 35 | 35 (100%) |
| C NoOpEvent/UseProbationEvent | 35 | 35 (100%) |
| D NeedsOfThePeoplePassEvent | 33 | 33 (100%) |
| D ReorderTopQuorumCardsEvent | 30 | 30 (100%) |
| C DiscardHeldQuorumCardEvent/InspirationalSpeechEvent | 29 | 29 (100%) |
| C DiscardSkillCardsEvent/DrawTraumaEvent | 27 | 27 (100%) |
| C NoOpEvent/UseArbitratorEvent | 27 | 27 (100%) |
| C ChooseAllyDrawerEvent | 22 | 22 (100%) |
| C PlaceMissionCardsEvent | 22 | 22 (100%) |
| C LaunchViperEvent/ViperActivationRoundEvent | 20 | 20 (100%) |
| C DestroyShipsInAreaEvent | 19 | 19 (100%) |
| C NoOpEvent/RepairDamagedVipersEvent | 19 | 19 (100%) |
| C ArrestOrderEvent/DiscardHeldQuorumCardEvent | 18 | 18 (100%) |
| C DiscardFromDestinyDeckEvent | 18 | 18 (100%) |
| C DiscardFromDestinyDeckEvent/NoOpEvent | 18 | 18 (100%) |
| C MakeAdmiralEvent/MakePresidentEvent/NoOpEvent | 17 | 17 (100%) |
| C MoralCompassEvent/ResolveDifferentPathEvent | 17 | 17 (100%) |
| C ReturnCivilianShipEvent | 15 | 15 (100%) |
| C AuthorizationOfBrutalForceEvent/DiscardHeldQuorumCardEvent | 14 | 14 (100%) |
| C DiscardHeldQuorumCardEvent/FoodRationingEvent | 13 | 13 (100%) |
| D GlimpseTheFaceOfGodPlaceEvent | 13 | 13 (100%) |
| C ConsultTheOracleEvent/DiscardHeldQuorumCardEvent | 12 | 12 (100%) |
| C DiscardHeldQuorumCardEvent/EnactProductionQuotasEvent | 12 | 12 (100%) |
| C DiscardHeldQuorumCardEvent/ReleaseCylonMugshotsEvent | 10 | 10 (100%) |
| C Discard1MutinyCardEvent/NoOpEvent | 8 | 8 (100%) |
| C DiscardHeldQuorumCardEvent/EncourageMutinyEvent | 8 | 8 (100%) |
| C DiscardHeldQuorumCardEvent/ExecutePrisonerEvent | 8 | 8 (100%) |
| C DiscardHeldQuorumCardEvent/ProbationEvent | 8 | 8 (100%) |
| C AcceptProphecyEvent/DiscardHeldQuorumCardEvent | 7 | 7 (100%) |
| C AssignChiefOfStaffEvent/DiscardHeldQuorumCardEvent | 7 | 7 (100%) |
| C AssignMissionSpecialistEvent/DiscardHeldQuorumCardEvent | 7 | 7 (100%) |
| C DiscardHeldQuorumCardEvent/ResourcesForGalacticaEvent | 7 | 7 (100%) |
| D ChooseCharacterForBrigEvent | 7 | 7 (2%) |
| D LookAtLoyaltyCardEvent | 7 | 7 (5%) |
| C AssignVicePresidentEvent/DiscardHeldQuorumCardEvent | 6 | 6 (100%) |
| C DiscardHeldQuorumCardEvent/UnsavoryConnectionsEvent | 5 | 5 (100%) |
| D MoveAnywhereEvent | 5 | 5 (100%) |
| C DiscardHeldQuorumCardEvent/ResignationEvent | 4 | 4 (100%) |
| C QuarantineChoiceEvent | 4 | 4 (100%) |
| C AssignArbitratorEvent/DiscardHeldQuorumCardEvent | 2 | 2 (100%) |
| C DiscardHeldQuorumCardEvent/EstablishDogsvilleEvent | 2 | 2 (100%) |
| C DiscardHeldQuorumCardEvent/PresidentialOrderEvent | 2 | 2 (100%) |
| C DiscardHeldQuorumCardEvent/PresidentialPardonEvent | 2 | 2 (100%) |
| C DrawTraumaEvent/ForcedDiscardEvent | 2 | 2 (100%) |
| C NoOpEvent/RepairDamagedVipersEvent/RepairLocationsEvent | 2 | 2 (100%) |
| C DrawQuorumCardEvent/NoOpEvent | 1 | 1 (100%) |
| C ResolveFinalFiveCardEvent | 1 | 1 (100%) |
| C TakeQuorumCardEvent | 1 | 1 (100%) |
| D ArrestOrderEvent | 1 | 1 (8%) |
| D LaunchViperEvent | 1 | 1 (0%) |
| D LocationEvent | 1 | 1 (0%) |

## Time

| | Median | 99th percentile | Most |
|---|---|---|---|
| A bot's answer | 0.05 ms | 0.95 ms | 73.57 ms |
| Folding its log | 0.07 ms | 0.31 ms | 29.86 ms |

<!-- arena:end -->
