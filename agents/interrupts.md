# Interrupt Cards and die rolls

Ten Skill Cards are played in response to something, outside the Action step: "Strategic Planning", "Calculations",
"Evasive Maneuvers", "Run Interference", "Best of the Best" and "Major Victory", "Maximum Firepower" after an attack on
New Caprica's occupation forces, and in a skill check "Political Prowess", "Declare Emergency" and "Change of Plans"
(see [Skill Checks](skill-checks.md)). They are played in interrupt
windows, in `event/interrupt/`.

- `InterruptWindow` (`state/interrupt/`) is a sealed set of records, one per window, and `cards()` lists the card types
  each takes: before a die roll, before a piloted viper's attack roll, before a reroll (`BeforeReroll`), after a die
  roll, after the "FTL Control" roll (`AfterFtlControlRoll`, for "FTL Operator"), after an attack on the
  occupation forces (`AfterOccupationForcesAttacked`), after a viper is attacked, before raiders activate, after a
  basestar or centurion is destroyed, before a location's skill check is made (`BeforeSkillCheckMade`), once a check's strength is
  totaled (`AfterStrengthTotaled`) and after it passes (`AfterSkillCheckPassed`). `startsDieRoll()` and
  `followsDieRoll()` say where it stands to its roll.
- `OpenInterruptWindowEvent(window)` is an ordinary queued event. Its processor asks, as the hands are at that moment,
  every player who can play a card for the window at once, a set of decisions in seat order from the current player
  (`FollowupUtils.simultaneous`, see [Engine](engine.md#engine); `PlayInterruptCardEventProcessor.canPlay`: humans
  only, rule 6.1.2.3, plus each card's own condition) or has a character ability for it (`RollAbilities.hasAbilityFor`,
  see [Character Abilities](character-abilities.md)). Each is asked one question: a holder of a card a
  `PlayInterruptCardEvent`, whose answers offer his ability beside the cards, a player with an ability alone a
  `UseRollAbilityEvent`, and no card or ability means a pass.
  `PlayInterruptCardEvent(cards, calculationsModifier, ability, discard, result)` plays one card (the +1 or -1 of
  "Calculations" is its `calculationsModifier`) or his ability on the roll, never two at once: the rest is offered again
  once it has resolved. `cards` is a list only for the games from before format 87, whose answers could play one of each
  type. An answer only lays its card or ability into the window, so in a game that waits none depends on another's.
  Without holders the window doesn't open and the game doesn't pause.
- `PlayInterruptCardEvent` and `UseRollAbilityEvent` are `SecretEvent`s, so `PendingInput.secret()` is true while one
  is pending, and `GameEngine.status` shows it only to the player who answers. The others get a plain `Waiting`.
- The option "Wait for interrupt cards" (`GameOptions.waitForInterrupts`, off in a new game) decides only when a window
  closes. With it that is once every player asked has answered. Without it the first card or ability laid into the window
  closes it (`PlayInterruptCardEventProcessor.isClosed`, which `canPlay` and `RollAbilities.canUse` ask): a pass is the
  only answer left, and the engine takes it as any only answer. A pass closes nothing. So two cards never tie, and what is said here of
  ties, of several players' cards and of `FirstRerollEvent` is for a game that waits. A card that crossed the first one
  on its way is turned down as stale and stays in its player's hand (`GameSessionsTest`).
- In both, once what was played has resolved, `ReopenInterruptWindowEvent(window)` asks everyone who can still play something there, as the window did
  (`OpenInterruptWindowEventProcessor.ask`, without starting the roll anew), and so on until all pass: after a
  "Calculations" the "ECO Officer" is asked again, and nobody for a second "Calculations". `CloseInterruptWindowEvent`
  queues it after any play, whether anyone is left to ask or not, so its line in the log tells nobody that someone is,
  but not after a reroll, whose new roll opens the window anyway, nor when everyone passed. So a card's condition has to
  see what already resolved: one "Strategic Planning", "Calculations" and "Best of the Best" a roll, and no "Run
  Interference" where the raiders of the area already miss. A "Strategic Planning" that resolved before a "Longshot" or
  a "Hotshot" is spent.
- A "Change of Plans" its player takes back beside "Intolerant" resolved nothing: the window stays open and asks again
  (`TakeBackChangeOfPlansEventProcessor`, `OpenInterruptWindowEventProcessor.askAgain`), as the card may have closed it to
  another holder or won the tie with his. Whoever took his back isn't asked again (`TurnView.tookWindowCardBack`, until
  the window closes). One kept in play closes the window with its order (`OrderChangeOfPlansEvent`), as no second one
  replaces the pass.
- `CloseInterruptWindowEvent` runs once everyone has answered. Two cards of a type conflict ("Run Interference" only in
  the same space area), and the current player keeps one, choosing among `TiebreakInterruptCardsEvent` options, one per
  way to keep a card of each conflict (rule 13.3): the options show him the cards. His tiebreak policy "Keep first", the
  default, picks for him without asking ([Engine](engine.md#engine)). The other goes back to its owner's
  hand. Then each card resolves in seat order, clockwise from the current player, however the answers came in (`Turn`
  lays the window's cards and abilities so) (`InterruptCardResolved`, into the discard pile),
  then each ability (`RollAbilityResolved`, which records its use), and the window closes. One reroll a window: a
  reroll ability after an "Evasive Maneuvers" or another reroll is withdrawn (`RollAbilityWithdrawn`) and can be used
  in the window that opens again on the new roll. When "ECO Officer" and "FTL Operator" both reroll, the current player
  first picks who rerolls first (`FirstRerollEvent`, FAQ), which withdraws the other. Windows never nest: a window
  closes before what its cards queue runs.
- Die rolls: `FollowupUtils.rollDie(roller, rollFor, result)` returns `all(window before, RollDieEvent, window after,
  result)`, and the result event reads `TurnView.dieRoll()`. The window before a roll starts a new `DieRoll`
  (`DieRollStarted(rollFor, roller)`). The `roller` is the player who rolls (`DieRollView.roller()`, the list is in
  `choices.md`), which isn't always the acting player: "Hotshot" and the portrait of the log's line go by it. The
  current player's rolls pass `GameView.decidingPlayerNumber()`, an attack on a Cylon ship the `roller` of its
  `AttackCylonShipEvent`, and "Best of the Best" makes its player the roller as its window closes (`DieRollerChanged`).
  A roll from a journal before the rollers (format 77) is the acting player's. The `RollFor` the window carries says what the roll is for and what it decides, a
  `RollKind` (a raider's or a basestar's attack, an attack on a raider, a heavy raider or a basestar, the Cylon Fleet
  placement, or `OTHER`), its `steps`, the lowest result of each outcome after the first, and for an `OTHER` its
  `RollSource`: what rolls the die, a location, the Admiral's nuke, a Quorum, Mutiny or Skill Card, a destination's
  risk, "Major Victory" or a Crisis Card (one constant per card, "Starvation in Dogsville"'s two sections share it).
  Its `source()` is the card, location or title the table pictures for it (the wire schema's `sources`, as an event's
  `@Source`, which `state/` can't use). A result processor builds it with `RollFor.of(kind, outcomeAt)` or
  `RollFor.of(source, outcomeAt)` from the function it decides by (`AttackViperResultEventProcessor.rollFor`,
  `ArmoryResultEventProcessor.ROLL_FOR`, `CrisisCardFollowups.rollFor`, ...), so the steps can't say other, and every
  roll passes one. A roll from a journal before the labels is `OTHER` without steps, one from before the sources
  (format 56) has none; the fuzzer notes a roll that names neither its source nor an attack (`UNNAMED_ROLL`).
  `DieRollView.outcome()` counts the steps the result reached, none once "Best of the Best" makes it a raider count,
  and `PlayInterruptCardEventProcessor.calculationsChangesOutcome` tells whether ±1 changes it: "Calculations" is
  offered only then, or on a roll without steps. A reroll in the same window keeps a card's ±1, and the window opens
  again on the new roll, where its holder may play it then. And
  `DieRollCardPlayed(card, modifier)` records each card that takes effect on it. A reroll is another `DieRolled` and
  keeps the cards (rule A2.1.1.10). The result is clamped to 1-8 after all of them (rule 13.1). An `ArchitectureTest`
  rule lets only `RollDieEventProcessor` call `GameOps.rollDie()`. An ability that sets the face instead of the die
  (`DieRollReplaced`: "Hotshot", "Longshot") makes `RollDieEvent` roll nothing, and its face is fixed: the result as it
  is, and no window opens after it, nor again before it (rule A2.1.1.13). "Hotshot" is for the roller in her own Action step
  (`RollAbilities.canUse`): on another player's attack Kat may use it only in the window that opens again once her "Best
  of the Best" has resolved. In a game that waits
  she keeps the discard (`RollAbilityWithdrawn`) when another player's "Best of the Best" takes the roll from her. `DieRollAbilityUsed` records each ability on the roll
  (`DieRollView.abilities()`).
- A processor that rolls queues the roll, and a `XxxResultEvent` in its package does what the roll decides, e.g.
  `ArmoryEvent` and `ArmoryResultEvent`.
- A reroll, whatever rolls it, opens `BeforeReroll` first: a "Strategic Planning" may be played on the new roll while
  none is on the old one, which it would keep (Corey Konieczka in the BoardGameGeek FAQ), and "Longshot" and "Hotshot"
  may take its place as they take a first roll's (`InterruptWindow.precedesDieRoll`). The cards the roll keeps don't
  modify a face they set.
- Card effects: "Strategic Planning" +2, "Calculations" +1 or -1 once per roll. "Evasive Maneuvers" queues a reroll and
  the same window again, -2 once for a piloted viper. "Maximum Firepower", the attacker's own and while the die may be
  rerolled, rerolls the attack on the occupation forces with the cards on the roll kept ("Strategic Planning"'s +2,
  rule 8.4.2) and opens the same window again; `AutoPass` offers no pass where it is offered, as no toggle skips it.
  "Best of the Best" marks the attack's own roll, and the attack's result destroys that many raiders instead
  (`DestroyRaidersEventProcessor.destroyRaidersIn`). "Run Interference" records `RaidersWillMiss(area, count)`, at most
  the raiders there, and `ActivateRaiderEventProcessor` counts them down with `RaiderMissed`. "Major Victory" is for the
  acting player, once a turn (`TurnView.resolvedInterruptCards()`), and rolls for 1 morale. "Political Prowess" asks its
  player to pass or fail the check (`PoliticalProwessEvent`), "Declare Emergency" lowers its difficulty by 2 and "Change
  of Plans" replaces its pass result with 2 Skill Cards for each human. `TurnStarted` clears the roll, the resolved
  cards and the misses.
