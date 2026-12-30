# Code map

`core`'s packages, under `xyz.zlatanov.frakkintoasters`. Each links to the topic file that explains it.

- root: `EventProcessor` (base class of all processors), the attacks and the viper activation.
- `event/`: event records and their processors, grouped by area: `action`, `board`, `character`, `crisis`, `deck`,
  `endgame`, `interrupt`, `jump`, `location/{galactica,pegasus,colonialone,cylon,rebelbasestar,demetrius,newcaprica}`,
  `loyalty`, `officials`, `player`, `sandbox`, `ship`, `skillcheck`, `skillcheck/ability`, `skillcheck/result`, `turn`.
  Also `placeholder/` (`PlayerDecisionEvent`) and `constraint/` (`EventConstraint`, `ConstrainedEvent`). See
  [events.md](events.md).
  - `location/`: `LocationActionProcessor`, the base of the location action processors. `location/rebelbasestar/`
    holds the Rebel Basestar's actions, `RebelBasestarCost` (a miracle token or a Super Crisis Card for each) and
    `PlaceRebelBasestarEvent`; `location/demetrius/` Demetrius' ("Bridge", "Tactical Plot", "Captain's Cabin");
    `location/newcaprica/` the New Caprica board's "Human Actions" and "Cylon Actions", with `ActionSide`, who takes
    which ([new-caprica.md](new-caprica.md#the-boards-actions)).
  - `mission/`: a Mission Card's life on "Active Mission": `MissionResolvedEvent`, `TurnMissionFaceDownEvent` and
    `RemoveMissionCardEvent` (the jump's step 3).
  - `trauma/`: the Ionian Nebula's trauma tokens: the draws (`DrawTraumaEvent`, `DrawStartingTraumaEvent`), a
    disaster (`TraumaDisasterEvent`), the discards, the token on "Sickbay" and the "Brig" ([ionian-nebula.md](ionian-nebula.md)).
  - `ally/`: the Ionian Nebula's allies: the encounter (`EncounterAllyEvent`), the draws and replacements
    (`DrawAllyEvent`, `ReplaceAllyEvent`, `RemoveAlliesEvent`), the setup's deal, `AllyCardFollowups` with the
    70 results and the events only they need ([ionian-nebula.md](ionian-nebula.md#allies)).
  - `crossroads/`: the Ionian Nebula's Crossroads phase: the battle, the deal, the token picks, the reveals with
    `CrossroadsCardFollowups` and the events only its results need, the Trial (`TrialEvent`) and the elimination
    (`EliminatePlayerEvent`); `CrossroadsSides` ([ionian-nebula.md](ionian-nebula.md#the-crossroads-phase)).
  - `newcaprica/`: New Caprica's phase, its setup (`NewCapricaPhaseEvent`), the President's roll for a Quorum Card,
    the occupation forces and the stacks' events, the attack on the occupation forces and the detention of a human,
    the moves out of "Detention" and up to Galactica, the events of the New Caprica Crisis Cards, Galactica's return
    (`GalacticaReturnsEvent`) with the evacuation icon (`OfferEvacuationEvent`), and its leaving
    (`LeaveNewCapricaEvent`) ([new-caprica.md](new-caprica.md#occupation-forces-and-the-stacks)).
  - `action/`: `Actions` (what a player can do now), the Skill, Quorum and Mutiny Card plays, the character actions and
    movements, the grants; an event per Skill Card "Action:"/"Movement:" (`action/skillcard/`), per Quorum Card
    (`action/quorum/`), per Mutiny Card (`action/mutiny/`), per sheet "Action:"/"Movement:" (`action/character/`), and
    the Title Card actions (`action/title/`). See [actions.md](actions.md) and
    [quorum-and-mutiny-cards.md](quorum-and-mutiny-cards.md).
  - `character/`: `CharacterAbilities`, the bans, costs and penalties, the other ability events
    ([character-abilities.md](character-abilities.md)).
  - `loyalty/`: the Cylon reveal, the Final Five, Personal Goals, Motive Cards
    ([cylons-and-loyalty.md](cylons-and-loyalty.md)).
- `operation/`: the game ops, the only code that decides what changes. `GameOps` (entry point) hands out `PlayerOps`,
  `ShipOps`, `GalacticaOps`, `PegasusOps`, `CylonFleetOps`, `SkillCheckOps`, `LoyaltyDeckOps`, `TitleOps`,
  `InterruptOps`, `MissionOps`, `TraumaOps`, `AllyOps`, `CrossroadsOps`, `NewCapricaOps`. They extend `AbstractOps` (holds the `Game` and a `FactRecorder`; offers `record`, `draw`,
  `shuffle`). Ops record facts, they never write to components ([journal.md](journal.md)).
- `engine/`: `GameEngine`, `Agenda` (stack of pending followups), `AgendaReplayer`, `ProcessorRegistry` (event class
  to processor) and `EventCatalog` (every event type), both scanned once by `ClasspathScanner`; `PendingInput`,
  `EngineStatus`, `ScopeActor` ([engine.md](engine.md)).
- `engine/answer/`: `LegalAnswers`, `ShapedAnswer`, `Pick`, and the search: `AnswerClasses`, `Domains`, `Shapes`,
  `AnswerSearch` ([engine.md](engine.md#legal-answers)).
- `engine/journal/`: `Journal`, `JournalEntry`, `FactRecorder`, `FactApplier`, `ShipZones`, `GameReplayer`, and `fact/`
  with the `Fact` records ([journal.md](journal.md)).
- `projection/`: what a `Viewer` may see, as plain records the backend turns into JSON, and what a finished game counts
  (`GameReport`, `GameTally`, `Feat`; [projections.md](projections.md)). In `core` only `bot/` reads it.
- `bot/`: the bots, which play a seat from what its player sees: `Bot`, `BotMemory`, `Situation`, `BotPreset`, the
  policies in `bot/policy/`, the estimates they score with in `bot/eval/` (`EffectTable`, `PositionValue`,
  `CheckOdds`, `Suspicion`, `CardWorth`, `Dice`), and what they say in the chat in `bot/talk/` (`Line`, `LineText`,
  `Cue`, `TalkRound`; [bots.md](bots.md)).
- `state/`: the game state model. `Game` (top level), `Turn` (see [turn-loop.md](turn-loop.md)), `Player` (`turns()` counts his own turns),
  `Team` (the winner in `GameView.outcome()`), `Die` (d8), `DieRoll`, `Randomness`, `RemovedComponents`, `PlayerPile`,
  the `@Mutates` marker.
  - `state/interrupt/`: `InterruptWindow` (sealed records, the cards each takes), `PlayedInterruptCard`.
  - `state/view/`: read-only view interfaces (`GameView`, `TurnView`, `DieRollView`, `PlayerView`, `BoardsHolderView`,
    `BattlestarBoardView` (damaged locations), `DecksHolderView` (Skill Cards and civilian ships left), `SkillCheckView`, ...) implemented by the state classes. Processors read
    state only through these.
  - `state/board/`: `Board` (tracks characters by location) -> `BattlestarBoard` (damage) ->
    `GalacticaBoard`/`PegasusBoard`; `CylonFleetBoard`, `SpaceLocationsBoard`, `RebelBasestarBoard` (its `Allegiance`
    marker, `null` until it is in play), `DemetriusBoard`, `NewCapricaBoard` (its `NewCapricaStep`, `null` until the
    phase, and the Locked and Prepared Civilian Ships), `BoardsHolder` (all boards). The `Location` enum has the 48
    board spaces in scope, Colonial One as in Daybreak; `HUB_DESTROYED` is the Cylon Locations overlay's other side,
    `HYBRID_TANK`, `DATASTREAM` and `RAIDER_BAY` the Rebel Basestar's, `BRIDGE`, `TACTICAL_PLOT` and `CAPTAINS_CABIN`
    Demetrius', the last six New Caprica's. Each lies in a `LocationsArea` of its own, and `isCylonLocation()` asks the area, not the declaration
    order (the codec writes enums by name, so a new constant shifts no journal). `GameView.inPlay(location)` says which
    are on the table.
  - `state/ship/`: `Ship` with `Viper`, `ViperMarkVII`, `Raptor`, `AssaultRaptor`, `Basestar`, `Raider`,
    `HeavyRaider`, `Centurion`, `CivilianShip`. `CylonShips` manages the Cylon ship supply. Ships have unique int ids.
  - `state/GameOptions` and `ResourceModifiers`: what the host changes of the rules, and `state/character/CharacterPool`,
    the characters the bans leave ([turn-loop.md](turn-loop.md#game-options)).
  - `state/deck/`: generic `Deck<T>` (draw/discard/shuffle); `DecksHolder` holds all decks and routes discards.
  - `state/skill/`: `SkillCard`, `SkillCardType`, `SkillCardColor` (6 colors), `SkillCheck` (the active check and its
    piles), `SkillCheckType`, `PlayedCard`.
  - `state/card/`: `LoyaltyCard`, `LoyaltyDeckComposition` (the Loyalty deck's cards for a player count, and the characters with an extra card), `QuorumCard`, `MutinyCard`, `ObjectiveCard` (with its distances, the Ionian Nebula's Crossroads distance among them), `MissionCard`
    (its check and distance), `MissionOutcome`, `DestinationCard`, `MotiveCard`, `QuorumCardInPlay`. `state/Missions`
    holds the Mission Cards out of their deck (`MissionsView`).
  - `state/trauma/`: `TraumaToken` (its count in the box) and `Trauma`, the pool as counts and the tokens on locations
    (`TraumaView`); a player's tokens are `Player.trauma`.
  - `state/ally/`: `AllyCard` (its location and characters), `Allies` with its `AllyInPlay` (`AlliesView`), and
    why one is skipped or removed (`AllySkip`, `AllyRemoval`).
  - `state/crossroads/`: `CrossroadsCard`, `CrossroadsStep` and `Crossroads` (`CrossroadsView`), the phase's record.
  - `state/crisis/`: `CrisisCard` (with its printed `CrisisChooser` and `CylonActivation`), `SuperCrisisCard`.
  - `state/damage/`: `GalacticaDamage`, `PegasusDamage`, `BasestarDamage`.
  - `state/track/`: `BoardingParty`, `JumpPreparation`, `Pursuit`.
  - `state/character/`: `Character` (33 characters), `CharacterType`, `CharacterAbility` (the 99 abilities, with
    character, `AbilityKind` and miracle tokens).
  - `state/util/`: `AllCardsProvider` (the full decks in canonical order; the Skill decks follow the strengths of
    Appendix A2.3.8, `AllCardsProviderTest`).
  - `state/exception/`: `InvalidActionException` (an event failed validation) and `FrakCallTheAdmiralException`
    (should never happen: a programming error).
