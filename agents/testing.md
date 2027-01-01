# Testing

JUnit 5 + Mockito. A test sets up game state, executes the event, and asserts the state changes and followups. Use
real game ops in processor tests, not mocks, since processors may read their own changes.

## Harnesses and doubles

- `TestHarness`: base class that builds a `Game` with fake components and exposes the boards, decks, ships, the
  `journal` and `recorder`, and an `ops` instance bound to them. Game op tests (`operation/`, e.g.
  `PlayerOpsDrawSkillCardTest`) extend it directly, and also assert the logged facts (`journal.facts()`). The game's
  randomness is the template's (`Game.builder().randomness(...)`), unseeded unless a test seeds it.
  `FactApplierTest` covers each fact.
- `EventTestHarness<E>`: base class for processor tests. Name the test `XxxEventProcessorTest` in the processor's
  package and the harness creates the processor by reflection. Use `execute(event)`, `assertFollowup(...)`,
  `assertInvalid(event)`, `assertSkillCheckTriggered(type)`. A test that asserts no followup is checked for
  `Followup.NONE`. Players start without a character: a location action test gives one and `moveTo`s the location
  first. A character can be set only once.
- `FakeDie`: `nextRoll(int)` controls the die. `holdsRoll()` says whether the roll set is still to come, and `seed(long)`
  makes the rolls after it repeat. A result event test calls `rolled(int)` first, which starts and rolls a
  `DieRoll` the way the window and `RollDieEvent` do.
- `FakeDeck<T>`: `nextCard(T...)` controls draws (the stacked cards count in `size()` as if on top already), `clear()`
  empties the draw pile.
- Engine tests use a seeded `Randomness`, not `FakeDeck`, because restore rebuilds the real decks.
- `FaqHarness` (package `faq`): base class for the official answers of the BoardGameGeek FAQ, a test class per section of
  it, each answer quoted over its test. The game idles between what a test runs (`run(events)`, `setUp(ops -> ...)`), the
  test answers as the players do (`submit`, `choose`, `passUntil`), the die shows the faces of `rolls(...)` and no
  others, and every pause is restored and compared.

## Test fixtures

`core` has test fixtures (`src/testFixtures`, plugin `java-test-fixtures`) for what `backend` tests use too, which
`ArchitectureTest` leaves out like the tests:

- the test-only events with their processors and `TestOps` (in the fixtures' `operation` package, because only the ops
  can record a fact);
- `GameSnapshot` (`engine/journal/`): a `Game` as comparable plain values; replay tests compare a live game with its
  replayed twin;
- `ScriptedScenario.play(journal)` records every kind of fact, which `GameReplayerTest` checks (one of its scopes has no
  event, so only `GameReplayer` rebuilds it, not `GameEngine.restore`);
- `ScriptedTurns`: `TurnLoopTest`'s seeded game as a list of inputs, each computed from the game when it's its turn, for
  tests that drive a game from outside (the codec, the sessions, the web socket). Starbuck lets each revealed Crisis
  Card resolve ("Secret Destiny") and Laura Roslin picks from her 2 ("Religious Visions"), so 5 cards are stacked;
- `TestEngines` (starts an engine with any first event) and the random playouts (`fuzz/`, below).

Test-only setup events: `ScriptEvent` (calls `ops.startGame()` and queues a script), `FailingEvent` (changes the game,
then throws: rollback), `AnytimeTestEvent` (spends its player's miracle token, runs ahead of decisions, choices and
secret inputs), `StackedStartGameEvent` (starts like `StartGameEvent` with simple Crisis Cards on top: only the section
to ask, no die rolls), `GiveSkillCardEvent`, `StackDestinyDeckEvent`, `StackCrisisCardEvent`, `SetUpGalacticaEvent`, `SetUpEarthEvent`, `SetUpNewCapricaEvent` (the set-aside New Caprica Crisis deck, which a
scripted game has no `StartGameEvent` to shuffle), `FillTraumaPoolEvent` (the pool's counts),
`PlaceRaiderEvent`, `StackDeckEvent` (also the Ally and Crossroads decks, which a scripted game never shuffles),
`DrawMotiveCardsEvent`, `ReachDestinationEvent` (a destination's distance without its effects). The registry finds test processors such as `ScriptEventProcessor` too, because
it scans the whole classpath. The sandbox events (`GiveQuorumCardToPresidentEvent`, `GiveMutinyCardToPlayerEvent`,
`GiveSuperCrisisCardToPlayerEvent`, `GiveLoyaltyCardToPlayerEvent`) deal cards in tests as well.

## Engine tests

Engine tests play through `submit` and `choose` and restore at every pause: `restore` has to give the same
`GameSnapshot` and statuses. A test script that plays to the end has to end the game, e.g. with a `CylonsWinEvent`.

| Test | What it plays |
|---|---|
| `GameEngineTest` | a script of real events started by `ScriptEvent`; rollback (`FailingEvent`), anytime input (`AnytimeTestEvent`), a set of decisions (`SecretTestEvent`, whose card is the miracle token; `QueuingSecretTestEvent`, an answer that queues something), undo (past the bots' inputs to a person's), the reveal of whom a secret pause waits for, added time and the undo that keeps it |
| `AutoPassTest` | the offers on real windows and choices ("Strategic Planning" before a roll, one on "Launch Scout" with its toggle of its own, "Recon", "Meticulous" without its token, an input the use queued); each roll's context (`rollContext`, "Basestar Bridge"'s two rolls in one); the engine passing a decision, a set's player and a choice, "Pass once" used up, a change of the toggles at a pause, undo past a pass and past a pause the toggles pass, a rollback that gives the toggles back; the catalog against the windows' cards, no "Pass" of the cards into a check, the recommended toggles |
| `TurnLoopTest` | a seeded game through several full turns (`StackedStartGameEvent`), inputs relative to the first player the seed picks |
| `LocationSkillCheckTest` | the "Admiral's Quarters", "Brig" and "Airlock" checks from the action to `EndSkillCheckEvent`; cards dealt (`GiveSkillCardEvent`, `StackDestinyDeckEvent`), each check asserts its total strength; the secret cards before a check, asked at once, with only answers taken and the same check for any order of the answers, the cards passed by a seat's toggles, their ties settled by the tiebreak policy "Keep first" (each conflict on its own, between copies of one card only, the current player's policy only, set at the pause), a "Pass once" of the cards into the check that passes a seat once and one left unused that ends with the check, the cards chosen ahead (put in as the engine reaches the player, shown only to him, judged as his answer, dropping and dropped by a "Pass once", taken back, dropped by an undo), the window of "Change of Plans", two "Political Prowess" cards at once |
| `CrisisStepTest` | the Crisis step to the end of Activate Cylon Ships: a card's check or alternate instruction, "Fulfiller of Prophecy", "Secret Destiny" |
| `CrisisAbilitiesTest`, `SkillCheckAbilitiesTest` | the abilities that act on Crisis Cards, and in a skill check (from the location action to the end of the check) |
| `CharacterTriggersTest`, `CharacterPenaltiesTest` | triggers that answer something ("Memento", "For Love", "Necessary Steps", "Adaptable", "Manipulative"); penalties, bans and costs |
| `CrisisCardResolutionTest`, `SuperCrisisCardResolutionTest` | every section (and result) of every card through the real processors with a minimal engine, so none ends in an event without a processor |
| `EffectTableTest` (`EffectTableGenerator`) | every outcome of every card and of every die roll by what rolls it through the real processors on a mid-game game, diffed into `bot/effects.txt`, which it holds in step with the cards ([bots.md](bots.md#evaluation)) |
| `InterruptWindowTest` | the secret status, a pass, two holders asked at once and a tiebreak, the tiebreak policy "Keep first" (the closest other player's card, his own last, each conflict on its own, the current player's policy only, set at the pause), the same game for either order of their answers, an "Evasive Maneuvers" reroll, "Evasive Maneuvers" and "Calculations" one after the other, a game without the option "Wait for interrupt cards" (a card closes the window, and the engine takes the others' pass, a pass doesn't) |
| `RollAbilitiesTest` | a reroll, one question for a card or an ability, the ability while another holder is asked, the toggles that pass the one question for either, "Longshot", "FTL Operator" on a scripted "FTL Control" roll, "Hotshot" in a real Action step, and with the "Best of the Best" Kat plays on another player's attack, "Longshot" and "Hotshot" instead of a reroll, and what the window that opens again asks: with the option "Wait for interrupt cards" an ability after a card, and without it an ability after another player's card or his own, nothing after a pass, the first of two rerolls, and "Longshot" with "Strategic Planning" in either order |
| `SkillCardActionsTest` | Skill Cards for their "Action:" and "Movement:", a script starting at the step that offers them |
| `QuorumCardActionsTest`, `MutinyCardActionsTest` | Quorum and Mutiny Card plays |
| `faq/` (`FaqHarness`) | the answers of the BoardGameGeek FAQ (`assets/Rules/`), one test class per section and each test under the answer it quotes. `UnofficialAnswersTest` plays the ones without a designer behind them, by extension or by consensus. `SkillCheckSequenceTest` plays the FAQ's sequence of a crisis and its skill check, step by step |
| `CharacterActionsTest` | "Action:" abilities ("Organized"'s three locations, with "Dutiful" inside it, "Skilled Politician", "Abuse Power") |
| `CharacterMovementTest` | "Movement:" abilities and the ones that act on moving or at the end of a step, in 4-player games (a Cylon Leader needs more than 3) |
| `SuperCrisisCardTest` | a revealed Cylon plays Super Crisis Cards at "Caprica" |
| `TitleCardActionsTest` | the nuke, the CAG's two actions |
| `EngineRoomTest` | the "Engine Room" from the action through the Crisis step, where the card drawn takes its icon, to the Prepare for Jump step |
| `CylonRevealTest` | a power, the discards before it, a reveal on another player's turn, the execution's choice |
| `CylonLeaderTest`, `FinalFiveTest`, `PegasusDestructionTest`, `SevenPlayerSetupTest` | the return to the "Resurrection Ship", the Final Five, Pegasus' destruction, a 7 player start with its Cylon Leader |
| `MotiveCardRevealTest` | a Motive Card revealed through `submit` while another player decides and while he chooses |
| `PersonalGoalTest` | "Self Destruction" with the new Loyalty Card, "Selfish" with its discards |
| `CharacterSetupTest` | a seeded start with Tom Zarek (alt.) and Samuel T. Anders: the Mutiny Card "Disreputable" starts with, the Receive Skills step "Starts on the Bench" skips |
| `JumpAndKobolTest` | four jumps and the Kobol end game: the Sleeper Agent phase, a human win, a Personal Goal that turns it into a Cylon win |
| `GameOptionsTest` | seeded starts with options, restored at every pause: the resources above and below the rulebook's, the players' bans before they choose, all at once in any order, as many each as the option says or the host's leave, the same one of everyone, and that nobody else learns of one before the reveal, the host who starts as a Cylon at every player count and that no viewer is told of it, and the starts refused; a game without options journals nothing of them. What an option changes later is in its processor's test |
| `EarthSetupTest` | the objective as a start parameter: an Earth game journals `EARTH` and starts with the Mission deck shuffled, a Kobol game has none |
| `IonianSetupTest` | an Ionian Nebula game journals `IONIAN_NEBULA`, fills the trauma pool, puts a token on "Sickbay" and the "Brig", shuffles the six basestar damage tokens, and each player starts with 3 tokens and no disaster; a Kobol game has no trauma and the four tokens |
| `DamageBasestarEventProcessorTest` | beside the core tokens, the Ionian Nebula's two (it holds the plan's `IonianBasestarDamageTest`, as a processor test is named after its processor): "Collateral Damage"'s pick of 0 to 3 raiders, "Damage to Personnel"'s draws by the Cylon players, both before a third damage destroys the basestar |
| `TraumaTest` | trauma draws and who sees them, an empty pool, a disaster for a human (executed, his tokens discarded, the new character's 3) and for a Cylon (2 more), the token of "Sickbay" taken and replaced at the turn start, a disaster on the "Brig" executing before the draw |
| `AllyTest` | the first three allies with pool tokens (none in a Kobol game), an encounter's benevolent, antagonistic and disaster tokens, a pick among several allies, no encounter outside the Movement step, a damaged location's ally replaced, a revealed Cylon replacing one with her token, a new character's ally replaced after her trauma and an executed one's skipped |
| `AllyCardsTest` | both results of each of the 35 Ally Cards as `AllyCardFollowups` builds them, with and without what the state-dependent ones need (`event/ally/`, beside the processor tests of the new effects and of `ReplaceAllyEvent`'s ties) |
| `CrossroadsPhaseTest` | the Crossroads phase's triggers (a jump to 8, "Legendary Discovery"), the battle in place of the Reset step, the secret token picks per viewer, a pick of the result without a token, the reveals clockwise with an execution among them, the raiders' order picked by the player whose card resolves, a result's move on the jump track kept, "Lion's Head Nebula" after the phase, Dee executed by her own card with her turn ended after the phase |
| `NewCapricaPhaseTest` | the New Caprica phase's triggers (a jump to 7, "Legendary Discovery"), once per game, its setup's reset in place of the Reset step, "Lion's Head Nebula" after the setup, the moves while Galactica is away (only New Caprica's locations, the hazardous two closed, no discard, for a human and a Cylon Leader), the stacks per viewer, the sandbox's moves between the stacks; `NewCapricaPhaseEventProcessorTest` holds each setup step |
| `GalacticaAwayTest` | what rule 14.4 ignores while Galactica is away, each effect and offer tried with Galactica in place first, where it does something: the Cylon ships, the Pursuit track, the centurions, ships placed, moved, damaged or destroyed in space, the battlestars' damage and repair, the withdrawn cards, abilities, titles and locations, also sent by a client; the rest of a larger effect, the vipers in the "Reserves" and the risked raptors stay (`event/newcaprica/`) |
| `DetentionTest`, `MedicalCenterTest`, `CylonExecutionTest`, `NewCapricaAbilitiesTest` | what New Caprica's two hazardous locations take over from the "Brig", "Sickbay" and the "Resurrection Ship" and what they don't, the Quorum Cards and the President's roll, the execution of a Cylon player and the characters chosen after one, and the abilities the FAQ rules on; each also with Galactica in place where the difference shows. They run their events one by one through `NewCapricaHarness`, whose `play` also runs what they queue |
| `NewCapricaDetentionTest` | the same through a whole engine: the President's roll on both sides of 3, the second Mutiny Card, the characters chosen after an execution; it, `NewCapricaActionsTest` and `NewCapricaPhaseTest` share `NewCapricaEngineHarness` |
| `OccupationForcesTest`, `CivilianStacksTest`, `NewCapricaLocationsTest` | the occupation forces (an activation, the empty board, the limit, the attack with its reroll and the detention of a human), the stacks (prepared, evacuated, destroyed, the Cylon's look and who learns of it) and the six locations' actions (each side's, an Infiltrating Leader's, "Resolute"'s, "Breeder's Canyon"'s card in a Cylon's turn), through `NewCapricaHarness`; its `orbit()` puts Galactica back in orbit through its fact, without the return's battle |
| `GalacticaReturnTest`, `LeaveNewCapricaTest` | Galactica's return at "Auto Jump" with its battle, the jump track, "FTL Control" and the jump icon unused in orbit, the evacuation icon, the Pursuit track without civilian ships, the sandbox's return; the Admiral's order (from "Detention" too, not before the return), the stacks lost top first, the humans on New Caprica executed clockwise without new characters, the Cylons left behind, the win with them, the resources and Motive Cards after the losses, through `NewCapricaHarness` |
| `NewCapricaEndTest` | the same through a whole engine: "Auto Jump" bringing Galactica back without a jump, the moves to Galactica and the Cylon locations for a card, the order through the Action step to the game's end |
| `NewCapricaCrisisCardsTest` | the 30 New Caprica Crisis Cards: their checks and icons as the scans print them, each section and result that targets, chooses or depends on where the current player and Galactica are, "Resistance Bombings"' options, and the occupation forces icon in the Activate Cylon Ships step, through `NewCapricaHarness` |
| `NewCapricaCrisisDeckTest` | the New Caprica Crisis deck set aside at the start, made the Crisis deck by the phase (the old piles and a card of theirs in play leave the game), its reshuffle, "Gas Cloud" at the phase's jump and before it, and the decks in the projection per objective |
| `NewCapricaActionsTest` | the same through a whole engine: the attack rerolled by "Maximum Firepower" with no auto-pass offered, the detention's three outcomes, "Breeder's Canyon"'s Crisis Card in a Cylon's turn, the "Shipyard"'s look hidden from the others in the projection and the log |
| `CrossroadsCardsTest` | both results of each of the 7 Crossroads Cards as `CrossroadsCardFollowups` builds them |
| `CrossroadsInterruptsTheTurnTest` | the phase as nobody's turn: the deciding player, "ECO Officer", "Memento" off and "Escort" on, "Preventative Policy" and "Negotiation" waiting for the turn, "For Love" off |
| `TrialTest` | the Trial's steps, the most tokens eliminated with the current player's turn passing on, the President's pick among tied humans, tied Cylons, a mixed tie, an unrevealed Cylon judged as a human, the Leaders' sides, nobody without tokens, no human left, the decision a setup began the phase ahead of skipped |
| `EliminationTest` | an eliminated player left out of the views, the turn, the deal and the titles' succession; his seat kept and marked, with his last character; his queued events and decisions skipped |
| `IonianEndGameTest` | the Ionian Nebula's jump after 8 distance (and the phase) is the end game; an eliminated player is not among the winners |
| `DemetriusTest` | Demetrius in play only under Earth, the move there with a discard, a failed "Bridge" mission (no Crisis Card that turn, nobody plays before the check) and a passed distance one counting at once, "Tactical Plot", "Captain's Cabin" |
| `MissionTest` | the jump's step 3 for a failed distance mission (shuffled back), a failed one without distance (discarded) and a passed distance one (reached) |
| `EarthEndGameTest` | 8 distance doesn't end an Earth game; a passed "The Search for Home" makes the same four jumps reach 10, and the fifth is the end game |
| `RebelBasestarTest` | the Rebel Basestar out of play, then placed: its projection, a move there on either side with the discard, a second placement that turns the marker under a human aboard, "Hybrid Tank" with the token while "The Farm" is in play, "Datastream" from the draw and discard piles |
| `HubDestroyedTest` | the overlay's flip (whoever is on the "Resurrection Ship" goes to "Hub Destroyed"), a reveal and a return after it, the Receive Skills step and the action there, "Heretic", an Infiltrating Athena with "Resolute" |
| `InterimProjectionTest` | the games between the lines of an update: each is the game replayed to there, over seeded games of the three objectives, ships for two areas come apart, a ship is gone before what it costs, a secret entry makes none for the others |

The bots' talk ([bots.md](bots.md#talk)):

| Test | What it covers |
|---|---|
| `LineTextTest` | every line of every card, location and character read back as itself, the lenient forms, a question by its usual words and whom it is put to, and what isn't a line (a statement with a question mark, a negation, a quotation, a name two characters have) |
| `CueTest`, `TalkRoundTest` | what there is to talk about at a pause, none in an interrupt window; who speaks when, one round of reactions, no word where the opener says nothing, a round held again when the game moved on |
| `BotMemoryTest` | a line heard where it was said, a memory folded at once and step by step, a seat that changes hands, the orders, looks and claims |
| `AnswerTalkTest` | what the bots answer a person: by name always, to everyone only with something to say, a hidden Cylon's answers, a promised card played |
| `CheckTalkTest`, `OrderTalkTest`, `LoyaltyTalkTest` | the bots of a set-up game talk and then do what they said, or don't (`TalkTable`): a promise kept or replaced, the cards named as they go in, truly or not, a solo with another's card, keeping out and stepping in, the Reckless card that stays, a check not worth the cards, an order used as promised, or refused to a person, a card asked for before the check, the trick, "Strategic Planning" on a roll, an accusation and a denial |
| `SuspicionTest` | what a word is worth: a missing card, one named that isn't there, a broken solo, cards nobody asked for, an order misused, a claim against the deals of the Loyalty deck |

One-event-per-card checks: `SkillCardEventsTest`, `QuorumCardEventsTest`, `MutinyCardEventsTest`,
`CharacterActionEventsTest`, `CharacterMovementEventsTest`.

## Random playouts

`fuzz/` in the test fixtures; run with `./gradlew :core:fuzz` (`-Pgames`, `-Pplayers`, `-Pseed`, ...).

- `Playout` plays a seeded game until it ends, a finding stops it or it runs past a cap, and restores it on the way (the
  twins have to stay equal). A run's games (`FuzzRun.play`, `Options.smart()`) try every answer of every pause, then a
  bot answers (`ArenaSeat.bots`, "Steady" at every seat), so the game takes a player's path to a real ending: about as
  many human wins as the arena's.
- `Explorer` gives every answer to a copy of the game each (the journal restored with the seed, so the game itself never
  moves and nothing is undone): every event, every option with every answer of the decision it asks, every Motive Card a
  Cylon Leader could reveal, and every filling of a pick up to `-Pfillings` (32; `all` for no cap). Over the cap
  `Fillings` takes a sample, its sizes by turns, and the report counts those pauses. A crash there, a pause after it
  without an answer (`NO_ANSWER`, `DEAD_OPTION`) and an ending without a reason are findings, which name what was
  `tried on a copy` and stop no game: only the pause the game stands at does. A decision tried with its option isn't
  tried again once a bot takes the option. The events that ran on a copy count as run in the report. An answer takes
  about a millisecond, a game about 6,000 of them: 200 games in some 3 minutes on 7 threads. `-Pfillings=all` takes
  about four times as long: a single pause can have tens of thousands of ways.
- The other games answer at random (`Playout.play(players, seed)`, `Options.defaults()`, `fillings` 0): the arena's
  `random` side, the tests and a `-Pdigests` run.
- `-Pobjective=EARTH` plays Earth games (`Options.withObjective`), `-Pobjective=IONIAN_NEBULA` the Ionian Nebula's,
  `-Pobjective=NEW_CAPRICA` New Caprica's, `-Pobjective=all` the four by turns (Kobol, Earth, the Ionian Nebula, New
  Caprica from seed 1; `FuzzRun.objective`, which the arena shares), so a seed always plays the same objective. An
  Earth, Ionian or New Caprica game's repro command, trace (`...-earth.txt`, `...-ionian_nebula.txt`,
  `...-new_caprica.txt`) and digest line name the objective; a Kobol game's are as before there were others. The
  endings add the Ionian Nebula's final jump for each side and "No human left after the Trial", which the watch list
  asks for only in a run with Ionian games, and New Caprica's order to leave for each side (`NEW_CAPRICA_HUMANS`, and
  `NEW_CAPRICA_CYLONS` when what stays behind or a Personal Goal empties a resource). A New Caprica game that never
  reaches the order ends as any other, by a resource or Galactica (`EndingsTest`, `FuzzRunTest`).
- A game's options are drawn from its seed and player count (`MixedOptions`), so a run plays them in every combination;
  `-Poptions=default` plays the lobby's defaults, and a repro command says so. The arena plays the defaults, or with
  `-Poptions=practice` those recommended for a practice game.
- `-PautoPass` gives every seat random auto-pass toggles at the start and changes a random seat's at 1 in 40 pauses
  (`changePassModes`), from a `Random` of their own, so a run without them plays as before. The twins get the seats'
  toggles, as the backend gives them to a restored game. A game with them ends later: more of them reach the round cap
  with a human in and out of the "Brig" (at a cap of 300 every 3-player Earth game of seeds 1-200 ended).
- `AnswerFinder` answers a random game from the game's `LegalAnswers` ([Legal answers](engine.md#legal-answers)): a random class among
  them, then a random answer of it, a shape filled at random and judged again (its example when no filling fits). Empty
  answers are a `NO_ANSWER`, or a `DEAD_OPTION` for a choice (it looks ahead at the decision an option leads to).
- At 1 in 20 decisions a `Probe` first submits a hostile candidate (`Candidates.hostile`, from the wide domains of
  `Domains.wide`: any card of the decks, players 0 to n + 1, unknown ship ids, nulls), which the engine has to reject
  leaving the game as it was (`Twins`), or take, and then the answers have to cover it. The `Explorer` probes a copy, so
  the bots' game goes on without it. At 1 in 10 answers `Mutations`
  sets one component to each of its wide values: an input the game takes that the answers don't cover is a
  `HINT_MISSING`.
- A `Finding` (`CRASH`, `INPUT_CRASH`, `NO_ANSWER`, `DEAD_OPTION`, `HINT_MISSING`, `RESTORE`, `NO_END`, `BAD_ENDING`,
  `REJECTED_BUT_CHANGED`, `UNNAMED_ROLL`: a die roll whose `RollFor` names neither what rolls it nor an attack, by the
  event that queued it, `FUZZER`) has an ID from a signature without line numbers, and its `Pause` (where, the pending
  input, the inputs before it, and with `Options.withRepro` the `Repro`: the journal there and the input that failed).
  `Endings.classify` reads the rule's ending from the final state.
- `-Pdigests` writes each game's digest (the SHA-256 of its facts, which hold no unordered sets) to
  `core/build/fuzz/digests.txt`, so a change that must leave the games alone is compared with a run from before it.
  Such a run plays random legal answers and tries none, without probes and mutations: a bot plays otherwise with every
  change to it, and the candidates of a probe come from every event class and constant, so a new one would move the
  random draws although no game changed. `-Pseed` prints the game's digest.
  Nothing a processor or the legal answers iterate may be a `HashMap` or `HashSet` keyed by an enum or a class: their
  order follows identity hashes, which any new class shifts, so the digests move without a rule change (group with
  `LinkedHashMap::new`, or use an `EnumMap`).
- `FuzzRun` plays the seeds on a thread pool and `FuzzReport` rewrites the block of `fuzzer-report.md` between its
  markers (statuses from the hand-written "Fixes" and "Questions"), with a trace per finding in `core/build/fuzz`. A
  finding becomes a regression journal ([Backend](backend.md), "Regression journals").
- `AnswerFinderTest`, `CandidatesTest`, `EndingsTest`, `ExplorerTest`, `FillingsTest`, `PlayoutTest` (trying the answers
  leaves the bots' game as it is without), `ProbeTest` and `FuzzReportTest` cover it without failing on what the engine
  does wrong.
- `Playout` takes an `Answerer` per seat (`play(players, seed, options, answerers, atEnd)`): a seat whose answerer
  answers plays its answer, the others the fuzzer's; without answerers it plays as before, draw for draw. The arena
  ([bots.md](bots.md#arena)) plays its bots through it, and the fuzzer the same seats, which don't talk.
- `AnswerFinder` plays whole games outside the fuzzer too: `GameReportTest` (seeded games to their end, for the report)
  and the backend's `SessionExitTest`, milestone D's exit: a seeded four-player game through `GameSessions`, restored
  from the rows every 40 inputs, its second seat voted over to an observer mid-game, to the ending with the right
  winner, report, seat history and each holder's history of games (`PlayerHistory`).
