# Bot report

Written by `./gradlew :core:arena` (`agents/bots.md`, "Arena"): seeded games with a player per side, `default`
the default policy alone, `random` the fuzzer's answers. Notes go outside the markers.

<!-- arena:begin -->
## Run

2026-12-21 08:13 at `19d97abe`, 300 games per player count (3-7, seeds 1 to 300), ALL, humans `steady`, Cylons `steady`, a cap of 300 rounds, in 5 min 30 s.

## Results

| Players | Games | Humans won | Cylons won | No ending | "Brig" stalls | Rounds (mean) | Distance (mean) |
|---|---|---|---|---|---|---|---|
| 3 | 300 | 25 (8%) | 275 (92%) | 0 | 0 | 11.6 | 6.5 |
| 4 | 300 | 29 (10%) | 271 (90%) | 0 | 0 | 8.2 | 7.0 |
| 5 | 300 | 8 (3%) | 292 (97%) | 0 | 0 | 6.0 | 6.5 |
| 6 | 300 | 25 (8%) | 275 (92%) | 0 | 0 | 5.0 | 6.9 |
| 7 | 300 | 11 (4%) | 289 (96%) | 0 | 0 | 4.3 | 6.4 |

## Objectives

| Objective | Games | Humans won | Cylons won | No ending | "Brig" stalls | Rounds (mean) | Distance (mean) |
|---|---|---|---|---|---|---|---|
| KOBOL | 375 | 50 (13%) | 325 (87%) | 0 | 0 | 6.8 | 6.5 |
| EARTH | 375 | 17 (5%) | 358 (95%) | 0 | 0 | 7.6 | 7.3 |
| IONIAN_NEBULA | 375 | 19 (5%) | 356 (95%) | 0 | 0 | 6.4 | 6.4 |
| NEW_CAPRICA | 375 | 12 (3%) | 363 (97%) | 0 | 0 | 7.2 | 6.3 |

## Endings

| Ending | 3 | 4 | 5 | 6 | 7 |
|---|---|---|---|---|---|
| Fuel at 0 | 22 | 14 | 18 | 16 | 16 |
| Food at 0 | 2 | 4 | 3 | 6 | 7 |
| Morale at 0 | 76 | 51 | 53 | 46 | 56 |
| Population at 0 | 78 | 100 | 127 | 116 | 131 |
| 6 damaged Galactica locations | 43 | 30 | 25 | 27 | 34 |
| Centurions at the end of the Boarding Party track | 17 | 18 | 16 | 18 | 9 |
| Kobol, the humans win | 11 | 10 | 5 | 16 | 8 |
| Kobol, a resource at 0 after the Personal Goals | 11 | 22 | 18 | 13 | 15 |
| Earth, the humans win | 5 | 8 | 0 | 4 | 0 |
| Earth, a resource at 0 after the Personal Goals | 9 | 7 | 8 | 10 | 8 |
| Ionian Nebula, the humans win | 6 | 7 | 2 | 1 | 3 |
| Ionian Nebula, a resource at 0 after the Personal Goals | 16 | 24 | 20 | 19 | 11 |
| New Caprica, the humans win | 3 | 4 | 1 | 4 | 0 |
| New Caprica, a resource at 0 after the Personal Goals | 1 | 1 | 4 | 4 | 2 |

## Losses

Per game, each resource lost, the Skill Cards that left and reached the hands, the Mutiny Cards drawn and the players sent to the "Brig", by the events they happened in (the closest first, `<` the event it ran in), the 8 largest of each.

| What | Per game | In |
|---|---|---|
| Food lost | 4.01 | LoseResource < ChooseCrisisSection < ResolveCrisisCard 2.41<br>LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 0.91<br>DamageGalactica < DamageBattlestar < AttackGalacticaResult 0.19<br>LoseResource < ResolveCrisisRoll < ChooseCrisisSection 0.19<br>LoseResource < ResolveCrisisSection < ChooseCrisisSection 0.15<br>ChooseBattlestarDamageTokens < CylonPowerDamagePiles < CylonPowerDamageGalactica 0.02<br>DamageGalactica < DamageBattlestar < ResolveSkillCheckResult 0.02<br>ChooseGalacticaDamageTokens < CylonPowerDamagePiles < CylonPowerDamageGalactica 0.02<br> |
| Fuel lost | 6.41 | LoseResource < ResolveDestinationCard < ChooseDestination 4.13<br>LoseResource < ChooseCrisisSection < ResolveCrisisCard 0.61<br>LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 0.47<br>DestroyCivilianShip < ActivateRaider < ActivateRaiderArea 0.42<br>LoseResource < ResolveCrisisRoll < ChooseCrisisSection 0.19<br>DamageGalactica < DamageBattlestar < AttackGalacticaResult 0.19<br>LoseResource < ResolveDestinationCard < DrawDestinationCards 0.12<br>LoseResource < ResolveCrisisSection < ChooseCrisisSection 0.03<br> |
| Morale lost | 7.80 | LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 2.98<br>LoseResource < ChooseCrisisSection < ResolveCrisisCard 2.83<br>DestroyCivilianShip < ActivateRaider < ActivateRaiderArea 0.39<br>LoseResource < ResolveDestinationCard < ChooseDestination 0.33<br>LoseResource < ResolveCrisisSection < ChooseCrisisSection 0.16<br>Execute < TraumaDisaster < TakeLocationTrauma 0.15<br>LoseResource < ResolveCrisisRoll < ChooseCrisisSection 0.14<br>LoseResource < CylonPowerReduceMorale < RevealCylon 0.10<br> |
| Mutiny Cards drawn | 7.92 | PersonalVices < ResolveSkillCheckAbility < DetermineSkillCheckAbilitiesOrder 1.67<br>ExploitAWeakness < ResolveSkillCheckAbility < DetermineSkillCheckAbilitiesOrder 1.42<br>PrepareForJumpStep < StartTurn < EndTurn 1.19<br>ChooseCrisisSection < ResolveCrisisCard < CrisisStep 0.48<br>DiscardSkillCards < ChooseCrisisSection < ResolveCrisisCard 0.47<br>DiscardSkillCards < DiscardStep < StartTurn 0.31<br>RevealMutineer < CreateLoyaltyDeck < StartGame 0.25<br>Move < MovementStep < StartTurn 0.24<br> |
| Population lost | 10.55 | DestroyCivilianShip < ActivateRaider < ActivateRaiderArea 4.75<br>FTLControlResult < FTLControl < ActionStep 1.76<br>LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 0.98<br>LoseResource < ChooseCrisisSection < ResolveCrisisCard 0.92<br>DrawAndDestroyCivilianShips < ResolveDestinationCard < ChooseDestination 0.31<br>LoseResource < ResolveCrisisRoll < ChooseCrisisSection 0.18<br>FTLControlResult < FTLControl < Grant 0.16<br>DrawAndDestroyCivilianShips < ChooseCrisisSection < ResolveCrisisCard 0.15<br> |
| Sent to the "Brig" | 3.58 | ResolveSkillCheckResult < DetermineSkillCheckResult < TotalSkillCheckStrength 0.65<br>DrawMutinyCard < PrepareForJumpStep < StartTurn 0.57<br>DrawMutinyCard < PersonalVices < ResolveSkillCheckAbility 0.40<br>DrawMutinyCard < ExploitAWeakness < ResolveSkillCheckAbility 0.38<br>SleeperAgent < SleeperAgentPhase < ObjectiveInstructions 0.28<br>ChooseCharacterForBrig < ResolveCrisisSectionThen < ChooseCrisisSection 0.18<br>CylonPowerSendToBrig < RevealCylon < ActionStep 0.10<br>SendHumanOnNewCaprica < ChooseCrisisSection < ResolveCrisisCard 0.09<br> |
| Skill Cards gained | 204.20 | DrawSkillCards < ReceiveSkillsStep < StartTurn 135.52<br>DrawSkillCards < ReceiveStartingSkills < StartGame 11.84<br>PersonalVices < ResolveSkillCheckAbility < DetermineSkillCheckAbilitiesOrder 6.68<br>DrawSkillCards < ReceiveSkillCards < ReceiveSkillsStep 5.30<br>DrawSkillCardsOfColor < ChooseCrisisSection < ResolveCrisisCard 4.71<br>CaptainsCabin < Grant < ExecutiveOrder 3.98<br>DrawSkillCards < CloseInterruptWindow < OpenInterruptWindow 3.94<br>DrawSkillCards < ResolveCardsBeforeSkillCheck < RevealCardsBeforeSkillCheck 3.70<br> |
| Skill Cards lost | 179.83 | PlayCardsIntoSkillCheck < ResolveCardsBeforeSkillCheck < RevealCardsBeforeSkillCheck 77.05<br>DiscardSkillCards < DiscardStep < StartTurn 16.77<br>DiscardSkillCards < ChooseCrisisSection < ResolveCrisisCard 11.80<br>Move < MovementStep < StartTurn 7.36<br>PlayCardsBeforeSkillCheck < MakeSkillCheck < ResolveCrisisCard 6.59<br>DiscardSkillCards < RevealCylon < ActionStep 6.47<br>EngineRoom < ActionStep < StartTurn 4.87<br>ExecutiveOrder < ActionStep < StartTurn 3.95<br> |

The losses that emptied a resource, in the games that ended with it at 0:

| Resource and loss | Games |
|---|---|
| POPULATION DestroyCivilianShip < ActivateRaider < ActivateRaiderArea | 457 |
| MORALE LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult | 215 |
| POPULATION LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult | 85 |
| FUEL LoseResource < ResolveDestinationCard < ChooseDestination | 43 |
| FUEL LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult | 38 |
| MORALE LoseResource < ChooseCrisisSection < ResolveCrisisCard | 30 |
| POPULATION DestroyStackedShip < ActivateOccupationForces < ActivateCylonShipsStep | 24 |
| MORALE DestroyCivilianShip < ActivateRaider < ActivateRaiderArea | 23 |
| MORALE Execute < TraumaDisaster < TakeLocationTrauma | 21 |
| POPULATION DestroyStackedShip < ActivateOccupationForces < OccupationAuthorityCylon | 21 |
| FOOD LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult | 18 |
| POPULATION LoseResource < ChooseCrisisSection < ResolveCrisisCard | 17 |

## Actions

Per game, what the humans and the Cylons did with their actions (an action's decision, its option, a viper's activation by its kind), the 40 most frequent; `no action` where the bot let one go:

| Action | Humans | Cylons |
|---|---|---|
| ExecutiveOrder | 4.26 | 0.05 |
| Command | 3.80 | 0.02 |
| EngineRoom | 3.64 | 0.00 |
| Brig | 2.29 | 0.13 |
| ActivateViper: launch | 2.10 | 0.01 |
| ActivateViper: escort | 1.88 | 0.01 |
| FTLControl | 1.77 | 0.01 |
| HangarDeck | 1.74 | 0.01 |
| ActivateViper: move | 1.70 | 0.02 |
| ActivateUnmannedViper: escort | 1.58 | 0.01 |
| LaunchNuke | 1.59 | 0.00 |
| CylonFleet | 0.00 | 1.55 |
| CagPilotAction | 1.54 | 0.00 |
| ConsolidatePower | 0.91 | 0.44 |
| PresidentsOffice | 1.20 | 0.14 |
| CaptainsCabin | 1.28 | 0.04 |
| LaunchScout | 0.22 | 0.99 |
| PresidentTitleAction | 0.96 | 0.24 |
| CapricaDrawAndResolveCrisisCards | 0.00 | 1.13 |
| ActivateUnmannedViper: attack | 1.11 | 0.01 |
| RevealCylon | 0.00 | 1.11 |
| ActivateUnmannedViper: move | 0.97 | 0.01 |
| Armory | 0.96 | 0.01 |
| ResearchLab | 0.29 | 0.67 |
| ActivateViper: attack | 0.93 | 0.00 |
| AdmiralsQuarters | 0.78 | 0.16 |
| Communications | 0.90 | 0.03 |
| ActivateUnmannedViper: launch | 0.83 | 0.03 |
| UnorthodoxPlan | 0.72 | 0.01 |
| CapricaPlaySuperCrisisCard | 0.00 | 0.66 |
| RevealPersonalGoal | 0.62 | 0.00 |
| Shipyard | 0.55 | 0.01 |
| MaximumFirepower | 0.54 | 0.00 |
| Bridge | 0.53 | 0.00 |
| WeaponsControl | 0.35 | 0.00 |
| ScoutForFuel | 0.32 | 0.00 |
| Detention | 0.30 | 0.00 |
| MainBatteries | 0.30 | 0.00 |
| BreedersCanyonCylon | 0.00 | 0.27 |
| CombatVeteran | 0.24 | 0.00 |

## Events

Per game, the 60 most frequent:

| Event | Per game |
|---|---|
| OpenInterruptWindowEvent | 109.26 |
| PlayCardsIntoSkillCheckEvent | 78.85 |
| PlayCardsBeforeSkillCheckEvent | 66.49 |
| ActivateRaiderEvent | 54.73 |
| DrawSkillCardsEvent | 44.38 |
| RollDieEvent | 43.38 |
| CrisisStepEvent | 33.35 |
| ActivateCylonShipsStepEvent | 33.35 |
| MovementStepEvent | 33.33 |
| ReceiveSkillsStepEvent | 33.33 |
| StartTurnEvent | 33.33 |
| ActionStepEvent | 33.33 |
| PlayInterruptCardEvent | 33.30 |
| PrepareForJumpStepEvent | 33.11 |
| DiscardStepEvent | 33.08 |
| EndTurnEvent | 33.08 |
| CloseInterruptWindowEvent | 28.80 |
| ResolveCrisisCardEvent | 25.64 |
| DetermineSkillCheckAbilitiesOrderEvent | 21.19 |
| DiscardSkillCardsEvent | 19.88 |
| MoveEvent | 19.05 |
| NoOpEvent | 18.10 |
| IncreaseJumpPreparationEvent | 17.95 |
| ActivateRaiderAreaEvent | 17.19 |
| ActivateRaiderAreasEvent | 17.19 |
| MakeSkillCheckEvent | 16.50 |
| ResolveSkillCheckResultEvent | 16.49 |
| EndSkillCheckEvent | 16.48 |
| LoseResourceEvent | 16.12 |
| ResolveCardsBeforeSkillCheckEvent | 15.91 |
| RevealCardsBeforeSkillCheckEvent | 15.91 |
| ShuffleAndDivideCardsEvent | 15.91 |
| DetermineSkillCheckResultEvent | 15.91 |
| TotalSkillCheckStrengthEvent | 15.91 |
| PlayFromDestinyDeckEvent | 15.43 |
| ChooseCrisisSectionEvent | 15.38 |
| AttackGalacticaEvent | 14.61 |
| AttackGalacticaResultEvent | 14.61 |
| ActivateRaidersEvent | 13.60 |
| GrantEvent | 12.73 |
| ResolveSkillCheckAbilityEvent | 12.20 |
| ResolveConsequencesEvent | 10.05 |
| AdvancePursuitTrackEvent | 9.48 |
| PlaceShipOnCylonFleetBoardEvent | 9.26 |
| EndOfMovementStepEvent | 8.99 |
| DrawMutinyCardEvent | 7.92 |
| PlaceShipOnCylonFleetBoardResultEvent | 7.59 |
| OfferAllyEncounterEvent | 7.52 |
| PlaceCivilianShipEvent | 7.08 |
| ActivateViperEvent | 6.66 |
| DealLoyaltyCardsEvent | 6.01 |
| SelectCharacterEvent | 5.53 |
| ActivateHeavyRaidersAndCenturionsEvent | 5.25 |
| LaunchViperEvent | 5.20 |
| DestroyCivilianShipEvent | 5.20 |
| ActivateCylonBasestarsEvent | 5.06 |
| DamageBattlestarEvent | 4.98 |
| AttackViperEvent | 4.79 |
| AttackViperResultEvent | 4.79 |
| AttackCylonShipEvent | 4.74 |

## Skill checks

By their stakes when their cards were first asked for: how much better a pass left the humans than a fail, in resources at 8 (`PositionValue`). A check is flipped where its result would have been another without the hidden Cylons' cards.

| Stakes | Checks | Passed | Partly passed | Cards in (mean) | Flipped by hidden Cylons |
|---|---|---|---|---|---|
| 0 to 1 | 3295 | 1542 (47%) | 66 (2%) | 3.7 | 536 (16%) |
| 1 to 3 | 13034 | 6913 (53%) | 338 (3%) | 4.8 | 1299 (10%) |
| 3 to 10 | 6637 | 3027 (46%) | 211 (3%) | 5.6 | 558 (8%) |
| 10 and more | 895 | 270 (30%) | 28 (3%) | 5.2 | 21 (2%) |

## Suspicion

How suspect the human bots found the players who were hidden Cylons and those who were humans, once a turn each (`Suspicion`), by the round.

| Rounds | Hidden Cylons (mean) | Humans (mean) | Readings |
|---|---|---|---|
| 1 to 3 | 0.24 | 0.18 | 290640 |
| 4 to 6 | 0.40 | 0.26 | 131376 |
| 7 to 9 | 0.53 | 0.18 | 30385 |
| 10 on | 0.64 | 0.16 | 11022 |

## Cylons

The players who held a "You Are a Cylon" card (a Cylon Leader not counted): how many revealed, how many of them at their execution, and how many were sent to the "Brig" while hidden.

| Hidden Cylons | Revealed | At their execution | Never revealed | Sent to the "Brig" while hidden | Of those, revealed later |
|---|---|---|---|---|---|
| 2159 | 1758 (81%) | 105 (5%) | 401 (19%) | 717 (33%) | 635 (89%) |

The reveals by the reason of the bot's answer (its numbers left out; `executed` for the reveal an execution brings, `unrecorded` where no bot answered), with the round and the distance they came at, and how often the Cylons won in the turn of the reveal:

| Reason | Reveals | Round (mean) | Distance (mean) | Cylons won that turn |
|---|---|---|---|---|
| reveal: exposed, # | 753 | 4.5 | 4.8 | 0 (0%) |
| reveal: a turn in the Brig | 301 | 4.8 | 5.0 | 0 (0%) |
| reveal: the power costs the humans # | 231 | 3.8 | 4.4 | 0 (0%) |
| reveal: accused into the Brig | 230 | 4.5 | 4.5 | 0 (0%) |
| reveal: no way out of the Brig, # | 144 | 4.4 | 4.8 | 0 (0%) |
| executed | 108 | 4.0 | 5.0 | 9 (8%) |
| reveal: it wins now | 8 | 6.9 | 6.1 | 8 (100%) |
| unrecorded | 3 | 7.0 | 8.0 | 1 (33%) |

| Power | Reveals | Round (mean) | Distance (mean) | Cylons won that turn |
|---|---|---|---|---|
| CYLON_CAN_PLACE_CENTURION | 235 | 4.5 | 4.9 | 2 (1%) |
| CYLON_DECREASE_JUMP_TRACK | 243 | 4.6 | 5.0 | 1 (0%) |
| CYLON_DRAW_TREACHERY_CARDS | 239 | 4.8 | 4.7 | 2 (1%) |
| CYLON_SEND_TO_BRIG | 255 | 4.0 | 4.3 | 3 (1%) |
| CYLON_DAMAGE_GALACTICA | 288 | 4.0 | 4.4 | 2 (1%) |
| CYLON_REDUCE_MORALE | 277 | 4.8 | 5.1 | 8 (3%) |
| CYLON_SEND_TO_SICKBAY | 241 | 4.6 | 5.1 | 0 (0%) |

## Findings

None.

## Fallbacks

None.

## Decisions

736554 bot answers, 4098 (1%) of them by the default policy. The 40 most frequent kinds (D a decision on that action, C a choice among those events):

| Kind | Answers | By policy |
|---|---|---|
| D PlayCardsIntoSkillCheckEvent | 118275 | cylon_leader skill check 4443<br>hidden_cylon skill check 14140<br>human skill check 86914<br>revealed_cylon skill check 12778<br> |
| D PlayCardsBeforeSkillCheckEvent | 99730 | cylon_leader motive 1<br>cylon_leader skill check 1942<br>hidden_cylon skill check 13683<br>human skill check 84104<br> |
| D DrawSkillCardsEvent | 66581 | cylon_leader cards 1649<br>cylon_leader motive 7<br>hidden_cylon cards 8990<br>human cards 51062<br>revealed_cylon cards 4873<br> |
| D ActionEvent | 65040 | cylon_leader intent 1272<br>hidden_cylon intent 6537<br>human intent 52311<br>revealed_cylon intent 4920<br> |
| C ActionEvent/NoOpEvent | 58985 | cylon_leader accuse 16<br>cylon_leader motive 1<br>cylon_leader turn 1286<br>hidden_cylon accuse 257<br>hidden_cylon new caprica 13<br>hidden_cylon reveal 5772<br>hidden_cylon turn 329<br>human accuse 2252<br>human new caprica 8<br>human turn 44132<br>revealed_cylon cylon turn 4919<br> |
| C MoveEvent/NoOpEvent | 32164 | cylon_leader accuse 13<br>cylon_leader turn 592<br>hidden_cylon accuse 474<br>hidden_cylon turn 3468<br>human accuse 1097<br>human turn 21601<br>revealed_cylon cylon turn 4919<br> |
| D MoveEvent | 28575 | cylon_leader intent 717<br>hidden_cylon intent 3609<br>human intent 21335<br>revealed_cylon intent 2914<br> |
| D DiscardSkillCardsEvent | 26228 | cylon_leader cards 386<br>hidden_cylon cards 2969<br>human cards 21022<br>human intent 8<br>revealed_cylon cards 1843<br> |
| C ChooseCrisisSectionEvent | 22238 | cylon_leader crisis 207<br>hidden_cylon crisis 2975<br>human crisis 18410<br>revealed_cylon crisis 646<br> |
| D PlayInterruptCardEvent | 21403 | cylon_leader interrupt 184<br>hidden_cylon interrupt 3539<br>human interrupt 17680<br> |
| C ResolveCrisisCardEvent/SecretDestinyEvent | 11318 | hidden_cylon ability 1666<br>human ability 9652<br> |
| D PlaceCivilianShipEvent | 10624 | hidden_cylon combat 1709<br>human combat 8915<br> |
| D ActivateViperEvent | 9992 | cylon_leader intent 36<br>hidden_cylon intent 31<br>human intent 9925<br> |
| C ActionEvent/ActivateViperEvent/NoOpEvent | 9896 | cylon_leader turn 14<br>hidden_cylon accuse 1<br>hidden_cylon reveal 210<br>human accuse 1<br>human new caprica 3<br>human turn 9667<br> |
| C MoveEvent/MovementAbilityEvent/NoOpEvent | 9627 | cylon_leader accuse 3<br>cylon_leader turn 509<br>hidden_cylon accuse 178<br>hidden_cylon turn 1529<br>human accuse 262<br>human turn 7146<br> |
| D SelectCharacterEvent | 8296 | human setup 8296<br> |
| D ActivateUnmannedViperEvent | 6825 | cylon_leader intent 38<br>hidden_cylon intent 24<br>hidden_cylon turn 24<br>human intent 6487<br>human turn 252<br> |
| C ActivateUnmannedViperEvent/NoOpEvent | 6750 | cylon_leader turn 40<br>hidden_cylon turn 31<br>human turn 6679<br> |
| C ActivateViperEvent/NoOpEvent | 6582 | cylon_leader turn 36<br>hidden_cylon turn 4<br>human turn 6542<br> |
| C GrantEvent | 6029 | cylon_leader turn 8<br>hidden_cylon turn 179<br>human turn 5842<br> |
| C DamageGalacticaEvent/DamagePegasusEvent | 5265 | cylon_leader combat 171<br>cylon_leader motive 3<br>hidden_cylon combat 619<br>human combat 3661<br>revealed_cylon combat 811<br> |
| C ChooseDestinationEvent | 5162 | hidden_cylon jump 674<br>human jump 4488<br> |
| C ResolveSkillCheckAbilityEvent | 4972 | cylon_leader ability 163<br>hidden_cylon ability 359<br>human ability 3683<br>revealed_cylon ability 767<br> |
| D Discard1MutinyCardEvent | 4135 | cylon_leader cards 200<br>hidden_cylon cards 336<br>human cards 3594<br>human intent 5<br> |
| C BlindDevotionEvent/NoOpEvent | 4117 | hidden_cylon ability 616<br>human ability 3501<br> |
| D MovementAbilityEvent | 3888 | cylon_leader intent 45<br>hidden_cylon intent 131<br>human intent 3712<br> |
| C FastLearnerEvent/NoOpEvent | 3724 | hidden_cylon ability 678<br>human ability 3046<br> |
| C GrantedViperActivationEvent/NoOpEvent | 3536 | cylon_leader turn 9<br>hidden_cylon turn 20<br>human turn 3507<br> |
| C MoveCivilianShipEvent/NoOpEvent | 3509 | cylon_leader combat 55<br>hidden_cylon combat 46<br>human combat 3382<br>human default 26<br> |
| C PlaceCrisisCardsEvent | 3214 | cylon_leader jump 1<br>hidden_cylon jump 455<br>human jump 2758<br> |
| C ActivateRaiderAreaEvent | 3191 | cylon_leader combat 136<br>hidden_cylon combat 451<br>human combat 1869<br>revealed_cylon combat 735<br> |
| C DrawSkillCardsEvent/NoOpEvent | 3100 | cylon_leader cards 60<br>hidden_cylon cards 323<br>human cards 2716<br>revealed_cylon cards 1<br> |
| C DiscardSkillCardsEvent | 2950 | hidden_cylon cards 296<br>human cards 2654<br> |
| C NoOpEvent/ReconEvent | 2872 | hidden_cylon ability 310<br>human ability 2562<br> |
| C MementoEvent/NoOpEvent | 2714 | hidden_cylon ability 432<br>human ability 2282<br> |
| D LaunchViperEvent | 2657 | cylon_leader intent 1<br>cylon_leader turn 9<br>hidden_cylon intent 7<br>human default 1<br>human intent 14<br>human turn 2625<br> |
| C DestroyCivilianShipEvent | 2576 | cylon_leader combat 108<br>hidden_cylon combat 393<br>human combat 1278<br>revealed_cylon combat 797<br> |
| C NoOpEvent/ReturnAssaultRaptorEvent | 2399 | cylon_leader jump 9<br>hidden_cylon jump 50<br>human jump 2338<br>revealed_cylon jump 2<br> |
| C MovementAbilityEvent/NoOpEvent | 2284 | cylon_leader turn 41<br>hidden_cylon turn 227<br>human turn 2016<br> |
| D ExploitAWeaknessEvent | 2261 | cylon_leader ability 57<br>hidden_cylon ability 174<br>human ability 1697<br>revealed_cylon ability 333<br> |

The kinds the default policy answered, with the share of the kind's answers it gave:

| Kind | By the default policy | Of the kind |
|---|---|---|
| C ChooseADifferentPathEvent/ChooseCrisisSectionEvent | 457 | 457 (100%) |
| C ForLoveOnPaidDiscardEvent/PaidDiscardEvent | 434 | 434 (100%) |
| C LoseResourceEvent/NoOpEvent | 311 | 311 (100%) |
| C PlaceInSetupLocationEvent | 282 | 282 (100%) |
| C TreatmentGiveEvent | 271 | 271 (100%) |
| C OrganizedLocationEvent | 179 | 179 (100%) |
| C CylonPowerDamagePilesEvent | 166 | 166 (100%) |
| C CrossroadsTargetEvent | 142 | 142 (95%) |
| C ScanRaidersEvent | 140 | 140 (100%) |
| C MoveFromBrigEvent/NoOpEvent | 129 | 129 (100%) |
| C NoOpEvent/UseChiefOfStaffEvent | 109 | 109 (100%) |
| D SetTheAgendaChoiceEvent | 90 | 90 (100%) |
| C AllyTargetEvent/NoOpEvent | 80 | 80 (100%) |
| C ChooseCharacterForBrigEvent/NoOpEvent | 71 | 71 (100%) |
| C LaunchShipsEvent | 67 | 67 (100%) |
| C DamageChosenBasestarEvent | 65 | 65 (100%) |
| C SkilledPoliticianChoiceEvent | 62 | 62 (100%) |
| C IntolerantEvent/SendToBrigEvent | 54 | 54 (100%) |
| C NoOpEvent/UseProbationEvent | 54 | 54 (100%) |
| C AbusePowerChoiceEvent | 50 | 50 (100%) |
| C DrawQuorumCardEvent/NoOpEvent/QuorumCardEvent | 50 | 50 (100%) |
| D ChooseCrisisTargetEvent | 50 | 50 (13%) |
| D ReorderTopQuorumCardsEvent | 48 | 48 (100%) |
| C CollateralDamageEvent | 40 | 40 (100%) |
| C DestroyCylonShipsEvent | 40 | 40 (100%) |
| C ArrestOrderEvent/DiscardHeldQuorumCardEvent | 35 | 35 (100%) |
| D NeedsOfThePeoplePassEvent | 33 | 33 (100%) |
| C DiscardHeldQuorumCardEvent/InspirationalSpeechEvent | 31 | 31 (100%) |
| C NoOpEvent/UseArbitratorEvent | 27 | 27 (100%) |
| C LookAtAllLoyaltyCardsEvent | 26 | 26 (100%) |
| C MoveCivilianShipEvent/NoOpEvent | 26 | 26 (1%) |
| C DiscardHeldQuorumCardEvent/ProbationEvent | 23 | 23 (100%) |
| C NoOpEvent/RepairDamagedVipersEvent | 23 | 23 (100%) |
| C MakeAdmiralEvent/MakePresidentEvent/NoOpEvent | 22 | 22 (100%) |
| C PlaceMissionCardsEvent | 22 | 22 (100%) |
| C ChooseAllyDrawerEvent | 21 | 21 (100%) |
| C DiscardFromDestinyDeckEvent | 19 | 19 (100%) |
| C DiscardHeldQuorumCardEvent/FoodRationingEvent | 19 | 19 (100%) |
| C DiscardFromDestinyDeckEvent/NoOpEvent | 18 | 18 (100%) |
| C ConsultTheOracleEvent/DiscardHeldQuorumCardEvent | 16 | 16 (100%) |
| C DestroyShipsInAreaEvent | 16 | 16 (100%) |
| C DiscardHeldQuorumCardEvent/PresidentialPardonEvent | 16 | 16 (100%) |
| C DiscardSkillCardsEvent/DrawTraumaEvent | 16 | 16 (100%) |
| C MoralCompassEvent/ResolveDifferentPathEvent | 15 | 15 (100%) |
| C DiscardHeldQuorumCardEvent/EstablishDogsvilleEvent | 14 | 14 (100%) |
| C DiscardHeldQuorumCardEvent/PresidentialOrderEvent | 14 | 14 (100%) |
| C ReturnCivilianShipEvent | 14 | 14 (100%) |
| C AcceptProphecyEvent/DiscardHeldQuorumCardEvent | 12 | 12 (100%) |
| C DiscardHeldQuorumCardEvent/EncourageMutinyEvent | 11 | 11 (100%) |
| C DiscardHeldQuorumCardEvent/ResignationEvent | 11 | 11 (100%) |
| C DiscardHeldQuorumCardEvent/ResourcesForGalacticaEvent | 11 | 11 (100%) |
| C DiscardHeldQuorumCardEvent/UnsavoryConnectionsEvent | 11 | 11 (100%) |
| C LaunchViperEvent/ViperActivationRoundEvent | 11 | 11 (100%) |
| C QuarantineChoiceEvent | 11 | 11 (100%) |
| C DiscardHeldQuorumCardEvent/ExecutePrisonerEvent | 10 | 10 (100%) |
| C DiscardHeldQuorumCardEvent/ReleaseCylonMugshotsEvent | 10 | 10 (100%) |
| C PlaceCivilianShipsInFrontEvent/PlaceShipsEvent | 10 | 10 (100%) |
| C Discard1MutinyCardEvent/NoOpEvent | 9 | 9 (100%) |
| D GlimpseTheFaceOfGodPlaceEvent | 9 | 9 (100%) |
| C AssignMissionSpecialistEvent/DiscardHeldQuorumCardEvent | 7 | 7 (100%) |
| C DiscardHeldQuorumCardEvent/EnactProductionQuotasEvent | 7 | 7 (100%) |
| C AssignArbitratorEvent/DiscardHeldQuorumCardEvent | 6 | 6 (100%) |
| C AssignChiefOfStaffEvent/DiscardHeldQuorumCardEvent | 6 | 6 (100%) |
| D ChooseCharacterForBrigEvent | 6 | 6 (2%) |
| D MoveAnywhereEvent | 6 | 6 (100%) |
| C AuthorizationOfBrutalForceEvent/DiscardHeldQuorumCardEvent | 5 | 5 (100%) |
| C AssignVicePresidentEvent/DiscardHeldQuorumCardEvent | 4 | 4 (100%) |
| C CivilianSelfDefenseEvent/DiscardHeldQuorumCardEvent | 4 | 4 (100%) |
| C DamageHumanFighterEvent | 3 | 3 (100%) |
| C DrawQuorumCardEvent/NoOpEvent | 2 | 2 (100%) |
| C DrawSkillCardsOfColorEvent | 2 | 2 (100%) |
| D LookAtLoyaltyCardEvent | 2 | 2 (1%) |
| C NoOpEvent/RepairDamagedVipersEvent/RepairLocationsEvent | 1 | 1 (100%) |
| C TakeQuorumCardEvent | 1 | 1 (50%) |
| D ArrestOrderEvent | 1 | 1 (5%) |
| D LaunchViperEvent | 1 | 1 (0%) |
| D LocationEvent | 1 | 1 (0%) |

## Time

| | Median | 99th percentile | Most |
|---|---|---|---|
| A bot's answer | 0.05 ms | 0.95 ms | 57.57 ms |
| Folding its log | 0.07 ms | 0.30 ms | 23.34 ms |

<!-- arena:end -->
