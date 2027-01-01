# Projections

`projection/` holds what each `Viewer` (`PlayerViewer(n)`, `Observer`, a sandbox's user `Sandbox` or anyone else at a
sandbox, `SandboxObserver`, who sees what its user sees: `Viewer.seesEverything`) may know. Projections are data, not text:
the frontend owns the wording.

- `GameProjection.of(view, pendingInput, viewer)` is the game. The `options` and the `playerBans` (empty until the
  bans are revealed: a `BanPicked` shows to its player alone) are everyone's, but for `GameOptions.startAsCylon`, which no viewer gets, here or in the update of `GameStarted`. What
  lies open on the table is public: the boards list
  only the locations in play (`GameView.inPlay`), and `rebelBasestar` is `null` until the Rebel Basestar is in play,
  then its marker's side and its locations. Under Earth `demetrius` lists Demetrius' locations and `missions`
  (`MissionsProjection`) the card on "Active Mission" with its side and outcome, the cards reached and the Mission
  discard pile, all face up; both are `null` in a Kobol game. Under the Ionian Nebula `ionianNebula`
  (`IonianNebulaProjection`, `null` otherwise) counts the trauma pool and lists the locations that hold a token, its
  kind only to a viewer who sees everything, and the allies (`AllyProjection`: the card, its location, whether a token
  lies on it and who placed it; the token's kind only to its placer), the allies out of the game (`alliesOut`, face
  up); `TurnProjection.allyEncounter` holds the ally the current player encountered this turn and its revealed token;
  each player's `trauma` is a
  `HiddenCards<TraumaToken>`; and `crossroads` (`CrossroadsProjection`, `null` until the phase): its step, the
  Leaders' sides and a `CrossroadsSeat` per seat, whose card and token show to their player and to everyone once
  revealed. `PlayerProjection.eliminated` marks an eliminated seat, which stays in `players` without a `character`:
  `eliminatedCharacter` is the one he left with.
  `GameReport.PlayerReport.eliminated` marks him in the results. The Ally and Crossroads
  decks are in `decks` only in an Ionian game, as the Mission deck only in Earth's and the set-aside New Caprica Crisis
  deck (`NEW_CAPRICA_CRISIS`) only in New Caprica's. Under New Caprica `newCaprica`
  (`NewCapricaProjection`, `null` otherwise) holds the phase's step (`null` before it), the board's locations in play,
  the occupation forces on each location of their track and in the supply, and the Locked and Prepared Civilian Ships
  as `CivilianShipStack`s: their sizes for everyone, their ships top first only to a viewer who sees everything, as
  they lie face down, and the ships the viewer looked at, without their places
  ([new-caprica.md](new-caprica.md#what-each-viewer-sees)).
  `GalacticaProjection.colonialOneDestroyed` reads `GameView.colonialOneDestroyed()`. A hidden card is a
  count (a face down Skill Card doesn't show its color either, in a hand or in a skill check), and a field holding
  cards is `null` for a viewer who may not see them (`SkillHand`, `HiddenCards<T>`). `GameProjector`'s javadoc lists the rules: hands, Loyalty and other
  player cards, the President's Quorum hand (the Quorum Cards in play are public), looked-at Loyalty Cards and civilian
  ship cargo, face down discard piles (`Disclosure.FACEDOWN_DISCARDS`; of any discard pile only the top card shows,
  `DeckProjection.discardTop`, to a sandbox and once the game has ended too), cards played before a skill check, an open
  interrupt window's cards (the others count them in the hand), the pending input (backend decision 6) with its
  `Topic` (`GameProjection.of(view, pendingInput, pendingScope, viewer)`: the event that queued it, a `SecretEvent` only
  to its actor and its fields only when public, as the log shows the scope; a secret input is a `Waiting` with its topic
  and no player, as one event asks every player it asks; a set of decisions shows each of its players his own decision, a
  sandbox the first one left, and everyone else, a player of it who has answered too, a `Waiting` where it is secret and
  a `WaitingFor` with all the `players` left where it is open, for which `picks` (`PicksAtOnce`, `null` at any other
  pause) shows every viewer the same: each player the set asks, in turn order, whether he has `picked`, and the colors
  he draws or the cards he discards; the others don't see
  a choice's options, only the character abilities and the Quorum Cards in play among them, which lie open on the table
  (`WaitingFor.offers`, a `PublicOffer` each: the event that uses it, and whether he may go on without it. Only a
  `PlayerEvent` with a `@Source` is a use, `EventSources.usedWith`: the event that goes on without it, e.g.
  `ForcedDiscardEvent`, names nobody); a sandbox's
  observer answers nothing, so he gets a `WaitingFor` that names the seat its user answers, a secret input's too) and with its legal
  answers (`Decide.answers`, and `Choose.answers`: an `OptionAnswers` per option that asks the chooser a decision at
  once, e.g. the action of the Action step) and the pass the auto-pass toggles would give (`Decide.pass`, the answer;
  `Choose.passOption`, the option's index; `null` where nothing is to pass), what a player may do at any pause (`anytime`: an `AnytimeAnswers` per
  player the viewer acts for who can do something, his own, a sandbox's every player's, none to its observer; empty
  once the game has ended), the cards a seat's player may choose ahead for the skill check under way (`cardsAhead`,
  `CardsAheadAnswers`: the legal answers of his queued decision and the cards he chose, none for who can put no card in,
  from `GameEngine.cardsAhead`
  through `GameProjection.of(…, cardsAhead)`; only to him, not to a sandbox's user, who answers each decision as it
  comes), and everything once the game has ended. The Mutineer card is faceup once held ("immediately reveal this card").
- `LiveUpdateProjection.of(journal, times, from, viewer)` is what happened: the scopes (`ScopeLog`: actor, event type,
  its fields when public, the facts, `automatic` for the only answer the engine took, which only its actor sees: that
  it was his only one can tell what he holds, and `at`, the time of the entry it begins with, from the `times` the
  backend stored beside the journal: the engine has no clock, so without them it's `null`), the choices (`ChoiceLog`)
  and the traces of undos (`UndoLog`), of the host's reveals (`WaitRevealedLog`: whom a secret pause waited for, to
  everyone; the pause's `Waiting` still names nobody, or its change would tell when he answered) and of added time
  (`TimeAddedLog`), each with the `at` of its entry. `entriesBefore` places the chat between them: how many entries of
  the viewer's log come before a point of the journal. `LiveUpdateProjector` has an exhaustive switch over every
  fact, so a new fact doesn't compile until it has a rule. A fact the viewer may not see becomes `Hidden` (a count;
  the log names the color of a draw by the Skill Card deck it came from). A shuffle never shows its order, a draw only a count. The scope of a `SecretEvent` shows only to its actor until it plays a card face up
  (`Disclosure.isSecret`): a pass, a card played face down or an ability stays hidden, a "Declare Emergency" shows.
  Followups never show. It reads the whole journal, e.g. for who was President when a Quorum Card was drawn, and for
  the cards played before the active skill check: the `Shown` of `PlayedBeforeRevealed` names them by who played them
  (`revealed`, from the check's `CardsPlayedBefore` facts), so the log can say what the reveal showed.
- `InterimProjection.of(journal, from, viewer, update)` is the game between the lines of an update, so the table can
  show each line of the log with the game it tells: after the first `facts` facts of the update's entry `entry`, only
  the components that `changed` (their names, since the wire leaves an empty value out). `InterimProjector` replays the
  journal up to the update, applies its facts one by one and projects at the cuts: where an entry the viewer sees
  ends, and inside one between two changes of the board the log tells apart (`boardChange`). Nowhere else: in the middle
  of an entry the state may be one the projection can't show (a skill check whose target isn't chosen yet). An entry
  the viewer doesn't see makes no game, or the game would tell of it: what it changed shows with the next entry he sees. The
  games never hold what the viewer is asked or may do (`GameProjection.withoutOffers`), and the one the update ends
  with isn't among them: it is the next `GameProjection`.
- `GameReport.of(journal)` tells a finished game whole, for its results (empty while it goes on): the winner and
  winners, every player's character (and the ones he lost), all his Loyalty and Motive Cards, whether he ended a Cylon
  (a Cylon Loyalty Card, hidden or revealed, or a Cylon Leader, infiltrating or not: not the rules' `isHuman`), the
  turns he got that card and revealed it, his statistics (`PlayerStatistics`), the game's statistics (Crisis Cards and those
  without a printed jump icon, "Engine Room" activations and the jump icons they gave cards that print none, skill
  checks by result, jumps, steps of jump preparation lost but to a jump, ships lost by
  type, vipers and locations damaged, nukes launched, the dice), the resources at each turn's start and at the end, who
  took each title when (turn 0 is the setup), and the story. `GameReporter` applies the facts one by one to a game of
  its own, as a restore does, and tallies each with the game as it stood then. Everything is public once the game has
  ended, so it is one report for every viewer. Beside it:
  - `ScopeTrail`: the scopes as the walk passes them, for what no fact says (an execution, why a player went to the
    "Brig") and for whose attack destroys a Cylon ship: nobody's for a skill check's result, a Destination Card or the
    Crossroads phase. A heavy raider whose centurion boards and the basestar "Primacy" takes back aren't destroyed.
    `cause` is the nearest card, ability, location or trauma disaster that led to a scope, none for what a step of the
    turn does (the Cylon ships that activate after the Crisis Card).
  - `GameStory`: the `Moment`s: jumps (an early one with what it cost), "Legendary Discovery", missions completed, the
    start of the Sleeper Agent phase with the distance it began at (after the jump or card that reached it), the
    Cylon Civil War, Cylon reveals with the Loyalty Card shown, Personal Goals and Motive Cards revealed by choice, miracle abilities used with the
    card they were used on (a "Blind Jump" by its jump), Super Crisis Cards, who the
    Admiral's Quarters sent to the "Brig" or "Detention", executions, eliminations, nukes with what they destroyed, basestars destroyed
    otherwise, the first boarding of Galactica with the furthest any centurion got in the game, Pegasus destroyed, the
    turn that cost the most resources (from 3 on, told at its end), and the end with how it came to it (`Ending`).
    Executions, basestars, the boarding, Pegasus, the worst turn and the end name what they came from (`Cause`): the end
    what took the last of each resource.
  - `ChangedRolls`: each card and ability of a die roll, judged by the finished roll without it, a reroll (also
    "Evasive Maneuvers" and "Maximum Firepower") by the face it took away: one that changed the outcome counts, for
    better or worse. `DiceTally`: the faces rolled, and how many attacks of raiders and vipers hit.

  `GameReportTest` plays seeded random games to their end and checks the report, `GameReporterTest` a scripted game per
  thing it counts or tells.
- `GameTally.of(journal, holders)` is what a finished game adds to the statistics of who played it, from the same walk as
  the report: a game is never counted twice. `GameFigures` is the game's (its length, distance, players, skill checks, why
  the humans lost, the Cylons at the start), `SiteFigures` what the table did that only the site counts (`SiteTally`),
  `SeatFigures` how it ended for each seat (also the side of one the Trial eliminated), and `PlayerStatistics` what each
  holder did: `SeatHolders` says who held the seat at each entry, so a seat that changed hands counts for each only while
  he held it. The report's statistics are the seat's, whoever held it. `PlayTally` counts them per fact:
  - An ability counts each time it is used or, acting by itself, takes effect (`PlayerFact.AbilityUsed`), a negative one
    too; the costs and "Emotionally Fragile", which have no such fact, by their own events. One that only forbids
    something never takes effect, so it is never counted.
  - The Cylons at the start hold a "You Are a Cylon" card as the first turn begins. A Cylon Leader isn't one of them.
  - The character a player won with is the one he had at the end: neither an executed human's nor an eliminated player's.
  - An execution of a player left behind on New Caprica who was executed otherwise meanwhile is told by the story, and
    counted once.
  - A title counts for who holds it as a turn begins, apart where he is a Cylon who isn't revealed.
  - Only a pilot in his ship is shot down: one that lands, or gives his viper back, is not.
  - The cards of a skill check that no player put in are the Destiny deck's.
  - Whom a passed check of "Admiral's Quarters", the "Airlock" or "Resistance HQ" condemns counts as suspected rightly or
    not, but for a revealed Cylon and a Cylon Leader, whom nobody has to suspect.
  They hold only counts (ints, and maps of them by an enum or a number), so `Totals.sum` adds any two up, and a new count
  needs no code there. What isn't a count is kept as what makes it up, and the pages work it out: the rolls per number
  for their average, the turns of the reveals and the turns hidden before them for how long a Cylon stays hidden.
  `GameTallyTest` scripts a game per count, and checks random games against their journals.
  The tally's `feats` (`Feat`) are what each holder did in the game that no count tells, e.g. five raiders destroyed in one
  attack, for the backend's achievements. `FeatsTest` scripts a game per feat.
- What a player learns is a fact (backend decision 8): a player who looks at cards he doesn't take records
  `PlayerFact.CardsSeen` (`PlayerOps.see`), which applies nothing, like `LoyaltyCardSeen` and `CivilianShipRevealed`.
  `LoyaltyCardSeen` shows to the looker and to the owner, who may know which of his cards is looked at (FAQ).
  `FinalFiveCardShown` shows to everyone, and puts the card in every other player's `seenLoyaltyCards`.
- `Disclosure.CARD_COMPONENTS` marks every event component that holds a card public or private, and a test fails until
  a new one is marked. An event shows its fields only when all its cards are public.
- A civilian ship's id says nothing about its cargo: every shuffle of the civilian ship deck deals the ids anew
  (`AbstractOps.shuffle`), and a ship that goes back into the deck is forgotten by whoever looked at it
  (`CivilianShipForgotten`).
