# Bot report

Written by `./gradlew :core:arena` (`agents/bots.md`, "Arena"): seeded games with a player per side, `default`
the default policy alone, `random` the fuzzer's answers. Notes go outside the markers.

<!-- arena:begin -->
## Run

2026-12-13 00:06 at `a559f953`, 300 games per player count (3-7, seeds 1 to 300), ALL, humans `steady`, Cylons `steady`, a cap of 300 rounds, in 2 min 41 s.

## Results

| Players | Games | Humans won | Cylons won | No ending | "Brig" stalls | Rounds (mean) | Distance (mean) |
|---|---|---|---|---|---|---|---|
| 3 | 300 | 18 (6%) | 282 (94%) | 0 | 0 | 10.6 | 6.1 |
| 4 | 300 | 31 (10%) | 269 (90%) | 0 | 0 | 7.8 | 6.9 |
| 5 | 300 | 8 (3%) | 292 (97%) | 0 | 0 | 5.7 | 6.3 |
| 6 | 300 | 15 (5%) | 285 (95%) | 0 | 0 | 4.7 | 6.7 |
| 7 | 300 | 9 (3%) | 291 (97%) | 0 | 0 | 4.0 | 6.4 |

## Objectives

| Objective | Games | Humans won | Cylons won | No ending | "Brig" stalls | Rounds (mean) | Distance (mean) |
|---|---|---|---|---|---|---|---|
| KOBOL | 500 | 31 (6%) | 469 (94%) | 0 | 0 | 6.6 | 6.2 |
| EARTH | 500 | 14 (3%) | 486 (97%) | 0 | 0 | 7.2 | 6.7 |
| IONIAN_NEBULA | 500 | 36 (7%) | 464 (93%) | 0 | 0 | 5.9 | 6.5 |

## Endings

| Ending | 3 | 4 | 5 | 6 | 7 |
|---|---|---|---|---|---|
| Fuel at 0 | 17 | 24 | 22 | 20 | 28 |
| Food at 0 | 5 | 2 | 7 | 4 | 6 |
| Morale at 0 | 68 | 52 | 51 | 44 | 49 |
| Population at 0 | 101 | 96 | 127 | 120 | 114 |
| 6 damaged Galactica locations | 23 | 8 | 11 | 6 | 12 |
| Centurions at the end of the Boarding Party track | 24 | 16 | 19 | 16 | 21 |
| Kobol, the humans win | 5 | 13 | 3 | 8 | 2 |
| Kobol, a resource at 0 after the Personal Goals | 19 | 19 | 18 | 26 | 19 |
| Earth, the humans win | 3 | 6 | 0 | 2 | 3 |
| Earth, a resource at 0 after the Personal Goals | 5 | 14 | 8 | 10 | 15 |
| Ionian Nebula, the humans win | 10 | 12 | 5 | 5 | 4 |
| Ionian Nebula, a resource at 0 after the Personal Goals | 20 | 38 | 29 | 39 | 27 |

## Losses

Per game, each resource lost, the Skill Cards that left and reached the hands, the Mutiny Cards drawn and the players sent to the "Brig", by the events they happened in (the closest first, `<` the event it ran in), the 8 largest of each.

| What | Per game | In |
|---|---|---|
| Food lost | 3.82 | LoseResource < ChooseCrisisSection < ResolveCrisisCard 2.12<br>LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 0.97<br>DamageGalactica < DamageBattlestar < AttackGalacticaResult 0.23<br>LoseResource < ResolveCrisisSection < ChooseCrisisSection 0.17<br>LoseResource < ResolveCrisisRoll < ChooseCrisisSection 0.14<br>ChooseGalacticaDamageTokens < CylonPowerDamageGalactica < RevealCylon 0.06<br>DamageGalactica < DamageBattlestar < ResolveSkillCheckResult 0.03<br>DamageGalactica < DamageBattlestar < ResolveConsequences 0.02<br> |
| Fuel lost | 6.22 | LoseResource < ResolveDestinationCard < ChooseDestination 3.84<br>LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 0.63<br>LoseResource < ChooseCrisisSection < ResolveCrisisCard 0.59<br>DestroyCivilianShip < ActivateRaider < ActivateRaiderArea 0.40<br>DamageGalactica < DamageBattlestar < AttackGalacticaResult 0.24<br>LoseResource < ResolveCrisisRoll < ChooseCrisisSection 0.11<br>LoseResource < ResolveDestinationCard < DrawDestinationCards 0.08<br>ChooseGalacticaDamageTokens < CylonPowerDamageGalactica < RevealCylon 0.07<br> |
| Morale lost | 7.79 | LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 3.57<br>LoseResource < ChooseCrisisSection < ResolveCrisisCard 2.30<br>DestroyCivilianShip < ActivateRaider < ActivateRaiderArea 0.45<br>LoseResource < ResolveDestinationCard < ChooseDestination 0.26<br>Execute < TraumaDisaster < TakeLocationTrauma 0.18<br>LoseResource < ResolveCrisisSection < ChooseCrisisSection 0.13<br>LoseResource < ResolveCrisisRoll < ChooseCrisisSection 0.10<br>LoseResource < CylonPowerReduceMorale < RevealCylon 0.10<br> |
| Mutiny Cards drawn | 8.17 | PersonalVices < ResolveSkillCheckAbility < DetermineSkillCheckAbilitiesOrder 2.09<br>ExploitAWeakness < ResolveSkillCheckAbility < DetermineSkillCheckAbilitiesOrder 1.63<br>PrepareForJumpStep < StartTurn < EndTurn 1.11<br>DiscardSkillCards < ChooseCrisisSection < ResolveCrisisCard 0.43<br>ResolveSkillCheckResult < DetermineSkillCheckResult < TotalSkillCheckStrength 0.41<br>ChooseCrisisSection < ResolveCrisisCard < CrisisStep 0.35<br>Move < MovementStep < StartTurn 0.28<br>RevealMutineer < CreateLoyaltyDeck < StartGame 0.26<br> |
| Population lost | 10.69 | DestroyCivilianShip < ActivateRaider < ActivateRaiderArea 5.12<br>FTLControlResult < FTLControl < ActionStep 1.72<br>LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 1.25<br>LoseResource < ChooseCrisisSection < ResolveCrisisCard 0.71<br>DrawAndDestroyCivilianShips < ResolveDestinationCard < ChooseDestination 0.24<br>DrawAndDestroyCivilianShips < ChooseCrisisSection < ResolveCrisisCard 0.20<br>DrawAndDestroyCivilianShips < ResolveSkillCheckResult < DetermineSkillCheckResult 0.18<br>LoseResource < ResolveDestinationCard < ChooseDestination 0.14<br> |
| Sent to the "Brig" | 3.53 | ResolveSkillCheckResult < DetermineSkillCheckResult < TotalSkillCheckStrength 0.71<br>DrawMutinyCard < PrepareForJumpStep < StartTurn 0.50<br>DrawMutinyCard < PersonalVices < ResolveSkillCheckAbility 0.47<br>DrawMutinyCard < ExploitAWeakness < ResolveSkillCheckAbility 0.44<br>SleeperAgent < SleeperAgentPhase < ObjectiveInstructions 0.27<br>ChooseCharacterForBrig < ResolveCrisisSectionThen < ChooseCrisisSection 0.15<br>CylonPowerSendToBrig < RevealCylon < ActionStep 0.11<br>NecessarySteps < DrawMutinyCard < PrepareForJumpStep 0.08<br> |
| Skill Cards gained | 193.94 | DrawSkillCards < ReceiveSkillsStep < StartTurn 125.61<br>DrawSkillCards < ReceiveStartingSkills < StartGame 11.84<br>PersonalVices < ResolveSkillCheckAbility < DetermineSkillCheckAbilitiesOrder 8.25<br>DrawSkillCards < ReceiveSkillCards < ReceiveSkillsStep 6.96<br>CaptainsCabin < Grant < ExecutiveOrder 4.80<br>CaptainsCabin < ActionStep < StartTurn 4.66<br>DrawSkillCardsOfColor < ChooseCrisisSection < ResolveCrisisCard 3.93<br>DrawSkillCards < ResolveCardsBeforeSkillCheck < RevealCardsBeforeSkillCheck 3.69<br> |
| Skill Cards lost | 170.70 | PlayCardsIntoSkillCheck < ResolveCardsBeforeSkillCheck < RevealCardsBeforeSkillCheck 84.05<br>DiscardSkillCards < DiscardStep < StartTurn 10.95<br>DiscardSkillCards < ChooseCrisisSection < ResolveCrisisCard 10.01<br>Move < MovementStep < StartTurn 6.81<br>DiscardSkillCards < RevealCylon < ActionStep 6.80<br>PlayCardsBeforeSkillCheck < MakeSkillCheck < ResolveCrisisCard 4.55<br>EngineRoom < ActionStep < StartTurn 4.18<br>ExecutiveOrder < ActionStep < StartTurn 2.97<br> |

The losses that emptied a resource, in the games that ended with it at 0:

| Resource and loss | Games |
|---|---|
| POPULATION DestroyCivilianShip < ActivateRaider < ActivateRaiderArea | 524 |
| MORALE LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult | 217 |
| POPULATION LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult | 75 |
| FUEL LoseResource < ResolveDestinationCard < ChooseDestination | 71 |
| FUEL DamageGalactica < DamageBattlestar < AttackGalacticaResult | 47 |
| MORALE DestroyCivilianShip < ActivateRaider < ActivateRaiderArea | 36 |
| MORALE LoseResource < ChooseCrisisSection < ResolveCrisisCard | 31 |
| FUEL LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult | 30 |
| POPULATION DrawAndDestroyCivilianShips < ResolveSkillCheckResult < DetermineSkillCheckResult | 23 |
| MORALE EliminatePlayer < Trial < CrossroadsPhase | 22 |
| FUEL DestroyCivilianShip < ActivateRaider < ActivateRaiderArea | 21 |
| MORALE Execute < TraumaDisaster < TakeLocationTrauma | 15 |

## Actions

Per game, what the humans and the Cylons did with their actions (an action's decision, its option, a viper's activation by its kind), the 40 most frequent; `no action` where the bot let one go:

| Action | Humans | Cylons |
|---|---|---|
| Brig | 3.39 | 0.14 |
| Command | 3.42 | 0.02 |
| ExecutiveOrder | 3.27 | 0.02 |
| ActivateViper: launch | 3.24 | 0.03 |
| EngineRoom | 2.91 | 0.00 |
| ActivateViper: escort | 2.75 | 0.02 |
| ActivateViper: move | 2.32 | 0.02 |
| CagPilotAction | 2.04 | 0.00 |
| CylonFleet | 0.00 | 1.76 |
| ActivateViper: attack | 1.67 | 0.01 |
| FTLControl | 1.67 | 0.01 |
| CaptainsCabin | 1.62 | 0.04 |
| HangarDeck | 1.54 | 0.00 |
| LaunchNuke | 1.49 | 0.00 |
| RevealCylon | 0.00 | 1.22 |
| CapricaDrawAndResolveCrisisCards | 0.00 | 1.18 |
| AdmiralsQuarters | 0.96 | 0.16 |
| ConsolidatePower | 0.62 | 0.40 |
| RevealPersonalGoal | 0.98 | 0.00 |
| Armory | 0.94 | 0.01 |
| LaunchScout | 0.12 | 0.83 |
| PresidentsOffice | 0.76 | 0.14 |
| Communications | 0.83 | 0.02 |
| PresidentTitleAction | 0.63 | 0.20 |
| ResearchLab | 0.25 | 0.57 |
| CapricaPlaySuperCrisisCard | 0.00 | 0.77 |
| UnorthodoxPlan | 0.61 | 0.00 |
| Bridge | 0.60 | 0.00 |
| MaximumFirepower | 0.39 | 0.00 |
| WeaponsControl | 0.32 | 0.01 |
| CombatVeteran | 0.27 | 0.00 |
| MainBatteries | 0.24 | 0.00 |
| ScoutForFuel | 0.23 | 0.00 |
| FullThrottle | 0.17 | 0.00 |
| no action | 0.13 | 0.03 |
| PassCagTitle | 0.15 | 0.01 |
| PopularInfluence | 0.08 | 0.07 |
| WeaponsArmed | 0.13 | 0.01 |
| Treatment | 0.12 | 0.01 |
| BuildNuke | 0.13 | 0.00 |

## Events

Per game, the 60 most frequent:

| Event | Per game |
|---|---|
| OpenInterruptWindowEvent | 101.41 |
| PlayCardsIntoSkillCheckEvent | 87.43 |
| PlayCardsBeforeSkillCheckEvent | 72.94 |
| ActivateRaiderEvent | 54.67 |
| DrawSkillCardsEvent | 41.19 |
| RollDieEvent | 39.07 |
| MovementStepEvent | 31.56 |
| ReceiveSkillsStepEvent | 31.56 |
| StartTurnEvent | 31.56 |
| ActionStepEvent | 31.56 |
| CrisisStepEvent | 31.52 |
| ActivateCylonShipsStepEvent | 31.52 |
| PrepareForJumpStepEvent | 31.41 |
| DiscardStepEvent | 31.38 |
| EndTurnEvent | 31.38 |
| DetermineSkillCheckAbilitiesOrderEvent | 24.71 |
| PlayInterruptCardEvent | 24.02 |
| ResolveCrisisCardEvent | 23.16 |
| CloseInterruptWindowEvent | 21.77 |
| NoOpEvent | 18.82 |
| MakeSkillCheckEvent | 18.21 |
| ResolveSkillCheckResultEvent | 18.21 |
| EndSkillCheckEvent | 18.21 |
| MoveEvent | 18.01 |
| ResolveCardsBeforeSkillCheckEvent | 17.64 |
| RevealCardsBeforeSkillCheckEvent | 17.64 |
| ShuffleAndDivideCardsEvent | 17.64 |
| DetermineSkillCheckResultEvent | 17.64 |
| TotalSkillCheckStrengthEvent | 17.64 |
| PlayFromDestinyDeckEvent | 17.61 |
| ActivateRaiderAreaEvent | 17.29 |
| ActivateRaiderAreasEvent | 17.29 |
| IncreaseJumpPreparationEvent | 16.79 |
| DiscardSkillCardsEvent | 16.41 |
| LoseResourceEvent | 15.41 |
| ResolveSkillCheckAbilityEvent | 14.22 |
| ChooseCrisisSectionEvent | 13.90 |
| AttackGalacticaEvent | 13.55 |
| AttackGalacticaResultEvent | 13.55 |
| ActivateRaidersEvent | 12.72 |
| ResolveConsequencesEvent | 11.53 |
| GrantEvent | 10.93 |
| EndOfMovementStepEvent | 10.60 |
| ActivateViperEvent | 10.06 |
| OfferAllyEncounterEvent | 9.32 |
| AdvancePursuitTrackEvent | 8.76 |
| PlaceShipOnCylonFleetBoardEvent | 8.52 |
| DrawMutinyCardEvent | 8.17 |
| PlaceShipOnCylonFleetBoardResultEvent | 6.98 |
| DealLoyaltyCardsEvent | 6.55 |
| PlaceCivilianShipEvent | 6.55 |
| LaunchViperEvent | 6.08 |
| DestroyCivilianShipEvent | 5.64 |
| SelectCharacterEvent | 5.54 |
| AttackViperEvent | 5.12 |
| AttackViperResultEvent | 5.12 |
| ActivateHeavyRaidersAndCenturionsEvent | 4.91 |
| DrawSkillCardsOfColorEvent | 4.76 |
| ActivateCylonBasestarsEvent | 4.56 |
| DamageBattlestarEvent | 4.48 |

## Skill checks

By their stakes when their cards were first asked for: how much better a pass left the humans than a fail, in resources at 8 (`PositionValue`). A check is flipped where its result would have been another without the hidden Cylons' cards.

| Stakes | Checks | Passed | Partly passed | Cards in (mean) | Flipped by hidden Cylons |
|---|---|---|---|---|---|
| 0 to 1 | 4271 | 1893 (44%) | 65 (2%) | 3.8 | 572 (13%) |
| 1 to 3 | 14979 | 6887 (46%) | 350 (2%) | 4.7 | 1161 (8%) |
| 3 to 10 | 6396 | 2598 (41%) | 158 (2%) | 5.6 | 402 (6%) |
| 10 and more | 819 | 227 (28%) | 23 (3%) | 5.3 | 9 (1%) |

## Suspicion

How suspect the human bots found the players who were hidden Cylons and those who were humans, once a turn each (`Suspicion`), by the round.

| Rounds | Hidden Cylons (mean) | Humans (mean) | Readings |
|---|---|---|---|
| 1 to 3 | 0.27 | 0.19 | 307182 |
| 4 to 6 | 0.47 | 0.27 | 118507 |
| 7 to 9 | 0.61 | 0.17 | 25017 |
| 10 on | 0.62 | 0.18 | 8092 |

## Cylons

The players who held a "You Are a Cylon" card (a Cylon Leader not counted): how many revealed, how many of them at their execution, and how many were sent to the "Brig" while hidden.

| Hidden Cylons | Revealed | At their execution | Never revealed | Sent to the "Brig" while hidden | Of those, revealed later |
|---|---|---|---|---|---|
| 2200 | 1881 (86%) | 88 (4%) | 319 (15%) | 668 (30%) | 605 (91%) |

The reveals by the reason of the bot's answer (its numbers left out; `executed` for the reveal an execution brings, `unrecorded` where no bot answered), with the round and the distance they came at, and how often the Cylons won in the turn of the reveal:

| Reason | Reveals | Round (mean) | Distance (mean) | Cylons won that turn |
|---|---|---|---|---|
| reveal: exposed, # | 902 | 4.2 | 4.4 | 0 (0%) |
| reveal: a turn in the Brig | 291 | 4.7 | 4.9 | 0 (0%) |
| reveal: accused into the Brig | 251 | 4.2 | 4.4 | 0 (0%) |
| reveal: the power costs the humans # | 216 | 3.7 | 4.5 | 0 (0%) |
| reveal: no way out of the Brig, # | 153 | 4.0 | 4.6 | 0 (0%) |
| executed | 92 | 3.7 | 4.7 | 5 (5%) |
| reveal: it wins now | 11 | 5.3 | 6.7 | 10 (91%) |
| unrecorded | 5 | 5.2 | 8.8 | 2 (40%) |

| Power | Reveals | Round (mean) | Distance (mean) | Cylons won that turn |
|---|---|---|---|---|
| CYLON_CAN_PLACE_CENTURION | 288 | 4.3 | 4.6 | 0 (0%) |
| CYLON_DECREASE_JUMP_TRACK | 268 | 4.5 | 4.7 | 1 (0%) |
| CYLON_DRAW_TREACHERY_CARDS | 237 | 4.4 | 4.8 | 1 (0%) |
| CYLON_SEND_TO_BRIG | 295 | 3.8 | 4.3 | 2 (1%) |
| CYLON_DAMAGE_GALACTICA | 299 | 3.8 | 4.4 | 5 (2%) |
| CYLON_REDUCE_MORALE | 252 | 4.4 | 4.7 | 6 (2%) |
| CYLON_SEND_TO_SICKBAY | 282 | 4.1 | 4.5 | 2 (1%) |

## Findings

None.

## Fallbacks

None.

## Decisions

751076 bot answers, 3728 (0%) of them by the default policy. The 40 most frequent kinds (D a decision on that action, C a choice among those events):

| Kind | Answers | By policy |
|---|---|---|
| D PlayCardsIntoSkillCheckEvent | 131150 | cylon_leader skill check 4933<br>hidden_cylon skill check 14858<br>human skill check 96435<br>revealed_cylon skill check 14924<br> |
| D PlayCardsBeforeSkillCheckEvent | 109410 | cylon_leader motive 2<br>cylon_leader skill check 1942<br>hidden_cylon skill check 14350<br>human skill check 93116<br> |
| D DrawSkillCardsEvent | 61791 | cylon_leader cards 1518<br>cylon_leader motive 3<br>hidden_cylon cards 8227<br>human cards 47160<br>revealed_cylon cards 4883<br> |
| D ActionEvent | 60040 | cylon_leader intent 1193<br>hidden_cylon intent 6054<br>human intent 47845<br>revealed_cylon intent 4948<br> |
| C ActionEvent/NoOpEvent | 53411 | cylon_leader accuse 17<br>cylon_leader motive 5<br>cylon_leader turn 1196<br>hidden_cylon accuse 285<br>hidden_cylon reveal 5348<br>hidden_cylon turn 290<br>human accuse 4027<br>human turn 37296<br>revealed_cylon cylon turn 4947<br> |
| D PlayInterruptCardEvent | 36028 | cylon_leader interrupt 378<br>cylon_leader motive 2<br>hidden_cylon interrupt 6853<br>human interrupt 28795<br> |
| C MoveEvent/NoOpEvent | 30556 | cylon_leader accuse 6<br>cylon_leader turn 488<br>hidden_cylon accuse 599<br>hidden_cylon turn 3216<br>human accuse 1298<br>human turn 20002<br>revealed_cylon cylon turn 4947<br> |
| D MoveEvent | 27016 | cylon_leader intent 661<br>hidden_cylon intent 3519<br>human intent 19858<br>revealed_cylon intent 2978<br> |
| D DiscardSkillCardsEvent | 21692 | cylon_leader cards 334<br>cylon_leader motive 1<br>hidden_cylon cards 2370<br>human cards 17143<br>human intent 12<br>revealed_cylon cards 1832<br> |
| C ChooseCrisisSectionEvent | 20149 | cylon_leader crisis 221<br>cylon_leader motive 2<br>hidden_cylon crisis 2563<br>human crisis 16891<br>revealed_cylon crisis 472<br> |
| D ActivateViperEvent | 15097 | cylon_leader intent 71<br>hidden_cylon intent 50<br>human intent 14976<br> |
| C ActivateRaiderAreaEvent | 12539 | cylon_leader combat 495<br>cylon_leader motive 1<br>hidden_cylon combat 1026<br>human combat 7503<br>revealed_cylon combat 3514<br> |
| C ActivateViperEvent/NoOpEvent | 12021 | cylon_leader turn 70<br>hidden_cylon turn 26<br>human turn 11925<br> |
| C ActionEvent/ActivateViperEvent/NoOpEvent | 10056 | cylon_leader turn 9<br>hidden_cylon reveal 171<br>human accuse 4<br>human turn 9872<br> |
| D PlaceCivilianShipEvent | 9818 | hidden_cylon combat 1506<br>human combat 8312<br> |
| C ResolveCrisisCardEvent/SecretDestinyEvent | 9542 | hidden_cylon ability 1279<br>human ability 8263<br> |
| C MoveEvent/MovementAbilityEvent/NoOpEvent | 8447 | cylon_leader accuse 8<br>cylon_leader turn 541<br>hidden_cylon accuse 189<br>hidden_cylon turn 1181<br>human accuse 308<br>human turn 6220<br> |
| D SelectCharacterEvent | 8309 | human setup 8309<br> |
| C ResolveSkillCheckAbilityEvent | 5796 | cylon_leader ability 162<br>hidden_cylon ability 323<br>human ability 4644<br>revealed_cylon ability 667<br> |
| C DamageGalacticaEvent/DamagePegasusEvent | 4997 | cylon_leader combat 148<br>cylon_leader motive 2<br>hidden_cylon combat 592<br>human combat 3330<br>revealed_cylon combat 925<br> |
| C ChooseDestinationEvent | 4909 | hidden_cylon jump 645<br>human jump 4264<br> |
| C BlindDevotionEvent/NoOpEvent | 4875 | hidden_cylon ability 775<br>human ability 4100<br> |
| C GrantEvent | 4801 | cylon_leader turn 5<br>hidden_cylon turn 171<br>human turn 4625<br> |
| C FastLearnerEvent/NoOpEvent | 4765 | hidden_cylon ability 624<br>human ability 4141<br> |
| D Discard1MutinyCardEvent | 4574 | cylon_leader cards 198<br>cylon_leader intent 1<br>hidden_cylon cards 311<br>hidden_cylon intent 1<br>human cards 4060<br>human intent 3<br> |
| D MovementAbilityEvent | 3357 | cylon_leader intent 41<br>hidden_cylon intent 87<br>human intent 3229<br> |
| C PlaceCrisisCardsEvent | 3171 | hidden_cylon jump 422<br>human jump 2749<br> |
| C MoveCivilianShipEvent/NoOpEvent | 3166 | cylon_leader combat 46<br>hidden_cylon combat 8<br>human combat 3041<br>human default 71<br> |
| C DestroyCivilianShipEvent | 3065 | cylon_leader combat 153<br>hidden_cylon combat 341<br>human combat 1534<br>revealed_cylon combat 1037<br> |
| C DrawSkillCardsEvent/NoOpEvent | 2871 | cylon_leader cards 38<br>hidden_cylon cards 302<br>human cards 2530<br>revealed_cylon cards 1<br> |
| C GrantedViperActivationEvent/NoOpEvent | 2813 | cylon_leader turn 9<br>hidden_cylon turn 19<br>human turn 2785<br> |
| C NoOpEvent/ReturnAssaultRaptorEvent | 2768 | cylon_leader jump 17<br>hidden_cylon jump 59<br>human jump 2662<br>revealed_cylon jump 30<br> |
| C DiscardSkillCardsEvent | 2744 | hidden_cylon cards 273<br>human cards 2471<br> |
| C NoOpEvent/ReconEvent | 2725 | hidden_cylon ability 255<br>human ability 2470<br> |
| C MementoEvent/NoOpEvent | 2681 | hidden_cylon ability 430<br>human ability 2251<br> |
| D ExploitAWeaknessEvent | 2558 | cylon_leader ability 64<br>hidden_cylon ability 168<br>human ability 2067<br>revealed_cylon ability 259<br> |
| D LaunchViperEvent | 2370 | cylon_leader turn 6<br>hidden_cylon intent 14<br>human default 2<br>human intent 22<br>human turn 2326<br> |
| C MysteriousIntuitionEvent/NoOpEvent | 2212 | hidden_cylon ability 358<br>human ability 1854<br> |
| D LeaveBrigEvent | 2014 | cylon_leader turn 25<br>hidden_cylon intent 5<br>hidden_cylon turn 31<br>human intent 33<br>human turn 1920<br> |
| C MovementAbilityEvent/NoOpEvent | 2000 | cylon_leader turn 31<br>hidden_cylon turn 202<br>human turn 1767<br> |

The kinds the default policy answered, with the share of the kind's answers it gave:

| Kind | By the default policy | Of the kind |
|---|---|---|
| C ChooseADifferentPathEvent/ChooseCrisisSectionEvent | 462 | 462 (100%) |
| C LoseResourceEvent/NoOpEvent | 384 | 384 (100%) |
| C PlaceInSetupLocationEvent | 275 | 275 (100%) |
| C DrawSkillCardsOfColorEvent | 274 | 274 (100%) |
| C CrossroadsTargetEvent | 205 | 205 (93%) |
| C TreatmentGiveEvent | 180 | 180 (100%) |
| C OrganizedLocationEvent | 148 | 148 (100%) |
| C ScanRaidersEvent | 140 | 140 (100%) |
| C MoveFromBrigEvent/NoOpEvent | 127 | 127 (100%) |
| C AllyTargetEvent/NoOpEvent | 104 | 104 (100%) |
| C DamageChosenBasestarEvent | 98 | 98 (100%) |
| C LoseResourceEvent | 95 | 95 (90%) |
| C NoOpEvent/OneOf | 84 | 84 (100%) |
| C IntolerantEvent/SendToBrigEvent | 72 | 72 (100%) |
| C MoveCivilianShipEvent/NoOpEvent | 71 | 71 (2%) |
| C SkilledPoliticianChoiceEvent | 63 | 63 (100%) |
| C NoOpEvent/UseChiefOfStaffEvent | 59 | 59 (100%) |
| C ChooseCharacterForBrigEvent/NoOpEvent | 54 | 54 (100%) |
| C LookAtAllLoyaltyCardsEvent | 50 | 50 (100%) |
| D SetTheAgendaChoiceEvent | 50 | 50 (100%) |
| C DestroyCylonShipsEvent | 49 | 49 (100%) |
| D ChooseCrisisTargetEvent | 49 | 49 (13%) |
| C AbusePowerChoiceEvent | 37 | 37 (100%) |
| D ReorderTopQuorumCardsEvent | 33 | 33 (100%) |
| C CollateralDamageEvent | 32 | 32 (100%) |
| C DrawQuorumCardEvent/NoOpEvent/QuorumCardEvent | 28 | 28 (100%) |
| C DiscardHeldQuorumCardEvent/InspirationalSpeechEvent | 27 | 27 (100%) |
| C DiscardSkillCardsEvent/DrawTraumaEvent | 27 | 27 (100%) |
| D NeedsOfThePeoplePassEvent | 24 | 24 (100%) |
| C ChooseAllyDrawerEvent | 23 | 23 (100%) |
| D GlimpseTheFaceOfGodPlaceEvent | 22 | 22 (100%) |
| C DiscardFromDestinyDeckEvent/NoOpEvent | 21 | 21 (100%) |
| C MakeAdmiralEvent/MakePresidentEvent/NoOpEvent | 20 | 20 (100%) |
| C ArrestOrderEvent/DiscardHeldQuorumCardEvent | 19 | 19 (100%) |
| C LaunchViperEvent/ViperActivationRoundEvent | 19 | 19 (100%) |
| C NoOpEvent/RepairDamagedVipersEvent | 19 | 19 (100%) |
| C NoOpEvent/UseArbitratorEvent | 18 | 18 (100%) |
| C PlaceMissionCardsEvent | 18 | 18 (100%) |
| C DestroyShipsInAreaEvent | 16 | 16 (100%) |
| C DiscardFromDestinyDeckEvent | 15 | 15 (100%) |
| C DiscardHeldQuorumCardEvent/ReleaseCylonMugshotsEvent | 15 | 15 (100%) |
| C ReturnCivilianShipEvent | 13 | 13 (100%) |
| D ChooseCharacterForBrigEvent | 13 | 13 (5%) |
| C AuthorizationOfBrutalForceEvent/DiscardHeldQuorumCardEvent | 11 | 11 (100%) |
| C DiscardHeldQuorumCardEvent/FoodRationingEvent | 11 | 11 (100%) |
| C AssignMissionSpecialistEvent/DiscardHeldQuorumCardEvent | 10 | 10 (100%) |
| C AcceptProphecyEvent/DiscardHeldQuorumCardEvent | 9 | 9 (100%) |
| C AssignArbitratorEvent/DiscardHeldQuorumCardEvent | 8 | 8 (100%) |
| C DiscardHeldQuorumCardEvent/ProbationEvent | 8 | 8 (100%) |
| C AssignChiefOfStaffEvent/DiscardHeldQuorumCardEvent | 7 | 7 (100%) |
| C AssignVicePresidentEvent/DiscardHeldQuorumCardEvent | 7 | 7 (100%) |
| C DiscardHeldQuorumCardEvent/ExecutePrisonerEvent | 7 | 7 (100%) |
| C QuarantineChoiceEvent | 7 | 7 (100%) |
| C ConsultTheOracleEvent/DiscardHeldQuorumCardEvent | 6 | 6 (100%) |
| C Discard1MutinyCardEvent/NoOpEvent | 6 | 6 (100%) |
| C DiscardHeldQuorumCardEvent/EnactProductionQuotasEvent | 6 | 6 (100%) |
| C DiscardHeldQuorumCardEvent/EstablishDogsvilleEvent | 6 | 6 (100%) |
| C DiscardHeldQuorumCardEvent/ResourcesForGalacticaEvent | 6 | 6 (100%) |
| C DiscardHeldQuorumCardEvent/UnsavoryConnectionsEvent | 6 | 6 (100%) |
| C NoOpEvent/UseProbationEvent | 6 | 6 (100%) |
| C CivilianSelfDefenseEvent/DiscardHeldQuorumCardEvent | 5 | 5 (100%) |
| C DiscardHeldQuorumCardEvent/EncourageMutinyEvent | 5 | 5 (100%) |
| C NoOpEvent/RepairDamagedVipersEvent/RepairLocationsEvent | 5 | 5 (100%) |
| C ResolveFinalFiveCardEvent | 4 | 4 (100%) |
| C DamageHumanFighterEvent | 3 | 3 (100%) |
| C DiscardHeldQuorumCardEvent/PresidentialOrderEvent | 3 | 3 (100%) |
| C DiscardHeldQuorumCardEvent/ResignationEvent | 3 | 3 (100%) |
| D MoveAnywhereEvent | 3 | 3 (100%) |
| C DiscardHeldQuorumCardEvent/EulogyEvent | 2 | 2 (100%) |
| C DiscardHeldQuorumCardEvent/PresidentialPardonEvent | 2 | 2 (100%) |
| C DrawTraumaEvent/ForcedDiscardEvent | 2 | 2 (100%) |
| C TakeQuorumCardEvent | 2 | 2 (100%) |
| D LaunchViperEvent | 2 | 2 (0%) |
| D LocationEvent | 2 | 2 (1%) |
| C BasestarBridgeAbilityEvent | 1 | 1 (100%) |
| C ChooseGalacticaDamageEvent | 1 | 1 (100%) |
| C DefendPresidencyEvent | 1 | 1 (100%) |
| C DrawQuorumCardEvent/NoOpEvent | 1 | 1 (100%) |
| C HereticDiscardEvent | 1 | 1 (100%) |
| D BasestarBridgeShipsEvent | 1 | 1 (100%) |

## Time

| | Median | 99th percentile | Most |
|---|---|---|---|
| A bot's answer | 0.05 ms | 0.93 ms | 65.26 ms |
| Folding its log | 0.07 ms | 0.29 ms | 32.50 ms |

<!-- arena:end -->
