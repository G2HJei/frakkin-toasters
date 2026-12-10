# Bot report

Written by `./gradlew :core:arena` (`agents/bots.md`, "Arena"): seeded games with a player per side, `default`
the default policy alone, `random` the fuzzer's answers. Notes go outside the markers.

<!-- arena:begin -->
## Run

2026-12-10 09:13 at `0a5ef5d2`, 200 games per player count (3-7, seeds 1 to 200), KOBOL, humans `steady`, Cylons `steady`, a cap of 300 rounds, in 1 min 27 s.

## Results

| Players | Games | Humans won | Cylons won | No ending | "Brig" stalls | Rounds (mean) | Distance (mean) |
|---|---|---|---|---|---|---|---|
| 3 | 200 | 8 (4%) | 191 (96%) | 1 | 1 | 12.5 | 5.7 |
| 4 | 200 | 10 (5%) | 190 (95%) | 0 | 0 | 7.2 | 6.1 |
| 5 | 200 | 6 (3%) | 194 (97%) | 0 | 0 | 5.2 | 5.5 |
| 6 | 200 | 6 (3%) | 194 (97%) | 0 | 0 | 4.2 | 5.8 |
| 7 | 200 | 3 (2%) | 197 (99%) | 0 | 0 | 3.5 | 5.3 |

## Endings

| Ending | 3 | 4 | 5 | 6 | 7 |
|---|---|---|---|---|---|
| Fuel at 0 | 4 | 6 | 2 | 8 | 7 |
| Food at 0 | 4 | 1 | 1 | 2 | 1 |
| Morale at 0 | 31 | 19 | 33 | 16 | 33 |
| Population at 0 | 95 | 104 | 109 | 104 | 106 |
| 6 damaged Galactica locations | 3 | 0 | 4 | 1 | 4 |
| Centurions at the end of the Boarding Party track | 20 | 30 | 21 | 28 | 24 |
| Kobol, the humans win | 8 | 10 | 6 | 6 | 3 |
| Kobol, a resource at 0 after the Personal Goals | 34 | 30 | 24 | 35 | 22 |

## Losses

Per game, each resource lost, the Skill Cards that left and reached the hands, the Mutiny Cards drawn and the players sent to the "Brig", by the events they happened in (the closest first, `<` the event it ran in), the 8 largest of each.

| What | Per game | In |
|---|---|---|
| Food lost | 3.54 | LoseResource < ChooseCrisisSection < ResolveCrisisCard 2.10<br>LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 0.88<br>LoseResource < ResolveCrisisRoll < ChooseCrisisSection 0.15<br>DamageGalactica < DamageBattlestar < AttackGalacticaResult 0.13<br>LoseResource < ResolveCrisisSection < ChooseCrisisSection 0.12<br>ChooseGalacticaDamageTokens < CylonPowerDamageGalactica < RevealCylon 0.05<br>DamageGalactica < DamageBattlestar < ResolveConsequences 0.03<br>DamageGalactica < DamageBattlestar < ResolveSkillCheckResult 0.03<br> |
| Fuel lost | 5.45 | LoseResource < ResolveDestinationCard < ChooseDestination 3.41<br>LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 0.53<br>LoseResource < ChooseCrisisSection < ResolveCrisisCard 0.51<br>DestroyCivilianShip < ActivateRaider < ActivateRaiderArea 0.45<br>DamageGalactica < DamageBattlestar < AttackGalacticaResult 0.11<br>LoseResource < ResolveCrisisRoll < ChooseCrisisSection 0.11<br>LoseResource < ResolveDestinationCard < DrawDestinationCards 0.09<br>ChooseGalacticaDamageTokens < CylonPowerDamageGalactica < RevealCylon 0.06<br> |
| Morale lost | 7.10 | LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 3.71<br>LoseResource < ChooseCrisisSection < ResolveCrisisCard 1.88<br>DestroyCivilianShip < ActivateRaider < ActivateRaiderArea 0.45<br>LoseResource < ResolveDestinationCard < ChooseDestination 0.22<br>LoseResource < CylonPowerReduceMorale < RevealCylon 0.13<br>LoseResource < ResolveCrisisSection < ChooseCrisisSection 0.10<br>IronWill < DetermineSkillCheckResult < TotalSkillCheckStrength 0.10<br>LoseResource < ResolveCrisisRoll < ChooseCrisisSection 0.08<br> |
| Mutiny Cards drawn | 7.34 | PersonalVices < ResolveSkillCheckAbility < DetermineSkillCheckAbilitiesOrder 1.95<br>ExploitAWeakness < ResolveSkillCheckAbility < DetermineSkillCheckAbilitiesOrder 1.56<br>PrepareForJumpStep < StartTurn < EndTurn 0.91<br>ResolveSkillCheckResult < DetermineSkillCheckResult < TotalSkillCheckStrength 0.46<br>ChooseCrisisSection < ResolveCrisisCard < CrisisStep 0.43<br>Move < MovementStep < StartTurn 0.33<br>RevealMutineer < CreateLoyaltyDeck < StartGame 0.26<br>RevealMutineer < DealLoyaltyCards < SleeperAgentPhase 0.21<br> |
| Population lost | 11.32 | DestroyCivilianShip < ActivateRaider < ActivateRaiderArea 5.53<br>FTLControlResult < FTLControl < ActionStep 2.25<br>LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult 1.22<br>LoseResource < ChooseCrisisSection < ResolveCrisisCard 0.62<br>DrawAndDestroyCivilianShips < ResolveSkillCheckResult < DetermineSkillCheckResult 0.20<br>DrawAndDestroyCivilianShips < ResolveDestinationCard < ChooseDestination 0.18<br>DrawAndDestroyCivilianShips < ChooseCrisisSection < ResolveCrisisCard 0.16<br>FTLControlResult < FTLControl < Grant 0.15<br> |
| Sent to the "Brig" | 2.94 | ResolveSkillCheckResult < DetermineSkillCheckResult < TotalSkillCheckStrength 0.58<br>DrawMutinyCard < ExploitAWeakness < ResolveSkillCheckAbility 0.34<br>DrawMutinyCard < PrepareForJumpStep < StartTurn 0.34<br>DrawMutinyCard < PersonalVices < ResolveSkillCheckAbility 0.34<br>SleeperAgent < SleeperAgentPhase < ObjectiveInstructions 0.26<br>ChooseCharacterForBrig < ResolveCrisisSectionThen < ChooseCrisisSection 0.15<br>DrawMutinyCard < ChooseCrisisSection < ResolveCrisisCard 0.14<br>CylonPowerSendToBrig < RevealCylon < ActionStep 0.13<br> |
| Skill Cards gained | 170.93 | DrawSkillCards < ReceiveSkillsStep < StartTurn 126.57<br>DrawSkillCards < ReceiveStartingSkills < StartGame 11.84<br>PersonalVices < ResolveSkillCheckAbility < DetermineSkillCheckAbilitiesOrder 7.48<br>DrawSkillCards < ConsolidatePower < ActionStep 3.36<br>DrawSkillCardsOfColor < ChooseCrisisSection < ResolveCrisisCard 3.19<br>DrawSkillCards < CloseInterruptWindow < OpenInterruptWindow 2.59<br>Memento < OfferMemento < DestroyCivilianShip 1.70<br>Memento < OfferMemento < LoseResource 1.46<br> |
| Skill Cards lost | 145.20 | PlayCardsIntoSkillCheck < ResolveCardsBeforeSkillCheck < RevealCardsBeforeSkillCheck 55.79<br>DiscardSkillCards < DiscardStep < StartTurn 24.06<br>EngineRoom < ActionStep < StartTurn 7.44<br>DiscardSkillCards < RevealCylon < ActionStep 7.18<br>Move < MovementStep < StartTurn 6.84<br>DiscardSkillCards < ChooseCrisisSection < ResolveCrisisCard 5.51<br>EngineRoom < Grant < ExecutiveOrder 4.04<br>ExecutiveOrder < ActionStep < StartTurn 3.92<br> |

The losses that emptied a resource, in the games that ended with it at 0:

| Resource and loss | Games |
|---|---|
| POPULATION DestroyCivilianShip < ActivateRaider < ActivateRaiderArea | 500 |
| MORALE LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult | 112 |
| POPULATION LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult | 50 |
| FUEL LoseResource < ResolveDestinationCard < ChooseDestination | 24 |
| MORALE DestroyCivilianShip < ActivateRaider < ActivateRaiderArea | 20 |
| POPULATION DestroyCivilianShip < DestroyCivilianShips < DrawAndDestroyCivilianShips | 19 |
| MORALE LoseResource < ChooseCrisisSection < ResolveCrisisCard | 18 |
| FUEL LoseResource < ResolveSkillCheckResult < DetermineSkillCheckResult | 13 |
| POPULATION DrawAndDestroyCivilianShips < ResolveSkillCheckResult < DetermineSkillCheckResult | 8 |
| FUEL DestroyCivilianShip < ActivateRaider < ActivateRaiderArea | 7 |
| FUEL DamageGalactica < DamageBattlestar < AttackGalacticaResult | 6 |
| FOOD LoseResource < ChooseCrisisSection < ResolveCrisisCard | 5 |

## Events

Per game, the 60 most frequent:

| Event | Per game |
|---|---|
| PlayCardsIntoSkillCheckEvent | 73.14 |
| OpenInterruptWindowEvent | 69.29 |
| PlayCardsBeforeSkillCheckEvent | 60.49 |
| ActivateRaiderEvent | 40.25 |
| DrawSkillCardsEvent | 38.95 |
| ReceiveSkillsStepEvent | 30.24 |
| StartTurnEvent | 30.24 |
| ActionStepEvent | 30.24 |
| MovementStepEvent | 30.24 |
| CrisisStepEvent | 30.20 |
| ActivateCylonShipsStepEvent | 30.20 |
| PrepareForJumpStepEvent | 30.07 |
| DiscardStepEvent | 30.05 |
| EndTurnEvent | 30.05 |
| RollDieEvent | 25.39 |
| PlayInterruptCardEvent | 24.02 |
| DetermineSkillCheckAbilitiesOrderEvent | 23.67 |
| ResolveCrisisCardEvent | 19.55 |
| CloseInterruptWindowEvent | 19.46 |
| NoOpEvent | 19.31 |
| DiscardSkillCardsEvent | 17.18 |
| MoveEvent | 16.15 |
| MakeSkillCheckEvent | 14.99 |
| ResolveSkillCheckResultEvent | 14.99 |
| EndSkillCheckEvent | 14.98 |
| IncreaseJumpPreparationEvent | 14.98 |
| DetermineSkillCheckResultEvent | 14.67 |
| PlayFromDestinyDeckEvent | 14.67 |
| ResolveCardsBeforeSkillCheckEvent | 14.67 |
| RevealCardsBeforeSkillCheckEvent | 14.67 |
| ShuffleAndDivideCardsEvent | 14.67 |
| TotalSkillCheckStrengthEvent | 14.67 |
| LoseResourceEvent | 14.14 |
| ResolveSkillCheckAbilityEvent | 13.62 |
| ActivateRaiderAreaEvent | 13.56 |
| ActivateRaiderAreasEvent | 13.56 |
| ChooseCrisisSectionEvent | 11.67 |
| GrantEvent | 10.99 |
| ActivateRaidersEvent | 10.45 |
| ResolveConsequencesEvent | 9.81 |
| AdvancePursuitTrackEvent | 7.86 |
| PlaceShipOnCylonFleetBoardEvent | 7.58 |
| DrawMutinyCardEvent | 7.34 |
| ActivateViperEvent | 6.58 |
| EngineRoomEvent | 6.53 |
| PlaceShipOnCylonFleetBoardResultEvent | 6.29 |
| LaunchViperEvent | 6.11 |
| DestroyCivilianShipEvent | 5.94 |
| DealLoyaltyCardsEvent | 5.84 |
| PlaceCivilianShipEvent | 5.69 |
| AttackGalacticaEvent | 5.62 |
| AttackGalacticaResultEvent | 5.62 |
| SelectCharacterEvent | 5.30 |
| DrawSkillCardsOfColorEvent | 4.34 |
| ExecutiveOrderEvent | 4.25 |
| ActivateHeavyRaidersAndCenturionsEvent | 4.20 |
| ResetActingPlayerEvent | 4.12 |
| ActivateCylonBasestarsEvent | 3.81 |
| AttackCylonShipEvent | 3.41 |
| AttackCylonShipResultEvent | 3.41 |

## Skill checks

By their stakes when their cards were first asked for: how much better a pass left the humans than a fail, in resources at 8 (`PositionValue`). A check is flipped where its result would have been another without the hidden Cylons' cards.

| Stakes | Checks | Passed | Partly passed | Cards in (mean) | Flipped by hidden Cylons |
|---|---|---|---|---|---|
| 0 to 1 | 2052 | 692 (34%) | 26 (1%) | 2.5 | 88 (4%) |
| 1 to 3 | 8505 | 3342 (39%) | 208 (2%) | 3.7 | 205 (2%) |
| 3 to 10 | 3708 | 1369 (37%) | 106 (3%) | 4.8 | 143 (4%) |
| 10 and more | 408 | 112 (27%) | 11 (3%) | 4.6 | 6 (1%) |

## Suspicion

How suspect the human bots found the players who were hidden Cylons and those who were humans, once a turn each (`Suspicion`), by the round.

| Rounds | Hidden Cylons (mean) | Humans (mean) | Readings |
|---|---|---|---|
| 1 to 3 | 0.30 | 0.21 | 187573 |
| 4 to 6 | 0.52 | 0.22 | 56461 |
| 7 to 9 | 0.54 | 0.22 | 10916 |
| 10 on | 0.79 | 0.52 | 11166 |

## Cylons

The players who held a "You Are a Cylon" card (a Cylon Leader not counted): how many revealed, how many of them at their execution, and how many were sent to the "Brig" while hidden.

| Hidden Cylons | Revealed | At their execution | Never revealed | Sent to the "Brig" while hidden | Of those, revealed later |
|---|---|---|---|---|---|
| 1450 | 1328 (92%) | 13 (1%) | 122 (8%) | 256 (18%) | 239 (93%) |

The reveals by the reason of the bot's answer (its numbers left out; `executed` for the reveal an execution brings, `unrecorded` where no bot answered), with the round and the distance they came at, and how often the Cylons won in the turn of the reveal:

| Reason | Reveals | Round (mean) | Distance (mean) | Cylons won that turn |
|---|---|---|---|---|
| reveal: # revealed against # hidden | 872 | 3.0 | 3.5 | 0 (0%) |
| reveal: exposed, # | 163 | 3.5 | 3.7 | 0 (0%) |
| reveal: a turn in the Brig | 119 | 4.1 | 3.9 | 0 (0%) |
| reveal: accused into the Brig | 118 | 3.8 | 3.4 | 0 (0%) |
| reveal: no way out of the Brig, # | 41 | 3.9 | 4.5 | 0 (0%) |
| executed | 13 | 2.0 | 2.1 | 0 (0%) |
| reveal: it wins now | 1 | 5.0 | 4.0 | 1 (100%) |
| reveal: nobody has revealed | 1 | 6.0 | 6.0 | 0 (0%) |

| Power | Reveals | Round (mean) | Distance (mean) | Cylons won that turn |
|---|---|---|---|---|
| CYLON_CAN_PLACE_CENTURION | 187 | 3.4 | 3.6 | 0 (0%) |
| CYLON_DECREASE_JUMP_TRACK | 175 | 3.3 | 3.8 | 0 (0%) |
| CYLON_DRAW_TREACHERY_CARDS | 197 | 3.6 | 3.8 | 0 (0%) |
| CYLON_SEND_TO_BRIG | 200 | 2.9 | 3.5 | 0 (0%) |
| CYLON_DAMAGE_GALACTICA | 190 | 2.8 | 3.0 | 1 (1%) |
| CYLON_REDUCE_MORALE | 189 | 3.5 | 3.5 | 0 (0%) |
| CYLON_SEND_TO_SICKBAY | 190 | 3.2 | 3.6 | 0 (0%) |

## Findings

The fuzzer's findings in these games; a NO_END where every human sits in the "Brig" is the valid stall (0 other stops).

| ID | Kind | Summary | Example |
|---|---|---|---|
| F-e700fd | NO_END | No ending after 300 rounds | `./gradlew :core:arena -Pplayers=3 -Pseed=114` |

## Fallbacks

None.

## Decisions

447971 bot answers, 1929 (0%) of them by the default policy. The 40 most frequent kinds (D a decision on that action, C a choice among those events):

| Kind | Answers | By policy |
|---|---|---|
| D PlayCardsIntoSkillCheckEvent | 73144 | cylon_leader skill check 2788<br>hidden_cylon skill check 4998<br>human skill check 54362<br>revealed_cylon skill check 10996<br> |
| D PlayCardsBeforeSkillCheckEvent | 60492 | cylon_leader motive 1<br>cylon_leader skill check 1131<br>hidden_cylon skill check 4998<br>human skill check 54362<br> |
| D ActionEvent | 39159 | cylon_leader intent 702<br>hidden_cylon intent 2074<br>human intent 32689<br>revealed_cylon intent 3694<br> |
| D DrawSkillCardsEvent | 38952 | cylon_leader cards 853<br>cylon_leader intent 1<br>cylon_leader motive 1<br>hidden_cylon cards 3303<br>hidden_cylon intent 2<br>human cards 31075<br>human intent 26<br>revealed_cylon cards 3691<br> |
| C ActionEvent/NoOpEvent | 38271 | cylon_leader accuse 9<br>cylon_leader motive 2<br>cylon_leader turn 699<br>hidden_cylon accuse 49<br>hidden_cylon reveal 2431<br>hidden_cylon turn 160<br>human accuse 2976<br>human turn 28254<br>revealed_cylon cylon turn 3691<br> |
| D PlayInterruptCardEvent | 24024 | cylon_leader interrupt 103<br>hidden_cylon interrupt 2439<br>human interrupt 21482<br> |
| C MoveEvent/NoOpEvent | 18438 | cylon_leader accuse 4<br>cylon_leader turn 383<br>hidden_cylon accuse 131<br>hidden_cylon turn 1511<br>human accuse 589<br>human turn 12129<br>revealed_cylon cylon turn 3691<br> |
| D MoveEvent | 16149 | cylon_leader intent 357<br>hidden_cylon intent 1810<br>human intent 11840<br>revealed_cylon intent 2142<br> |
| D DiscardSkillCardsEvent | 15316 | cylon_leader cards 109<br>hidden_cylon cards 823<br>human cards 12986<br>revealed_cylon cards 1398<br> |
| C ChooseCrisisSectionEvent | 11312 | cylon_leader crisis 128<br>hidden_cylon crisis 906<br>human crisis 9835<br>revealed_cylon crisis 443<br> |
| D ActivateViperEvent | 6582 | cylon_leader intent 20<br>hidden_cylon intent 66<br>human intent 6496<br> |
| C ActivateRaiderAreaEvent | 6293 | cylon_leader combat 288<br>hidden_cylon combat 208<br>human combat 3560<br>revealed_cylon combat 2237<br> |
| C ActivateViperEvent/NoOpEvent | 6264 | cylon_leader turn 20<br>hidden_cylon turn 69<br>human turn 6175<br> |
| C ResolveCrisisCardEvent/SecretDestinyEvent | 5827 | hidden_cylon ability 435<br>human ability 5392<br> |
| D PlaceCivilianShipEvent | 5687 | hidden_cylon combat 537<br>human combat 5150<br> |
| D SelectCharacterEvent | 5299 | human setup 5299<br> |
| C MoveEvent/MovementAbilityEvent/NoOpEvent | 4385 | cylon_leader accuse 1<br>cylon_leader turn 209<br>hidden_cylon accuse 42<br>hidden_cylon turn 518<br>human accuse 161<br>human turn 3454<br> |
| C ResolveSkillCheckAbilityEvent | 3715 | cylon_leader ability 127<br>cylon_leader motive 1<br>hidden_cylon ability 130<br>human ability 2904<br>revealed_cylon ability 553<br> |
| C MoveCivilianShipEvent/NoOpEvent | 3701 | cylon_leader combat 21<br>hidden_cylon combat 46<br>human combat 3634<br> |
| C GrantEvent | 3454 | hidden_cylon turn 135<br>human turn 3319<br> |
| C FastLearnerEvent/NoOpEvent | 3128 | hidden_cylon ability 308<br>human ability 2820<br> |
| C MovementAbilityEvent/NoOpEvent | 2988 | cylon_leader turn 18<br>hidden_cylon turn 92<br>human turn 2878<br> |
| C ChooseDestinationEvent | 2898 | hidden_cylon jump 256<br>human jump 2642<br> |
| C BlindDevotionEvent/NoOpEvent | 2882 | hidden_cylon ability 284<br>human ability 2598<br> |
| C ActionEvent/ActivateViperEvent/NoOpEvent | 2815 | cylon_leader turn 3<br>hidden_cylon reveal 7<br>human turn 2805<br> |
| C DamageGalacticaEvent/DamagePegasusEvent | 2778 | cylon_leader combat 90<br>cylon_leader motive 1<br>hidden_cylon combat 199<br>human combat 1841<br>revealed_cylon combat 647<br> |
| D Discard1MutinyCardEvent | 2509 | cylon_leader cards 88<br>cylon_leader intent 1<br>hidden_cylon cards 66<br>hidden_cylon intent 2<br>human cards 2344<br>human intent 8<br> |
| C PlaceCrisisCardsEvent | 2364 | hidden_cylon jump 81<br>human jump 2283<br> |
| D MovementAbilityEvent | 2335 | cylon_leader intent 22<br>hidden_cylon intent 148<br>human intent 2165<br> |
| C DestroyCivilianShipEvent | 1983 | cylon_leader combat 109<br>hidden_cylon combat 119<br>human combat 898<br>revealed_cylon combat 857<br> |
| C NoOpEvent/ReconEvent | 1900 | hidden_cylon ability 133<br>human ability 1767<br> |
| C DiscardSkillCardsEvent | 1722 | hidden_cylon cards 63<br>human cards 1659<br> |
| C MementoEvent/NoOpEvent | 1598 | hidden_cylon ability 130<br>human ability 1468<br> |
| D ExploitAWeaknessEvent | 1593 | cylon_leader ability 45<br>hidden_cylon ability 50<br>human ability 1277<br>revealed_cylon ability 221<br> |
| C ResolveCapricaCrisisCardEvent | 1519 | cylon_leader crisis 231<br>revealed_cylon crisis 1288<br> |
| D LaunchViperEvent | 1427 | cylon_leader turn 3<br>hidden_cylon intent 4<br>hidden_cylon turn 6<br>human intent 8<br>human turn 1406<br> |
| C MysteriousIntuitionEvent/NoOpEvent | 1377 | hidden_cylon ability 178<br>human ability 1199<br> |
| C CommandAuthorityEvent/NoOpEvent | 1266 | hidden_cylon ability 171<br>human ability 1095<br> |
| C GiveLoyaltyCardsEvent | 1201 | revealed_cylon target 1201<br> |
| C NoOpEvent/ReturnAssaultRaptorEvent | 1014 | cylon_leader jump 8<br>hidden_cylon jump 19<br>human jump 956<br>revealed_cylon jump 31<br> |

The kinds the default policy answered, with the share of the kind's answers it gave:

| Kind | By the default policy | Of the kind |
|---|---|---|
| C ChooseADifferentPathEvent/ChooseCrisisSectionEvent | 247 | 247 (100%) |
| C LoseResourceEvent/NoOpEvent | 219 | 219 (100%) |
| D TiebreakCardsBeforeSkillCheckEvent | 169 | 169 (100%) |
| C PlaceInSetupLocationEvent | 166 | 166 (100%) |
| C TreatmentGiveEvent | 117 | 117 (100%) |
| C OrganizedLocationEvent | 88 | 88 (100%) |
| C NoOpEvent/UseChiefOfStaffEvent | 68 | 68 (100%) |
| C LoseResourceEvent | 56 | 56 (98%) |
| C MoveFromBrigEvent/NoOpEvent | 54 | 54 (100%) |
| C NoOpEvent/UseProbationEvent | 54 | 54 (100%) |
| D SetTheAgendaChoiceEvent | 54 | 54 (100%) |
| C DrawSkillCardsEvent/NoOpEvent | 51 | 51 (100%) |
| D ChooseCrisisTargetEvent | 45 | 45 (20%) |
| C SkilledPoliticianChoiceEvent | 43 | 43 (100%) |
| C ChooseCharacterForBrigEvent/NoOpEvent | 37 | 37 (100%) |
| C DestroyCylonShipsEvent | 34 | 34 (100%) |
| C IntolerantEvent/SendToBrigEvent | 32 | 32 (100%) |
| C AbusePowerChoiceEvent | 27 | 27 (100%) |
| C Discard1MutinyCardEvent/NoOpEvent | 26 | 26 (100%) |
| D ReorderTopQuorumCardsEvent | 26 | 26 (100%) |
| C DiscardHeldQuorumCardEvent/EstablishDogsvilleEvent | 24 | 24 (100%) |
| C ArrestOrderEvent/DiscardHeldQuorumCardEvent | 23 | 23 (100%) |
| C DiscardHeldQuorumCardEvent/ExecutePrisonerEvent | 19 | 19 (100%) |
| C DiscardHeldQuorumCardEvent/PresidentialPardonEvent | 17 | 17 (100%) |
| C DiscardHeldQuorumCardEvent/ProbationEvent | 17 | 17 (100%) |
| C DiscardHeldQuorumCardEvent/FoodRationingEvent | 15 | 15 (100%) |
| C DrawQuorumCardEvent/NoOpEvent/QuorumCardEvent | 14 | 14 (100%) |
| C DiscardHeldQuorumCardEvent/InspirationalSpeechEvent | 13 | 13 (100%) |
| C DiscardHeldQuorumCardEvent/UnsavoryConnectionsEvent | 13 | 13 (100%) |
| C AcceptProphecyEvent/DiscardHeldQuorumCardEvent | 12 | 12 (100%) |
| C DiscardHeldQuorumCardEvent/EnactProductionQuotasEvent | 12 | 12 (100%) |
| C QuarantineChoiceEvent | 12 | 12 (100%) |
| D ChooseCharacterForBrigEvent | 12 | 12 (4%) |
| C ConsultTheOracleEvent/DiscardHeldQuorumCardEvent | 10 | 10 (100%) |
| C DiscardFromDestinyDeckEvent | 10 | 10 (100%) |
| C DiscardHeldQuorumCardEvent/ResourcesForGalacticaEvent | 10 | 10 (100%) |
| D GlimpseTheFaceOfGodPlaceEvent | 10 | 10 (100%) |
| C AssignMissionSpecialistEvent/DiscardHeldQuorumCardEvent | 9 | 9 (100%) |
| C AuthorizationOfBrutalForceEvent/DiscardHeldQuorumCardEvent | 9 | 9 (100%) |
| C NoOpEvent/UseArbitratorEvent | 9 | 9 (100%) |
| C AssignVicePresidentEvent/DiscardHeldQuorumCardEvent | 8 | 8 (100%) |
| C DiscardHeldQuorumCardEvent/EncourageMutinyEvent | 8 | 8 (100%) |
| C DiscardHeldQuorumCardEvent/ReleaseCylonMugshotsEvent | 7 | 7 (100%) |
| C DiscardFromDestinyDeckEvent/NoOpEvent | 6 | 6 (100%) |
| C DiscardHeldQuorumCardEvent/PresidentialOrderEvent | 5 | 5 (100%) |
| C DiscardHeldQuorumCardEvent/ResignationEvent | 5 | 5 (100%) |
| C AssignArbitratorEvent/DiscardHeldQuorumCardEvent | 3 | 3 (100%) |
| C CivilianSelfDefenseEvent/DiscardHeldQuorumCardEvent | 2 | 2 (100%) |
| C AssignChiefOfStaffEvent/DiscardHeldQuorumCardEvent | 1 | 1 (100%) |
| C DamageHumanFighterEvent | 1 | 1 (100%) |

## Time

| | Median | 99th percentile | Most |
|---|---|---|---|
| A bot's answer | 0.04 ms | 0.65 ms | 65.10 ms |
| Folding its log | 0.06 ms | 0.35 ms | 34.05 ms |

<!-- arena:end -->
