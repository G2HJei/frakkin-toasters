 Bots plan (roadmap J)

 Status (2026-12-06): planned, nothing executed. On approval this file is saved as bots-plan.md in the repo root,
 Bots plan (roadmap J)

 Status (2026-12-06): planned, nothing executed. On approval this file is saved as bots-plan.md in the repo root,
 and only the phases the user names are executed.

 Bots hold seats in lobbies and running games, answer in the backend when the game asks their seat, pick only from
 the answers the engine lists, and play reasonably on either side, with cheap heuristics instead of search.

 Context

 - Roadmap J ("Bot players") and its Principles already fix the frame: a bot holds a seat, reads only its seat's
   projection, answers from LegalAnswers through the same path as a player (with the state token), its answers are
   inputs like any other (a replay never runs a bot), its randomness never comes from Game.randomness(), and it
   thinks off the per-game lock with a short pause before visible moves.
 - What exists to build on:
   - GameProjection.of(view, pendingInput, pendingScope, PlayerViewer(n)) already carries the seat's legal answers
     (Decide(player, action, constraints, LegalAnswers, topic), Choose(player, options, List<OptionAnswers>, topic),
     anytime), and LegalAnswers(events, shapes) with ShapedAnswer(example, pick).
   - LiveUpdateProjection.of(journal, from, viewer) is what a seat learns step by step: the scopes and facts it may
     see, hidden ones as counts.
   - The fuzzer's AnswerFinder (core test fixtures) plays whole games from LegalAnswers, but reads the GameView
     and lives in the fixtures, so the backend's main code can't use it. SessionExitTest drives it through
     GameSessions. Playout is hard-wired to it. The only code that fills a ShapedAnswer is the fixtures'
     AnswerFinder.fill (with Records.indexOf/with), and a filling covers accepts can still be refused (one
     Reckless card), while the shape's example is always legal.
   - What a seat can know about a skill check: the projection's SkillCheckProjection has one total count of the
     cards in (Destiny cards mixed in), playedBefore counts per player until the reveal, shownCards under
     "Investigative Committee", and strength/standing only from the shuffle on. Who put how many cards in comes
     from the log: a PlayCardsIntoSkillCheckEvent scope isn't secret, and each card is a
     Hidden(CardsLost, playerNumber, SKILL, 1); the Destiny cards are the PlayFromDestinyDeckEvent scope. The
     seat's PlayerProjection has its seenLoyaltyCards, and every player's hand count, revealedCylon and titles.
   - The decks: 35 cards per colour with strengths 0 to 6 (a mean of about 2.2), Treachery 26 cards (about 2), the
     Destiny deck 2 cards of each of the five colours (AllCardsProvider).
   - A leak to fix first: GameProjector builds the skill check's difficulty and partialPass from
     DetermineSkillCheckResultEventProcessor.difficulty(game), which takes 4 off for a "Jury Rigged" as soon as it is
     laid face down before the check (SkillCheck.playedBeforeSkillCheck() holds the unrevealed cards). miracleFrom
     and effects wait for the reveal (beforeKnown); the difficulty doesn't. So while the cards before a check are
     asked, the others see the difficulty drop, which tells them a card was played and which, and sends them a new
     projection (the token's seesTheSame no longer hides the answer). A bot reads the same projection, so its
     fairness is only as good as this.
   - SkillCheckType holds each check's difficulty, partial pass and colours; CrisisCard its chooser, activation and
     jump icon; DestinationCard its distance; LoyaltyCard the seven Cylon reveal powers. What a result does lives
     only in code (SkillCheckResultFollowups, CrisisCardFollowups, DestinationCardFollowups), and
     CrisisCardResolutionTest/SkillCheckResultFollowupsTest already run every section and result through the real
     processors on a small TestHarness game.
 - Backend facts that shape the design:
   - Every seat is a real user: participant(game_bundle_id, user_id NOT NULL, player_number) with the primary key
     (game, user), and seat_holder.user_id NOT NULL. Participants.of and Seats.history join app_user.
   - Nothing runs after a command but the socket pushes: GameSessions.run() appends, writes the summary, then
     publishes to the one ProjectionSink (ConnectionPool) under the per-game lock (reentrant, so a callback that
     submits on the same thread would nest in it). GameSessions publishes RoomChanged only when a command ends
     the game; Lobby publishes it after each change it commits.
   - GameSessions.status(id, viewer) gives a seat its token and projection, and submit(id, viewer, token, JsonNode)
     / choose(id, viewer, token, option) answer, as the socket does.
   - GameLimit (8 games per user), the votes (needed counts seated players), Presence (a user with a socket) and
     GET /api/users all assume a seat is a person.
   - Scheduling: @EnableScheduling with fixed-delay jobs (ConnectionPool.sweep, Cleanup, ActivityLog), virtual
     threads on, no executor of our own, nothing persisted. Everything in memory is gone after a restart.
 - Frontend: RoomPage draws the seats inline (a free seat shows "free"), the table's seat tools are in
   table/session/SessionPanel.tsx inside the gear's popover, and presence is a dot from room.online. A user with no
   socket shows "away"/"disconnected" everywhere, and the hand-written Room/Participant types type userId as a
   non-null string.

 Target design

 The bot in core (bot/)

 A bot is a function from what its seat knows to one of the listed answers:

 BotInput(projection: GameProjection for PlayerViewer(n), memory: BotMemory, tuning: BotTuning, random: Random)
   -> BotAnswer(Submit(event) | Choose(option) | Anytime(event) | Wait, reason)

 - Fair by construction. ..bot.. reads GameProjection, the LiveUpdateProjection logs of its viewer, the
   answer records (engine.answer), the event records it returns, the state enums and value records (cards,
   locations, colours) and the fact records inside its log. It never depends on Game, GameView or
   ..state.view.., ..operation.., any EventProcessor, GameEngine or the journal's machinery. An
   ArchitectureTest rule says so, and the rule "nothing in core depends on projection/" becomes "nothing but
   ..bot..". A public rule the bot needs and a processor holds as a static (e.g. the Loyalty deck's composition in
   CreateLoyaltyDeckEventProcessor) moves to state so both read it.
 - Only listed answers. A bot returns one of Decide.answers.events(), a ShapedAnswer filled from its pick
   (the elements by position, within min/max, judged again with covers), a Choose option index, or an
   anytime event. Filling moves into core's main code as ShapedAnswer.fill(positions) (the fixtures'
   Records.indexOf/with), which AnswerFinder then uses too. An option whose decision comes at once
   (OptionAnswers) is judged with that decision's answers, and the answer picked is kept as the bot's intent for
   the next pause, as the table's intent does.
 - Bot.answer never throws to its caller. A policy that throws, or returns something the answers don't
   cover, falls back to the default policy, then to the first listed answer; each fallback is reported (the arena
   counts them, the backend logs them with the game id).
 - Memory is derived, never stored. BotMemory folds the seat's LiveUpdateProjection scopes in order, so it is
   rebuilt from the journal after a restart, an eviction or an undo, and kept up to date from the update after each
   command. It holds:
   - for each skill check: who put how many cards in (the Hidden(CardsLost, player, SKILL) facts of each
     PlayCardsIntoSkillCheckEvent scope), the Destiny cards (the PlayFromDestinyDeckEvent scope), the cards once
     divided (face up in the piles), cards shown ("Investigative Committee", "Logic-Bound") or looked at
     ("Probation"), the result, and the check's stakes at the time;
   - who sent whom to the "Brig" or "Sickbay", by what (a player's action or card, or a rule: a second Mutiny Card,
     "Sleeper Agent", a Crisis Card);
   - Loyalty Cards the bot has seen, Personal Goals and Final Five cards revealed, revealed Cylons, the Sleeper Agent
     phase;
   - each other player's suspicion (below), and the bot's own exposure: the same model applied to itself, as the
     others could compute it.
 - Its randomness is a Random seeded from the game's id (or seed), the seat and the journal's played size, so
   the same position gives the same answer (a test, a bug report) and the game's dice never move.
 - Cheap. No engine copy, no simulation, no tree search. Each decision scores its listed answers with closed-form
   estimates: a hand of up to ~12 cards is enumerated by subsets of the relevant cards (at most a few hundred), the
   rest is arithmetic. Target: under 5 ms a decision in the arena (measured and reported).

 Evaluation (bot/eval/)

 - EffectTable (generated): what each outcome does, as a vector of deltas: fuel, food, morale, population,
   Galactica (and Pegasus) damage, vipers and raptors lost, civilian ships lost, raiders, heavy raiders, basestars and
   centurions placed or moved closer, the jump preparation track, distance, Skill Cards lost and gained by the humans,
   Treachery shuffled into the Destiny deck, characters sent to the "Brig" or "Sickbay" or executed. One row per
   skill check result (pass, partial pass, fail of every SkillCheckType), per Crisis Card section without a check
   (the alternate instructions and the event crises), per Super Crisis Card, per Destination Card and per Cylon reveal
   power. EffectTableGenerator (a core test, beside CrisisCardResolutionTest) runs each through the real
   processors on a small TestHarnes
   cliff near 0, distance and jump track progress (more as the end nears), damaged Galactica locations (cliff at the
   sixth), the boarding party track (cliff at its end), the threat in space (raiders and heavy raiders by area, next
   to civilian ships and vipers, basestars), vipers and raptors left, nukes, and the humans' Skill Cards. A hidden or
   revealed Cylon maximises −V. Weights in BotTuning. stakes(outcomeA, outcomeB) = V(state + A) − V(state + B)
   with the EffectTable rows, so "how bad is this fail now" depends on the state: losing 1 morale at 7 is small, at
   2 it decides the game.
 - CheckOdds: the chance of each result of the active or a coming skill check. The total is a sum of
   contributions, each a normal distribution: the bot's own cards (exact), the cards already put in by others (their
   count known; each card's mean and spread from the decks' strengths, about 2.2 a card, matching for a human and
   against for a Cylon, mixed by the player's suspicion), the players
   still to play (an expected number of cards from their hand sizes, BotTuning.helpRate, capped by what they may
   put in: 1 in the "Brig" or as a revealed Cylon, the "Calculating" and "Misguided" limits), and the two Destiny cards
   (by the colours the check counts and the Treachery known to be in the Destiny deck). P(result) is then Φ of the
   margins against the difficulty and the partial pass. Once the cards are divided, the projection's strength and
   standing replace the estimate.
 - Suspicion: the chance that each other player is a hidden Cylon (log-odds). Its prior comes from the Loyalty
   deck's composition for the player count, the Sleeper Agent phase raising it. Evidence, each with a weight in
   BotTuning:
   - a check's unexplained non-matching strength (the divided piles, less the bot's own cards, less what the Destiny
     cards account for on average), shared among the players who put cards in by their counts, scaled by the check's
     stakes; a large help that matches clears a little;
   - cards shown or looked at: exact;
   - a Loyalty Card the bot saw: certain (until the Sleeper Agent phase deals a new one); a Personal Goal revealed
     before the Sleeper Agent phase: human until then;
   - a chooser's pick that cost the humans much more than the other section by the EffectTable (a Crisis section,
     a destination, a target); an accusation of a player the bot knows to be human;
   - a revealed Cylon: certain.
     The same function, run as the others would run it (without what only the bot knows), is the bot's exposure.

 Policies (bot/policy/)

 A policy per kind of decision, chosen by the decision's action class or the choice's option events, and a default
 for everything else. Each scores its answers and returns the best, with a little noise from BotTuning.temperature
 so bots aren't predictable.

 - DefaultPolicy: optional things that cost a card or a token are passed (an interrupt card, a card before a
   check, an ability offered on a trigger: the same "pass" shapes as input/autoPass.ts's passOf), otherwise a
   random answer of a random class, like AnswerFinder without probes. A shape is filled with its cheapest legal
   elements (the lowest strength first). The arena reports how often each kind reached it, which orders the work.
 - The others are listed in Behaviour, each with the side it plays for: human, hidden Cylon
   (plays for −V and against its exposure), revealed Cylon (plays for −V, nothing to hide), and the Cylon
   Leader (plays the side its Motive Cards favour; reveals a Motive Card as soon as its requirement is met).

 Where each kind of decision goes (D: a decision on that action class, C: a choice among those events):

 ┌───────────────────────────────────────────────────────────────────────────────────────────┬──────────────────────────┬───────┐
 │                                         Decision                                          │          Policy          │ Phase │
 ├───────────────────────────────────────────────────────────────────────────────────────────┼──────────────────────────┼───────┤
 │ D PlayCardsIntoSkillCheckEvent; secret D PlayCardsBeforeSkillCheckEvent; C                │ SkillCheckPolicy         │ 5     │
 │ TiebreakCardsBeforeSkillCheckEvent                                                        │                          │       │
 ├───────────────────────────────────────────────────────────────────────────────────────────┼──────────────────────────┼───────┤
 │ C ChooseCrisisSectionEvent, ChooseSuperCrisisSectionEvent, ReligiousVisionsEvent,         │ CrisisPolicy             │ 5     │
 │ "Caprica"'s choice                                                                        │                          │       │
 ├───────────────────────────────────────────────────────────────────────────────────────────┼──────────────────────────┼───────┤
 │ Secret D PlayInterruptCardEvent, UseRollAbilityEvent; C TiebreakInterruptCardsEvent,      │ InterruptPolicy (pass    │ 5, 7  │
 │ PoliticalProwessEvent                                                                     │ until phase 7)           │       │
 ├───────────────────────────────────────────────────────────────────────────────────────────┼──────────────────────────┼───────┤
 │ D ActionEvent with RevealCylonEvent among its answers; C the CylonPower*Events,           │ RevealPolicy             │ 6     │
 │ RevealCylonOnExecutionEvent, PassMutineerCardEvent, ChooseExtraLoyaltyCardEvent           │                          │       │
 ├───────────────────────────────────────────────────────────────────────────────────────────┼──────────────────────────┼───────┤
 │ D ChooseCrisisTargetEvent, the "Admiral's Quarters" and "Airlock" targets,                │ AccusationPolicy         │ 6     │
 │ ChooseCharacterForBrigEvent, Quorum Card targets                                          │                          │       │
 ├───────────────────────────────────────────────────────────────────────────────────────────┼──────────────────────────┼───────┤
 │ C Movement and Action steps (MoveEvent, MovementAbilityEvent, ActionEvent,                │ TurnPolicy               │ 7     │
 │ ActivateViperEvent, NoOpEvent) and their follow-ups                                       │                          │       │
 ├───────────────────────────────────────────────────────────────────────────────────────────┼──────────────────────────┼───────┤
 │ C AttackViperEvent, ActivateRaiderAreaEvent, DamageGalacticaEvent/DamagePegasusEvent,     │ CombatPolicy             │ 7     │
 │ viper activations, the nuke                                                               │                          │       │
 ├───────────────────────────────────────────────────────────────────────────────────────────┼──────────────────────────┼───────┤
 │ C ChooseDestinationEvent, GasGiantEvent, RiskShipsEvent, ReturnAssaultRaptorEvent         │ JumpPolicy               │ 7     │
 ├───────────────────────────────────────────────────────────────────────────────────────────┼──────────────────────────┼───────┤
 │ D DrawSkillCardsEvent, DiscardSkillCardsEvent (every DISCARD_*), DiscardQuorumCardsEvent, │ CardsPolicy              │ 7     │
 │  Discard1MutinyCardEvent                                                                  │                          │       │
 ├───────────────────────────────────────────────────────────────────────────────────────────┼──────────────────────────┼───────┤
 │ D SelectCharacterEvent, C PlaceInSetupLocationEvent                                       │ SetupPolicy              │ 7     │
 ├───────────────────────────────────────────────────────────────────────────────────────────┼──────────────────────────┼───────┤
 │ RevealMotiveCardEvent (the only AnytimeEvent)                                             │ RevealPolicy (at once)   │ 6     │
 ├───────────────────────────────────────────────────────────────────────────────────────────┼──────────────────────────┼───────┤
 │ everything else                                                                           │ DefaultPolicy            │ 1     │
 └───────────────────────────────────────────────────────────────────────────────────────────┴──────────────────────────┴───────┘

 BotTuning and personas

 A record of weights and thresholds: the resource curves, helpRate, card thrift (keep cards early, spend late),
 risk appetite, sabotage boldness, stealth (how much exposure costs a hidden Cylon), reveal patience, the suspicion
 needed to accuse, and the temperature. A few named presets ("Steady", "Bold", "Wary", and "Rookie" with a high
 temperature and low thrift for new players), each seat's copy jittered a little from its seed. The arena tunes the
 defaults; the presets differ only in a few numbers.

 The arena (core test fixtures, arena/)

 ./gradlew :core:arena -Pgames=200 -Pplayers=3-7 -Phumans=steady -Pcylons=default [-Pobjective=EARTH] [-Pseed=S]
 (a preset's name, default for DefaultPolicy, or random for the fuzzer's AnswerFinder)
 plays seeded games with a policy per side (each seat asks its own projection which side it is on, so the split is
 fair), building each seat's projection and log at each pause like the backend does. It reuses the fuzzer's playout
 loop (which gets an Answerer seam per seat, AnswerFinder being the fuzzer's), its restores, its Endings and
 the GameReport of each game (who was a Cylon, the turn he revealed, cards into checks), and writes bot-report.md
 (between markers, like fuzzer-report.md):

 - win rates per side and preset, with the game length (turns, distance);
 - skill checks: pass rate by stakes bucket, cards spent per check, how often a hidden Cylon's sabotage flipped a
   result, how often a hidden Cylon was sent to the "Brig" or executed before it revealed;
 - reveals: turn, distance, power and why (the reason tag), immediate wins from a reveal;
 - the decisions that reached DefaultPolicy, by kind, and every fallback (BOT_FALLBACK, a finding);
 - the time per decision (median, 99th percentile);
 - the fuzzer's findings still apply: a bot game that doesn't end, crashes or restores differently is reported as
   the fuzzer would.

 Backend (backend/bot/)

 - Bot users. A bot is an app_user row with bot set to its preset (migration V13__bots.sql: the column,
   and seven bot users with neutral names, e.g. "Bot Alpha" to "Bot Golf", no identity, no email). The participant
   key (game, user) then needs nothing new: each bot seat is a different bot user, and seven cover a table of seven
   bots (decision 9). GameLimit skips bot users, GET /api/users leaves them out, and a bot's page
   (/users/{id}) shows its record, which makes the bots' results visible for free.
 - Lobby and seats (Lobby, each a room command over the socket, the room re-sent to everyone):
   - addBot {preset?}: the host seats a free bot user in the lobby's next free seat, or in a vacant seat of a
     running game (takeSeat's path, seat_holder row as usual).
   - removeBot {playerNumber}: the host takes a bot out of a lobby, or out of a running game, whose seat becomes
     vacant (seat_holder.reason REMOVED), and the game waits there.
   - leave {toBot: true}: a seated player of a running game leaves (LEFT, staying as an observer as today) and a
     bot takes his seat at once.
   - takeSeat on a bot's seat: a user takes it over as he would take a vacant one (the bot leaves with REPLACED;
     a user who held a seat of the game may still only take that one back).
   - A bot that leaves a seat leaves the game (its participant row goes; a bot never observes), and the rule "only
     your own seat back" doesn't apply to bots, whose memory belongs to the seat, not to the bot user. addBot picks a
     bot user that hasn't held a seat of the game when there is one, so the names don't wander between seats.
   - rematch seats the bots again with the people. The seat_holder.reason check (if the migrations have one) takes
     REMOVED and REPLACED.
   - start needs at least one human player. Bots never vote and don't count among the voters. A running game whose
     seats are all bots plays on to its end.
   - Room gets the bots: Participant.bot (the preset, null for a person). online stays the people with a
     socket; the frontend draws a bot chip from bot where it draws the presence dot, and never calls a bot away.
 - BotDriver. GameSessions publishes GameAdvanced(gameId, sequence, asked) after each command that changed
   the game (start, answer, anytime event, undo; a plain Spring event, like RoomChanged; under the lock its listener
   only queues, as the lock is reentrant and a submit there would nest in it). BotDriver keeps the bot seats of each
   running game (from Seats, refreshed on RoomChanged, which also wakes a bot just seated where the game waits),
   and for each bot seat the game asks (waiting_for_player_numbers, or a Cylon Leader bot's anytime answers)
   schedules one task on a bot executor (virtual threads, at most one task per seat):
   a. after frakkin.bots.pace (1.5 s by default, 0 in the tests; the same for every decision, so the time a bot
      takes says nothing about its hand), it asks GameSessions.botView(id, viewer, fromSequence): the token, the
      projection and the log since the bot's last sequence, under the lock. It records what it hands out as a
      connection's frames do (GameSession.published), so seesTheSame keeps a bot's token good while another
      player answers in secret, exactly as for a person;
   b. it updates the seat's BotMemory (kept in a Caffeine cache per game and seat; a miss or a sequence that went
      back, after an undo, rebuilds it from sequence 0) and calls Bot.answer, off the lock;
   c. it answers through GameSessions.submit/choose with that token, the event written by JournalCodec as a
      client's would be. A STALE rejection (someone answered first) drops the task; the next GameAdvanced asks
      again. Any other rejection is a bot bug: logged with the game id and position, and the seat answers with its
      first listed answer instead (a shape's example, option 0), so a game never waits on a bot.
      A wake that comes while the seat's task runs marks it to run once more afterwards. A sweep every 30 s
      (frakkin.bots.sweep, a query on waiting_for_player_numbers of the running games with bot seats) and the start
      of the app (ApplicationReadyEvent) wake every game that waits for a bot seat without a task, so a restart or a
      lost task never leaves a game stuck.
 - Observability. ActivityLog adds the bot seats and the tasks queued. A bot fallback is a WARN with the game
   id, the seat, the sequence and the policy's reason.
 - No new fact, event or projection: the journal can't tell a bot's answer from a person's, so FORMAT_VERSION
   stays. The socket's new room commands go through WireSchemaTest and npm run gen.

 Frontend

 - Lobby (RoomPage): the host's "Add bot" on a free seat (a menu of presets, "Steady" by default), "Remove" on a
   bot's seat; a bot's seat shows its name, a "bot" chip and its preset, and no link to a user's page is broken
   (bots have pages). "Start" counts the bots and needs a human player among the seats.
 - Table (SessionPanel, PlayersPanel, InputPanel): a bot's seat shows the "bot" chip where a person's shows
   - a revealed Cylon: certain.
     The same function, run as the others would run it (without what only the bot knows), is the bot's exposure.

 Policies (bot/policy/)

 A policy per kind of decision, chosen by the decision's action class or the choice's option events, and a default
 for everything else. Each scores its answers and returns the best, with a little noise from BotTuning.temperature
 so bots aren't predictable.

 - DefaultPolicy: optional things that cost a card or a token are passed (an interrupt card, a card before a
   check, an ability offered on a trigger: the same "pass" shapes as input/autoPass.ts's passOf), otherwise a
   random answer of a random class, like AnswerFinder without probes. A shape is filled with its cheapest legal
   elements (the lowest strength first). The arena reports how often each kind reached it, which orders the work.
 - The others are listed in Behaviour, each with the side it plays for: human, hidden Cylon
   (plays for −V and against its exposure), revealed Cylon (plays for −V, nothing to hide), and the Cylon
   Leader (plays the side its Motive Cards favour; reveals a Motive Card as soon as its requirement is met).

 Where each kind of decision goes (D: a decision on that action class, C: a choice among those events):

 ┌───────────────────────────────────────────────────────────────────────────────────────────┬──────────────────────────┬───────┐
 │                                         Decision                                          │          Policy          │ Phase │
 ├───────────────────────────────────────────────────────────────────────────────────────────┼──────────────────────────┼───────┤
 │ D PlayCardsIntoSkillCheckEvent; secret D PlayCardsBeforeSkillCheckEvent; C                │ SkillCheckPolicy         │ 5     │
 │ TiebreakCardsBeforeSkillCheckEvent                                                        │                          │       │
 ├───────────────────────────────────────────────────────────────────────────────────────────┼──────────────────────────┼───────┤
 │ C ChooseCrisisSectionEvent, ChooseSuperCrisisSectionEvent, ReligiousVisionsEvent,         │ CrisisPolicy             │ 5     │
 │ "Caprica"'s choice                                                                        │                          │       │
 ├───────────────────────────────────────────────────────────────────────────────────────────┼──────────────────────────┼───────┤
 │ Secret D PlayInterruptCardEvent, UseRollAbilityEvent; C TiebreakInterruptCardsEvent,      │ InterruptPolicy (pass    │ 5, 7  │
 │ PoliticalProwessEvent                                                                     │ until phase 7)           │       │
 ├───────────────────────────────────────────────────────────────────────────────────────────┼──────────────────────────┼───────┤
 │ D ActionEvent with RevealCylonEvent among its answers; C the CylonPower*Events,           │ RevealPolicy             │ 6     │
 │ RevealCylonOnExecutionEvent, PassMutineerCardEvent, ChooseExtraLoyaltyCardEvent           │                          │       │
 ├───────────────────────────────────────────────────────────────────────────────────────────┼──────────────────────────┼───────┤
 │ D ChooseCrisisTargetEvent, the "Admiral's Quarters" and "Airlock" targets,                │ AccusationPolicy         │ 6     │
 │ ChooseCharacterForBrigEvent, Quorum Card targets                                          │                          │       │
 ├───────────────────────────────────────────────────────────────────────────────────────────┼──────────────────────────┼───────┤
 │ C Movement and Action steps (MoveEvent, MovementAbilityEvent, ActionEvent,                │ TurnPolicy               │ 7     │
 │ ActivateViperEvent, NoOpEvent) and their follow-ups                                       │                          │       │
 ├───────────────────────────────────────────────────────────────────────────────────────────┼──────────────────────────┼───────┤
 │ C AttackViperEvent, ActivateRaiderAreaEvent, DamageGalacticaEvent/DamagePegasusEvent,     │ CombatPolicy             │ 7     │
 │ viper activations, the nuke                                                               │                          │       │
 ├───────────────────────────────────────────────────────────────────────────────────────────┼──────────────────────────┼───────┤
 │ C ChooseDestinationEvent, GasGiantEvent, RiskShipsEvent, ReturnAssaultRaptorEvent         │ JumpPolicy               │ 7     │
 ├───────────────────────────────────────────────────────────────────────────────────────────┼──────────────────────────┼───────┤
 │ D DrawSkillCardsEvent, DiscardSkillCardsEvent (every DISCARD_*), DiscardQuorumCardsEvent, │ CardsPolicy              │ 7     │
 │  Discard1MutinyCardEvent                                                                  │                          │       │
 ├───────────────────────────────────────────────────────────────────────────────────────────┼──────────────────────────┼───────┤
 │ D SelectCharacterEvent, C PlaceInSetupLocationEvent                                       │ SetupPolicy              │ 7     │
 ├───────────────────────────────────────────────────────────────────────────────────────────┼──────────────────────────┼───────┤
 │ RevealMotiveCardEvent (the only AnytimeEvent)                                             │ RevealPolicy (at once)   │ 6     │
 ├───────────────────────────────────────────────────────────────────────────────────────────┼──────────────────────────┼───────┤
 │ everything else                                                                           │ DefaultPolicy            │ 1     │
 └───────────────────────────────────────────────────────────────────────────────────────────┴──────────────────────────┴───────┘

 BotTuning and personas

 A record of weights and thresholds: the resource curves, helpRate, card thrift (keep cards early, spend late),
 risk appetite, sabotage boldness, stealth (how much exposure costs a hidden Cylon), reveal patience, the suspicion
 needed to accuse, and the temperature. A few named presets ("Steady", "Bold", "Wary", and "Rookie" with a high
 temperature and low thrift for new players), each seat's copy jittered a little from its seed. The arena tunes the
 defaults; the presets differ only in a few numbers.

 The arena (core test fixtures, arena/)

 ./gradlew :core:arena -Pgames=200 -Pplayers=3-7 -Phumans=steady -Pcylons=default [-Pobjective=EARTH] [-Pseed=S]
 (a preset's name, default for DefaultPolicy, or random for the fuzzer's AnswerFinder)
 plays seeded games with a policy per side (each seat asks its own projection which side it is on, so the split is
 fair), building each seat's projection and log at each pause like the backend does. It reuses the fuzzer's playout
 loop (which gets an Answerer seam per seat, AnswerFinder being the fuzzer's), its restores, its Endings and
 the GameReport of each game (who was a Cylon, the turn he revealed, cards into checks), and writes bot-report.md
 (between markers, like fuzzer-report.md):

 - win rates per side and preset, with the game length (turns, distance);
 - skill checks: pass rate by stakes bucket, cards spent per check, how often a hidden Cylon's sabotage flipped a
   result, how often a hidden Cylon was sent to the "Brig" or executed before it revealed;
 - reveals: turn, distance, power and why (the reason tag), immediate wins from a reveal;
 - the decisions that reached DefaultPolicy, by kind, and every fallback (BOT_FALLBACK, a finding);
 - the time per decision (median, 99th percentile);
 - the fuzzer's findings still apply: a bot game that doesn't end, crashes or restores differently is reported as
   the fuzzer would.

 Backend (backend/bot/)

 - Bot users. A bot is an app_user row with bot set to its preset (migration V13__bots.sql: the column,
   and seven bot users with neutral names, e.g. "Bot Alpha" to "Bot Golf", no identity, no email). The participant
   key (game, user) then needs nothing new: each bot seat is a different bot user, and seven cover a table of seven
   bots (decision 9). GameLimit skips bot users, GET /api/users leaves them out, and a bot's page
   (/users/{id}) shows its record, which makes the bots' results visible for free.
 - Lobby and seats (Lobby, each a room command over the socket, the room re-sent to everyone):
   - addBot {preset?}: the host seats a free bot user in the lobby's next free seat, or in a vacant seat of a
     running game (takeSeat's path, seat_holder row as usual).
   - removeBot {playerNumber}: the host takes a bot out of a lobby, or out of a running game, whose seat becomes
     vacant (seat_holder.reason REMOVED), and the game waits there.
   - leave {toBot: true}: a seated player of a running game leaves (LEFT, staying as an observer as today) and a
     bot takes his seat at once.
   - takeSeat on a bot's seat: a user takes it over as he would take a vacant one (the bot leaves with REPLACED;
     a user who held a seat of the game may still only take that one back).
   - A bot that leaves a seat leaves the game (its participant row goes; a bot never observes), and the rule "only
     your own seat back" doesn't apply to bots, whose memory belongs to the seat, not to the bot user. addBot picks a
     bot user that hasn't held a seat of the game when there is one, so the names don't wander between seats.
   - rematch seats the bots again with the people. The seat_holder.reason check (if the migrations have one) takes
     REMOVED and REPLACED.
   - start needs at least one human player. Bots never vote and don't count among the voters. A running game whose
     seats are all bots plays on to its end.
   - Room gets the bots: Participant.bot (the preset, null for a person). online stays the people with a
     socket; the frontend draws a bot chip from bot where it draws the presence dot, and never calls a bot away.
 - BotDriver. GameSessions publishes GameAdvanced(gameId, sequence, asked) after each command that changed
   the game (start, answer, anytime event, undo; a plain Spring event, like RoomChanged; under the lock its listener
   only queues, as the lock is reentrant and a submit there would nest in it). BotDriver keeps the bot seats of each
   running game (from Seats, refreshed on RoomChanged, which also wakes a bot just seated where the game waits),
   and for each bot seat the game asks (waiting_for_player_numbers, or a Cylon Leader bot's anytime answers)
   schedules one task on a bot executor (virtual threads, at most one task per seat):
   a. after frakkin.bots.pace (1.5 s by default, 0 in the tests; the same for every decision, so the time a bot
      takes says nothing about its hand), it asks GameSessions.botView(id, viewer, fromSequence): the token, the
      projection and the log since the bot's last sequence, under the lock. It records what it hands out as a
      connection's frames do (GameSession.published), so seesTheSame keeps a bot's token good while another
      player answers in secret, exactly as for a person;
   b. it updates the seat's BotMemory (kept in a Caffeine cache per game and seat; a miss or a sequence that went
      back, after an undo, rebuilds it from sequence 0) and calls Bot.answer, off the lock;
   c. it answers through GameSessions.submit/choose with that token, the event written by JournalCodec as a
      client's would be. A STALE rejection (someone answered first) drops the task; the next GameAdvanced asks
      again. Any other rejection is a bot bug: logged with the game id and position, and the seat answers with its
      first listed answer instead (a shape's example, option 0), so a game never waits on a bot.
      A wake that comes while the seat's task runs marks it to run once more afterwards. A sweep every 30 s
      (frakkin.bots.sweep, a query on waiting_for_player_numbers of the running games with bot seats) and the start
      of the app (ApplicationReadyEvent) wake every game that waits for a bot seat without a task, so a restart or a
      lost task never leaves a game stuck.
 - Observability. ActivityLog adds the bot seats and the tasks queued. A bot fallback is a WARN with the game
   id, the seat, the sequence and the policy's reason.
 - No new fact, event or projection: the journal can't tell a bot's answer from a person's, so FORMAT_VERSION
   stays. The socket's new room commands go through WireSchemaTest and npm run gen.

 Frontend

 - Lobby (RoomPage): the host's "Add bot" on a free seat (a menu of presets, "Steady" by default), "Remove" on a
   bot's seat; a bot's seat shows its name, a "bot" chip and its preset, and no link to a user's page is broken
   (bots have pages). "Start" counts the bots and needs a human player among the seats.
 - Table (SessionPanel, PlayersPanel, InputPanel): a bot's seat shows the "bot" chip where a person's shows
   presence; the host's "Give to a bot" on a vacant seat and "Remove bot" on a bot's; anyone's "Take this seat" on a
   bot's seat; a seated player's "Leave and let a bot play"; the waiting line names the bot ("Bot Alpha decides").
   The VACATE vote isn't offered on a bot's seat.
 - Practice: "Practice against bots" on the play page (PlayPage): players and objective, then a lobby with the
   user seated and bots in the other seats, started at once (POST /api/practice: Lobby.host, addBot per seat
   and start in one request; it counts toward the user's 8 games like any other).
 - Sandbox: "Let the bot answer" answers the asked seat once through the bot, and shows the bot's reason (the
   sandbox sees everything anyway). It is the tool to look at a policy in a set-up position while the policies are
   written.
 - Wording inline where the room's wording is today, and in labels/results.ts for a bot's results.

 Behaviour

 What each policy does, with the side it plays for. "Stakes" are PositionValue differences of EffectTable rows in
 the current state, so the same card matters more when a resource is low. The ideas from the request are marked ★.

 Skill checks

 Situation: ★ Cards into a check
 Human: Enumerate the subsets of his matching cards; pick the one with the best P(pass)·V(pass) + P(partial)·V(partial) +
   P(fail)·V(fail) − cost(cards). A card's cost is its strength and its ability's value times a thrift that is high early (many
   jumps left) and low late, and zero for a card the Discard step would take anyway (over the hand limit).
 Hidden Cylon: Choose the outcome he wants by stakes; put in the least non-matching strength that flips the estimated result, in
   as few cards as the cover allows (what the Destiny cards and the other contributors can explain), and weigh each subset by the
   exposure it would add (the public suspicion model run on himself). When the check fails anyway or matters little, a low
   matching card or nothing, to look helpful.
 Revealed Cylon: At most 1 card (rule 6.1.2.3): his strongest non-matching card when the check matters to the humans, otherwise
   nothing.
 ────────────────────────────────────────
 Situation: ★ Important check
 Human: The stakes multiply everything: a fail that would empty a resource, damage the sixth location or end the boarding party
   track is worth spending the hand on, and over-spending for a margin against sabotage.
 Hidden Cylon: High stakes raise the sabotage he accepts and lower the stealth weight: a decisive check is worth being noticed.
 Revealed Cylon: Same, always.
 ────────────────────────────────────────
 Situation: Order of play
 Human: The first to play estimates the others from priors; the current player, last, knows how many cards everyone put in and
   fills the gap.
 Hidden Cylon: The last player knows the most: he sabotages exactly enough, and a lone contributor besides the Destiny never plays
   more non-matching cards than the Destiny could explain.
 Revealed Cylon: —
 ────────────────────────────────────────
 Situation: Treachery cards
 Human: Never into a check unless they count ("At Any Cost").
 Hidden Cylon: Only when Treachery is known to be in the Destiny deck (after "Psychological Warfare" or a fail that shuffles it
   in), when he reveals soon, or when the check decides the game.
 Revealed Cylon: Gladly: the strongest card.
 ────────────────────────────────────────
 Situation: "Investigative Committee" played
 Human: —
 Hidden Cylon: Plays like a human (or nothing): the cards are shown.
 Revealed Cylon: —
 ────────────────────────────────────────
 Situation: Cards before a check
 Human: "Investigative Committee" on a high-stakes check when a suspect still has to play; "Declare Emergency" when it flips the
   result and the stakes beat the card's value; "A Second Chance", "Support the People" and the others by the default (pass)
   unless the stakes are high.
 Hidden Cylon: Never helps; "Declare Emergency" only if passing hurts the humans.
 Revealed Cylon: —
 ────────────────────────────────────────
 Situation: Hopeless check
 Human: Puts in nothing (saves the cards), unless a partial pass is in reach.
 Hidden Cylon: Puts in a low matching card: help that costs nothing.
 Revealed Cylon: Nothing.

 Crisis Cards and choices

 - Crisis section (a skill check or its alternate instruction, or an event crisis' two sections): the human chooser
   takes the better expected value (the check through CheckOdds with everyone's expected help, the other section
   through its EffectTable row). A hidden Cylon takes the worse one only while the gap is small enough to look like
   a judgment call, the threshold falling as his exposure rises or the end nears; otherwise he takes the good one.
 - "Caprica" (revealed Cylon): draws two Crisis Cards and resolves the worse one for the humans; plays a Super Crisis
   Card when its stakes beat the crisis'.
 - Destination (Admiral): the card with the best V after its row and its distance, preferring distance while the
   resources hold and safety when one is low; a hidden Cylon Admiral takes the worst card within his deniability.
   The Mission Specialist's three cards the same way.
 - Targets of an effect (a miracle token, a Mutiny Card, "Interrogation", a player to discard or lose cards):
   humans pick the most suspicious who it hurts, Cylons the most valuable human (a title, a big hand).

 The Cylon reveal (hidden Cylon, at his Action step)

 Reveal when power(card, state) + revealedFuture − hiddenFuture is positive, with these overrides:

 - ★ It wins now: "Reduce Morale" at 1 morale (a reveal on his own turn ends it, and the end of the turn checks
   the resources), "Damage Galactica" with four locations damaged (he picks two of up to five tokens, and six damaged
   locations win at once).
 - ★ In the "Brig", the power doesn't resolve (rule 6.1.1), but the reveal gets him out with a Super Crisis Card:
   reveal when another player sent him there (an accusation: the humans suspect him and won't let him out), or
   when his chance to leave is low (the "Brig" check's CheckOdds with 1 card of his and the others' help scaled by
   their trust in him), or after a turn in it.
 - ★ When it matters: the power's value is read from the state: "Damage Galactica" grows with the damage already
   there, "Reduce Morale" as morale falls, "Decrease Jump Track" as the track nears a jump, "Send to Brig"/"Send to
   Sickbay" with the target's titles and hand (the Admiral or the President before a jump or a decisive check), "Place
   Centurion" with the centurions on the track.
 - Exposed: his exposure above BotTuning.revealPatience, a human has seen his Loyalty Card, or an "Airlock" or
   "Admiral's Quarters" check aimed at him is coming: reveal while the power still counts.
 - The end nears: from 6 distance (Kobol) or 8 (Earth), or when a resource is at 2 or less, the hidden future is
   short and the reveal's damage counts more.
 - Hold: while he holds a title he can misuse (Admiral's destinations, President's Quorum Cards, CAG), or his
   exposure is low and many checks are left, the hidden future wins.
 - An execution reveals him by the rules (RevealCylonOnExecutionEvent): he shows the card whose power he lost least.

 The "Brig", titles and accusations

 - Humans in the "Brig" try its check when their one card and the others' trust make it likely; a President plays
   Quorum Cards from there.
 - Humans accuse (the "Admiral's Quarters", the "Airlock", "Arrest Order", the President's targets) the most
   suspicious player once his suspicion passes BotTuning.accuse, and never a player they know to be human. They
   help a check that frees a trusted player and starve one that frees a suspect.
 - A hidden Cylon accuses rarely: only a human the table already suspects (so the accusation looks like theirs), or
   the Admiral or the President when his own exposure is high anyway.
 - Titles handed on by a card ("Assign Vice President", "Assign Arbitrator", ...) go to the least suspicious human;
   a hidden Cylon gives them to someone plausible, never to himself in an obvious way.
 - President: plays a Quorum Card when its value in the state (resources it restores, a suspect it arrests) beats
   keeping it, holds "Arrest Order" for a suspect; a hidden Cylon President sits on the useful cards.

 The turn

 - Threats first: each turn the bot ranks the dangers it sees (raiders next to civilian ships or vipers, heavy
   raiders and centurions, basestars, damaged locations, a resource at 3 or less, a jump track behind its threats) and
   scores each legal movement and action by how much of the top danger it removes, with the stakes of not acting.
 - Plans the turn as a pair: a movement is worth the best action at its destination less the Skill Card a move
   between ships costs; the bot chooses both at once and keeps the action as its intent.
 - Action values, one small function each: "Weapons Control" and "Command" (threat removed times the hit chance from
   the Attack Table), "Armory" (centurions), "Communications" (civilian ships in danger), "FTL Control" (jumping now:
   distance and threats escaped against the population roll), "Admiral's Quarters" (suspicion times what a Cylon in the
   "Brig" stops), "Research Lab", "Press Room", "President's Office", "Hangar Deck" (cards and launching), the "Action:"
   Skill Cards ("Executive Order" to the human best placed to act, "Launch Scout", "Repair", ...). Anything else gets a
   small default value, so the bot still acts.
 - Combat: a viper attacks the raider next to a civilian ship first, then heavy raiders, then basestars; it moves
   into an area where raiders threaten civilians; the Admiral nukes two basestars or a basestar about to hit Galactica
   hard; the CAG activates unmanned vipers by the same scores.
 - Hidden Cylon turns look like a human's: he mostly draws cards and moves plausibly, takes a weaker but plausible
   action against a threat, and keeps strong non-matching cards for checks.
 - Revealed Cylon turns: a Super Crisis Card at "Caprica" when it has one worth playing, otherwise the Cylon Fleet
   when raiders could hit civilians or vipers, "Caprica"'s two Crisis Cards, the "Human Fleet", the "Resurrection Ship"
   for a Super Crisis Card; Earth's "Hub Destroyed" and the Rebel Basestar on its side by the same scores.

 Cards and windows

 - Draws (a skill set's colours): the colours the remaining crises ask most (counted from SkillCheckType's colours,
   weighted by the Crisis deck), balanced against the hand; a hidden Cylon also keeps strong cards of colours the
   common checks don't count.
 - Discards: the lowest value first (strength, ability, colour need); a human gets rid of Treachery he can't use.
 - Interrupt windows: pass by default; "Strategic Planning" on a roll with large stakes (a nuke, "FTL Control"'s
   population, an attack on a basestar), "Calculations" when ±1 changes the outcome (the projection's changedByOne)
   and it matters, "Evasive Maneuvers" after a hit on his piloted viper, "Run Interference" when raiders threaten
   civilians, "Major Victory" when morale is below its top. A hidden Cylon plays them against the humans only when it
   is deniable or decisive, since the card shows once the window closes.
 - Character selection (setup and after an execution): balance the table (a pilot if nobody is one, a military or a
   political leader), within the pools the legal answers allow, the preset's taste breaking ties.
 - Personal Goals: revealed when the condition holds and no threat needs the action. Motive Cards: at once.

 The table's phase

 - Early (0 to 3 distance): thrift high, cards kept, threats handled cheaply.
 - Middle: the Sleeper Agent phase re-reads the bot's own Loyalty Cards (a bot that becomes a Cylon switches sides on
   the spot) and raises the prior suspicion of everyone.
 - Late (from 6 distance, Earth 8): thrift low, humans push the jump track and spend hands on checks; hidden Cylons
   reveal for damage.
 - Crisis of a resource (2 or less): every check whose fail touches it is decisive.

 Decisions

 1. Bots live in core (bot/), the backend only drives them. The arena measures them without Spring, and the
    projections, answers and enums are there. core stays without libraries.
 2. A bot reads only its seat's projection and its viewer's log. ArchitectureTest proves it by the packages
    ..bot.. may not depend on. Bots never see a hidden card, so a bot in a seat is fair to the table and to the seat's
    next holder.
 3. Bots answer only with the listed answers, through GameSessions.submit/choose with the state token, the
    event written by the codec as a client's. The journal can't tell a bot from a person: no new fact, no
    FORMAT_VERSION change.
 4. Heuristics, no search. One-step scores with closed-form odds and a memory folded from the log. Determinized
    search over hidden cards is left for later, if the arena shows heuristics fall short.
 5. The effects come from the engine, not from a second copy of the card text. EffectTable is generated by
    running each outcome through the real processors and checked in with a lock test.
 6. A bot's randomness is its own, seeded from the game, the seat and the journal's size; never
    Game.randomness().
 7. A bot is an app_user with a preset (app_user.bot), seven of them seeded by migration. Each bot seat is a
    different bot user, so the participant key, the seat history and the results need no change. Bot users skip
    GameLimit, aren't listed among the users, never vote and don't count among the voters.
 8. The host adds and removes bots, in the lobby and in a running game (a vacant seat only, or his removal leaves
    the seat vacant); a seated player may hand his own seat to a bot as he leaves; anyone may take a bot's
    seat as he would a vacant one.
 9. A game starts with at least one human player. If every seat later holds a bot, the game plays to its end.
 10. One pace for every visible bot answer (frakkin.bots.pace), whatever the bot thought, so timing tells
     nothing; tests run at 0.
 11. A bot never stalls a game: a fallback answers with the first listed answer, and the sweep wakes any game
     that waits for a bot without a task.
 12. Presets instead of difficulty levels: "Steady" (the default), "Bold", "Wary", and "Rookie" for new players.
 13. Bots don't chat.

 Phases

 Each phase ends green (./gradlew build; the fuzzer where it touches core; e2e where it touches the table), fixes
 the lines of CLAUDE.md and the agents/ topic files it makes wrong, and moves what it does in roadmap.md J to
 "Done already". A new topic file agents/bots.md (with its row in CLAUDE.md's table and packages.md's
 bot/) starts in phase 1 and grows with each phase.

 Phase 1: the bot's frame and the arena (core)

 - First, the leak: the projection's difficulty and partialPass count the cards before a check only once they are
   revealed (as miracleFrom does), with a GameProjectorTest case: a player still asked sees the printed
   difficulty while another lays "Jury Rigged" face down, and the reduction shows at the reveal. Check the other
   fields built from playedBeforeSkillCheck() the same way.
 - ShapedAnswer.fill(positions) in engine/answer (from the fixtures' Records), used by AnswerFinder too.
 - bot/: Bot, BotInput, BotAnswer (with its reason), answer handling (fill, covers, options with their
   decisions, the intent, the fallbacks), BotMemory folding the log (the counts per check, the "Brig" reasons, the
   seen cards; no suspicion yet), DefaultPolicy, BotTuning with the "Steady" preset.
 - The ArchitectureTest rules (what ..bot.. may not read; projection/ read only by ..bot..), and the Loyalty
   deck's composition moved to state.
 - The Answerer seam in Playout, the arena and bot-report.md.
 - Exit: DefaultPolicy bots in every seat play 1,000 seeded games per player count (3 to 7, Kobol and Earth) to an
   ending, with no fallback and no finding but the valid "Brig" stall.

 Phase 2: bot seats and the driver (backend)

 - V13__bots.sql, Lobby.addBot/removeBot, leave {toBot}, takeSeat on a bot's seat, start's human, the
   votes, GameLimit, /api/users, Room's bot, the room's commands.
 - GameAdvanced, GameSessions.botView, BotDriver with the pace, the cache of memories, the sweep and the start's
   wake; ActivityLog.
 - Tests: BotSeatsTest (adding and removing in a lobby and a running game, the hand-over to a bot, a takeover of a
   bot's seat, the start's human, votes without bots, GameLimit), BotDriverTest (a game of one AnswerFinder seat
   and three bots through GameSessions to its ending, with an eviction and a restart in the middle, a host's undo,
   a stale token, a policy that throws), BotLiveTest (bots and one socket client: the bots answer only when asked,
   after the pace).

 Phase 3: bots at the table (frontend)

 - The lobby's and the table's bot tools and chips, the waiting line, the results' names, "Practice against bots",
   the sandbox's "Let the bot answer".
 - Tests: RoomPage.test.tsx and unit tests of the table's seat tools; e2e: lobby.spec.ts adds and removes a bot
   and starts with two; a new bots.spec.ts plays a practice game for a few turns (the human answers, the bots answer
   by themselves) and hands a seat to a bot and back.
 - From here bots play legal, plain games; the next phases make them play well, each measured in the arena.

 Phase 4: evaluation

 - EffectTableGenerator, effects.txt, EffectTableTest; PositionValue; CheckOdds; Suspicion and the bot's
   exposure in BotMemory.
 - Unit tests on set-up projections (e.g. the stakes of "Water Sabotaged"'s fail at 8 food and at 2; the odds of a
   difficulty 10 check with 3 cards in), and the arena report's new columns (stakes per check, suspicion of the true
   Cylons against the humans over a game).

 Phase 5: skill checks and Crisis Cards

 - The skill check policies for each side, the cards before a check, "Declare Emergency", the Crisis section choice,
   "Caprica"'s choice.
 - Arena targets (first estimates, fixed after the first run): human bots pass the checks they can pass more often
   than DefaultPolicy at fewer cards per pass; hidden Cylon bots flip more high-stakes checks than low-stakes ones;
   "Steady" humans win more against DefaultPolicy Cylons than DefaultPolicy humans do.

 Phase 6: Cylons, the "Brig" and accusations

 - The reveal policy, the "Brig", accusations and titles handed on, the revealed Cylons' locations and Super Crisis
   Cards, the Cylon Leaders' side and Motive Cards, the execution's card.
 - Arena: reveal reasons and timings, hidden Cylons brigged before their reveal, wins from a reveal.

 Phase 7: the turn, combat, titles and cards

 - Threats, the movement and action pair, the action values, combat and the nuke, the CAG, destinations, the
   President's Quorum Cards, draws, discards, interrupt windows, character selection, Personal Goals.
 - Arena: the share of decisions reaching DefaultPolicy falls to the rare kinds, listed in the report.

 Phase 8: tuning and the presets

 - Tune BotTuning's defaults in the arena (a coordinate search over a few weights, run by hand, not at runtime),
   set the presets, and fix the arena's targets: with "Steady" in every seat, both sides win often (a band such as
   35% to 65% for the humans, to confirm against the first runs); "Rookie" loses clearly to "Steady".
 - CLAUDE.md ("Status": bots built; "Next"), roadmap.md (J out; I, K, M and N's references to the bots), the
   /roadmap page (J reached), and this file deleted, its decisions living on in CLAUDE.md and agents/bots.md.

 Open questions

 1. Who controls bots in a running game: the host alone plus a player for his own seat (decision 8), or also a
    vote of the seated players (the existing vote with a new kind, the host's vote passing at once)?
 2. Taking a bot's seat: anyone, like a vacant seat (decision 8), or only with the host's or the table's consent?
 3. Difficulty: presets only (decision 12), or an explicit level picked with the bot?
 4. Names: neutral call signs ("Bot Alpha"...) or names with the presets in them ("Steady Bot")?
 5. Practice games in the site's records: like any game (as planned), or left out of SiteHistory.lastGame?

 Not in this plan

 - Search: determinization over hidden cards, rollouts, learning from games. The arena's numbers decide whether a
   later plan needs them.
 - Bots that chat, explain themselves to the table, or answer accusations.
 - Bots in ranked games and tournaments (roadmap open question 3), the clock's fallback (K), the silent seat by email
   (I) and the tutorial (M): they use these bots later.
 - A "hint" for human players from the bot of their own seat.
 - New Caprica, the Ionian Nebula, variants (G): the bots play what core plays.
 (a preset's name, default for DefaultPolicy, or random for the fuzzer's AnswerFinder)
 plays seeded games with a policy per side (each seat asks its own projection which side it is on, so the split is
 fair), building each seat's projection and log at each pause like the backend does. It reuses the fuzzer's playout
 loop (which gets an Answerer seam per seat, AnswerFinder being the fuzzer's), its restores, its Endings and
 the GameReport of each game (who was a Cylon, the turn he revealed, cards into checks), and writes bot-report.md
 (between markers, like fuzzer-report.md)
   - rematch seats the bots again with the people. The seat_holder.reason check (if the migrations have one) takes
     REMOVED and REPLACED.
   - start needs at least one human player. Bots never vote and don't count among the voters. A running game whose
     seats are all bots plays on to its end.
   - Room gets the bots: Participant.bot
