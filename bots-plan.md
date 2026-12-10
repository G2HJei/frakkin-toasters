 Bots plan (roadmap J)

 Status (2026-12-10): phases 1 to 7 done; the user asked for every phase, each committed when it's done. The open
 questions are answered (decisions 8, 9, 12, 14 and 15). Phase 7 is CardsPolicy, SetupPolicy, CombatPolicy,
 JumpPolicy, AbilityPolicy and TurnPolicy (with ActionValues and Board), every interrupt window in InterruptPolicy,
 and the arena's table of the kinds the default policy still answers (agents/bots.md).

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
   - The decks: 35 cards per colour with strengths 0 to 6 (a mean of about 2.2), Treachery 26 cards (about 2), the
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
   processors on a small TestHarness game, averages a die roll over its eight faces, takes a decision inside an
   effect by its first legal answer, and diffs the game before and after. An effect that reads the state ("Low
   Supplies" looks at the food, "Deceitful" changes discards) is measured in one standard mid-game state, so the table
   is an estimate, which is all a heuristic needs. It writes
   core/src/main/resources/bot/effects.txt; EffectTableTest fails while the file is stale (like FormatLockTest,
   rerun with -DupdateEffects=true). The card text stays in the followup builders, and a card fixed there changes
   the table in the same change.
 - PositionValue: V(state) for the humans, from the projection: each resource through a concave curve with a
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
   - ◆ the Sleeper Agent phase: what a player did before it counts less after it (a new Loyalty Card may have
     turned him), and a player who helped before it and holds back after it is suspect;
   - ◆ a player who draws a colour (his skill set, or the deck the log shows him choosing) and keeps it out of the
     checks that count it, e.g. a Politics drawer who never plays an "Investigative Committee" on a decisive check;
     a choice of deck against the coming checks ("Delusional Intuition" drawing Piloting before a Politics check);
   - ◆ an "Executive Order" or a once-per-game ability spent to little effect when a better use was on the board;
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
 │ D ChooseCrisisTargetEvent, the "Admiral's Quarters" and "Airlock" targets,                │ TargetPolicy             │ 6     │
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
 │ RevealMotiveCardEvent (the only AnytimeEvent)                                             │ MotivePolicy (at once)   │ 6     │
 ├───────────────────────────────────────────────────────────────────────────────────────────┼──────────────────────────┼───────┤
 │ everything else                                                                           │ DefaultPolicy            │ 1     │
 └───────────────────────────────────────────────────────────────────────────────────────────┴──────────────────────────┴───────┘

 BotTuning and personas

 A record of weights and thresholds: the resource curves, helpRate, card thrift (keep cards early, spend late),
 risk appetite, sabotage boldness, stealth (how much exposure costs a hidden Cylon), reveal patience, the quiet
 turns after the Sleeper Agent phase before an untitled Cylon reveals, the suspicion needed to accuse, and the
 temperature. A few named presets ("Steady", "Bold", "Wary", and "Rookie" with a high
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

 - Bot users. A bot is an app_user row with bot set to its preset (migration V23__bots.sql: the column, and six
   bot users per preset named after it, "Steady Bot 1" to "Steady Bot 6", "Bold Bot 1" and so on, no identity, no
   email; a person who already holds one of these names, case ignored, is first renamed as Users renames a taken
   default name, and a rename to one is refused like any taken name). The participant key (game, user) then needs
   nothing new: each bot seat is a different bot user, and six of a preset cover a table of one person and six bots
   (decision 9). GameLimit skips bot users, GET /api/users leaves them out, and a bot's page (/users/{id}) shows its
   record, which makes each preset's results visible for free.
 - Lobby and seats (Lobby, each a room command over the socket, the room re-sent to everyone):
   - The host controls every bot (decision 8): only he adds and removes them, and the one bot command of anyone
     else is leave {toBot}, for his own seat.
   - addBot {preset?}: the host seats a free bot user of the preset in the lobby's next free seat, or in a vacant
     seat of a running game (takeSeat's path, seat_holder row as usual). A lobby takes at most six bots, as a game
     needs a person (decision 9).
   - removeBot {playerNumber}: the host takes a bot out of a lobby, or out of a running game, whose seat becomes
     vacant (seat_holder.reason REMOVED), and the game waits there until someone takes it or the host seats
     another bot.
   - leave {toBot: true, preset?}: a seated player of a running game leaves (LEFT, staying as an observer as today)
     and a bot takes his seat at once. He asks nobody: no vote, no host. To play the seat again he needs the host to
     remove the bot, and then takes it back like any vacant seat (as today, the only seat of the game he may take).
   - takeSeat isn't offered on a bot's seat, and is refused there as on any held seat ("The seat is taken": the
     bot's participant row holds it). A bot's seat becomes free only through removeBot.
   - A bot that leaves a seat leaves the game (its participant row goes; a bot never observes), and the rule "only
     your own seat back" doesn't apply to bots, whose memory belongs to the seat, not to the bot user. addBot picks a
     bot user that hasn't held a seat of the game when there is one, so the names don't wander between seats.
   - rematch seats the bots again with the people. V23 adds REMOVED to seat_holder.reason's check (LEFT,
     VOTED_OUT, KICKED and BANNED today).
   - start needs at least one human player. Bots never vote and don't count among the voters.
   - No person, no game: a command that empties the last seat a person holds in a running game (leave,
     leave {toBot}, a VACATE vote, the host's kick or ban) also abandons the game, as a passed ABANDON vote does
     (GameSessions.abandon, EndReason.ABANDONED, nothing revealed); Lobby's Change then carries both the disconnect
     and the abandon. A person who is only disconnected still holds his seat, so the bots wait for him as for anyone.
     The frontend warns the last person before he confirms (Frontend). Only the arena, which has no backend, plays
     games of bots alone.
   - Room gets the bots: Participant.bot (the preset, null for a person). online stays the people with a
     socket; the frontend draws a bot chip from bot where it draws the presence dot, and never calls a bot away.
 - BotDriver. GameSessions publishes GameAdvanced(gameId, sequence, asked) after each command that changed
   the game (start, answer, anytime event, undo; a plain Spring event, like RoomChanged; under the lock its listener
   only queues, as the lock is reentrant and a submit there would nest in it). BotDriver keeps the bot seats of each
   running game (from Seats, refreshed on RoomChanged, which also wakes a bot just seated where the game waits and
   drops the seats of a game that ended or was abandoned),
   and for each bot seat the game asks (waiting_for_player_numbers, or a Cylon Leader bot's anytime answers)
   schedules one task on a bot executor (virtual threads, at most one task per seat):
   a. after frakkin.bots.pace (1.5 s by default, 0 in the tests; the same for every decision, so the time a bot
      takes says nothing about its hand), it asks GameSessions.botView(id, viewer, fromSequence): the token, the
      projection and the log since the bot's last sequence, under the lock. It records what it hands out as a
      connection's frames do (GameSession.published), so seesTheSame keeps a bot's token good while another
      player answers in secret, exactly as for a person;
   b. it updates the seat's BotMemory (kept in a Caffeine cache per game and seat; a miss or a sequence that went
      back, after an undo, rebuilds it from sequence 0) and calls Bot.answer, off the lock;
   c. it answers through GameSessions.submit/choose with that token, the event written by JournalCodec as a
      client's would be. A STALE rejection (someone answered first) drops the task; the next GameAdvanced asks
      again. Any other rejection is a bot bug: logged with the game id and position, and the seat answers with its
      first listed answer instead (a shape's example, option 0), so a game never waits on a bot.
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
   presence; the host's "Give to a bot" on a vacant seat and "Remove bot" on a bot's; a seated player's "Leave and
   let a bot play" (a menu of presets); the waiting line names the bot ("Steady Bot 1 decides"). Neither "Take this
   seat" nor the VACATE vote is offered on a bot's seat.
 - The last person: when the user is the only person seated in a running game, the confirmation of "Leave" and of
   "Leave and let a bot play" says that the game is abandoned for everyone, the bots not playing on alone; so do the
   host's kick, ban and VACATE on the last person's seat. The page reads it from the room's seats; the backend
   abandons the game whatever the page knew.
 - Practice: "Practice against bots" on the play page (PlayPage): players and objective, then a lobby with the
   user seated and bots in the other seats, started at once (POST /api/practice: Lobby.host, addBot per seat
   and start in one request; it counts toward the user's 8 games like any other).
 - Sandbox: "Let the bot answer" answers the asked seat once through the bot, and shows the bot's reason (the
   sandbox sees everything anyway). It is the tool to look at a policy in a set-up position while the policies are
   written.
 - Wording inline where the room's wording is today, and in labels/results.ts for a bot's results.

 Behaviour

 What each policy does, with the side it plays for. "Stakes" are PositionValue differences of EffectTable rows in
 the current state, so the same card matters more when a resource is low. The ideas from the request are marked ★,
 those from two BoardGameGeek threads ("How to get good as a Cylon?" and "A comprehensive strategy guide to
 Battlestar Galactica: The Boardgame") ◆. Their advice that works by talking to the table doesn't apply: bots don't
 chat (decision 13), so only what a bot does says anything.

 Skill checks

 Situation: ★ Cards into a check
 Human: Enumerate the subsets of his matching cards; pick the one with the best P(pass)·V(pass) + P(partial)·V(partial) +
   P(fail)·V(fail) − cost(cards). A card's cost is its strength and its ability's value times a thrift that is high early (many
   jumps left) and low late, and zero for a card the Discard step would take anyway (over the hand limit).
 Hidden Cylon: Choose the outcome he wants by stakes; put in the least non-matching strength that flips the estimated result, in
   as few cards as the cover allows (what the Destiny cards and the other contributors can explain), and weigh each subset by the
   exposure it would add (the public suspicion model run on himself). When the check fails anyway or matters little, a low
   matching card or nothing, to look helpful.
 Revealed Cylon: At most 1 card (rule 6.1.2.3): his strongest non-matching card when the check matters to the humans and is
   close (◆ not won or lost without it), otherwise nothing.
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
 ────────────────────────────────────────
 Situation: ◆ Picking the battles
 Human: The table draws about a hand a turn and can't pass every check: one whose pass gains little and costs many cards is let
   go (nothing in), and so is one that passes only if every hand empties into it, which is a sabotage's or a reveal's best
   moment. While a revealed Cylon holds a Super Crisis Card, the humans keep enough cards between them to meet it.
 Hidden Cylon: Over-helps where nobody can blame him: pours his matching cards into a check that passes anyway, so the cards the
   next check needs are gone and his empty hand is his excuse.
 Revealed Cylon: —
 ────────────────────────────────────────
 Situation: ◆ Enough is in
 Human: Once CheckOdds makes the pass likely with the cards already in, the next human adds nothing: fewer contributors keep
   the cards for later and leave a sabotage fewer suspects.
 Hidden Cylon: —
 Revealed Cylon: —
 ────────────────────────────────────────
 Situation: ◆ A sabotage worth its cover
 Human: —
 Hidden Cylon: No petty sabotage: one non-matching card narrows the suspects, so he sabotages only where the stakes pay for the
   exposure it adds. When he does, the result he wants holds by 3 or more, out of reach of "Declare Emergency"'s 2; his
   non-matching cards are of colours many seated characters draw (the skill sets are public), so the suspicion spreads; and
   what he gives besides is many weak matching cards, which look like a lot of help.
 Revealed Cylon: —
 ────────────────────────────────────────
 Situation: ◆ The crisis before his turn
 Human: —
 Hidden Cylon: When he plays next and means to reveal at his own Action step, he sabotages this turn's crisis with everything
   that fits: the cover he spends is cover he gives up anyway.
 Revealed Cylon: —
 ────────────────────────────────────────
 Situation: ◆ His Super Crisis Card
 Human: As any check, with the stakes of the card's fail.
 Hidden Cylon: Keeps a strong card of a colour his Super Crisis Card's check counts against, for the day he reveals.
 Revealed Cylon: Plays it when the humans' hands are thin (the hand counts are public) and its check can be failed; keeps a
   card of a colour that check counts against to put in.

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
 - ◆ Distance first: every extra jump cycle brings its crises and attacks, so a human Admiral takes a 3-distance card
   over a safe short one even at a cost ("Cylon Ambush" too, unless vipers or pilots are short), aiming at 5 or 6
   distance by the Sleeper Agent phase. A hidden Cylon Admiral mostly picks well, since a run of short destinations is
   evidence (Suspicion), and spends his choice once, on the worst card, when his exposure is already high and he
   reveals at his next Action step.
 - ◆ Looking at a deck ("Recon" at the end of Boomer's turn, "Launch Scout"): a human sends a card worse than the
   deck's average to the bottom (a short destination, a costly crisis) and leaves a good one on top; a Cylon does the
   opposite, a hidden one only while it stays deniable.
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
 - ◆ The hidden future is worth only the harm he does while hidden: a turn spent looking human helps the humans, so
   hiddenFuture counts the sabotage his position allows (a title, his skill set against the coming checks), not the
   trust he builds, which the Sleeper Agent phase wipes anyway. A power that does moderate damage now beats waiting
   for a perfect moment that may not come.
 - ◆ Nobody has revealed: a few turns into the Sleeper Agent phase (BotTuning.quietTurns) with no revealed Cylon,
   a hidden Cylon without a title reveals: a revealed Cylon and a hidden one do more than two hidden ones, and a
   partner with a title can then stay hidden. One with a title holds (above).
 - ◆ Given an "Executive Order": the humans count on what he does with it, which makes it his best moment. He spends
   the first action on harm they don't expect (civilian ships towards raiders at "Communications", vipers away from
   a fight) and reveals with the second when the reveal is among the answers; or, still hidden, spends both to little
   effect when the harm would be traced to him.
 - ◆ Next to his partner: when he knows the other Cylon (he saw his Loyalty Card) and they play one after the other,
   the earlier one reveals first and the other follows on his turn: two powers in a row.
 - ◆ Asked to save the day: when only his once-per-game ability (or, as Admiral, a nuke) would save a resource,
   he reveals instead of spending it.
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
 - ◆ Loyalty looks ("Cylon Detector", "Visions", the Quorum Cards that show a Loyalty Card): a human looks at the
   President first (a Cylon President with "Arrest Order" and "Presidential Pardon" is the humans' worst case), then
   the Admiral, then the most suspicious; before the Sleeper Agent phase only when a title holder is suspect now,
   since the answer may not last. A Cylon who looks and finds his partner never accuses him and never sends him to
   the "Brig"; one who finds a human acts against him only where the table already suspects him.
 - ◆ A revealed Cylon's Loyalty Cards (GiveLoyaltyCardsEvent, rules 6.1.1, 7.1): to the Admiral or the President,
   whatever they say: a "You Are a Cylon" turns the strongest seat, and any other card brings suspicion where it
   costs the humans most.
 - ◆ "Executive Order": a human gives it to the trusted player whose two actions remove the most danger (a pilot at
   "Command" activates four vipers, "Weapons Control" twice against a basestar, the "President's Office" twice), never
   to a suspect, for whom two actions are the moment to strike.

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
 - ◆ Calm turns: with no danger on the board, the humans scout (the Destination deck first, "Launch Scout" with a
   "Strategic Planning" when they have one), push the jump track and draw, rather than take a low-value action.
 - ◆ "FTL Control": the humans jump early whenever the population the roll may cost is affordable, since a jump
   skips a whole cycle of crises; keeping population out of danger keeps that option open.
 - Hidden Cylon turns look like a human's: he mostly draws cards and moves plausibly, takes a weaker but plausible
   action against a threat, and keeps strong non-matching cards for checks.
 - ◆ A hidden Cylon wears down the resource his position controls, each loss one a human could have chosen: as
   Admiral the fuel (the destinations' costs), as President the morale and food (the Quorum Cards he doesn't play), as
   a pilot the population (civilian ships left to the raiders). He switches to another resource once one is low.
 - ◆ Plausibly useless: a hidden Cylon's "Executive Order" goes where it does little, his "Launch Scout" risks a
   raptor without "Strategic Planning", and a pilot of his doesn't save his own viper with "Evasive Maneuvers".
 - Revealed Cylon turns: a Super Crisis Card at "Caprica" when it has one worth playing, otherwise the Cylon Fleet
   when raiders could hit civilians or vipers, "Caprica"'s two Crisis Cards, the "Human Fleet", the "Resurrection Ship"
   for a Super Crisis Card; Earth's "Hub Destroyed" and the Rebel Basestar on its side by the same scores.
 - ◆ A revealed Cylon picks one way to win at his reveal and sticks to it while it holds: with Cylon ships on the
   board and population low or Galactica damaged, the "Cylon Fleet" every turn; with morale or food lowest, the
   Crisis Cards of "Caprica", whose extra crises also wear down the humans' hands. The "Resurrection Ship" trades his
   Super Crisis Card only early in the game, or when his card can't hurt the humans now.
 - ◆ A revealed Cylon's draws: Treachery, which counts against nearly every check, or else the colour the coming
   checks count against most.

 Cards and windows

 - Draws (a skill set's colours): the colours the remaining crises ask most (counted from SkillCheckType's colours,
   weighted by the Crisis deck), balanced against the hand; a hidden Cylon also keeps strong cards of colours the
   common checks don't count.
 - Discards: the lowest value first (strength, ability, colour need); a human gets rid of Treachery he can't use.
 - Interrupt windows: pass by default; "Strategic Planning" on a roll with large stakes (a nuke, "FTL Control"'s
   population, an attack on a basestar), "Calculations" when ±1 changes the outcome (the projection's changedByOne)
   and it matters, "Evasive Maneuvers" after a hit on his piloted viper, "Run Interference" when raiders threaten
   civilians, "Major Victory" when morale is below its top. A hidden Cylon plays them against the humans only when it
   is deniable or decisive, since the card shows once the window closes; ◆ the helpful ones he leaves to others.
 - ◆ Before the Sleeper Agent phase a "You Are Not a Cylon" bot may still become one (his chance from the Loyalty
   deck's cards left): he pays for actions with weak cards and keeps the strong and rare ones, and he keeps his
   once-per-game ability for a resource or a decisive check in danger. After it, a human uses that ability as soon as
   it fits, never saving it for a day that may not come, and the Admiral's nukes alike.
 - Character selection (setup and after an execution): balance the table (a pilot if nobody is one, a military or a
   political leader), within the pools the legal answers allow, the preset's taste breaking ties. ◆ The table wants
   one Engineering drawer for repairs, and a second political leader adds little.
 - ◆ Abilities with a choice: Leoben's Destiny swap lays low cards of the colours most checks count for a human, and
   non-matching ones for a Cylon, and the bot remembers what it laid (BotMemory), which CheckOdds then uses; Kat's
   "Hotshot" keeps its piloting cards for heavy raiders, centurions and decisive rolls rather than raiders, which a
   die hits easily.
 - Personal Goals: revealed when the condition holds and no threat needs the action. Motive Cards: at once.

 The table's phase

 - Early (0 to 3 distance): thrift high, cards kept, threats handled cheaply.
 - Middle: the Sleeper Agent phase re-reads the bot's own Loyalty Cards (a bot that becomes a Cylon switches sides on
   the spot) and raises the prior suspicion of everyone.
 - Late (from 6 distance, Earth 8): thrift low, humans push the jump track and spend hands on checks; hidden Cylons
   reveal for damage.
 - Crisis of a resource (2 or less): every check whose fail touches it is decisive.
 - ◆ Fuel is counted against the jumps still to make (PositionValue): the jumps spend it at a known pace, so a fuel
   lost to anything else weighs more than its number, and two such losses can put the last jump out of reach.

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
 7. A bot is an app_user with a preset (app_user.bot), six per preset seeded by migration. Each bot seat is a
    different bot user, so the participant key, the seat history and the results need no change. Bot users skip
    GameLimit, aren't listed among the users, never vote and don't count among the voters.
 8. The host controls every bot: he adds them, in the lobby and in a running game's vacant seats, and removes them,
    which leaves a running game's seat vacant. A seated player may hand his own seat to a bot as he leaves, without
    asking anyone; that is the only bot command of anyone but the host, and there is no vote about bots. Nobody
    takes a bot's seat: the host removes the bot first, and the vacant seat is then taken like any other.
 9. A game starts with at least one human player, and a running game whose seats are all bots or vacant is
    abandoned at once, as a passed ABANDON vote would abandon it. Whoever is about to empty the last seat a person
    holds (leaving, or the host's kick, ban or VACATE) is told so before he confirms. Only the arena plays games of
    bots alone.
 10. One pace for every visible bot answer (frakkin.bots.pace), whatever the bot thought, so timing tells
     nothing; tests run at 0.
 11. A bot never stalls a game: a fallback answers with the first listed answer, and the sweep wakes any game
     that waits for a bot without a task.
 12. Presets only, no difficulty levels: "Steady" (the default), "Bold", "Wary", and "Rookie" for new players.
 13. Bots don't chat.
 14. A bot's name carries its preset ("Steady Bot 1"), so the table sees how each bot plays.
 15. Practice games are games like any other: they count toward the user's 8 games, show in the players' pages and
     results, and can be the site's last game (SiteHistory.lastGame).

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

 - V23__bots.sql, Lobby.addBot/removeBot, leave {toBot}, the abandon when no person is seated, start's human, the
   votes, GameLimit, /api/users, Room's bot, the room's commands.
 - GameAdvanced, GameSessions.botView, BotDriver with the pace, the cache of memories, the sweep and the start's
   wake; ActivityLog.
 - Tests: BotSeatsTest (adding and removing in a lobby and a running game, only by the host, the lobby's six bots,
   the hand-over to a bot, takeSeat refused on a bot's seat and allowed once the host removed the bot, the abandon
   when the last person leaves, hands his seat to a bot, is voted out, kicked or banned, and none while he is only
   disconnected, the start's human, votes without bots, GameLimit, the bot names a rename can't take),
   BotDriverTest (a game of one AnswerFinder seat
   and three bots through GameSessions to its ending, with an eviction and a restart in the middle, a host's undo,
   a stale token, a policy that throws), BotLiveTest (bots and one socket client: the bots answer only when asked,
   after the pace).

 Phase 3: bots at the table (frontend)

 - The lobby's and the table's bot tools and chips, the waiting line, the last person's warning, the results' names,
   "Practice against bots", the sandbox's "Let the bot answer".
 - Tests: RoomPage.test.tsx and unit tests of the table's seat tools (no "Take this seat" on a bot's seat, the last
   person's warning); e2e: lobby.spec.ts adds and removes a bot and starts with two; a new bots.spec.ts plays a
   practice game for a few turns (the human answers, the bots answer by themselves), hands a seat to a bot, has the
   host remove it and takes the seat back, and leaves a practice game as its last person, which abandons it.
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

 - The reveal policy, the "Brig", accusations and titles handed on, the revealed Cylons' locations, way to win and
   Super Crisis Cards, the loyalty looks and the Loyalty Cards a revealed Cylon hands on, the Cylon Leaders' side and
   Motive Cards, the execution's card.
 - Arena: reveal reasons and timings, hidden Cylons brigged before their reveal, wins from a reveal.

 Phase 7: the turn, combat, titles and cards

 - Threats, the movement and action pair, the action values, calm turns and "FTL Control", combat and the nuke, the
   CAG, destinations and the looks at a deck, "Executive Order"'s target, the President's Quorum Cards, draws,
   discards, interrupt windows, once-per-game abilities, character selection, the abilities with a choice, Personal
   Goals.
 - Arena: the share of decisions reaching DefaultPolicy falls to the rare kinds, listed in the report.

 Phase 8: tuning and the presets

 - Tune BotTuning's defaults in the arena (a coordinate search over a few weights, run by hand, not at runtime),
   set the presets, and fix the arena's targets: with "Steady" in every seat, both sides win often (a band such as
   35% to 65% for the humans, to confirm against the first runs); "Rookie" loses clearly to "Steady".
 - CLAUDE.md ("Status": bots built; "Next"), roadmap.md (J out; I, K, M and N's references to the bots), the
   /roadmap page (J reached), and this file deleted, its decisions living on in CLAUDE.md and agents/bots.md.

 Not in this plan

 - Search: determinization over hidden cards, rollouts, learning from games. The arena's numbers decide whether a
   later plan needs them.
 - Bots that chat, explain themselves to the table, or answer accusations.
 - Bots in ranked games and tournaments (roadmap open question 3), the clock's fallback (K), the silent seat by email
   (I) and the tutorial (M): they use these bots later.
 - A "hint" for human players from the bot of their own seat.
 - New Caprica, the Ionian Nebula, variants (G): the bots play what core plays.
