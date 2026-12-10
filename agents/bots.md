# Bots

A bot plays a seat from what that seat's player sees, and answers only what the engine lists. It lives in `core`'s
`bot/` package. The arena (test fixtures, `arena/`) plays whole games of bots.

## The bot

`Bot.answer(BotInput)` maps what the seat knows to one of its listed answers:

- `BotInput(projection, memory, tuning, random)`: the seat's `GameProjection` (`PlayerViewer`), its `BotMemory`, its
  `BotTuning` and a `Random` of its own (`Bot.random(game, seat, playedSize)`: the same position gives the same answer,
  and the game's dice never move).
- `BotAnswer(move, reason, policy, fallbacks)`: the `BotMove` (`Submit(event)`, `Choose(option, then)`,
  `Anytime(event)`, `Wait`), a reason for the log and the reports, the policy that gave it, and the fallbacks on the
  way.
- `Situation.of(input)`: what the policies read: the seat, its `Side` (human, hidden Cylon, revealed Cylon, Cylon
  Leader, from the projection), the `Decide` or `Choose` asked of the seat, and the anytime answers. Only a Motive Card
  counts as anytime: a test's own anytime events are left out.
- The policies (`bot/policy/`, `Policy.propose(situation)`) are asked in order, then `DefaultPolicy`. A policy that
  throws, proposes nothing listed or a dead option, or waits while asked is a `Fallback` (`THREW`, `NOT_LISTED`) and
  the next one answers; `DefaultPolicy.firstListed` is the last resort. `Bot.answer` never throws.
- `Bot.listed(situation, move)` is the check: an event `covers` accepts, an option in range that isn't dead (its
  decision has answers), its `then` among the answers of that decision, an anytime event among the anytime answers,
  `Wait` only when not asked.
- The intent: the answer picked with an option (`Choose.then`) is kept in the memory and given when that decision is
  asked, as the table's intent does; it's dropped when it no longer covers.
- `Bot.standard()` is the bot the backend and the presets play; `Bot.plain()` only `DefaultPolicy`.

`DefaultPolicy` passes what the auto-pass toggles would pass (`Decide.pass`, `Choose.passOption`: an interrupt card,
the cards before a check, an ability offered on a trigger), but never the cards into a check, and otherwise takes a
random answer of a random class (`Answers.random`): a shape is filled with its cheapest elements, the weakest Skill
Cards first or, for a `minStrength`, the strongest until it's reached. A `ShipPick` takes its example: a place's ships
of several kinds are one pick, where a rule may take only one kind ("Authorization of Brutal Force").

`BotTuning` holds a bot's numbers; `BotPreset` names them ("Steady", the default, "Bold", "Wary", "Rookie"), and a
seat's copy is jittered by its seed (`jittered`).

## Fair by construction

`ArchitectureTest` holds the bots to what a player sees: `..bot..` doesn't depend on `Game`, `..state.view..`,
`..operation..`, any `EventProcessor` or the engine (only `engine.answer` and the fact records), and nothing in `core`
but `..bot..` reads `projection/`. A rule the bot needs and a processor holds moves to `state`
(`LoyaltyDeckComposition`). The projection's skill check counts a "Jury Rigged" played before it only once the cards
before it are revealed (`beforeKnown`), or its difficulty would give the card away.

## Memory

`BotMemory` is derived, never stored: `fold(log, sequence)` reads the seat's `LiveUpdateProjection` from where it left
off, so it is rebuilt from the journal after a restart or an undo (`fold` returns `false` for an incremental log with
an undo: fold anew from 0). It holds:

- each skill check (`CheckMemory`): who put how many cards in (a `CardsLost` from a hand, shown or hidden, then the
  cards placed; a card from a hand straight into a divided pile, "Force Their Hand", counts too), the Destiny cards,
  the seat's own cards (hidden in its log too: its hand showed them leaving), the cards played before it, the divided
  piles, cards shown or looked at, the strength and the result;
- who went to the "Brig" or "Sickbay" (`Confinement`), with the events that led there and their actors;
- the Loyalty Cards the seat saw, the ones revealed, the Final Five cards shown, the Motive Cards revealed, the
  revealed Cylons, the Sleeper Agent phase, and the intent;
- the looks at Loyalty Cards with their turn (`Look`): the seat's own, and the others' at the seat's cards
  (`looksAtMe`, the card unseen where the log hides it); the Crisis and Super Crisis sections each chooser picked
  (`SectionChoice`, from the `ChoiceLog`; a choice the seat doesn't see has no option); and the Skill Cards each
  player drew from each colour's deck (`Draw`: the deck drawn from, then the cards he gained).

`BotMemoryTest` checks a seat's counts against the game's report, and that a log folded at once gives what folding it
as it went gave.

## Evaluation

`bot/eval/` estimates; the policies score their answers with it.

- `EffectTable` (`bot/effects.txt`, `EffectTable.standard()`): what each outcome does, an `Effect` of a change per
  `Measure` (the four resources, Galactica's and Pegasus' damaged locations, vipers and raptors that can fly, civilian
  ships left, raiders, heavy raiders and basestars in space, the boarding party's steps, the jump track, distance, the
  humans' Skill Cards, Treachery in the Destiny deck, characters in the "Brig" and "Sickbay", executions). A row
  (`EffectKey`) per skill check result, per section of a Crisis Card without a check (the alternative of a check
  crisis, both of an event crisis), per section of the three Super Crisis Cards without a check, per Destination Card
  (with its distance; "Misjump" has none) and per reveal power. `EffectTableGenerator` (a core test) measures each
  through the real processors on a mid-game `TestHarness` game: 4 players, fewer resources, ships in space, three
  cards each without an interrupt, so no window opens; a decision takes its first legal answer, a choice its first
  option with one, a mission check plays in an Earth game with the mission active, the "Brig" check's target sits in the "Brig", and an outcome that rolls is
  averaged over the eight faces (the deck order and the later rolls seeded). `EffectTableTest` fails while the file is
  out of step with the cards: `./gradlew :core:test --tests '*EffectTableTest' -DupdateEffects=true` writes it anew.
- `Position.of(projection)`: the level of each measure as the seat sees it (the Treachery in the Destiny deck isn't
  shown: 0), so `position.plus(effect)` is the position after an outcome. `PositionValue.value` is V for the humans,
  in resources at 8: each resource through a concave curve with a cliff at 0, distance growing towards the final jump,
  the jump track, Galactica's damage with a cliff at the sixth location, the boarding party, the Cylon ships in space
  (more with civilian ships there), the vipers, raptors, civilian ships, nukes and Skill Cards. `stakes(position, a, b)`
  is V after `a` less V after `b`: "Water Sabotaged"'s fail costs about two resources at 8 food and the game at 2.
  The weights are `PositionValue.Weights` in `BotTuning.value`.
- `CheckOdds`: the chance of each result of the active check, a sum of normal contributions: the seat's own cards
  (exact), each player's cards put in (from the memory; a card's strength from the decks, `DeckStats`, for the check
  from a human and against it from a Cylon, mixed by his suspicion), the cards whose source the log didn't show, the
  players still to play (after the one asked, the current player last: `helpRate` times his hand, one at most in the
  "Brig", none from a revealed Cylon, their count spread as well) and the two Destiny cards (two of each of five
  colours). `odds(added)` is the same with cards the bot would add; once the cards are divided their strength decides.
- `CardWorth`: a Skill Card's worth in a hand by side: a colour's need (the share of the Crisis Cards' checks that
  count it, Treachery none), its strength and its ability (`ability`: "Executive Order", "Declare Emergency",
  "Critical Situation" and "Build Nuke" most); for a human the need, for a revealed Cylon the colours the checks don't
  count and Treachery, for a hidden Cylon the mean of both. `Dice`: the eight faces, a roll's outcome by its steps
  (`DieRollProjection.steps`), its expectation with a modifier, and whether a higher roll helps the humans (`forHumans`:
  not on a raider's or a basestar's attack).
- `Suspicion.of(projection, memory, seat, tuning)`: the chance that each other player is a hidden Cylon. The prior is
  the Loyalty deck's composition (`LoyaltyDeckComposition`, the extra cards of Boomer and Baltar included) less the
  cards the seat knows, over the cards he holds that nobody showed the seat; a Cylon Leader starts even. A revealed
  Cylon or a Cylon card the seat saw is certain, a human card it saw since his last deal clears him. Evidence in
  log-odds (`Suspicion.Weights` in `BotTuning.suspicion`): strength against a divided check that the seat's own
  cards, the Destiny cards' average and the cards shown don't explain, shared by the cards each put in and raised by
  the check's stakes; a clean pass clears its helpers a little; cards shown or looked at; a section that cost the
  humans beyond the other by the table (half for a check's top, its odds unknown); sending to the "Brig" a player the
  seat knows to be human; ◆ helping before the Sleeper Agent phase and holding back after it; ◆ keeping out of a
  failed check of a colour drawn in the round before. What came before the Sleeper Agent phase counts half after it.
  `exposure()` is the same model on the seat from what everyone sees (its own cards not taken out), certain once
  another player looked at a Cylon card of it.

The unit tests (`PositionValueTest`, `CheckOddsTest`, `SuspicionTest`) set up a `TestHarness` game, project it for a
seat, and fold a hand-built log where they need one.

## Policies

`Bot.standard()` asks `MotivePolicy`, `SkillCheckPolicy`, `CrisisPolicy`, `InterruptPolicy`, `TargetPolicy`,
`AccusePolicy`, `RevealPolicy`, `RevealedCylonPolicy`, `CardsPolicy`, `SetupPolicy`, `CombatPolicy`, `JumpPolicy`,
`AbilityPolicy` and `TurnPolicy`, then `DefaultPolicy`. They play for `Situation.playing()`:
the seat's side, and for a Cylon Leader the team of his Motive Cards (`Side.leaderTeam`: the allegiance of most of
them, a revealed one counting twice, the Cylons on a tie), as a human or as a revealed Cylon, since everyone knows what
he is. `Outcomes` (`bot/policy/`) is what they share, read once per answer: the humans' value after a row of the table,
with a player the effect sends to the "Brig" (as good for the humans when he is a Cylon as bad when he is human), to
"Sickbay" or to his execution weighed by the seat's suspicion of him (the check's target, otherwise the current
player); a prospective check (`CheckOdds.prospective`, everyone putting in his share); the cost of cards (`CARD_WORTH`
plus their strength, by `thrift`, less late in the game, nothing for the cards the hand limit takes, the next draw's
included, so a full hand spends its weakest cards for free, half for a Cylon); a destination's value (`destination`);
a hidden Cylon's exposure cost (the exposure an act adds by `stealth`, less where the stakes are high, more as the end
nears); the noise by `temperature`; and for the Cylon policies a Super Crisis Card's value played now and drawn blind
(`superCrisisWorth`), whether an effect ends the game (`loses`), a player's weight as a target (`importance`: his
titles and his hand), the suspicion the table gives a player as far as the seat can tell (`tableCylon`: its exposure
for itself, and for a Cylon it knows of the average of the others), and the rounds left (`roundsLeft`, the distance to
go at 1.5 rounds a unit, half with a resource at 2 or less). The side plays for the humans' value or against it.

- `MotivePolicy`: a Cylon Leader reveals a Motive Card as soon as one is listed, ahead of whatever he is asked (the
  engine runs an anytime event before the pending input), a card of the team he plays for first.

- `SkillCheckPolicy`, the cards into a check (`PlayCardsIntoSkillCheckEvent`): every set of the seat's usable cards
  (its 10 strongest by what they add) within the pick's sizes, each scored by the expected value of the results with
  `CheckOdds.odds(cards)` less their cost. A human uses only the cards the check counts; a hidden Cylon any card but
  Treachery (unless the stakes are 10 or more), scored by the humans' loss times `sabotageBoldness`, less the exposure
  cost of the evidence the others will read (`Suspicion.expectedEvidence`: the strength against the check that the
  Destiny cards don't explain, shared by everyone's cards and raised by the stakes, or seen directly under
  "Investigative Committee"; keeping out of a check of a colour he just drew); a revealed Cylon by the humans' loss.
  So a human lets a hopeless check go and adds nothing once a pass is likely, and a Cylon sabotages where it pays.
  The best set the decision covers is filled; a filling a rule refuses gives way to the next.
- The cards before a check (`PlayCardsBeforeSkillCheckEvent`): a human plays "Investigative Committee" when the
  stakes are 3 or more and another player is a suspect (0.35), "Jury Rigged" when the 4 it takes off are worth twice
  the card; the others pass. A Cylon passes. A tiebreak of conflicting cards keeps the cards of the players the seat
  trusts (a Cylon those of the players he takes for Cylons).
- `CrisisPolicy`: a Crisis Card's section (its check by its prospective odds, the other by the table), a Super Crisis
  Card's section, the card "Religious Visions" resolves, the card "Caprica" resolves (a card by its check, or by the
  section its chooser picks, the better one weighed by the chooser's trust). A human takes the better one; a hidden
  Cylon the worse section when it decides the game (a gap of 10) or when the others would read little into it (the
  choice evidence within `ALLOWANCE` times `sabotageBoldness` over `stealth`, less as his exposure rises and the end
  nears), and the worse card where nobody sees the other one; a revealed Cylon the worse.
- `InterruptPolicy`, every window (`PlayInterruptCardEvent`): the pass, or a play scored by what it does in the
  window less its cost: "Declare Emergency" (2 off the difficulty, or a fail "Iron Will" then prevents, against twice
  the card), "Strategic Planning" and "Calculations" by the roll's outcomes they reach (`Dice`, the steps weighed by
  what each changes: a raider, a basestar, Galactica, a nuke's or "FTL Control"'s roll), "Evasive Maneuvers" after a
  hit on his viper, "Run Interference" by the raiders next to his viper (more beside civilian ships), "Best of the
  Best", "Major Victory" below the top of morale. A hidden Cylon leaves the helpful ones to the others unless his side
  gains twice `HIGH_STAKES`. The roll abilities (`UseRollAbilityEvent`: a reroll, "Longshot", "Hotshot") go by the
  expected roll against the result, the tiebreak of interrupt cards keeps those of the side's players, and "Political
  Prowess" takes the better result for the side.
- `TargetPolicy`: the player an effect lands on, where a decision's answers or a choice's options are each one event
  (`hits`): the "Brig" (`ChooseCharacterForBrigEvent`, "Arrest Order", the "Admiral's Quarters", the "Send to Brig"
  power), "Sickbay", an execution ("Execute Prisoner", the "Airlock"), a burden (the Mutineer card, a Loyalty Card more,
  a revealed Cylon's Loyalty Cards handed on), a boon (a title an "Assign ..." card hands on, a miracle token, the
  presidency "The Circle" and "Requested Resignation" move), a look at a Loyalty Card ("Cylon Detector", "Visions",
  "Interrogation"'s). Each hit is worth the position value's own weight times the player's importance, by the chance
  he is a Cylon: the "Brig", an execution or a burden is as good on a Cylon as it is bad on a human, "Sickbay" only
  costs, a boon is the reverse; a look is worth more on a suspect with a title, nothing on a player the seat knows. A
  human plays for the humans and a Cylon against them, never hitting a Cylon he knows of; a hidden Cylon also pays the
  exposure of the gap between his pick and the one the table's suspicion would make. So a revealed Cylon's Loyalty
  Cards go to a title holder, and a title to a player the seat knows to be human.
- `AccusePolicy`, at the Movement and Action steps (a decision, or an option whose decision it is): a human in the
  "Brig" tries its check when it passes at 40% (his exposure against the others' help); a human accuses the most
  suspect player past `BotTuning.accuse` with "Arrest Order" or the "Admiral's Quarters" (moving there to do it), and
  the "Airlock" only for one in the "Brig" or a player 85% sure. A hidden Cylon who doesn't reveal accuses the human the
  table suspects most past the same threshold, or the Admiral or the President once his exposure nears his patience.
- `RevealPolicy`: a hidden Cylon with a reveal listed (in the Action step's decision or an option's) reveals when his
  power, a Super Crisis Card's blind worth and the rounds left at half a harm a round beat the rounds left hidden at a
  full one, more with each title and less with his exposure (`verdict`). The power is read from the state: "Damage
  Galactica" by the worst two of the tokens the pile can hold, "Decrease Jump Track" more from 3 on the track, "Send to
  Brig"/"Send to Sickbay" by the human who counts most. He reveals at once where it wins now (morale to 0, Galactica
  destroyed), past `revealPatience` or once a human saw his card, in the "Brig" where an accusation sent him, after a
  round there or with its check out of reach (below 25%), and `quietTurns` rounds into the Sleeper Agent phase with
  nobody revealed when he holds no title; next to a Cylon he knows of who plays after him, the reveal counts more.
  Staying hidden he takes another listed answer (`hold`), since the default's random one may be the reveal. It also
  takes a power's "may", picks the "Damage Galactica" tokens that hurt the humans most, and at an execution reveals
  his weakest card: the others go on to a human, who becomes a Cylon.
- `RevealedCylonPolicy`: a revealed Cylon moves to the Cylon location whose best action hurts the humans most and
  takes it: "Caprica" (his worst Super Crisis Card for the humans, or two Crisis Cards), the "Cylon Fleet" (the type of
  ship whose activation does the most by the ships in space, or the basestars' launch), the "Resurrection Ship" (a
  Super Crisis Card when he holds none), the "Human Fleet"'s look, and Earth's "Hub Destroyed" (its Super Crisis Card
  and its "Cylon Fleet", less the 3 Skill Cards).
- `CardsPolicy`: a draw takes the colours the Crisis deck's checks count most (`CardWorth.need`), less of a colour the
  hand holds, a revealed Cylon's Treachery or the colour the checks count least; a discard lets go of the cards the
  side misses least (`CardWorth` by `playing()`, a human's "Bait" and "Dradis Contact" a little dearer since a chosen
  discard of them draws a Mutiny Card), the President's of his weakest Quorum Cards (`CardValues.quorum`), and of two
  Mutiny Cards a human keeps the one that harms the humans least, a Cylon the one that harms them most
  (`CardValues.mutinyHarm`, from what each card's processor queues).
- `SetupPolicy`: character selection (`worth`): a pilot if nobody flies, a military and a political leader, one
  Engineering drawer, a second political leader adds little and a Cylon Leader is the last pick, the noise breaking
  ties; a setup location with a choice by its action's value.
- `Scored` is what the rest share: an answer with its value for the humans, picked for the side (`best`): a human the
  best, a revealed Cylon the worst, a hidden Cylon a plausible one, about half the best, and never one that visibly
  harms the humans unless they all do. `Asked` finds the decision of an action, asked outright or as an option's.
- `CombatPolicy`: a civilian ship placed where the raiders threaten it least, the civilian ship lost by its cargo
  (seen, else the deck's average), the ship that takes a hit (Galactica's or Pegasus' damage by the position value),
  the viper a raider attacks (a Mark VII's lower odds, a pilot sent to "Sickbay") or is damaged, the raider area that
  activates first (the least dangerous: a raider moving into an area still to come doesn't act again), a civilian
  ship moved from the raiders, "Escort" (the viper and its use against the ship), the nuke's basestar. `Board` reads
  the space areas: the ships of each, what killing a Cylon ship there is worth (a raider beside civilian ships more, a
  heavy raider its boarding party), each area's danger.
- `JumpPolicy`: the Admiral's destination by its effect table row and distance, "Gas Giant"'s viper for fuel, the
  risks of "Cylon Refinery", "Icy Moon" and "Tylium Planet" by their odds, an assault raptor flown home, the deck a
  look goes to, and the order a look leaves the Crisis or Destination Cards in (the best for the humans first).
- `AbilityPolicy`: the abilities with a choice, an option's own event or the answers of the decision it asks, beside
  their baseline (staying, the card or section that would resolve, the card's Cylon activation): "Politically Adroit"
  gives a trusted player his cheapest card for the two it draws, "Human Delusion" and "Fast Learner"'s cards go into a
  check by their strength there, "Secret Destiny" and "Choose a Different Path" swap a crisis worse than the
  average one, "Moral Compass" takes the better section, "Mysterious Intuition" a pass or a fail by the check's
  value, "Modifications" the activation by `RevealedCylonPolicy.fleet`, "Fast Learner" by the colour's need, "Blind
  Devotion" zeroes a colour the check doesn't count, "Friends in Low Places" by trust in the checked player, "Necessary
  Steps" and "Exploit a Weakness" the Mutiny Card to where it harms least, "Dogfight", "Quick Thinking" and "Force
  Their Hand" by the card's strength for or against the check, a new President by trust; any other optional ability
  helps its owner a little. A once-per-game use (`CharacterAbility.isMiracle`) costs 1.2 before the Sleeper Agent
  phase, since the bot may still become a Cylon, and 0.2 after it, when he uses it as soon as it fits.
- `TurnPolicy`, the Movement and Action steps, granted actions and viper activations (decisions of an action, options
  of them, staying, grants): each listed answer scored by `ActionValues` and picked by `Scored.best`. A move is worth
  the best action at its destination less the card a move between ships costs, so it carries its action; staying is
  worth the best action where he stands; a movement ability adds to it. `ActionValues` holds one small function per
  action from the threats on the board: "Weapons Control" by its hit odds on the most dangerous Cylon ship, "Command"
  by the two best activations, "Communications" by the civilian ships the raiders threaten, "FTL Control" by the
  crises the track would still take and the ships a jump clears against the population the roll risks (the final jump
  always), the Research Lab by the colour's need, the Armory by the centurion's step, "Executive Order" by its target's
  trust and where he stands, the nuke by what it destroys, a Skill Card's action, a Quorum Card (`CardValues.quorum`),
  a Mutiny Card, a Personal Goal by its resource, the Cylon locations through `RevealedCylonPolicy.harm`; an action it
  doesn't know is worth a little. The accusations ("Admiral's Quarters", the "Airlock", "Arrest Order") are
  `AccusePolicy`'s, past the seat's threshold; "Execute Prisoner" only on a known Cylon.

The tests (`bot/policy/`, `PolicyHarness`) ask a policy about a set-up four-player game projected for the seat, with
a hand-built `AwaitingDecision` or `AwaitingChoice` whose answers the engine lists.

## Arena

`./gradlew :core:arena -Pgames=200 -Pplayers=3-7 -Phumans=steady -Pcylons=default [-Pobjective=EARTH|all]
[-Pseed=S] [-Prounds=300]` plays seeded games with a player per side: a preset's name, `default` for `Bot.plain()`,
`random` for the fuzzer's answers. Each seat (`ArenaSeat`, an `Answerer` for `Playout`) builds its projection and
folds its log at each pause, as the backend does, and plays for its side as its projection says. A filling the
processor refuses, or a wait while asked, is a fallback (`REFUSED`, `WAITED`) and the first listed answer plays.
Between decisions a seat is asked only about its Motive Cards, the one anytime answer at a table (the test fixtures'
own anytime event isn't one).
The round cap is 300: bots that send each other to the "Brig" play long games.

`ArenaReport` writes `bot-report.md` between its markers: win rates and game lengths per player count, the skill
checks by their stakes when their cards were first asked for (how many passed, partly passed, the cards in, and how
many the hidden Cylons flipped: the journal played again at the end, each card by the hand it left, a check whose
result would have been another without their cards), how
suspect the human bots found the true hidden Cylons and the humans by the round (`ArenaGame.observe`, once a turn per
seat, outside the answer's time), the hidden Cylons (each player who held a "You Are a Cylon" card, a Cylon Leader not
counted: whether he revealed, at his execution, which the journal shows as a reveal inside a
`RevealCylonOnExecutionEvent` scope, and whether he went to the "Brig" while hidden), the reveals by the reason of the
bot's answer (`ArenaGame.revealing`, its numbers left out) and by power, each with its round, distance and how often
the Cylons won in its turn, the fuzzer's findings (a `NO_END` with every human in the "Brig" is the valid stall, and
every other stop is listed), the fallbacks, the decisions by kind and by policy, the kinds the default policy
answered with the share of each kind's answers it gave, and the time per answer and per fold.
`-Pseed` plays one game and prints how it ended, with the inputs before a finding.

Measured at 200 games per player count (3 to 7, Kobol), with no fallback and no finding:

- The checks and the crises: "Steady" humans pass the checks with stakes about half the time (47% to 50% from 1 up
  against `default` Cylons, against 5% to 7% for `default` humans) with 3.7 to 5.5 cards a check. Before the Cylon
  policies, "Steady" hidden Cylons flipped 9% of the checks at stakes 3 to 10 against 4% below 3; now that they reveal
  in the third or fourth round, they are hidden for fewer checks and flip 2% to 3% at every stake.
- The Cylons ("Steady" on both sides): 91% of the hidden Cylons reveal, half of them by the weighing (in round 3, at
  distance 2.5), a third from the "Brig" (after a round there, accused, or with no way out), a sixth exposed, and 2% at
  their execution; each of the 5 reveals that won at once won. "Steady" humans send 46% of the `default` hidden Cylons
  to the "Brig" before they reveal, `default` humans 31%, and "Steady" Cylons are sent there 20% of the time.
- The decisions ("Steady" on both sides): the default policy answers 0.4% of them (1,751 of 448,787, Earth 1,972 of
  503,765), down from 52% before the turn's policies; what is left are kinds below 250 answers in 1,000 games ("Choose
  a Different Path" beside a section choice, a resource lost by choice, the tiebreaks, "Treatment", ...), listed in
  the report.
- "Steady" humans win 29 games in 1,000 against "Steady" Cylons (Earth 6), and 85 against `default` Cylons, passing
  54% of the checks with stakes from 1 up. The "Brig" stall the turn's policies first brought (every human sent there
  by Mutiny Cards, each holding 10 cards and playing one into the "Brig" check) is gone since a full hand's next draw
  counts as free cards. The balance of the sides is phase 8's.

## Backend

The bots are users (`app_user.bot`, six of each preset, `V23`) who hold seats like anyone: the host seats one in his
lobby or a vacant seat (`addBot`), removes it (`removeBot`), and a player may leave his seat to one (`leave {toBot}`).
A game needs a person: its start, and it is abandoned once no person holds a seat. The bots never vote and don't
count among the voters, and no vote vacates a bot's seat.

`BotDriver` plays them (see [Backend](backend.md)): each `GameAdvanced` queues a task for the bot seats it names (the
asked ones, and a Cylon Leader holding Motive Cards, who may reveal one at any time). The task waits the pace,
the same whatever the bot thinks, so its time tells nothing of its hand, then takes the seat's view
(`GameSessions.botView`: the projection, its token, and the log since the memory's sequence) and folds it into the
seat's memory. The memory is kept per game and seat, whoever holds it, and folded anew from 0 on a miss, an undo or
a restore: the view's `epoch` changes whenever stored entries were replaced. The bot thinks off the game's lock and
answers with the token it was given. The seat's tuning is its preset's, jittered by the game's seed and the seat;
its randomness is `Bot.random(seed, seat, playedSize)`, so a bot answers a position the same way after a restart.
A stale token drops the answer (the game moved on, and the task runs again if it was asked meanwhile); any other
refusal is a bug, logged, and the first listed answer plays instead. The sweep wakes the bot seats a running game
waits for without a task, as after a restart.

## Frontend

A bot's seat shows a "bot" chip where a person's shows whether he is there (`SeatState` `bot`), and the waiting line
names the bot. The lobby's host seats bots in the free seats and removes them; at the table he gives a vacant seat to
a bot and removes one, and a player leaves his seat to a bot (`table/session/BotMenu`: the presets as one menu,
"Steady" first). The last person's leave, and the host's hand-over or ban of him, warn that the game is abandoned.
"Practice against bots" on the play page starts a game of the user and bots (`POST /api/practice`), and the sandbox's
"Let the bot answer" answers its asked seat once through the standard bot at the default preset and shows its policy and reason: the tool to
look at a policy in a set-up position.
