# Engine and legal answers

## Engine

`GameEngine` runs a game. `submit(player, event)` answers the pending `PlayerDecisionEvent` with a concrete event, and
`choose(player, option)` picks an option of the pending `OneOf`. Both run the game forward until a player has to act
again, so `status(player)` is always `Waiting(PendingInput)` or `Finished(winner)`. It holds no game rules: processors
decide.
`GameEngine.start(playerCount, randomness)` begins a game with `StartGameEvent` (see [Turn Loop](turn-loop.md)). A package-private
constructor takes any first event, and `GameEngineTest` uses the test-only `ScriptEvent` for it.

- `Agenda` is a stack of `(followup, parentScope)` frames, so followups run depth first. Pushing flattens a followup:
  `None` adds nothing and `AllOf` pushes its children in reverse, so every frame is a `Single` or a `OneOf`.
- The run loop takes the event on top, gets a new processor from `ProcessorRegistry`, `prepare`s it, opens its scope,
  runs it, puts the results of `WinChecks` and `AbilityTriggers` ("Memento") before the followup, closes the scope with
  them all and pushes them. It stops at a
  `PlayerDecisionEvent`, a `SimultaneousDecisionsEvent` or a `OneOf`, and clears the agenda once the game has an
  outcome. Only that empties the agenda: running out of events before the game ends throws
  `FrakCallTheAdmiralException`.
- A set of decisions (`SimultaneousDecisionsEvent`, built with `FollowupUtils.simultaneous`, which gives the decisions
  in their order when they ask one player) asks its players at once: each answers his own decisions in their order,
  the players in any order. `Agenda.answer(player)` takes the answered decision out of the frame, which leaves once
  empty. Its decisions are all `SecretEvent`s or all open (`requireOneSecrecy`, `PendingInput.secret()`): cards in an
  interrupt window or before a check, Crossroads tokens and the players' bans are secret; draws and discards (`PickDrawEvent`,
  `PickDiscardEvent`) are open. An answer queues nothing (its followup, win
  checks and triggers included, has to be `NONE`): the others answer whether they saw it or not, so it may change only what is
  its own player's, and what the answers settle between them waits for the event after the set. The one exception is
  the first card or ability played in an interrupt window of a game that doesn't wait for them, which leaves only passes
  ([interrupts.md](interrupts.md)). `pendingInput()` is
  `AwaitingDecisions` (the decisions left), `pendingInput(player)` and `PendingInput.asks(player)` what one player
  answers now, and `status(player)` his own decision, or a `Waiting` for the others, answered or not.
- The chooser of a `OneOf` is the player of the `PlayerEvent`s in its options, otherwise the current player
  (`GameView.decidingPlayerNumber()`: while a Crossroads Card resolves, its player, see
  [The Crossroads phase](ionian-nebula.md#the-crossroads-phase)). That
  works because `PlayerEvent.playerNumber()` is always the acting player: an event that names a target, such as
  `SendToBrigEvent`, is a plain `Event`. Options that name different players are a bug.
- Input check: the right player (one with a decision left in a set: his first), `decision.action().isInstance(event)`
  (so `ActionEvent` takes any location action), and a submitted `PlayerEvent` names the submitter.
- Rejected input throws `InvalidActionException` and changes nothing. A queued event that fails validation and a
  decision with constraints its event can't carry throw `FrakCallTheAdmiralException`. A queued event goes through
  `EventProcessor.prepareQueued`, which skips the check of one whose player was eliminated since and runs it as
  nothing (the Ionian Nebula, rule 15.4.1.1). Every concrete event class has to
  have a processor, and `ProcessorRegistry.create` asserts it, also without asserts (`ProcessorRegistryTest`).
- A decision nobody can answer any more is skipped as it comes to the top, also one in a set (`isMoot`): its player was
  eliminated since, or a setup injected since it was queued (`Journal.setUpSince`) left it without a legal answer. Its
  scope holds the `PlayerDecisionEvent` itself and nothing else, which `AgendaReplayer` takes as no input and the log
  leaves out. Any other decision without an answer is a bug and stays pending, so the fuzzer finds it.
- Rollback: anything thrown after an input was accepted rolls the call back, and the engine rethrows it as a
  `FrakCallTheAdmiralException`. `advance` notes the journal's size, and on failure `rebuild`s the engine from the
  entries before it. The same input stays pending. `view()` and `journal()` return new objects
  afterwards, so callers ask again.
- `GameEngine.restore(journal)` rebuilds a game from a copy of the journal: `GameReplayer` applies the facts and
  `AgendaReplayer` folds the scope entries through the `Agenda` moves of the run loop (`ScopeOpened` takes the top
  event, `ScopeClosed` pushes its followup, `ChoiceMade` selects the option, and the scope with a `GameEnded` fact
  clears the agenda when it closes). The first event's `ScopeOpened` finds an empty agenda. A journal that doesn't match
  those moves, or ends neither at a pause nor with the end of the game, throws `IllegalArgumentException`.
  `AgendaReplayer.pauses(journal)` lists the inputs the game stood at: whom each asked, who answered and whether the
  engine did it for him (the backend's response times).
- Seeds: `GameEngine.start(playerCount, seed)` and `restore(journal, seed)` make a seeded engine, which reseeds its
  `Randomness` (`reseed`) before each input from the seed mixed with the journal's size. So the same seed and inputs
  give the same game, also after a restore. A game started with a `Randomness`, or restored without a seed, gets fresh
  randomness after a restore. `pendingInput()` is the pending input in full, a secret one included, and
  `pendingScope()` the `ScopeOpened` of the event that queued it (the agenda frame's parent, `Journal.scope`).
- Sandbox: `inject(SandboxEvent)` runs a setup event at once, ahead of the pending input, through the same run loop
  (win checks included). `JournalEntry.EventInjected(event)` before its scope tells `AgendaReplayer` to push it, with
  the root as its parent. `submit` never takes a `SandboxEvent`. A choice the setup makes stale keeps its options.
- Undo (the sandbox's and the host's, see [Backend](backend.md), which takes none once the game is over):
  `undo(playerNumber)` goes back input by input to the
  last pause that asks a player for one of at least two answers: a choice of two options or more, or a decision that
  isn't a `SecretEvent` and whose `LegalAnswers` aren't one `only()` answer (a search that couldn't judge every class
  counts, as the player was asked), and that the seat's auto-pass toggles don't pass (the engine would never stand
  there). A secret pause is always undone, a set's too: standing at it would show the table
  that someone may play a card. An open set stops it where one of the players left has such an answer to give. `undo(playerNumber, botSeats)` also goes back past every input of a seat a bot holds
  now (the answer's actor, the chooser, an anytime event's player), as a bot would only give it again: it stops only
  once it has taken back a person's input. The engine knows where each input began (live from `advance`, after a restore from
  `AgendaReplayer.replayWithInputs`: the scope that answered a decision, its actor's first one in a set, each
  `ChoiceMade`, each `EventInjected`),
  rebuilds from each prefix in turn until one stops there, and leaves `JournalEntry.Undone(playerNumber)` after it (the
  seat of whoever undid, `null` without one): a trace for the log, neither a fact nor an input, which the replayers skip
  and a later undo that goes further back takes with it. Without such a pause the undo is rejected and changes nothing.
  It returns how many entries it kept, which what it left comes after: the traces of added time it went back past, then
  its own.
  A seeded engine reseeds from `Journal.playedSize()`, the size without the traces, so an undo and the same inputs give
  the same game.
- Reveal (the host's): `revealWaitedFor(playerNumber, botSeats)` leaves `JournalEntry.WaitRevealed(playerNumber,
  waitedFor)` at a secret pause, the players it waits for (of a set, those left to answer; no bot beside a person, for
  whom it only waits) for everyone's log. A trace as `Undone` is:
  the pause, its projection and the seeded draws stay as they were, and an undo takes it back with the pause. Rejected
  at a pause everyone sees asked; at a secret one it may come again, each with its own line.
- Added time (a live game's): `addTime(playerNumber, voted, minutes)` leaves `JournalEntry.TimeAdded` at any pause, for
  everyone's log. The engine has no clock: the time is the backend's (`SeatClock`, [backend.md](backend.md)), so an
  undo keeps the trace, as the time stays. Rejected once the game is over.
- Anytime input: an `AnytimeEvent` (a `PlayerEvent`, e.g. `RevealMotiveCardEvent`) is something a player may do at any
  pause without being asked. `submit` takes one from its own player at any pause, a choice or a secret decision too,
  and runs it ahead of the pending input as `inject` does (`runAhead`, recorded as `EventInjected`), so restore and undo
  treat it as one input. It answers nothing: the pending input stays as it was. A finished game, an event that names
  another player or fails `isValid()` is rejected and changes nothing. `LegalAnswers.anytime(game, n)` lists the ones a
  player may submit now, which the projection carries (see [Projections](projections.md)).
- Only answers: an engine after `takeOnlyAnswers()` (the backend's, `frakkin.take-only-answers`) answers a decision
  whose `LegalAnswers.only()` is present itself, as the run loop reaches it: one concrete answer, or one shape that
  takes every element of its pick (by position, so two equal cards are two ways and he is asked). A search that reported
  a crash or an unsupported class asks. `JournalEntry.OnlyAnswerTaken` comes before the answer's scope, which is logged
  under the decision's player; `AgendaReplayer` counts it as no input, so undo goes back past it. A choice is always
  asked: `one(...)` collapses a single option, so a choice of one is built only to ask. Where taking the only answer
  would show the table that a player holds no card, the decision is a `SecretEvent` instead, which nobody else sees
  asked or taken. In a set, it takes the only answer of each player's first decision left as the set reaches the top
  and after each answer, and pauses while one is left. It applies from the next input on: the pause it stands at
  stays, so a restore changes no journal.
- Auto-pass (`engine/pass/`): each seat has `PassModes`, a toggle per kind of offer set to `ASK` or `PASS` (the
  cards into a skill check to `PASS_ONCE` instead). A toggle is `PassToggles`' key of a card or an ability (`SkillCardType:X`, `CharacterAbility:X`,
  `QuorumCard:X`), `CardsIntoSkillCheck` (`CARDS_INTO_CHECK`), or a narrower one of the situation (`…|RollKind:Y`,
  `…|MISSED`, or what rolls where that has toggles of its own, `PassToggles.OWN_ROLLS`: `…|SkillCardType:LAUNCH_SCOUT`,
  `…|Location:MAIN_BATTERIES`, `…|Location:PEGASUS_CIC`, `…|Location:BASESTAR_BRIDGE` for both its rolls; such a roll
  is no `RollKind:OTHER`, `PassToggles.rollContext`). `PassModes.RECOMMENDED` is a new user's defaults and the "Recommended defaults" of the settings and the table: "Calculations",
  "Strategic Planning", "ECO Officer" and "Hotshot" passed on a raider's attack, an attack on a raider, the Cylon
  Fleet placement and the rolls with toggles of their own, "Evasive Manoeuvres" when the attack missed, everything else
  asked, and the tiebreak policy "Keep first". `PassToggles` is the catalog: the cards of every `InterruptWindow` (but "Maximum Firepower",
  whose reroll of an attack on the occupation forces `AutoPass` never passes), the cards played before a check, the
  cards put into one, the Quorum Cards that ask, and the abilities that may be skipped (`TRIGGER`, and not an "Action:"
  or "Movement:" taken as one). `PassToggles.modesOf` says the modes a toggle takes (`PassModes` drops any other):
  `CARDS_INTO_CHECK` alone takes `PASS_ONCE`, and never `PASS`: it passes one check. The engine drops it
  (`PassModes.usedUp`) once it passed, and unused when a skill check ends (in `run`), so a check decided before its
  player was asked doesn't leave it to pass the next one. `AutoPass.offer`
  judges a pause from its `LegalAnswers`: an interrupt window passed without a card or an ability (each card and the ability is an offer of its own, so it asks
  while one of them does), the cards before a check passed
  with none, the cards into a check passed with none where he could put one in, or a choice between one card's or ability's use and going
  on without it (not a miracle ability without its token, nor what the use itself queued; a use is a `PlayerEvent`,
  `EventSources.usedWith`, so the `ForcedDiscardEvent` beside "For Love" is its pass). It gives the pass (an
  answer, or a choice's option) and each offer's toggles, most specific first; `AutoPass.skips` says whether the seat's
  toggles send it: when each offer has a toggle that doesn't ask. The run loop passes after it looks for an only answer: a decision, each
  player's first one in a set, and a choice, by the chooser's toggles. `JournalEntry.AutoPassed(scopeId)` comes before
  the answer's scope or the `ChoiceMade`, the pass is no input (undo goes back past it, `AgendaReplayer`) and logs as
  the player's own answer: nobody sees that the engine sent it. An undo doesn't give back a
  `PASS_ONCE` that passed: the toggles aren't the game's. `withPassModes(seat, modes)` sets them where
  the engine stands without passing (the backend at a start and a restore, so a load writes no journal);
  `changePassModes(seat, modes)` sets them and passes the pause it stands at if they now skip it, as an `advance`
  that is no input. A rollback restores the toggles with the journal.
- The tiebreak policy (`PassToggles.TIEBREAK_POLICY`, `ASK` or `KEEP_FIRST`, a mode of its own) sits among the toggles,
  but passes nothing: where the current player would choose among `TiebreakInterruptCardsEvent` options or answer the
  `TiebreakCardsBeforeSkillCheckEvent` of the cards played before a check (rule 13.3), `AutoPass.tiebreak` picks the one
  that keeps, of each conflict, the card of the closest other player in turn order, his own last. The engine takes it as
  it does a pass (`AutoPassed` before the `ChoiceMade` or the answer's scope, no input), by the chooser's policy. Before
  a check it settles only ties between copies of one card: two different Reckless cards, or one and "Restore Order", are
  a choice between effects, so he is asked, about every conflict of the check, as one answer settles them all. A game
  that doesn't wait for interrupt cards has only the ties before a check. It is no `AutoPass.offer`, so the projection
  shows no pass for either.
- Cards ahead (`chooseCardsAhead(seat, cards)`, `cardsAhead(seat)`, `engine/pass/CardsAhead`): a seat whose decision on
  the cards into the skill check under way (`PlayCardsIntoSkillCheckEvent`) waits under another input
  (`Agenda.queued`) may choose them now, judged by the processor's `prepare` as his answer would be. The engine keeps
  them per seat beside the toggles, never in the journal nor stored (a restore loses them), and answers his decision
  with them as the run loop reaches it, after an only answer and before the toggles, judged again: cards no longer
  legal leave him asked. The answer is marked `AutoPassed`: no input, and it logs as his own. His decision, the end of
  the check and an undo drop them (a rollback gives them back with the toggles), an empty list takes them back, and a
  "Pass once" of `CARDS_INTO_CHECK` and the cards drop each other, the later one staying. `cardsAhead(seat)` is his
  queued decision with his cards, for the projection and the notifications: none for who can put no card in, and
  for who draws first ("Support the People") until he has his cards (`drawsFirst`).
- `event/sandbox/` holds the `SandboxEvent` marker and the setup events, plain `Event`s with typed fields (one per kind
  of card): put a Crisis, Destination, Skill or Destiny card on top, give a Skill Card, a Mutiny Card, a Super Crisis
  Card or a Loyalty Card (`GiveLoyaltyCardToPlayerEvent`: from the Loyalty or the "You Are Not a Cylon" deck, or a "You
  Are a Cylon" card nobody has), give the President a Quorum
  Card, move a character, place a ship,
  change a resource, set the jump preparation track, damage a location, assign a title, turn the Cylon Locations
  overlay to "Hub Destroyed" (`DestroyHubEvent`, Earth only), place the Rebel Basestar on either side
  (`SetRebelBasestarEvent`, Earth only; placing it again turns the marker), put a Mission Card on top of its deck
  (`PutMissionCardOnTopEvent`, Earth only), add a Destination Card to those reached without a jump or its effects
  (`AddReachedDestinationEvent`: the distance it makes begins the objective's phases as a jump would, the Sleeper Agent
  and the Ionian Nebula's Crossroads), and New Caprica's ([new-caprica.md](new-caprica.md#the-sandbox)). Their processors use the
  rules' ops where one fits, and `SandboxOps` (`GameOps.sandbox()`) for the rest. `DeckFact.CardsPulled` takes a
  stacked or given card out of its draw pile, so no copy appears.

## Legal answers

`LegalAnswers.of(game, decision)` (`engine/answer/`) lists the answers a pending decision takes, for the player it
asks. It adds no rule: every candidate comes from the game as it is and its processor's `prepare` judges it, as it
judges a client's input.

- `LegalAnswers(events, shapes)`: an event is an answer `submit` takes as it is, with the decision's constraints on it.
  A `ShapedAnswer(example, pick)` has a part to pick: the example is legal, and the `Pick` (`SkillCardPick`,
  `QuorumCardPick`, `CrisisCardPick`, `ShipPick`) names the component, the elements to pick from by position, `min` and
  `max`, and whether the order counts. A move's discard is a pick of one card. `fill(positions)` puts the elements at
  those positions into the example (`null` where they don't fit the pick), unjudged: the processor judges a filling.
  `covers(event)` says whether an event is
  one of them (a list compares as a multiset), `forOption(game, option)` gives the answers of the decision an option of
  a choice asks first (`decisionOf`), `answerTypes(action)` the classes that may answer, and `anytime(game, n)` the
  `AnytimeEvent`s a player may submit now, as the answers of a decision on `AnytimeEvent` itself.
- `AnswerClasses`: the records that may answer an action (not a sandbox event, and an anytime event only for the action
  `AnytimeEvent`), each skipped when the
  check the game asks before it offers one says no (`SkillCardPlays.canPlay`, `QuorumCardPlays.hasEffect`, `MutinyCardPlays`,
  `CharacterActions`, `CharacterMovements`, `LocationEvent.canAct`, `canActIgnoringDamage` with
  `ANYWHERE_EVEN_IF_DAMAGED`).
- `Domains`: the values of a scalar component, by type and name: the asked player for `playerNumber`, every player
  for another one, the ships of the kind the name says (`civilianShipId`, `raiderId`, `basestarId`, `cylonShipId`,
  `viperId`/`fighterId`, `centurionId`; any ship for `shipId`), the cards of the pile an enum comes from (his hand,
  the President's hand while he is President, the turn's Crisis Cards), every constant of any other enum, the
  activations of every fighter in space, and null for every reference. A skill check's cards count once they are
  divided, face up.
- `Shapes`: where a list's elements come from (the hand, the President's hand, the top Quorum Cards for
  "Influential", the top Crisis Cards for "Hybrid Tank", a Skill deck's draw and discard piles for "Datastream", the
  ships of one place, of one kind there and of one kind anywhere), or the few list values to try as they are (the color selections of
  a draw, up to the constraint's count; every mix of the trauma tokens a player holds; enum lists of up to 2; the tiebreak of the cards before a check; the cards of an
  interrupt window, none or one). The search
  judges a witness per size (the first and the last elements), so a source puts its elements in the order that makes
  the first ones legal: the strongest first for "Selfish" (`minStrength` 20), a Reckless card last before a check.
  Size 0 is a concrete answer, each run of legal sizes a shape, and a shape that another holds is dropped. A pick of
  ships holds only those that, in place of one of the witness's, still make an answer (not the basestar beside the
  raiders of "Authorization of Brutal Force", nor Kat's own viper for "Sacrifice"), and a run breaks where they change,
  so a place's ships of several kinds come down to a kind's pick, which holds it. Cards stay whole: a card no witness
  takes may go with stronger ones ("Selfish"). A record
  with a list and no source is reported, and `LegalAnswersTest` lists the five that only a choice offers.
- The search asks `EventProcessor.accepts`, the check of `prepare` as a yes or no: an exception for each of the thousands
  of candidates it rejects takes longer than the check. `covers` takes a list a client left out as an empty one and
  ignores a null in a list, as the processors do.
- A candidate whose check throws is left out, not a crash of the table; `LegalAnswers.Listener` gets it, and the
  classes the search has no values for. `LegalAnswersTest` checks a decision of each kind (every answer is taken, a
  known one is there and an illegal one is not), `LegalAnswersEngineTest` the scripted turns and an interrupt window.
