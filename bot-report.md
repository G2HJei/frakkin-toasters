# Bot report

Written by `./gradlew :core:arena` (`agents/bots.md`, "Arena"): seeded games with a player per side, `default`
the default policy alone, `random` the fuzzer's answers. Notes go outside the markers.

<!-- arena:begin -->
## Run

2026-12-11 06:50 at `6588dd34`, 200 games per player count (3-7, seeds 1 to 200), KOBOL, humans `steady`, Cylons `steady`, a cap of 300 rounds, in 1 min 37 s.

## Results

| Players | Games | Humans won | Cylons won | No ending | "Brig" stalls | Rounds (mean) | Distance (mean) |
|---|---|---|---|---|---|---|---|
| 3 | 200 | 16 (8%) | 184 (92%) | 0 | 0 | 10.9 | 5.9 |
| 4 | 200 | 10 (5%) | 190 (95%) | 0 | 0 | 7.4 | 6.4 |
| 5 | 200 | 5 (3%) | 195 (98%) | 0 | 0 | 5.8 | 6.0 |
| 6 | 200 | 13 (7%) | 187 (94%) | 0 | 0 | 4.5 | 6.2 |
| 7 | 200 | 6 (3%) | 194 (97%) | 0 | 0 | 3.8 | 6.0 |

## Endings

| Ending | 3 | 4 | 5 | 6 | 7 |
|---|---|---|---|---|---|
| Fuel at 0 | 9 | 8 | 8 | 6 | 7 |
| Food at 0 | 5 | 0 | 4 | 1 | 4 |
| Morale at 0 | 30 | 20 | 34 | 16 | 33 |
| Population at 0 | 61 | 73 | 82 | 68 | 75 |
| 6 damaged Galactica locations | 16 | 2 | 9 | 4 | 11 |
| Centurions at the end of the Boarding Party track | 26 | 42 | 26 | 48 | 25 |
| Kobol, the humans win | 16 | 10 | 5 | 13 | 6 |
| Kobol, a resource at 0 after the Personal Goals | 37 | 45 | 32 | 44 | 39 |

## Losses

Per game, each resource lost, the Skill Cards that left and reached the hands, the Mutiny Cards drawn and the players sent to the "Brig", by the events they happened in (the closest first, `<` the event it ran in), the 8 largest of each.

| What | Per game | In |
|---|---|---|
| Food lost | 3.78 | LoseResource < ChooseCrisisSection < ResolveCrisisCard 2.14<br>LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 0.94<br>DamageGalactica < DamageBattlestar < AttackGalacticaResult 0.22<br>LoseResource < ResolveCrisisRoll < ChooseCrisisSection 0.16<br>LoseResource < ResolveCrisisSection < ChooseCrisisSection 0.14<br>ChooseGalacticaDamageTokens < CylonPowerDamageGalactica < RevealCylon 0.06<br>DamageGalactica < DamageBattlestar < ResolveSkillCheckResult 0.04<br>DamageGalactica < DamageBattlestar < ResolveConsequences 0.03<br> |
| Fuel lost | 5.84 | LoseResource < ResolveDestinationCard < ChooseDestination 3.63<br>LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 0.58<br>LoseResource < ChooseCrisisSection < ResolveCrisisCard 0.52<br>DestroyCivilianShip < ActivateRaider < ActivateRaiderArea 0.42<br>DamageGalactica < DamageBattlestar < AttackGalacticaResult 0.21<br>LoseResource < ResolveCrisisRoll < ChooseCrisisSection 0.11<br>LoseResource < ResolveDestinationCard < DrawDestinationCards 0.10<br>ChooseGalacticaDamageTokens < CylonPowerDamageGalactica < RevealCylon 0.06<br> |
| Morale lost | 7.41 | LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 3.79<br>LoseResource < ChooseCrisisSection < ResolveCrisisCard 2.02<br>DestroyCivilianShip < ActivateRaider < ActivateRaiderArea 0.45<br>LoseResource < ResolveDestinationCard < ChooseDestination 0.24<br>LoseResource < CylonPowerReduceMorale < RevealCylon 0.15<br>LoseResource < ResolveCrisisSection < ChooseCrisisSection 0.12<br>LoseResource < ResolveCrisisRoll < ChooseCrisisSection 0.10<br>IronWill < DetermineSkillCheckResult < TotalSkillCheckStrength 0.08<br> |
| Mutiny Cards drawn | 8.03 | PersonalVices < ResolveSkillCheckAbility < DetermineSkillCheckAbilitiesOrder 2.11<br>ExploitAWeakness < ResolveSkillCheckAbility < DetermineSkillCheckAbilitiesOrder 1.61<br>PrepareForJumpStep < StartTurn < EndTurn 1.02<br>ResolveSkillCheckResult < DetermineSkillCheckResult < TotalSkillCheckStrength 0.57<br>ChooseCrisisSection < ResolveCrisisCard < CrisisStep 0.42<br>Move < MovementStep < StartTurn 0.39<br>RevealMutineer < CreateLoyaltyDeck < StartGame 0.26<br>RevealMutineer < DealLoyaltyCards < SleeperAgentPhase 0.22<br> |
| Population lost | 10.58 | DestroyCivilianShip < ActivateRaider < ActivateRaiderArea 5.03<br>FTLControlResult < FTLControl < ActionStep 1.77<br>LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 1.27<br>LoseResource < ChooseCrisisSection < ResolveCrisisCard 0.66<br>DrawAndDestroyCivilianShips < ResolveSkillCheckResult < DetermineSkillCheckResult 0.21<br>DrawAndDestroyCivilianShips < ResolveDestinationCard < ChooseDestination 0.19<br>DrawAndDestroyCivilianShips < ChooseCrisisSection < ResolveCrisisCard 0.18<br>FTLControlResult < FTLControl < Grant 0.15<br> |
| Sent to the "Brig" | 3.10 | ResolveSkillCheckResult < DetermineSkillCheckResult < TotalSkillCheckStrength 0.46<br>DrawMutinyCard < PrepareForJumpStep < StartTurn 0.42<br>DrawMutinyCard < PersonalVices < ResolveSkillCheckAbility 0.38<br>DrawMutinyCard < ExploitAWeakness < ResolveSkillCheckAbility 0.36<br>SleeperAgent < SleeperAgentPhase < ObjectiveInstructions 0.27<br>ChooseCharacterForBrig < ResolveCrisisSectionThen < ChooseCrisisSection 0.15<br>CylonPowerSendToBrig < RevealCylon < ActionStep 0.14<br>DrawMutinyCard < ChooseCrisisSection < ResolveCrisisCard 0.12<br> |
| Skill Cards gained | 176.62 | DrawSkillCards < ReceiveSkillsStep < StartTurn 127.70<br>DrawSkillCards < ReceiveStartingSkills < StartGame 11.84<br>PersonalVices < ResolveSkillCheckAbility < DetermineSkillCheckAbilitiesOrder 7.93<br>DrawSkillCards < ResolveCardsBeforeSkillCheck < RevealCardsBeforeSkillCheck 3.63<br>DrawSkillCardsOfColor < ChooseCrisisSection < ResolveCrisisCard 3.49<br>DrawSkillCards < CloseInterruptWindow < OpenInterruptWindow 3.07<br>DrawSkillCards < ConsolidatePower < ActionStep 2.03<br>Memento < OfferMemento < LoseResource 1.55<br> |
| Skill Cards lost | 151.33 | PlayCardsIntoSkillCheck < ResolveCardsBeforeSkillCheck < RevealCardsBeforeSkillCheck 68.72<br>DiscardSkillCards < DiscardStep < StartTurn 12.89<br>Move < MovementStep < StartTurn 7.24<br>DiscardSkillCards < RevealCylon < ActionStep 6.57<br>DiscardSkillCards < ChooseCrisisSection < ResolveCrisisCard 5.83<br>EngineRoom < ActionStep < StartTurn 5.73<br>ExecutiveOrder < ActionStep < StartTurn 4.28<br>PlayCardsBeforeSkillCheck < MakeSkillCheck < ResolveCrisisCard 3.45<br> |

The losses that emptied a resource, in the games that ended with it at 0:

| Resource and loss | Games |
|---|---|
| POPULATION DestroyCivilianShip < ActivateRaider < ActivateRaiderArea | 369 |
| MORALE LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult | 125 |
| POPULATION LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult | 46 |
| FUEL LoseResource < ResolveDestinationCard < ChooseDestination | 43 |
| MORALE DestroyCivilianShip < ActivateRaider < ActivateRaiderArea | 24 |
| MORALE LoseResource < ChooseCrisisSection < ResolveCrisisCard | 22 |
| FUEL LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult | 13 |
| FUEL DestroyCivilianShip < ActivateRaider < ActivateRaiderArea | 12 |
| FUEL DamageGalactica < DamageBattlestar < AttackGalacticaResult | 11 |
| POPULATION DrawAndDestroyCivilianShips < ResolveSkillCheckResult < DetermineSkillCheckResult | 9 |
| FOOD LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult | 7 |
| FOOD DamageGalactica < DamageBattlestar < AttackGalacticaResult | 6 |

## Actions

Per game, what the humans and the Cylons did with their actions (an action's decision, its option, a viper's activation by its kind), the 40 most frequent; `no action` where the bot let one go:

| Action | Humans | Cylons |
|---|---|---|
| EngineRoom | 4.73 | 0.02 |
| ExecutiveOrder | 4.58 | 0.15 |
| Command | 3.99 | 0.08 |
| ActivateViper: launch | 3.92 | 0.10 |
| Brig | 3.43 | 0.12 |
| HangarDeck | 2.90 | 0.02 |
| ActivateViper: escort | 2.49 | 0.05 |
| CylonFleet | 0.00 | 2.23 |
| ActivateViper: attack | 2.12 | 0.01 |
| ActivateViper: move | 2.07 | 0.05 |
| CagPilotAction | 1.94 | 0.00 |
| FTLControl | 1.69 | 0.01 |
| LaunchNuke | 1.62 | 0.06 |
| CapricaDrawAndResolveCrisisCards | 0.00 | 1.66 |
| ConsolidatePower | 1.41 | 0.08 |
| RevealCylon | 0.00 | 1.39 |
| no action | 0.46 | 0.75 |
| RevealPersonalGoal | 1.00 | 0.00 |
| CapricaPlaySuperCrisisCard | 0.00 | 0.95 |
| Communications | 0.88 | 0.05 |
| UnorthodoxPlan | 0.83 | 0.03 |
| PresidentTitleAction | 0.65 | 0.06 |
| LaunchScout | 0.57 | 0.08 |
| AdmiralsQuarters | 0.50 | 0.03 |
| WeaponsControl | 0.40 | 0.04 |
| CombatVeteran | 0.40 | 0.01 |
| ScoutForFuel | 0.31 | 0.01 |
| MainBatteries | 0.29 | 0.03 |
| FullThrottle | 0.28 | 0.00 |
| PresidentsOffice | 0.27 | 0.00 |
| MaximumFirepower | 0.24 | 0.00 |
| BuildNuke | 0.21 | 0.00 |
| Treatment | 0.20 | 0.01 |
| WeaponsArmed | 0.20 | 0.01 |
| ResearchLab | 0.18 | 0.03 |
| PopularInfluence | 0.18 | 0.01 |
| InspirationalSpeech | 0.17 | 0.01 |
| PassCagTitle | 0.11 | 0.05 |
| TheStrongSurvive | 0.13 | 0.01 |
| RaptorSpecialist | 0.12 | 0.01 |

## Events

Per game, the 60 most frequent:

| Event | Per game |
|---|---|
| OpenInterruptWindowEvent | 90.68 |
| PlayCardsIntoSkillCheckEvent | 81.40 |
| PlayCardsBeforeSkillCheckEvent | 66.80 |
| ActivateRaiderEvent | 48.00 |
| DrawSkillCardsEvent | 41.43 |
| RollDieEvent | 34.89 |
| ActionStepEvent | 31.05 |
| MovementStepEvent | 31.05 |
| ReceiveSkillsStepEvent | 31.05 |
| StartTurnEvent | 31.05 |
| CrisisStepEvent | 30.96 |
| ActivateCylonShipsStepEvent | 30.95 |
| PrepareForJumpStepEvent | 30.78 |
| DiscardStepEvent | 30.76 |
| EndTurnEvent | 30.76 |
| PlayInterruptCardEvent | 25.36 |
| DetermineSkillCheckAbilitiesOrderEvent | 24.52 |
| CloseInterruptWindowEvent | 21.87 |
| ResolveCrisisCardEvent | 21.28 |
| NoOpEvent | 17.85 |
| MoveEvent | 17.63 |
| MakeSkillCheckEvent | 16.72 |
| ResolveSkillCheckResultEvent | 16.72 |
| EndSkillCheckEvent | 16.71 |
| DetermineSkillCheckResultEvent | 16.39 |
| ResolveCardsBeforeSkillCheckEvent | 16.39 |
| RevealCardsBeforeSkillCheckEvent | 16.39 |
| ShuffleAndDivideCardsEvent | 16.39 |
| TotalSkillCheckStrengthEvent | 16.39 |
| PlayFromDestinyDeckEvent | 16.39 |
| IncreaseJumpPreparationEvent | 15.70 |
| ActivateRaiderAreaEvent | 15.64 |
| ActivateRaiderAreasEvent | 15.64 |
| LoseResourceEvent | 14.94 |
| DiscardSkillCardsEvent | 14.94 |
| GrantEvent | 14.81 |
| ResolveSkillCheckAbilityEvent | 14.08 |
| ChooseCrisisSectionEvent | 12.65 |
| AttackGalacticaEvent | 11.83 |
| AttackGalacticaResultEvent | 11.83 |
| ActivateRaidersEvent | 11.59 |
| ResolveConsequencesEvent | 11.01 |
| ActivateViperEvent | 10.80 |
| LaunchViperEvent | 9.13 |
| AdvancePursuitTrackEvent | 8.40 |
| PlaceShipOnCylonFleetBoardEvent | 8.11 |
| DrawMutinyCardEvent | 8.03 |
| PlaceShipOnCylonFleetBoardResultEvent | 6.67 |
| DealLoyaltyCardsEvent | 6.27 |
| PlaceCivilianShipEvent | 6.25 |
| DestroyCivilianShipEvent | 5.47 |
| SelectCharacterEvent | 5.32 |
| OfferUnmannedViperActivationEvent | 5.00 |
| EngineRoomEvent | 4.99 |
| ExecutiveOrderEvent | 4.92 |
| CommandEvent | 4.87 |
| ResetActingPlayerEvent | 4.74 |
| ActivateHeavyRaidersAndCenturionsEvent | 4.68 |
| DrawSkillCardsOfColorEvent | 4.57 |
| AttackViperEvent | 4.17 |

## Skill checks

By their stakes when their cards were first asked for: how much better a pass left the humans than a fail, in resources at 8 (`PositionValue`). A check is flipped where its result would have been another without the hidden Cylons' cards.

| Stakes | Checks | Passed | Partly passed | Cards in (mean) | Flipped by hidden Cylons |
|---|---|---|---|---|---|
| 0 to 1 | 2114 | 809 (38%) | 43 (2%) | 3.0 | 193 (9%) |
| 1 to 3 | 9853 | 4190 (43%) | 230 (2%) | 4.2 | 483 (5%) |
| 3 to 10 | 4016 | 1441 (36%) | 113 (3%) | 4.8 | 117 (3%) |
| 10 and more | 409 | 104 (25%) | 11 (3%) | 4.9 | 5 (1%) |

## Suspicion

How suspect the human bots found the players who were hidden Cylons and those who were humans, once a turn each (`Suspicion`), by the round.

| Rounds | Hidden Cylons (mean) | Humans (mean) | Readings |
|---|---|---|---|
| 1 to 3 | 0.24 | 0.18 | 189718 |
| 4 to 6 | 0.42 | 0.17 | 65941 |
| 7 to 9 | 0.61 | 0.14 | 15550 |
| 10 on | 0.35 | 0.10 | 6198 |

## Cylons

The players who held a "You Are a Cylon" card (a Cylon Leader not counted): how many revealed, how many of them at their execution, and how many were sent to the "Brig" while hidden.

| Hidden Cylons | Revealed | At their execution | Never revealed | Sent to the "Brig" while hidden | Of those, revealed later |
|---|---|---|---|---|---|
| 1488 | 1403 (94%) | 18 (1%) | 85 (6%) | 303 (20%) | 286 (94%) |

The reveals by the reason of the bot's answer (its numbers left out; `executed` for the reveal an execution brings, `unrecorded` where no bot answered), with the round and the distance they came at, and how often the Cylons won in the turn of the reveal:

| Reason | Reveals | Round (mean) | Distance (mean) | Cylons won that turn |
|---|---|---|---|---|
| reveal: # revealed against # hidden | 919 | 3.1 | 3.7 | 0 (0%) |
| reveal: exposed, # | 163 | 3.3 | 3.9 | 0 (0%) |
| reveal: a turn in the Brig | 161 | 4.4 | 4.3 | 0 (0%) |
| reveal: accused into the Brig | 89 | 4.2 | 3.8 | 0 (0%) |
| reveal: no way out of the Brig, # | 52 | 4.1 | 4.7 | 0 (0%) |
| executed | 18 | 2.3 | 2.3 | 0 (0%) |
| reveal: it wins now | 1 | 5.0 | 4.0 | 1 (100%) |

| Power | Reveals | Round (mean) | Distance (mean) | Cylons won that turn |
|---|---|---|---|---|
| CYLON_CAN_PLACE_CENTURION | 201 | 3.4 | 3.8 | 0 (0%) |
| CYLON_DECREASE_JUMP_TRACK | 188 | 3.4 | 3.9 | 0 (0%) |
| CYLON_DRAW_TREACHERY_CARDS | 202 | 3.7 | 4.1 | 0 (0%) |
| CYLON_SEND_TO_BRIG | 214 | 3.1 | 3.6 | 0 (0%) |
| CYLON_DAMAGE_GALACTICA | 191 | 2.8 | 3.3 | 0 (0%) |
| CYLON_REDUCE_MORALE | 205 | 3.5 | 3.8 | 1 (0%) |
| CYLON_SEND_TO_SICKBAY | 202 | 3.6 | 4.0 | 0 (0%) |

## Findings

None.

## Fallbacks

None.

## Decisions

492667 bot answers, 1740 (0%) of them by the default policy. The 40 most frequent kinds (D a decision on that action, C a choice among those events):

| Kind | Answers | By policy |
|---|---|---|
| D PlayCardsIntoSkillCheckEvent | 81396 | cylon_leader skill check 2985<br>hidden_cylon skill check 5649<br>human skill check 59830<br>revealed_cylon skill check 12932<br> |
| D PlayCardsBeforeSkillCheckEvent | 66802 | cylon_leader motive 2<br>cylon_leader skill check 1321<br>hidden_cylon skill check 5649<br>human skill check 59830<br> |
| D ActionEvent | 43361 | cylon_leader intent 771<br>hidden_cylon intent 2343<br>human intent 35832<br>revealed_cylon intent 4415<br> |
| D DrawSkillCardsEvent | 41428 | cylon_leader cards 986<br>cylon_leader motive 3<br>hidden_cylon cards 3806<br>human cards 32219<br>revealed_cylon cards 4414<br> |
| C ActionEvent/NoOpEvent | 39749 | cylon_leader accuse 9<br>cylon_leader motive 5<br>cylon_leader turn 769<br>hidden_cylon accuse 41<br>hidden_cylon reveal 2796<br>hidden_cylon turn 224<br>human accuse 3504<br>human turn 27989<br>revealed_cylon cylon turn 4412<br> |
| D PlayInterruptCardEvent | 25364 | cylon_leader interrupt 138<br>hidden_cylon interrupt 2352<br>human interrupt 22874<br> |
| C MoveEvent/NoOpEvent | 20549 | cylon_leader accuse 6<br>cylon_leader turn 437<br>hidden_cylon accuse 148<br>hidden_cylon turn 1860<br>human accuse 464<br>human turn 13222<br>revealed_cylon cylon turn 4412<br> |
| D MoveEvent | 17628 | cylon_leader intent 445<br>hidden_cylon intent 2094<br>human intent 12592<br>revealed_cylon intent 2497<br> |
| D DiscardSkillCardsEvent | 13114 | cylon_leader cards 133<br>hidden_cylon cards 803<br>human cards 10708<br>revealed_cylon cards 1470<br> |
| C ChooseCrisisSectionEvent | 12218 | cylon_leader crisis 142<br>cylon_leader motive 1<br>hidden_cylon crisis 1085<br>human crisis 10506<br>revealed_cylon crisis 484<br> |
| D ActivateViperEvent | 10800 | cylon_leader intent 63<br>hidden_cylon intent 142<br>human intent 10595<br> |
| C ActivateViperEvent/NoOpEvent | 9711 | cylon_leader turn 59<br>hidden_cylon turn 157<br>human turn 9495<br> |
| C ActivateRaiderAreaEvent | 7435 | cylon_leader combat 291<br>hidden_cylon combat 264<br>human combat 4058<br>revealed_cylon combat 2822<br> |
| C ResolveCrisisCardEvent/SecretDestinyEvent | 6273 | hidden_cylon ability 454<br>human ability 5819<br> |
| D PlaceCivilianShipEvent | 6254 | hidden_cylon combat 646<br>human combat 5608<br> |
| C ActionEvent/ActivateViperEvent/NoOpEvent | 5963 | cylon_leader turn 13<br>hidden_cylon reveal 10<br>human turn 5940<br> |
| D SelectCharacterEvent | 5323 | human setup 5323<br> |
| C MoveEvent/MovementAbilityEvent/NoOpEvent | 4580 | cylon_leader accuse 2<br>cylon_leader turn 237<br>hidden_cylon accuse 27<br>hidden_cylon turn 562<br>human accuse 101<br>human turn 3651<br> |
| C GrantEvent | 4155 | cylon_leader turn 1<br>hidden_cylon turn 267<br>human turn 3887<br> |
| C ResolveSkillCheckAbilityEvent | 3781 | cylon_leader ability 108<br>hidden_cylon ability 129<br>human ability 3004<br>revealed_cylon ability 540<br> |
| C DamageGalacticaEvent/DamagePegasusEvent | 3251 | cylon_leader combat 79<br>hidden_cylon combat 212<br>human combat 2031<br>revealed_cylon combat 929<br> |
| C FastLearnerEvent/NoOpEvent | 3134 | hidden_cylon ability 363<br>human ability 2771<br> |
| C ChooseDestinationEvent | 3073 | cylon_leader jump 1<br>hidden_cylon jump 288<br>human jump 2784<br> |
| C BlindDevotionEvent/NoOpEvent | 2982 | hidden_cylon ability 344<br>human ability 2638<br> |
| D LaunchViperEvent | 2970 | cylon_leader intent 1<br>cylon_leader turn 13<br>hidden_cylon intent 8<br>hidden_cylon turn 4<br>human intent 11<br>human turn 2933<br> |
| D Discard1MutinyCardEvent | 2867 | cylon_leader cards 126<br>cylon_leader intent 2<br>hidden_cylon cards 108<br>hidden_cylon intent 3<br>human cards 2625<br>human intent 3<br> |
| C MoveCivilianShipEvent/NoOpEvent | 2505 | cylon_leader combat 36<br>hidden_cylon combat 87<br>human combat 2382<br> |
| D MovementAbilityEvent | 2364 | cylon_leader intent 26<br>hidden_cylon intent 129<br>human intent 2209<br> |
| C PlaceCrisisCardsEvent | 2075 | cylon_leader jump 3<br>hidden_cylon jump 98<br>human jump 1974<br> |
| C DestroyCivilianShipEvent | 2003 | cylon_leader combat 98<br>hidden_cylon combat 102<br>human combat 943<br>revealed_cylon combat 860<br> |
| C DrawSkillCardsEvent/NoOpEvent | 1866 | cylon_leader cards 31<br>hidden_cylon cards 137<br>human cards 1698<br> |
| C NoOpEvent/ReconEvent | 1857 | hidden_cylon ability 131<br>human ability 1726<br> |
| C MovementAbilityEvent/NoOpEvent | 1695 | cylon_leader turn 20<br>hidden_cylon turn 96<br>human turn 1579<br> |
| C ResolveCapricaCrisisCardEvent | 1661 | cylon_leader crisis 234<br>revealed_cylon crisis 1427<br> |
| C DiscardSkillCardsEvent | 1659 | hidden_cylon cards 62<br>human cards 1597<br> |
| D ExploitAWeaknessEvent | 1655 | cylon_leader ability 34<br>hidden_cylon ability 55<br>human ability 1335<br>revealed_cylon ability 231<br> |
| C GrantedViperActivationEvent/NoOpEvent | 1585 | cylon_leader turn 9<br>hidden_cylon turn 18<br>human turn 1558<br> |
| C NoOpEvent/ReturnAssaultRaptorEvent | 1530 | cylon_leader jump 14<br>hidden_cylon jump 20<br>human jump 1460<br>revealed_cylon jump 36<br> |
| C MementoEvent/NoOpEvent | 1477 | hidden_cylon ability 127<br>human ability 1350<br> |
| C MysteriousIntuitionEvent/NoOpEvent | 1429 | hidden_cylon ability 162<br>human ability 1267<br> |

The kinds the default policy answered, with the share of the kind's answers it gave:

| Kind | By the default policy | Of the kind |
|---|---|---|
| C ChooseADifferentPathEvent/ChooseCrisisSectionEvent | 251 | 251 (100%) |
| C LoseResourceEvent/NoOpEvent | 231 | 231 (100%) |
| C TreatmentGiveEvent | 179 | 179 (100%) |
| C PlaceInSetupLocationEvent | 164 | 164 (100%) |
| C OrganizedLocationEvent | 145 | 145 (100%) |
| D SetTheAgendaChoiceEvent | 69 | 69 (100%) |
| C NoOpEvent/UseChiefOfStaffEvent | 67 | 67 (100%) |
| C LoseResourceEvent | 62 | 62 (93%) |
| C MoveFromBrigEvent/NoOpEvent | 62 | 62 (100%) |
| D ChooseCrisisTargetEvent | 58 | 58 (21%) |
| C SkilledPoliticianChoiceEvent | 45 | 45 (100%) |
| C ChooseCharacterForBrigEvent/NoOpEvent | 41 | 41 (100%) |
| C DestroyCylonShipsEvent | 33 | 33 (100%) |
| C AbusePowerChoiceEvent | 26 | 26 (100%) |
| C NoOpEvent/UseProbationEvent | 23 | 23 (100%) |
| D ReorderTopQuorumCardsEvent | 23 | 23 (100%) |
| C ArrestOrderEvent/DiscardHeldQuorumCardEvent | 19 | 19 (100%) |
| C Discard1MutinyCardEvent/NoOpEvent | 16 | 16 (100%) |
| C DiscardHeldQuorumCardEvent/EstablishDogsvilleEvent | 16 | 16 (100%) |
| C IntolerantEvent/SendToBrigEvent | 16 | 16 (100%) |
| C QuarantineChoiceEvent | 16 | 16 (100%) |
| D ChooseCharacterForBrigEvent | 14 | 14 (6%) |
| C DiscardHeldQuorumCardEvent/FoodRationingEvent | 13 | 13 (100%) |
| C DiscardHeldQuorumCardEvent/ProbationEvent | 11 | 11 (100%) |
| D GlimpseTheFaceOfGodPlaceEvent | 11 | 11 (100%) |
| C DiscardHeldQuorumCardEvent/EncourageMutinyEvent | 10 | 10 (100%) |
| C DiscardHeldQuorumCardEvent/ResignationEvent | 10 | 10 (100%) |
| C DrawQuorumCardEvent/NoOpEvent/QuorumCardEvent | 10 | 10 (100%) |
| C AuthorizationOfBrutalForceEvent/DiscardHeldQuorumCardEvent | 9 | 9 (100%) |
| C DiscardHeldQuorumCardEvent/PresidentialPardonEvent | 9 | 9 (100%) |
| C DiscardHeldQuorumCardEvent/EnactProductionQuotasEvent | 8 | 8 (100%) |
| C DiscardHeldQuorumCardEvent/ReleaseCylonMugshotsEvent | 8 | 8 (100%) |
| C DiscardHeldQuorumCardEvent/ExecutePrisonerEvent | 7 | 7 (100%) |
| C DiscardHeldQuorumCardEvent/InspirationalSpeechEvent | 7 | 7 (100%) |
| C DiscardHeldQuorumCardEvent/ResourcesForGalacticaEvent | 7 | 7 (100%) |
| C NoOpEvent/UseArbitratorEvent | 7 | 7 (100%) |
| C AcceptProphecyEvent/DiscardHeldQuorumCardEvent | 6 | 6 (100%) |
| C AssignMissionSpecialistEvent/DiscardHeldQuorumCardEvent | 5 | 5 (100%) |
| C AssignVicePresidentEvent/DiscardHeldQuorumCardEvent | 5 | 5 (100%) |
| C DiscardFromDestinyDeckEvent | 5 | 5 (100%) |
| C DiscardHeldQuorumCardEvent/UnsavoryConnectionsEvent | 5 | 5 (100%) |
| C DiscardFromDestinyDeckEvent/NoOpEvent | 3 | 3 (100%) |
| C AssignChiefOfStaffEvent/DiscardHeldQuorumCardEvent | 2 | 2 (100%) |
| C AssignArbitratorEvent/DiscardHeldQuorumCardEvent | 1 | 1 (100%) |
| C CivilianSelfDefenseEvent/DiscardHeldQuorumCardEvent | 1 | 1 (100%) |
| C ConsultTheOracleEvent/DiscardHeldQuorumCardEvent | 1 | 1 (100%) |
| C DamageHumanFighterEvent | 1 | 1 (100%) |
| C DiscardHeldQuorumCardEvent/PresidentialOrderEvent | 1 | 1 (100%) |
| D LocationEvent | 1 | 1 (0%) |

## Time

| | Median | 99th percentile | Most |
|---|---|---|---|
| A bot's answer | 0.04 ms | 0.75 ms | 35.28 ms |
| Folding its log | 0.06 ms | 0.30 ms | 13.71 ms |

<!-- arena:end -->
