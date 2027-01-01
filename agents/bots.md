# Bots

A bot plays a seat from what that seat's player sees, answers only what the engine lists, and says in the chat what it
plans. It lives in `core`'s `bot/` package. The arena (test fixtures, `arena/`) plays whole games of bots.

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
- The policies (`bot/policy/`) are all asked: `Policy.propose(situation)` returns the answers it would give with a score
  of 0 to 100 ([Scores](#scores)), and the bot draws one of the three highest. A policy that throws, or proposes
  something not listed, a dead option or a wait while asked, is left out as a `Fallback` (`THREW`, `NOT_LISTED`). Where
  nothing scores, `DefaultPolicy` answers, and `DefaultPolicy.firstListed` is the last resort. `Bot.answer` never
  throws.
- `Bot.listed(situation, move)` is the check: an event `covers` accepts, an option in range that isn't dead (its
  decision has answers), its `then` among the answers of that decision, an anytime event among the anytime answers,
  `Wait` only when not asked.
- The intent: the answer picked with an option (`Choose.then`) is kept in the memory and given when that decision is
  asked, as the table's intent does; it's dropped when it no longer covers.
- `Bot.say(input, cue)` is what it says in the chat, and `Bot.say(input, move)` what it says of its answer right before
  it gives it ([Talk](#talk)).
- `Bot.standard()` is the bot the backend and the presets play; `Bot.plain()` only `DefaultPolicy`, and it is silent.

`DefaultPolicy` passes what the auto-pass toggles would pass (`Decide.pass`, `Choose.passOption`: an interrupt card,
the cards before a check, an ability offered on a trigger), but never the cards into a check, and otherwise takes a
random answer of a random class (`Answers.random`): a shape is filled with its cheapest elements, the weakest Skill
Cards first or, for a `minStrength`, the strongest until it's reached. A `ShipPick` takes its example: each of its ships
goes into some answer, not each set of them. So do the cards before a check, of which one at most is Reckless or "Restore
Order".

`BotTuning` holds a bot's numbers; `BotPreset` names them ("Steady", the default, "Bold", "Wary", "Rookie"), and a
seat's copy is jittered by its seed (`jittered`). The weights shape how a bot plays more than how often it wins (see
"Arena"); `slips` is the share of its answers a bot leaves to `DefaultPolicy`, as a new player slips (`Bot.SLIP`,
only "Rookie", at 0.4), which is what makes it lose. It never slips where the others count on what it said.

## Fair by construction

`ArchitectureTest` holds the bots to what a player sees: `..bot..` doesn't depend on `Game`, `..state.view..`,
`..operation..`, any `EventProcessor` or the engine (only `engine.answer` and the fact records), and nothing in `core`
but `..bot..` reads `projection/`. What the others plan or saw a bot knows only from the text of the chat, a bot's read
as a person's ([Talk](#talk)). A rule the bot needs and a processor holds moves to `state` (`LoyaltyDeckComposition`).
The projection's skill check counts a "Jury Rigged" played before it only once the cards before it are revealed
(`beforeKnown`), or its difficulty would give the card away.

## Memory

`BotMemory` is derived, never stored: `fold(log, sequence, said)` reads the seat's `LiveUpdateProjection` and the chat
from where it left off, so it is rebuilt from the journal and the stored lines after a restart or an undo (`fold`
returns `false` for an incremental log with an undo: fold anew from 0; a host's reveal of whom a secret pause waits for
and added time tell them nothing). It holds:

- each skill check (`CheckMemory`): who put how many cards in (a `CardsLost` from a hand, shown or hidden, then the
  cards placed; a card from a hand straight into a divided pile, "Force Their Hand", counts too), the Destiny cards,
  the seat's own cards (hidden in its log too: its hand showed them leaving), the cards each player played before it
  (the seat's own when it plays them, everyone's at the reveal, `PlayedBeforeRevealed`), the colors that count
  (`counted`: its own, Engineering after "Scientific Research", Treachery after "At Any Cost" unless it lost the
  tiebreak, Politics for the Chief of Staff), the divided piles (`against` and `helping` judge a card put in as the
  engine totals it: the pile it lies on, a non-matching card of a color that counts helping; the piles stay as they were
  revealed, since a card thrown out or taken later was in the check all the same), the two Destiny cards
  "Trust Instincts" lays face up (`openDestiny`), cards shown or looked at (one added from a hand to the open check is
  its player's), who was a Cylon for everyone as it began (`openCylon`), the strength and the result;
- who went to the "Brig" or "Sickbay" (`Confinement`), with the events that led there and their actors;
- who chose whom for the "Brig", "Sickbay" or an execution (`Accusation`): the vote of the "Admiral's Quarters" or the
  "Airlock", whatever its result, a Quorum Card or a character's action that sent him, and a Crisis Card's pick, with
  the others he could have picked where he had to pick somebody (`others`; nobody chose for a Mutiny Card);
- what each player did for the fleet (`Deed`, by `DeedType`: "Executive Order", "Preventive Policy", "Major Victory",
  "Change of Plans", a Cylon ship or centurion destroyed, a resource gained, a repair, a color other than Treachery
  named at "Captain's Cabin", from the deck everyone drew from in its scope) and the cards he played on die rolls
  (`RollCard`), each found by walking up its scope's causes to the action it came from, so that nobody is credited for
  what a crisis or a skill check did;
- the Loyalty Cards the seat saw, the ones revealed, the Final Five cards shown, the Motive Cards revealed, the
  revealed Cylons, the Sleeper Agent phase, and the intent;
- the looks at Loyalty Cards with their turn (`Look`): the seat's own, and the others' at the seat's cards
  (`looksAtMe`, with the card, which its owner sees, FAQ); the Crisis and Super Crisis sections each chooser picked
  (`SectionChoice`, from the `ChoiceLog`; a choice the seat doesn't see has no option); and the Skill Cards each
  player drew from each color's deck (`Draw`: the deck drawn from, then the cards he gained);
- the seat's last move (`Moved`: its turn, where it went, and whether a card of its hand paid for it), so it takes the
  action it moved for;
- the ships it moved from one space area to another in this turn (`SpaceMove`, from each ship's `ShipMoved` facts in
  the scopes the seat acts in: a pilot's character moves with his fighter unrecorded), so it doesn't move one straight
  back (`leftThisTurn`);
- the Mission Card on top of its deck where the seat saw it (`missionOnTop`), who left one there after a look
  (`missionKeptBy`), and how many went under since the deck was last shuffled (`missionsUnder`);
- what the players said, and what they then did ([Talk](#what-a-bot-remembers-of-it)).

`BotMemoryTest` checks a seat's counts against the game's report and journal, and that a log folded at once gives what
folding it as it went gave.

## Evaluation

`bot/eval/` estimates; the policies score their answers with it.

- `EffectTable` (`bot/effects.txt`, `EffectTable.standard()`): what each outcome does, an `Effect` of a change per
  `Measure` (the four resources, Galactica's and Pegasus' damaged locations, vipers and raptors that can fly, civilian
  ships left, raiders, heavy raiders and basestars in space, the boarding party's steps, the jump track, distance, the
  humans' Skill Cards, Treachery in the Destiny deck, characters in the "Brig" and "Sickbay", executions, and the
  humans' Mutiny Cards, which the position value doesn't weigh: `Outcomes` does, by who draws them). A row (`EffectKey`)
  per skill check result, per section of a Crisis Card without a check (the alternative of a check crisis, both of an
  event crisis), per section of the three Super Crisis Cards without a check, per Destination Card (with its distance;
  "Misjump" has none), per reveal power, and per outcome of what rolls the die (`ROLL <RollSource> <outcome>`, the
  outcomes counted from 0 for the lowest results as the roll's steps count them: the source's result event on the faces
  that reach it, with a centurion boarded for the ones that destroy one and the main batteries' targets of each kind in
  their area; "FTL Control" has none, its roll is worth the population the jump saves, and a basestar's damage isn't a
  measure, so "Pegasus CIC" shows only its own damage). `EffectTableGenerator` (a core test) measures each through the
  real processors on a mid-game `TestHarness` game: 4 players, fewer resources, ships in space, three cards each without
  an interrupt, so no window opens; a decision takes its first legal answer, a choice its first option with one, a
  mission check plays in an Earth game with the mission active, the "Brig" check's target sits in the "Brig", and an
  outcome that rolls is averaged over the eight faces (the deck order and the later rolls seeded). `EffectTableTest`
  fails while the file is out of step with the cards: `./gradlew :core:test --tests '*EffectTableTest'
  -DupdateEffects=true` writes it anew.
- `Position.of(projection)`: the level of each measure as the seat sees it (the Treachery in the Destiny deck isn't
  shown: 0), so `position.plus(effect)` is the position after an outcome. `PositionValue.value` is V for the humans,
  in resources at 8: each resource through a concave curve with a cliff at 0, distance growing towards the final jump
  (the unit one short of it counts a fifth: the fleet needs a jump from there as from two short, so fuel isn't spent
  on it),
  the jump track, Galactica's damage with a cliff at the sixth location, the boarding party, the Cylon ships in space
  (more with civilian ships there), the vipers, raptors, civilian ships, nukes and Skill Cards, and in New Caprica's
  phase what the order to leave is likely to cost ([New Caprica](#new-caprica)). `stakes(position, a, b)`
  is V after `a` less V after `b`: "Water Sabotaged"'s fail costs about two resources at 8 food and the game at 2.
  The weights are `PositionValue.Weights` in `BotTuning.value`.
- `CheckOdds`: the chance of each result of the active check, a sum of normal contributions: the seat's own cards
  (exact), each player's cards put in (from the memory; a card's strength from the decks, `DeckStats`, for the check
  from a human and against it from a Cylon, mixed by his suspicion), the cards whose source the log didn't show, the
  players still to play (after the one asked, the current player last: `helpRate` times his hand, twice that from who
  accuses at the "Admiral's Quarters", no more than he may put in, none from a revealed Cylon, their count spread as
  well) and the two Destiny cards by what their deck holds (two of each of the six colors: `destinyCardMean` for the
  colors that count, and their spread), the only cards nobody knows under "Investigative Committee". The cards put in
  face up ("Investigative Committee") count as they are, the seat's own cards and those still to come besides.
  `odds(added)` is the same with cards the bot would add, `chance(threshold, added)` the chance of a total ("A Second
  Chance"'s miracle token), and `committed()` the strength in already: the cards the seat has seen, the others' at their
  expected strength and the Destiny cards as counted, none of the players still to play. Once the cards are divided
  their strength decides, and `strengthIn(check, card)` what a card adds there: by the pile it lies on (twice an
  Engineering card's after "Establish Network", 1 for a 0 after "All Hands on Deck"), otherwise by the colors that
  count, nothing for the color of "Blind
  Devotion". A Cylon's card against the check is any color it doesn't count, Treachery included. A Cylon puts nothing
  into a check that fails without him: below 5% to reach its partial pass or difficulty (`HOPELESS`), neither sabotage
  nor cover. The cards before a check change the estimate: `inSight()` has a Cylon still to play put in nothing rather
  than sabotage in sight ("Investigative Committee"), `counting(color)` counts a color for the check ("Scientific
  Research", "At Any Cost"), and `withoutDestiny()` drops the Destiny cards ("Guts and Initiative"). Once those cards
  are played, the active check counts their color (`counted`: the projection's `SkillCheckEffect`s, and the Politics of
  "Chief of Staff").
- `CheckLimit`: how many cards a player may put into a check if any, as everyone can tell: 1 at most in the "Brig" or as
  a Cylon, a Cylon Leader too, 2 Infiltrating or in "Detention", and what his character's abilities change ("Vanity",
  "Calculating", "Misguided", "Impulsive"), nothing of them in a Super Crisis. `CheckLimitTest` holds it against the
  processor's own rule, which the bots can't call.
- `CardWorth`: a Skill Card's worth in a hand by side: a color's need (the share of the Crisis Cards' checks that
  count it, Treachery none), its strength and its ability (`ability`: "Executive Order", "Declare Emergency",
  "Critical Situation" and "Build Nuke" most); for a human the need, for a revealed Cylon the colors the checks don't
  count and Treachery, for a hidden Cylon the mean of both, for a human who can pilot a Piloting card's ability twice
  (`pilot`: it works on his own fighter too). `Dice`: the eight faces, a roll's outcome by its steps
  (`DieRollProjection.steps`), its expectation with a modifier, of the outcomes or of a value for each, and whether a
  higher roll helps the humans (`forHumans`: not on a raider's or a basestar's attack).
- `Suspicion.of(projection, memory, seat, tuning)`: the chance that each other player is a hidden Cylon. It starts from
  the deals still possible: the Loyalty deck (`LoyaltyDeckComposition`, the extra cards of Boomer and Baltar included)
  less the cards the seat knows, dealt among the cards nobody showed it and the rest of the deck, each deal weighed by
  the evidence against the players it makes Cylons (`posterior`). The Cylon cards are only so many, so what clears one
  player speaks against the others and a Cylon found clears them. A Cylon Leader counts apart, from even. A revealed
  Cylon or a Cylon card the seat saw is `CERTAIN`, a human card it saw since his last deal clears him, and evidence
  alone stays below 0.99. The evidence is a sum of log-odds (`Suspicion.Weights` in `BotTuning.suspicion`):
  - the cards against a divided check beyond those its Destiny cards explain (`sabotage`, 0.8 a card): the Destiny cards
    in it (2, none after "Guts and Initiative", the two "Trust Instincts" lays face up taken out as they are) times the
    share of the six colors that don't count, a color made to count included; less the seat's own cards and the ones
    shown. Each card is shared, by how many cards they put in, among the players who put cards in and can hold its color
    (`canHold`: in his skill set, or drawn within two rounds), and a color none of them can hold was the Destiny deck's;
  - a check, passed or failed, with no more against it than that clears each by the cards he put in (`clear`, 0.02 a
    card); cards shown or looked at by their strength (`CheckMemory.strength`: 0 as 1 under "All Hands on Deck",
    Engineering twice under "Establish Network"), 1.2 a point against and 0.05 a point for;
  - accusing a player or sending him to the "Brig" or "Sickbay" (`Accusation`, `accusationEvidence`): 1.2 for one the
    seat trusts fully, nothing for one as likely a Cylon as not, 1.2 less for a known Cylon. Who had to pick somebody is
    judged only by how much more suspect the one he spared was. The players he chose among count as everything but the
    accusations shows them (a first pass over the deals), as of now, not as of then;
  - a card played before a check (1.3; "Jury Rigged" and "At Any Cost" into the "Admiral's Quarters" or the "Airlock"
    say nothing), "Investigative Committee" 2;
  - the deeds (`Weights.deeds`, each against his being a Cylon): "Executive Order" 1.3, "Preventive Policy" 1, "Major
    Victory" 0.4, "Change of Plans" 0.4, a Cylon ship or centurion destroyed 0.4, a resource gained 0.4, a repair 0.8,
    a color named at "Captain's Cabin" 0.3, "Strategic Planning" or "Calculations" for the humans 1.2 (against them as
    much more suspect);
  - what he said and didn't keep, and what others say he is ([Talk](#what-a-word-is-worth-afterwards));
  - a section that cost the humans beyond the other by the table (0.05 a resource, half for a check's top, its odds
    unknown; a hidden Cylon judges his own by 0.3, `CHOICE_JUDGED`, as a person at the table would); ◆ helping before
    the Sleeper Agent phase and holding back after it (0.7); ◆ keeping out of a failed check of a color drawn in the
    round before (0.4).

  What came before the Sleeper Agent phase counts a quarter after it (`sleeperDecay`), and what speaks against a player
  since then half as much again (`sleeperPress`), which a hidden Cylon expects of the others too
  (`SkillCheckPolicy.pressed`). `exposure()` is the same model on the seat from what everyone sees (its own cards not
  taken out), certain once another player looked at a Cylon card of it. The seat `suspects` a player it knows to be a
  Cylon, or whose odds what it saw at least doubled (evidence of ln 2), whatever his prior. How the values were found is
  in [Arena](#arena).

The unit tests (`PositionValueTest`, `CheckOddsTest`, `SuspicionTest`) set up a `TestHarness` game, project it for a
seat, and fold a hand-built log where they need one.

## Policies

`Bot.standard()` asks `MotivePolicy`, `SkillCheckPolicy`, `CrisisPolicy`, `InterruptPolicy`, `TargetPolicy`,
`NewCapricaPolicy` ([New Caprica](#new-caprica)), `AccusePolicy`, `RevealPolicy`, `RevealedCylonPolicy`, `CardsPolicy`,
`SetupPolicy`, `CombatPolicy`, `JumpPolicy`, `AbilityPolicy`, `IonianPolicy`, `TradePolicy` and `TurnPolicy`, all of
them, and `DefaultPolicy` where none scores. They play for `Situation.playing()`: the seat's side, and for a Cylon
Leader the team of his Motive Cards (`Side.leaderTeam`: the allegiance of most of them, a revealed one counting twice,
the Cylons on a tie), as a human or as a revealed Cylon, since everyone knows what he is. `Outcomes` (`bot/policy/`)
is what they share, read once per answer: the humans' value after a row of the table, with a player the effect sends
to the "Brig" (as good for the humans when he is a Cylon as bad when he is human), to "Sickbay" or to his execution
weighed by the seat's suspicion of him (the check's target, otherwise the current player; a human's distrusted player
counts 2.5 times there, the Admiral 3.5, `confinement`), the seat itself 3 more (`SELF_TO_BRIG`: the actions it spends
getting out); the Mutiny Cards it draws, one for its holder (a crisis section's chooser, otherwise the player hit),
who goes to the "Brig" past the ones he may keep and otherwise holds its risk; the Skill Cards it discards from the
holder's hand, nothing for those the hand limit takes and the rest up to half less the fuller the hand (`FULL_HAND`); a
prospective check (`CheckOdds.prospective`, everyone putting in his share); the cost of cards (`CARD_WORTH` plus their
strength, by `thrift`, less late in the game, nothing for the cards the hand limit takes, the next draw's included,
so a full hand spends its weakest cards for free, and a strong one for what it is worth above the one he keeps in its
place; half for a Cylon); a destination's value (`destination`); a hidden
Cylon's exposure cost (the exposure an act adds by `stealth`, less where the stakes are high, more as the end nears);
whether a hidden Cylon is nearly exposed (`nearlyExposed`, 0.8 of his `revealPatience`: he plays safe); and for the
Cylon policies a Super Crisis Card's value played now and drawn blind (`superCrisisWorth`), whether a human
takes a player for a Cylon (`distrusts`, from `BotTuning.distrust`: 60%, "Bold" 50%, "Wary" 80%; not surely enough to
spend a turn on him, but where the choice comes up he loses his titles, gets the Mutiny Cards and belongs in the
"Brig"), whom a human picks for the "Brig", "Sickbay" or a Mutiny Card (`mostSuspect`: the most suspect of those he may
pick, 5 points less as good; `spares` for a play that deals the Mutiny Card) and what a Mutiny Card on such a player is
worth (`mutinyCardOn`: the "Brig" where he holds the ones he may keep, 0.3 of it where it is his first), the chance
another trusted player plays a card (`playedByTrusted`, his hand guessed by its size and the colors he drew in the last
8 turns), whether an effect ends the game (`loses`), a player's weight as a target (`importance`: his titles and his
hand), the suspicion the table gives a player as far as the seat can tell (`tableCylon`: its exposure for itself, and
for a Cylon it knows of the average of the others), and the rounds left (`roundsLeft`, the distance to go at 1.5 rounds
a unit, half with a resource at 2 or less). The side plays for the humans' value or against it.

### Scores

`Score.of` turns what a policy's answers are worth to the seat's side (resources at 8) into scores:

- the best answer scores by its worth, 33 for nothing, 50 for 0.5, 60 for 1, on toward 99, and 100 (`Policy.MUST`) from
  20 on, what decides the game, so the policies compare;
- the next two fall from it by the gap over `BotTuning.temperature`, to about a third at a gap of the temperature
  (0.15 for "Steady"), and a policy gives no more than three;
- an answer worth less than the policy's pass scores 0;
- a pass is taken out where one of the three spends no card and no once-per-game use (`Score.unpassed`,
  `Miracles.free`): a free ability worth drawing is never let go.

`Bot.draw` pools the listed answers of every policy with a score above 0 (one two policies give counts once, at its
higher score) and takes the three highest: one at 100 at once; else the one the seat planned (`Proposal.planned`, the
action it moved for) if it is among them; else one by chance, each as likely as its share of the three scores (50, 30
and 20 are drawn 50%, 30% and 20% of the time). The draw comes from `BotInput.random`, so the same position gives the
same answer. A planned answer's score falls at a temperature of 0.15 at least. The tests play at a temperature of 0,
where only the best answer scores, and the planned one near it. `BotDrawTest` and `ScoreTest` cover it.

### Card plays

`CardPlays` values each Quorum Card, each Mutiny Card and each character's action on the board as it stands, for the
humans; `ActionValues.byName` finds a card by its event's name (every card is tested, "Make a Deal" too).

- A resource counts by the position value, so a scarce one more, and `OBJECTIVE_NEED` (1.3) times for the one the
  objective takes most: morale at the Ionian Nebula and New Caprica, fuel at Earth.
- A play that names a player goes by the seat's suspicion of him: "Presidential Pardon" is for a trusted prisoner,
  "Presidential Order" and the offices for a player trusted more than the holder, "Discharge of a Firearm" and "Execute
  Prisoner" only for a player the seat knows to be a Cylon (of those 85% suspect or more, 1 in 5 is one).
- `ActionValues.own` adds what a play is worth to the seat whatever its side: the risk of the "Brig" a played Mutiny
  Card takes off its holder (0.6, or 0.9 where the next one sends him there), so one that does little either way is
  played; a hidden Cylon's excuse for a harmful Mutiny Card or "Negotiation" (`TurnPolicy.excusable`: the table expects
  those played); his cover (`COVER`) for a neutral Quorum Card and "Launch Scout"; his shot at a human (`hiddenShot`,
  less its exposure); less the cost of a once-per-game use.
- A Quorum Card is neutral for a hidden Cylon President (`CardPlays.neutral`) when it says nothing of him ("Accept
  Prophecy", the four offices, "Consult the Oracle", "Probation") or when it does 0.35 at most on this board. He plays
  those, a human President any card that is worth it.
- `Miracles.keep` is the cost of a once-per-game ability: what a good use of it brings (`goodUse`), 1.3 times at the
  start of the game down to 0.1 at its end.
- `Motives.serves` is what a Cylon Leader's ability does for the requirement of each Motive Card he still holds,
  whatever team he plays for: "Primacy"'s basestar for "End the Chase", say.

### Each policy

- `MotivePolicy`: a Cylon Leader reveals a Motive Card as soon as one is listed, ahead of whatever he is asked (the
  engine runs an anytime event before the pending input), a card of the team he plays for first.

- `SkillCheckPolicy`, the cards into a check (`PlayCardsIntoSkillCheckEvent`): every set of the seat's usable cards (its
  10 strongest by what they add) within the pick's sizes, each scored by the expected value of the results with
  `CheckOdds.odds(cards)` less their cost. A human uses only the cards the check counts, and the humans still to play
  follow his lead (`CheckOdds.following`): each puts in his expected cards times the share of his own hand the set is
  (0.3 to 2 times), as far as he is trusted; so a first player who holds back isn't counting on help that won't come.
  Their cards' cost is theirs to weigh when they put them in: counted against the lead as well, the first players held
  back and the table passed fewer checks. A hidden Cylon any card but Treachery (unless the stakes are 10 or more),
  scored by the humans' loss times `sabotageBoldness`, less the exposure cost of the evidence the others will read
  (`Suspicion.expectedEvidence`: the cards against the check that the Destiny cards don't explain, shared by the cards
  of everyone who can hold their colors, or seen directly under "Investigative Committee"; keeping out of a check of a
  color he just drew), so one strong card may hide among the Destiny cards; a revealed Cylon by the humans' loss. A
  hidden Cylon who isn't about to reveal puts in cards that help the check only once `committed()` reaches its
  difficulty, never beside cards against it, and until then cards of strength 0 (less what their abilities do for the
  humans) or 1 or 2 against it (`MOST_HURTING`), each worth 0.4 more to him in a check whose fail costs the humans and
  where nobody sees it (`HURT`); "Red Tape" counts as one against a check of 3 colors or more. Now and then he covers,
  so that a helping card doesn't clear its player: a set of helping cards or 0s alone gains him 0.5 a card, in a check
  in 0.2 to 0.7 times his `stealth` face down (more the less a fail costs the humans, from stakes of 3 down to none),
  for one card up to a human's share as the fail costs less, and in 0.8 times under "Investigative Committee", for a
  human's share (2 at least). He covers where his help changes little. One who plays right after the current player can
  reveal at his Action step before anyone acts on the check: the exposure costs him only what staying hidden would still
  bring beyond that (`RevealPolicy.stayingHidden`), and where he would reveal then anyway he tanks the check, his
  Treachery cards too, the cards beyond the 3 the reveal keeps for free. So a human lets
  a hopeless check go and adds nothing once a pass is likely, and a Cylon sabotages where it pays. A human puts in no
  more than the check needs: once `committed()` reaches the difficulty, or the miracle token's 4 more under "A Second
  Chance" (`miracleFrom`) where he trusts the current player, he adds nothing, and a set that reaches it without its
  weakest card gives way to the sets that need every card (unless only such sets are listed). The miracle token counts
  in every set's score (0.6 by its chance, against the humans for a suspected current player). A hidden Cylon isn't held
  to it: he sabotages a check that holds enough where the humans' loss is worth the exposure. Under "At Any Cost" a
  human puts every Treachery card that adds strength into a check he wants passed (`ALL_IN`): it has no other use in his
  hand. A human puts a card of strength 0 in for its skill check ability (`CheckAbilities`, none after "Restore Order"),
  each ability once and by what it does with the set in: "Iron Will" by the fail it prevents from 4 under the difficulty
  against the morale lost at 0 or less, "All Hands on Deck" by the set's cards of 0 as 1 each, "Trust Instincts" by two
  Destiny cards at their deck mean for the counted colors, "Establish Network" by the set's Engineering strength again,
  "Install Upgrades" by its 1 or 2 Engineering draws, "Protect the Fleet" by an unmanned viper's activation with 3
  Piloting strength in, "Quick Thinking" a little; the last three for a trusted current player; "Dogfight" by its 2
  strength where the check counts Piloting, less the viper it may damage; "Force Their Hand" for a current player
  without a Mutiny Card; "Dradis Contact" into a space without raiders, which holds the pursuit track back, but not with
  a civilian ship in front of Galactica, and half as gladly with both boards nearly empty (`Board.quiet`: fewer than 3
  raiders and at most 1 basestar on each) or the jump one icon away; "Bait" against 3 raiders or more with no civilian
  ship for them; any card of 0 a little under "At Any Cost". Such a card doesn't count toward the lead or toward what
  the check needs, so "Install Upgrades" still goes into a check that holds enough. "Red Tape" is a Cylon's card. A
  Cylon puts his own in by `CheckAbilities.sabotage`: "Red Tape" by the strength it takes off the others' cards on a
  check of 3 colors or more (`redTapeHurts`), "Dradis Contact" where raiders are already in front of Galactica or next
  to it (more with civilian ships there) and no jump is near nor a Treachery card in his hand that hurts more, "Bait"
  where raiders reach the civilian ship it places, "Force Their Hand" on another current player who holds a Mutiny Card,
  a human on one he distrusts. The best set the decision covers is filled; a filling a rule refuses gives way to the
  next.
- The cards before a check (`PlayCardsBeforeSkillCheckEvent`): a human plays every card whose effect beats its cost and
  the card's strength put into the check instead, one of each and one Reckless or "Restore Order" card at most (rule
  10.4.4). Each by the check's odds it changes: "Investigative Committee" by `inSight()` and what the cards in sight
  tell of their players (0.15, 0.35 on a check that doesn't count Politics, where the card is no use otherwise; less by
  the chance that another trusted player plays one, since only one of them stays), "Jury Rigged" by the 4 it takes off
  (more on 2 colors), "Scientific Research" by the Engineering cards it counts, on a check of 2 colors at most and with
  another one of some strength in the hand to follow it, "At Any Cost" by the Treachery, a little more for each
  Treachery card the others drew in the last two turns, "Guts and Initiative" without the Destiny cards; "Support the
  People" by the humans with 4 cards or less (2 draws each, a suspect's against), "Restore Order" by the Treachery
  abilities the suspects would put in, "A Second Chance" by the odds of 4 above the difficulty for a trusted current
  player's miracle token, if he has none, on a check of 3 colors or more or with many cards in the hands. A Reckless
  card costs its Treachery draw besides (0.5: 12 of the 26 cards turn a second, and both abilities resolve). A hidden
  Cylon plays only "Jury Rigged" or "At Any Cost", into a check that sends
  a player he takes for human to the "Brig" or the "Airlock" or lets a Cylon out of it; anything else would show. A
  tiebreak of conflicting cards keeps the cards of the players the seat trusts (a Cylon those of the players he takes
  for Cylons) where the bot is asked: the recommended toggles' "Keep first" settles a tie between copies of one card
  before.
- `CrisisPolicy`: a Crisis Card's section (its check by its prospective odds, the other by the table), a Super Crisis
  Card's section, the card "Religious Visions" resolves, the card "Caprica" resolves (a card by its check, or by the
  section its chooser picks, the better one weighed by the chooser's trust). A human takes the better one, but a Crisis
  Card's section without its check unless that one costs the humans `REALLY_BAD` (2.5: about 2 resources at 8, or 1 at
  4 or less), since the check's value doesn't count the 4 or so Skill Cards the table spends on it; a hidden
  Cylon the worse section when it decides the game (a gap of 10) or when the others would read little into it (the
  choice evidence within `ALLOWANCE` times `sabotageBoldness` over `stealth`, less as his exposure rises and the end
  nears), and the worse card where nobody sees the other one; a revealed Cylon the worse.
- `InterruptPolicy`, every window (`PlayInterruptCardEvent`): the pass, or a play scored by what it does in the window
  less its cost: "Declare Emergency" (2 off the difficulty, or a fail "Iron Will" then prevents, against twice the
  card), "Strategic Planning" and "Calculations" by the outcome they bring the roll to (`Dice`): each outcome worth the
  humans' value of its `ROLL` row for what rolls the die (`DieRollProjection.source`, `Outcomes.roll`), the current
  player as the one it sends to the "Brig" or "Sickbay", so a known Cylon is left to "Cylon Genocide"'s roll; a roll the
  table holds no rows of, or another number of outcomes than it (a nuke on an area without a basestar), by its steps
  weighed by what each changes: a raider, a basestar, Galactica, and "FTL Control"'s by the population the jump would
  lose (its source, or the window after it), "Evasive Maneuvers" after a hit on his viper, "Run Interference" by the
  raiders next to his viper (more beside civilian ships), "Best of the Best" by the raiders its roll destroys in the
  area of the attacking viper, the acting player's, beyond the one the attack would, times `Board.pressure`, "Major
  Victory" below the top of morale, "Change of Plans" by the 2 Skill Cards of each human against the pass. The cards of
  the whole table outweigh any pass in the position value, so a human plays it only where the pass is worth no more than
  one Skill Card to the humans: he keeps a
  step of the jump track or a point of morale at its start. On the "Brig"'s pass he plays it where he suspects the
  prisoner (`Suspicion.suspects`), and keeps anyone else's release, his own too. A hidden Cylon leaves the helpful ones
  to the others unless his side gains twice `HIGH_STAKES`. The roll abilities (`UseRollAbilityEvent`, or a
  `PlayInterruptCardEvent` without cards: a reroll, "Longshot", "Hotshot") go by the expected roll against the result,
  each outcome at its value as for the cards. On a "Best of the Best"'s roll each result is an outcome, worth the raiders
  it destroys (`rollUnderWay`), for the cards and abilities offered after it. The
  tiebreak of interrupt cards keeps those of the side's players where the bot is asked (the recommended toggles' "Keep
  first" settles it before), and "Political Prowess" takes the better result for the
  side. "Political Prowess" itself is played before a location's check where the result the seat picks (`passes`) beats
  what the check is expected to bring: a human lets a prisoner out unless he distrusts him, sends a distrusted player to
  the "Brig", and past `AccusePolicy.executes` out of the "Airlock"; a Cylon gets himself out of the "Brig" and keeps a
  player he takes for human in.
- `TargetPolicy`: the player an effect lands on, where a decision's answers or a choice's options are each one event
  (`hits`): the "Brig" (`ChooseCharacterForBrigEvent`, "Arrest Order", the "Admiral's Quarters", the "Send to Brig"
  power), a Mutiny Card ("Secret Meetings"), "Sickbay" (`SendToSickbayEvent`, "Interrogation"), an execution ("Execute
  Prisoner", the "Airlock"), a burden (the Mutineer card, a Loyalty Card more, a revealed Cylon's Loyalty Cards handed
  on), a boon (a title an "Assign ..." card hands on, a miracle token, the presidency "The Circle" and "Requested
  Resignation" move), a look at a Loyalty Card ("Cylon Detector", "Visions", "Interrogation"'s). Each hit is worth the
  position value's own weight times the player's importance, by the chance he is a Cylon: the "Brig", an execution or a
  burden is as good on a Cylon as it is bad on a human, "Sickbay" only costs, a boon is the reverse; a look is worth
  more on a suspect with a title, nothing on a player the seat knows. A human plays for the humans and a Cylon against
  them, never hitting a Cylon he knows of. A human's "Brig", "Sickbay" or Mutiny Card goes to the most suspect player
  (`Outcomes.mostSuspect`) whatever his titles; the worth only decides between players as suspect, or against picking
  nobody. A hidden Cylon also pays the exposure of the gap between his pick and the one the table's suspicion would
  make, and of accusing a player the table trusts (`accusationEvidence`), also where he needn't pick anyone; the seat's
  own trip to the "Brig" costs it `SELF_TO_BRIG` besides. So a revealed Cylon's Loyalty Cards go to a title holder, and
  a title to a player the seat knows to be human; a Cylon takes a title himself where he may. Where a card says somebody
  "may" go to the "Brig", a human sends a player he distrusts, executes one past his `accuse` threshold, and a Cylon
  always takes a human. A release from the "Brig" or "Detention" goes to a trusted player, an ally's effect by whether
  it helps or hurts.
- `AccusePolicy`, at the Movement and Action steps (a decision, or an option whose decision it is): a human in the
  "Brig" tries its check when it passes at 40% (his exposure against the others' help). From `BotTuning.accuse` on
  ("Steady" 95%, "Bold" 85%, "Rookie" 90%, "Wary" known Cylons; the Admiral and the President as anyone) a human works
  against a player, the most suspect first, and these steps come before the turn's other plans (`Proposal.planned`):
  - `unseat`: he takes the title of such a President by "Administration" where the President holds a Mutiny Card,
    otherwise gives him one in the "Press Room". He starts there too with a Mutiny Card of his own past which the one
    "Administration" draws would send him to the "Brig": the "Press Room" lets his go;
  - `accuse`: "Arrest Order", or the vote of the "Admiral's Quarters" (not William Adama, "Emotionally Attached"). The
    "Airlock" is only for one in the "Brig" or a player 0.1 past the threshold (`AccusePolicy.executes`), a known Cylon
    at the latest.

  At the Movement step he goes there, for the cheapest card where it costs one, or stays where he stands there already;
  not to a damaged location, and a pilot leaves his fighter only with Galactica's space clear (`Board.clear`). A hidden
  Cylon who doesn't reveal accuses the human the table suspects past `accuse`, or the Admiral or the President once his
  exposure nears his patience, and spends no card on the way.
- `RevealPolicy`: a hidden Cylon stays hidden, where his sabotage does the most, and with a reveal listed (in the Action
  step's decision or an option's) reveals only once the humans have found him out or where his power hurts them badly
  (`verdict`). At once where it wins now (morale to 0, Galactica destroyed), past `revealPatience` or once a human saw
  his card, in the "Brig" where an accusation sent him, after a round there or with its check out of reach (below 25%);
  otherwise for a power of `SIGNIFICANT` (4) or more: morale from 2 to 1, Galactica's locations damaged twice with one
  damaged already, a second titled human to the "Brig". The power is read from the state: "Damage Galactica" by the
  worst two of the tokens the pile can hold, "Decrease Jump Track" more from 3 on the track, "Send to Brig"/"Send to
  Sickbay" by the human who counts most, half more for each human there already. `stayingHidden` is what staying hidden
  is worth beyond the reveal (the rounds left at a full harm a round, more with each title and less with his exposure,
  against his power, a Super Crisis Card's blind worth and the rounds left at half a harm), nothing where he reveals
  now; `revealsSoon` whether he means to (his exposure or his power at 0.8 of what reveals him). Staying hidden he gives
  `TurnPolicy`'s answer, which values no reveal and takes a neutral action where one is listed, and where it has none
  the first listed answer but the reveal, acting before staying (`hold`): the default's random one may be the reveal,
  and a random option let half his actions go where the choice was to act or stay. It also takes a power's "may",
  picks the "Damage Galactica" tokens that hurt the humans most (Pegasus' too), and at an execution reveals his
  weakest card: the others go on to a human, who becomes a Cylon.
- `RevealedCylonPolicy`: a revealed Cylon moves to the Cylon location whose best action hurts the humans most and
  takes it: "Caprica" (his worst Super Crisis Card for the humans, or two Crisis Cards), the "Cylon Fleet" (the type of
  ship whose activation does the most by the ships in space, or the basestars' launch), the "Resurrection Ship" (a
  Super Crisis Card when he holds none), the "Human Fleet"'s look, and Earth's "Hub Destroyed" (its Super Crisis Card
  and its "Cylon Fleet", less the 3 Skill Cards).
- `CardsPolicy`: the 3 cards before the first turn are Politics as far as the skill set draws them
  (`STARTING_POLITICS`); a draw offered with a pass ("Support the People", "Temple of the Five") is taken by either
  side; a draw takes the colors the Crisis deck's checks count most (`CardWorth.need`), less of a color the hand
  holds, a revealed Cylon's Treachery or the color the checks count least; a discard, alone or picked at once with
  others, lets go of the cards the side misses least (`CardWorth` by `playing()` and 0.12 a point of strength, a human's
  Treachery none, `pilot` for a human who can pilot; each card at the strength a discard counts it at,
  `Outcomes.discardStrength`: a human's Treachery of some strength before any other card, "Establish Network" at 3,
  "Quick Thinking" at 1, "Repair" at the damaged locations it may repair, Pegasus' only while she isn't destroyed, "Jury
  Rigged" and "Support the People" at 1 more, "Major Victory" at 2 more with morale below 4 and "Preventive Policy" with
  any resource below 4; "Bait" and "Dradis Contact" dearer by `Outcomes.mutinyCardDrawn`, since a chosen discard of them
  draws a Mutiny Card: the "Brig" at once for a player who holds the Mutiny Cards he may keep, otherwise the risk of
  it), the President's of his weakest Quorum Cards (`CardPlays.held`), "Popular Influence"'s played or discarded by it
  too, and of two Mutiny Cards a human keeps the one that harms the humans least, a Cylon the one that harms them most
  (`CardPlays.mutiny`); the one the "Press Room" lets go goes, unless playing it is worth more than the risk it holds.
- `SetupPolicy`: character selection (`worth`): a pilot if nobody flies, a military and a political leader, one
  Engineering drawer, a second political leader adds little and a Cylon Leader is the last pick, the draw breaking ties;
  a setup location with a choice by its action's value.
- `Scored` is what the rest share: an answer with its value for the humans and what it is worth to the seat besides
  (`own`), scored for the side (`proposals`): a human the best, a revealed Cylon the worst, a hidden Cylon a plausible
  one, about half the best, and hardly ever one that visibly harms the humans unless they all do (the harm counts 3
  times, `VISIBLE_HARM`); `unseen` picks for a hidden Cylon as for a revealed one, where nobody sees what he picks (the
  order a look leaves the cards in). `Asked` finds the decision of an action, asked outright or as an option's.
- `TradePolicy`: a resource for another ("A Civilian Convoy"'s fuel for morale, the allies' trades): a human takes the
  lower one, a hidden Cylon the opposite until he is nearly exposed (`Scored.excusable`).
- `CombatPolicy`: a civilian ship placed where the raiders reach it least (`Board.raiderReach`: each raider by the areas
  between, half for each, a third for one a fighter of its area holds off, then the Cylon Fleet board's from the area
  the auto attack brings them to, 0.6 when the pursuit track's next advance is the auto attack and 0.25 the one after),
  and between areas they reach alike 1, 2, 3, 4, 5-6, then 7-8; the civilian ship lost by its cargo (seen, else the
  deck's average), the ship that takes a hit (Galactica's or Pegasus' damage by the position value), the viper a raider
  attacks (a Mark VII's lower odds, a pilot sent to "Sickbay") or is damaged, the raider area that activates first (the
  least dangerous: a raider moving into an area still to come doesn't act again), a civilian ship moved by the danger it
  leaves less the one it meets, "Escort" (the viper and its use against the ship), the nuke's basestar, the raiders
  "Scanned" removes (those next to a civilian ship first, a Cylon the others), and how many tokens "Damage Galactica"
  takes from Pegasus (a human all he can, a hidden Cylon only once nearly exposed). `Board` reads the space areas: the
  ships of each, what killing a Cylon ship there is worth, each area's danger. A raider attacks a fighter of its area
  first, so each fighter holds off about two raiders and shields the civilian ships beside it; a raider no fighter holds
  off costs what a civilian ship is worth in the position (`civilianThreat`: the position value of an average one lost,
  by the chance the raiders activate first), so it weighs more as the population falls. A heavy raider is its boarding
  party. A civilian ship's danger (`civilianDanger`) is the chance it is lost before the humans act again: the raiders
  loose in its area, those a fighter holds off there and those next to it (they move in towards it), each shared among
  the civilian ships there, at least a little with any Cylon ship in space (0.08) and with none (0.05: the next ones may
  come for it); an escort is worth its loss by that danger (`escort`), and `mostEndangered` is the ship with the most of
  it. `pressure` says how badly the battle goes: 1, half more with 4 raiders or more and a civilian ship in their reach,
  half more with Galactica damaged 3 times or more, the added part half again with the population at 5 or less. The
  nuke, "Main Batteries" and "Best of the Best" count the raiders they destroy by it. `nuked` is what a nuke's roll does
  in an area, the humans' own ships lost on an 8 included, and `civiliansUnguarded` whether a raider is in or next to an
  area with a civilian ship and no fighter.
- `JumpPolicy`: the Admiral's destination by its effect table row and distance, "Gas Giant"'s viper for fuel, the
  ships "Ragnar Anchorage" repairs (each worth its viper or raptor weight, none for a Cylon), the
  risks of "Cylon Refinery", "Icy Moon" and "Tylium Planet" by their odds, a pilot staying in his assault raptor at
  the jump (the fighter kept in space, an unmanned one sent to the "Reserves"), the deck a look goes to, and the order
  a look leaves the Crisis or Destination Cards in (`Looks`; a hidden Cylon plays it as a revealed one, by
  `Scored.unseen`). A human keeps on top a Crisis Card that brings the distance ("Legendary Discovery"), then one with
  the jump icon, then one that gains the humans 1.5 or more with an activation that does 0.5 at most
  (`RevealedCylonPolicy.fleet`), the better first within each; any other goes under. A
  Destination Card is for the distance: the humans keep one of at least 2 distance on top (or what is left) and put
  a shorter one under, at least 3 with 3 left to the final jump's distance; the Cylons the other way round; past the
  final jump's distance the next jump draws none, and the Crisis deck is the one to look at. A Mission Card goes under
  unless it is "The Search for Home", until the fleet has reached that one. `scouting` is what a look at the better deck
  is worth, for "Launch Scout": a Destination Card drawn by an Admiral who picks the better of two, the short ones
  buried.
- `AbilityPolicy`: the abilities with a choice, an option's own event or the answers of the decision it asks, beside
  their baseline (staying, the card or section that would resolve, the card's Cylon activation): "Politically Adroit"
  gives a trusted player his cheapest card for the two it draws, "Human Delusion" and "Fast Learner"'s cards go into a
  check by their strength there, "Secret Destiny" and "Choose a Different Path" swap a crisis worse than the average
  one, "Moral Compass" takes the better section, "Mysterious Intuition" a pass or a fail by the check's value,
  "Modifications" the activation by `RevealedCylonPolicy.fleet`, "Fast Learner" by the color's need, "Blind Devotion"
  zeroes a color the check doesn't count (its own and those the cards before it add), "Friends in Low Places" by trust
  in the checked player, "Necessary Steps" the Mutiny Card that harms least and "Exploit a Weakness" the card to the
  most suspect player, between players as suspect to where it harms least, "Dogfight", "Quick Thinking", "Force Their
  Hand" and Cally's "Quick Fix" by what the card does to the check's odds (exact once the cards are divided, by
  `CheckOdds.strengthIn`, so an Engineering card after "Scientific Research" helps) plus a little for the margin, a new
  President by trust; "Skilled Politician" and "Abuse Power" play the best of the cards seen (`CardPlays`), "Set the
  Agenda" buries the cards that would do the least good, "Treatment"
  gives the Doc's weakest cards; any other optional ability helps its owner a little. A once-per-game use
  (`CharacterAbility.isMiracle`) costs `Miracles.keep`.
- `IonianPolicy`, the Ionian Nebula's decisions, first policies on the tokens the seat knows: the Trial counts a human's
  antagonistic tokens against him and a Cylon's benevolent ones, so each side sheds those, at the Crossroads
  (`PlayCrossroadsTokenEvent`) and in a discard (`DiscardTraumaEvent`; one it may pass, while it holds such a token),
  and puts the kind that helps it on an ally (`PlaceTraumaOnAllyEvent`: a benevolent token gives the next human the
  upper result). An encounter seeks the ally with its own token of that kind and avoids the other. Without a token a
  human picks the upper result and a Cylon the lower, and either way a dear result is avoided, even at the cost of a
  counted token: "Disturbing Vision"'s lower one for a human (the Admiral's execution) and "The Opera House"'s upper one
  for anyone (3 tokens drawn). The President eliminates the tied human he most suspects, a Cylon President the one most
  likely human, never himself; "The Opera House"'s tokens go the same way. The Cylons' pick of a replacement ally's
  drawer, and the choice between Skill Cards and trauma are left to `DefaultPolicy`; the other Crossroads cards' targets
  (`CrossroadsTargetEvent`) go by what each card does to its target.
- `TurnPolicy`, the Movement and Action steps, granted actions and viper activations (decisions of an action, options of
  them, staying, grants): each listed answer valued by `ActionValues` and scored by `Scored.proposals`. A move is worth
  the best action at its destination less the card a move between ships costs and 0.6 more the emptier the hand
  (`PAID_MOVE`: nothing where the hand limit takes the card anyway), so it carries its action, and pays only for one it
  needs; at a damaged location the action is the "Repair" the seat holds for it (`repairPlanned`: more the more
  locations are damaged, less the card); where no destination's action is worth 0.35 (`ActionValues.LOW`), the seat goes
  where an "Executive Order" would serve it (`orderSpot`: the President to the "Quorum Chamber", a pilot to the "Hangar
  Deck", anyone to the draws, "Command", "Communications", or the "Armory" with a centurion aboard); a human's move
  aboard is worth 0.3 less for each other character there (`CROWDED`: two act on the same threat, and one crisis hits
  both), but with an ability that needs one there ("Cult Leader", "Discharge of a Firearm") and to the "Armory" with a
  centurion two spaces or less from the end of its track; staying is worth the best action where he stands; a movement
  ability adds to it, and where the choice offers the action itself (a granted "movement or action") staying lets the
  action go. The target of an "Executive Order" acts twice rather than move and act, unless nothing where he stands is
  worth an action and he holds no card with one (`ActionValues.actsHere`), and what guards the civilian ships (an
  escort, an attack on a raider next to one, "Command", "Communications") counts twice for him (`ORDERED`). An action
  offered with a pass is taken rather than let go: 0.25 more for one that spends no card (`ACT`), and the action at the
  location the seat moved to in this turn (`BotMemory.moved`), or the "Repair" of it, is the planned answer: the bot
  takes it when it is one of the three highest scores, so it does what it moved for. A hidden Cylon picks among the
  neutral answers where any is listed that harms the humans in no way they see (`neutralFirst`): the draws and looks
  ("Research Lab", "President's Office", "Quorum Chamber", "Captain's Cabin", "Tactical Plot", "Hybrid Tank",
  "Datastream", the President's title), the neutral Quorum Cards, the Mutiny Cards, "Launch Scout", "Consolidate Power"
  and "Popular Influence", and the move to a location with one of those actions, or staying at one; his cover without
  the help a plausible action gives. The "Engine Room" is worth the jump track's space, half in a calm game (no Cylon
  ship around Galactica, nobody the seat suspects or knows to be a Cylon, before the Sleeper Agent phase: the cards are
  worth keeping for the checks), and nothing once activated in this turn (`PegasusProjection.engineRoomActivated`: the
  next Crisis Card takes one). A card paid for something (a move, the Engine Room, a Personal Goal) is a chosen discard
  (`Outcomes.discardCost`, at the strength a discard counts it at: a human's Treachery of some strength free, and a pick
  filled with the cards cheapest by it), a Mutiny Card besides for a "Bait"; an answer of its own that sends the seat to
  the "Brig" (a Mutiny Card past those it may keep, from "Administration" or a "Bait") is `INTO_BRIG`, never taken. A
  pilot in his fighter stays in space: his area is worth his fighter's best attack there (by its type) or escort, or the
  move on from it that his plan gains the most by (`Flights`, below), and 0.4 more for the fighter kept in space
  (`IN_FIGHTER`), and his move takes the fighter out of its area, to another by that plan, or back to the "Reserves"
  when he lands aboard. A fighter the seat moved out of an area in this turn doesn't go straight back there
  (`BotMemory.leftThisTurn`: the move, the activation or "Full Throttle" is no answer), as nothing changed there since.
  A Piloting card that attacks with his own fighter ("Maximum Firepower", "Full Throttle" with a Cylon ship at its
  destination, valued by its move and that attack) takes the place of the fighter's plain attack: the best one listed is
  worth at least what the attack was (`PILOTING_FIRST`), and the plain attack goes. From an assault raptor he lands only
  with Galactica's space clear (`Board.mayLand`: no Cylon ship in it and 2 civilian ships at most); otherwise a move
  aboard is no answer for him. He launches in an assault raptor first (0.3), which raiders destroy only on a 7 or 8 and
  which hits a basestar twice as often, then in a Mark II (0.15), leaving the Mark VIIs to the unmanned launches, next
  to a heavy raider in a launch area (his attack on it before it boards Galactica at its next activation) and else
  nearer the civilian ships (`Board.nearCivilians`: 0.05 for each in the area, halved for each area between). One pilot
  in space is enough: while another flies, a pilot takes neither the "Hangar Deck"'s action nor a crisis's offer to
  launch himself (a forced launch is the default policy's). `ActionValues` holds one small function per action from the
  threats on the board: "Weapons Control" by its hit odds on the most dangerous Cylon ship, "Command" by the two best
  activations (an attack, an escort or a move), a viper's launch or move by `Flights`, an unmanned viper launched only
  where it has work (`Board.vipersNeeded`: a civilian ship with a raider in its area or the next, or a basestar in its
  area, or 3 civilian ships in space) and kept in the "Reserves" otherwise (also by "Command", "Launch Reserves" and the
  CAG's action, whose other action adds nothing to an activation not worth doing), a Mark VII first, then a Mark II, an
  assault raptor last (0.02 and 0.01, a tie-break: the "Reserves" offer each type to each launch area), its escort by
  `Board.escort`, and where an escort is listed no unmanned launch is taken, the "Hangar Deck" for a pilot with a
  fighter left to launch, in the "Reserves" or unmanned in space (`launches`), by the launch, the action it adds and the
  best his viper does with it in the launch area and after it by the plan, and the fighter kept, "Communications" by the
  two civilian ships it moves furthest from danger, a move to "Communications" or "Command" a third more while civilian
  ships are in space (an "Executive Order" may send him back to them, and one counts a tenth more per civilian ship for
  a target there), the "Brig"'s check for a human at least the little an unknown action is worth (a fail costs nothing,
  so he tries it rather than let the action go), "Main Batteries" by its roll (raiders only, by `Board.pressure`: two on
  4 to 6, four on 7 or 8; a fighter there hit on 2 or 3, a civilian ship on 1), "Launch Scout" by `JumpPolicy.scouting`
  on a roll of 3 or more against the raptor lost below it, "FTL Control" by the crises the track would still take and
  the Cylon ships a jump puts off (they go to the Cylon Fleet board, and the pursuit track brings them back) against the
  population the roll risks, less with the seat's own "Strategic Planning" or "Calculations" in hand, divided by
  `riskAppetite` (the final jump always, unless its roll may take the last population; from the -3 space only with the
  Cylon ships pressing: 7 around Galactica, a basestar counting 2, and 2 fewer for each of raiders next to a civilian
  ship, a heavy raider in a launch area and Galactica damaged 3 times), the Research Lab by the color's need, "Captain's
  Cabin" by the card of the color the seat names to each player (a Treachery card costs a human; the color is
  `cabinColor`'s, see below), the Armory by the steps the centurion has come times its urgency (1, 1.5 and 2.5 on the
  first three spaces; on the last the loss it prevents, which only a jump that wins comes before), "Administration" by
  the Mutiny Card it draws and, with a Mutiny Card on a President the human distrusts, the title taken from him
  (`CardPlays.presidentReplaced`, a title counting twice there, 0.3 of it with "Accept Prophecy" in play), the "Press
  Room" by the first Mutiny Card on a distrusted player and half that title, "Attorney" by the prisoner's release (by
  trust, the seat itself above all) and the action where he goes, less the miracle kept, "Critical Situation" 0.6 less
  than the action where he stands (the card kept for a turn that needs it), "Executive Order" by its target's trust and
  two actions where he stands, as he would take them (one at "FTL Control" and in the "Engine Room", which do nothing
  the second time in a turn; none his sheet keeps him from, nor the "Engine Room"'s without two cards), and in a battle
  (`Board.battle`: 1 with 5 Cylon ships around Galactica, a basestar counting 2, or 3 civilian ships there, 2 once
  raiders reach a civilian ship) 0.5 more each for one who flies (in a fighter, a pilot at the "Hangar Deck" with one to
  launch and no other in space, or anyone at "Command" or "Communications"), and more for one in "Sickbay" or the
  "Medical Center" by the 4 Skill Cards he then draws at his turn and the trauma token he leaves there (`rescued`; so
  ordered he moves, whatever he could do where he is), the nuke by what each roll destroys times `Board.pressure`,
  lifted by the chance of "Strategic Planning" and "Calculations" (the seat's own hand, or `playedByTrusted`), less what
  holding it is worth: 3 nukes' worth at the start, falling to nothing as the game nears its end (`lateness`) or with 5
  to 15 Cylon ships around Galactica, a basestar counting 2, and 0.7 to 1.2 times that by the chance of "Strategic
  Planning", a Skill Card's action, a Quorum and a Mutiny Card ([Card plays](#card-plays)), "Negotiation" for a human
  only with no Cylon ship around Galactica (the pursuit track stands still), "Preventive Policy" for a human only on a
  resource at 3 or less, the fuel of a jump that is near, or the population with a civilian ship unguarded
  (`Board.civiliansUnguarded`) or from "FTL Control" about to jump at the -1 space, not twice for one resource, "Maximum
  Firepower" for 2 ships to hit at least, "Raptor Specialist" for a raptor when none is left, else an assault raptor,
  "Build Nuke" below 2 nukes, "Scout for Fuel" more at Earth or with fuel low, "Test the Limits" the less the damage,
  "Unorthodox Plan" as the location were it whole, a human's Personal Goal by its resource but at least 2.5 (kept to the
  end it costs the resource, which ended more games at Kobol than the humans won there, and its condition may not hold
  again; a Cylon keeps his), kept short of 7 distance while its resource is above 3 (revealed before, the card goes into
  the Loyalty deck for a new one, rule 5.3.1.1), "Sickbay" and the "Brig" by that reveal for the holder of "Self
  Destruction" (so he doesn't move out first), the Cylon locations through `RevealedCylonPolicy.harm`; an action it
  doesn't know is worth a little. The accusations ("Admiral's Quarters", the "Airlock", "Arrest Order") are
  `AccusePolicy`'s, past the seat's threshold, as is the planned way to the title of a President past it; a Mutiny Card
  dealt by the "Press Room", "Make a Deal" or "Ruined Reputation" goes to nobody but the most suspect
  (`Outcomes.spares`); "Execute Prisoner" and "Discharge of a Firearm" are for a player it knows to be a Cylon
  (`CardPlays`), a hidden Cylon's shot for a human. "Captain's Cabin" counts more for each player the fewer cards he
  holds (1.6 times a card with an empty hand, 0.12 less for each he holds, 0.3 at least), and everyone names Politics
  there, then Leadership, Tactics, Engineering and Piloting as the decks run out (`cabinColor`), but Treachery a Cylon
  who has revealed or means to (`RevealPolicy.revealsSoon`).
- `Missions`, for an Earth game's "Bridge" and "Tactical Plot": "The Search for Home" brings 2 distance, so the humans
  look for it and leave it on top. Until the fleet has reached it no mission is attempted before the Sleeper Agent
  phase, which the distance would bring on sooner. A look is worth 1.5 and more the likelier the top card is the one (1
  in the cards that didn't go under), nothing once the seat knows it there, and little once a player it trusts left one
  there. After the phase the "Bridge" is worth its 4 by that chance and by the strength the trusted hands could put in
  against its difficulty, any other mission 1.
- `Flights` plans what each fighter in space goes for: a Cylon ship to attack or a civilian ship to escort, each fighter
  another one, the pair worth most first, 0.7 of it for each area on the way. A launch, a move and a landing are worth
  what they add to that plan (0.8 of it, as the activation that deals with the target is still to come) and the shield
  they bring to or take from an area. The bot keeps no plan between its answers: the same board gives the same one, so
  the activations after a launch take the fighter on to its target, and one that brings it nearer (more than 0.01,
  `ON_ITS_WAY`) isn't let go for a pass. The civilian ship in most danger counts twice for a pilot, who acts for it
  every turn.

The tests (`bot/policy/`, `PolicyHarness`) ask a policy about a set-up four-player game projected for the seat, with
a hand-built `AwaitingDecision` or `AwaitingChoice` whose answers the engine lists.

### New Caprica

The objective's goal: its 7 distance, then Galactica's return, then the ships and the humans off the planet.

- `Position.of` reads the phase until the order to leave (`Position.Occupation`: the step, the Locked and the Prepared
  stacks' sizes, the human players on its locations, the occupation forces on the three locations of the track).
  `PositionValue.leftBehind` is what the order is likely to cost as things stand: each Locked ship by 0.85 while
  Galactica is away and 0.8 in orbit, each Prepared one by 0.55 and 0.4, the Locked ships the occupation forces would
  destroy first (a token reaches them 0.3, 0.45 or 0.6 of the time by its place on the track), each ship the average
  cargo (`PositionValue.CARGO`: a population, a twelfth of fuel and of morale), and a morale for each human on the
  planet by 0.2 and 0.5. `value` counts it at each resource's worth where its level stands (`slope`), not into the
  level: below the cliff the curve is flat, and a ship saved there would be worth nothing. The jump track counts only
  while Galactica is away.
- `Outcomes.roundsLeft` adds the phase's rounds (0.7 a step of the jump track to the return, 2 for the evacuation), and
  `progress` gives the distance 70% of the way, the track to the return 20% and the evacuation the rest.
- `ActionValues` values the board's "Human Actions" by what they change: "Resistance HQ" by its check on the other
  character there whose execution pays most, "Detention" as the "Brig", "Occupation Authority" for the President as the
  "Quorum Chamber", "Breeder's Canyon" a step of the jump track for the highest resource while Galactica is away, the
  "Shipyard" a ship prepared or, in orbit, evacuated (a civilian ship in space, in the raiders' reach of its area) with
  the move aboard after it, and the attack on the occupation forces a token less 4 times in 8. In orbit a human's move
  off the planet is worth what being left behind would cost, and a move back costs it. The order to leave isn't
  weighed: `NewCapricaPolicy` gives it.
- `RevealedCylonPolicy` moves to the board's locations too, by their "Cylon Actions": "Occupation Authority"'s
  activation (one token a step, one leaving the "Shipyard" destroying a Locked ship, then one more placed), "Breeder's
  Canyon"'s Crisis Card and the Prepare for Jump step it skips while Galactica is away, the "Shipyard"'s look, and the
  detain of a human where a token stands (3 in 8 "Detention", as good as the "Brig" on a Cylon, 4 in 8 the "Medical
  Center"). `TargetPolicy` weighs a New Caprica Crisis Card's send to "Detention" as the "Brig" and to the "Medical
  Center" as "Sickbay".
- `NewCapricaPolicy`: the Admiral's order to leave (rule 14.6) by the chance it empties a resource (`losingChance`:
  the stacks' ships the seat looked at as they are and every way to draw the others from the rest of the deck's 12, a
  morale for each human on the planet, then the unrevealed Personal Goals, the seat's own as it holds them and each
  card of the others one on a given resource 2 times in 31). A human Admiral orders at 10% or less, since waiting only
  risks the game, or at 35% or less once a resource is at 2 or below; a Cylon one at 50% or more. The evacuation's
  launch area and the choice between preparing and evacuating by `ActionValues`; the move aboard after the "Shipyard"'s
  evacuation against staying; the move out of "Detention"; the occupation force destroyed, the furthest toward the
  ships on a tie (a Cylon the least harmful); "Resistance Bombings"' pass, 1 morale against a revealed Cylon executed
  or two tokens destroyed; and the "Shipyard"'s Cylon look, which puts a ship costlier than the average on top of the
  Locked stack for a Cylon and at the bottom for a human. `NewCapricaPolicyTest` covers each.

## Talk

The bots say short lines in the chat: who passes a check alone, which cards each one adds and then puts in, when the
cards are better saved, whom an "Executive Order" would serve, "Strategic Planning" for a roll, and what a look at a
Loyalty Card showed. People may say the same lines, typed or through the page, and count as a bot that says them; what
a person asks, the bots answer. The talk brings no pause, question, event or fact: the bots speak at a pause the game
makes anyway, and with the talk off (`-Ptalk=off`, `frakkin.bots.talking`) every game goes as it went without it.

### The lines (`bot/talk/`)

`Line` is what a bot means and `LineText` its wording, both ways: `write` fills a template, and `read` finds the lines
among the sentences of a message. A bot learns of the others' plans only what `read` makes of their messages, so the
people at the table know as much as the bots do.

| Line | Text |
|---|---|
| `Pledge` | "I'll add 1 high, 2 mid, 1 low" (`Bracket`: low 0 to 2, mid 3 and 4, high 5 and 6) |
| `Playing` | "I'm playing 1 high, 1 mid", said right before those cards go in |
| `Solo` | "I can solo pass this", with a card "I can solo pass this if somebody plays {card}" |
| `Offer` | "I'll play {card}" |
| `Save` | "Let's save our cards: we can't pass this" and "Let's save our cards: failing this costs little" |
| `CanPass` | "We can pass this", which takes a "save" back |
| `OrderRequest` | "Give me an Executive Order", with a `Promise` "...: I'll escort the civilian ships", "attack the Cylon ships", "play a card", "use {location}" or "leave Sickbay" ("the Medical Center" on New Caprica) |
| `GiveOrder` | "I'll give {character} an Executive Order" |
| `RollRequest` | "Can somebody play Strategic Planning on my roll?" |
| `Claim` | "{character} is a Cylon", "{character} is human" |
| `Denial` | "I'm human" |
| `Suspect` | "I suspect {character}", "I suspect nobody" |
| `Question` | "Can anyone add more?", "Should we save our cards?", "Who do you suspect?", "Can somebody play {card}?", each also to one player: "{character}, can you add more?" |
| `Refusal` | "I won't add more", "I won't play {card}", "I won't give an Executive Order" |

`read` goes past case, punctuation and a few synonyms ("I can add", "I'm adding", "someone", "medium"), and takes a
character by any name that only one character of the game has. A question is read by its own forms
(`LineText.QUESTIONS`: "who can help", "can we pass this", "who is the Cylon", "who has {card}"), a player's name before
or after it; "Can you give me an Executive Order?" is an `OrderRequest`. Everything else says nothing to a bot: free
text, a statement with a question mark, and what stands in quotation marks. No line names a card's color, or tells whose
a card in a check was, and an answer gives no reason. The page gets the templates and names with the wire schema
(`TalkSchema`), and `lines.test.ts` holds the names to the table's labels.

### When the bots speak

`Cue.of(projection, memory)` lists what there is to talk about at a pause: a person's line (`CHAT`), a look at Loyalty
Cards (`LOOK`), the turn of a player who may hold an "Executive Order" (`ORDER`), a player asked for his action
(`ACTION`), a check that begins (`CHECK`), unless "Political Prowess" has named its result, and the first cards into it
asked for (`CARDS`). Everyone sees each of them, and an interrupt window has none: that the bots speak never tells whom
the game asks.

`TalkRound` holds one round per cue. Every bot may say one line, then once more a line on what it heard since; the last
to put cards into a check speaks first, so who plays first has heard everyone. A cue with an opener (who looked, who
acts) starts with his line, and without one nobody speaks. A revealed Cylon and an eliminated player don't speak, nor
does a Cylon Leader's bot. `Bot.say(input, cue)` gives the first line one of the `Talker`s has (`AnswerTalk`,
`CheckTalk`, `OrderTalk`, `RollTalk`, `LoyaltyTalk`), with a randomness apart from the answers' (`Bot.talkRandom`).

One line comes outside the rounds: `Bot.say(input, move)` is what a bot says of the move it is about to make. Whoever
plays the bot (the arena's seat, `BotDriver`) puts it into the chat first, so those who answer after it have heard it.

### What a bot remembers of it

`BotMemory.fold` hears each message where it was said (`Said`: its place in the seat's own log), the bot's own too, so
a memory folded anew hears them alike. Nobody listens to a revealed Cylon or an eliminated player, and an observer has
no seat. A `CheckMemory` holds the lines about its check, those said since its Crisis Card came included: `solos()` (a
person's before a bot's, then the first), `pledge(player)` (his last one; none once somebody the reader believes said,
before his cards went in, that they are better saved, nor once everyone saw the check lost), `playing(player)` (the
cards he named as he put his in; named before his turn they are a pledge), `cards(player)` (those, or else his pledge),
`offers(card)`, `saved(believed)` (whether the last word on it was a "save"), `refused(player)`, `cardsAskedFor()`. The
others are in `lines()`, `questions()` (what people asked everyone or the seat about this check or in this turn, until
the seat's own line answers it), `request(player)` (his ask for an "Executive Order" this turn, a person's from before
it included while it stands), `rollAsk()`, `orders()` (each "Executive Order", what its target had promised, and
whether he did it), `glances()` (who looked at how many of whose Loyalty Cards) and `claims()` (the last word of each
on each). A promise binds only who made it: when the seat changes hands (a `Said` without a text) its open promises go,
while its claims stay. After an undo the lines past it have no place any more, and a bot says again what still fits.

### Skill checks

`TalkTuning` holds the thresholds. A human takes a player's word while he suspects him by less than `trusted` (0.5), a
Cylon where the table does (`Outcomes.believes`, `Suspicion.table`). The presets differ in it: "Bold" passes a check
alone at 80%, and lies more often (70%) and for less (1 resource); "Wary" does it at 95% and believes only who he
suspects by less than 0.4; "Rookie" believes up to 0.7.

- **Solo.** A human says it where his strongest cards pass the check with 90% (`sure`), whatever its two Destiny cards
  are (`Destiny` counts every way they fall), with 3 to spare for each revealed Cylon still to play and up to 2 for the
  hidden ones, and where the pass is worth those cards (`SoloPlan`). Where they do it only with "Guts and Initiative",
  "Jury Rigged" or "Scientific Research" before the check, he plays his own or asks for one: the one those he trusts
  most likely hold, by the colors they drew, and none below 15% (`held`). `Deal` is the word that stands: the first one
  the seat believes. The others offer the card he asked for, or one that helps him (`SoloHelp`: one Reckless card at
  most), keep any other to themselves, and put nothing into the check. He plays the cheapest set that keeps his word,
  with what the others put in all the same as the odds have it (`CheckOdds.in`: its strength, and how far that may be
  off); where no set does any more, he weighs his cards as ever. His word falls when the card he asked for doesn't come,
  where he may not put in enough cards for it (`CheckLimit`), or once he put in fewer than could do it; then the others
  step in. They hold him to 75% (`kept`), not to their own 90%, since a "Bold" bot or a person says it sooner. Who puts
  cards in against it is a Cylon at 80% (`stranger`), and the humans weigh their own as ever; the one card of a Cylon
  everyone knows changes nothing, since the soloist reckons with it.
- **Pledge.** Where nobody passes it alone, each says which cards he means to put in (`SkillCheckPolicy.plan`), and
  later only more. `CheckOdds` counts the strength promised, as far as he is human, in place of the cards expected of
  him; one who says nothing though he did at other checks counts for 0.3 of his (`quiet`). A promised card left out
  costs him 2 (`word`), unless the check passes at 97% without it (`spare`). Where the cards go in face up
  ("Investigative Committee") the promise falls once everyone sees the check lost: even with what he promised, and two
  strong cards from each player after him, more than a strong card is missing.
- **"I'm playing ..."** Right before his cards go in a human names them, all of them, so those after him know what is
  in: `CheckOdds` counts them by the kinds named, and a solo stands only while the cards named can do it. Nothing where
  they are just those he promised, none, or in everyone's sight ("Investigative Committee"). A card of strength 0, which
  goes in for its ability, is a low one.
- **"Let's save our cards."** Only a human who keeps his own strong cards says it: that the check can't be passed, where
  somebody promised cards and those with all of his own give less than 25% (`hopeless`), and that failing costs little,
  where the results are less than 1 resource apart (`little`), but not of a check against a player. It is advice: the
  others are expected to put in 0.4 of their cards (`saved`), a pledge made before binds nobody, and who can bring the
  check to 50% (`enough`) says so and adds them, he who said it like any other. Before the check nobody plays a card
  then but "Support the People".
- **A hidden Cylon** (`CheckLies`) says one line a check at most, and none that nobody would believe. The cards he puts
  in for cover he names as they are. Otherwise, from 2 resources at stake (`lieFrom`), he lies every second time
  (`lying`): that he passes the check alone, that it can't be passed, or cards he doesn't put in. The lie could be true
  (enough cards in his hand, of the colors everyone saw him draw), and it is worth more to him than the suspicion it
  brings; which one he takes goes by that worth. As he puts in a card that hurts the check he calls his cards something
  else, as many of them, in any case: where everyone names his cards, silence would give him away. Only where he had
  promised as many he says nothing, and they pass for those.

- **A card before the check** (`CardAsk`). A human whose cards "Guts and Initiative", "Jury Rigged" or "Scientific
  Research" would lift by 0.8 resources or more (`cards.ask`) asks for it, one ask a check, where he holds none,
  somebody he trusts may hold one (`held`) and nobody passes the check alone or said to save the cards. Only he knows
  what it does for his hand, so the ask counts 0.5 (`cards.asked`) for a human who holds the card, by his trust in who
  asks: if it is then worth playing he says so, and plays it.

### Answers to people

`AnswerTalk` answers what a person asked, at the person's line (`CHAT`) or at the next one while the question stands; a
bot's question gets only the lines the bots say anyway. Of a question to everyone only who has something to say answers,
and one asked by name always, with a `Refusal` or "I suspect nobody" where he has nothing.

- More cards: his pledge as it stands, or that he adds none; the others then expect none of him. A hidden Cylon answers
  as in `CheckLies`.
- Saving the cards: a "save" by the same measures as his own, otherwise that the check can be passed. A hidden Cylon may
  say the opposite.
- Whom he suspects: the player he `suspects` the most. A hidden Cylon names the one the table suspects the most, where
  it does suspect somebody, and never another Cylon he knows.
- A card before the check: as for a bot's ask.
- An "Executive Order": he answers as he takes his action (`Bot.say(input, move)`), when it is decided, that he gives it
  to somebody or to nobody, so the answer is always true. A person may ask at any time: his ask stands until a current
  player who could give one takes his action, so one that comes after the action, in the asker's own turn or in a
  revealed Cylon's is the next player's to answer. A bot asks in time or not at all, and nobody once the current player
  said either.

### What a word is worth afterwards

`WordKept` holds what was said about an ended check against the cards that then lay open, knowing only what everyone
knows, and its reader's own looks. It is evidence like any other ([Evaluation](#evaluation), `Suspicion.Words`): 0.6 for
each promised card that is missing (too few put in, unless the check passed without them, or no card of that strength
among the open ones, shared by who promised one), 3 for each card named as it went in that is missing so, whatever was
at stake, since nothing comes between naming the cards and playing them, 2.2 for a solo without the cards for it, 0.8
for the first who put cards in though another was to pass it alone, 0.6 for a "save" on a check that nearly passed or
that cost a lot; the first and the last from stakes of 2 on. Cards promised or named that are there count 0.2
(`vouched`) where the ones against the check are looked for, so a sabotage falls on those who had said nothing. Keeping
out for a solo or a "save" is never held against anyone. A hidden Cylon weighs the same of himself before he plays
(`CheckWord`).

### "Executive Order" and "Strategic Planning"

- A human asks for an "Executive Order" where his two best actions where he stands (`OrderUse`) are worth 2 or more
  together (`orders.ask`), or 1 where they are more than everyone sees (`unseen`): he knows his cards, the giver
  doesn't. He keeps quiet where somebody else is the better choice for everyone all the same. Two ask in a turn at most,
  each once.
- He promises the action he will choose, so what guards the civilian ships comes first as it does for the target of an
  order (`guarding`), and a card only where he may play it (`playable`). A pilot who has to fly to the next area for it
  promises what he does there. From "Command" he promises an escort or an attack only with an unmanned fighter beside a
  civilian or a Cylon ship: one that has to fly there may be left behind for a launch.
- The ask adds 0.5 to the giver's own estimate (`ActionValues.ordered`), and what that lacks of 3 (`counts`), since
  whoever asks has something to do. It adds less by the asker's suspicion, twice that for who plays next, and nothing
  for a promise he can't keep as the table stands: no ship is left for it, or his sheet keeps him from the location
  (`OrderUse.possible`). It never replaces the estimate. A human keeps to his promise while it does the humans any good
  (`orders.word`), and whether he did speaks for him (0.3) or against him (0.8).
- **The trick.** A hidden Cylon who plays next and means to reveal then asks too (`OrderTalk.trick`). Ordered, he does
  the humans the most harm he can while hidden, and reveals in his turn, or with the order's last action where no action
  does more harm than a revealed Cylon's turn (`RevealPolicy.harmsFirst`).
- Who is about to roll asks for "Strategic Planning" where it adds 0.4 or more (`ActionValues.lift`), he holds none and
  somebody he trusts may hold one (`held`). The first who holds one says that he plays it, and does; the others keep
  theirs.

### Loyalty Cards

A human who looked at Loyalty Cards says what the player is. A hidden Cylon clears another Cylon, and accuses a human
every second time (`lying`), but nobody the table trusts more than him nor one somebody who looked has cleared. Who is
called a Cylon answers once that he is human.

A claim is weighed with the deals of the Loyalty deck (`Suspicion.claimed`): in each, a human who looked says what he
saw at 97% (`witness`), one who saw nothing is right at 60% (`guess`), and a Cylon says the one as well as the other. So
an accusation throws suspicion on both, and only the seat's own look is certain. A word the seat knows to be false is a
human's slip at 0.3%. A look showed only the cards he held then: one of the Sleeper Agent phase may have come since.

## Arena

`./gradlew :core:arena -Pgames=200 -Pplayers=3-7 -Phumans=steady -Pcylons=default
[-Pobjective=EARTH|IONIAN_NEBULA|NEW_CAPRICA|all|each] [-Poptions=default|practice] [-Pseed=S] [-Prounds=300]
[-PhumanTuning=...] [-PcylonTuning=...] [-Ptalk=on|off|Solo,Offer,...] [-Presults=path] [-Pbaseline=path]
[-Preport=path]` plays seeded games with a player per side: a preset's name, `default` for `Bot.plain()`, `random` for
the fuzzer's answers. `all` takes the objectives by turns and `each` plays every seed at each of them; `practice` plays
the options recommended for a practice game (`PracticeOptions`) in place of the lobby's defaults. Each seat
(`ArenaSeat`, an `Answerer` for `Playout`) builds its projection and folds its log at each pause, as the backend does,
and plays for its side as its projection says; it has the recommended auto-pass toggles (`PassModes.RECOMMENDED`,
`Playout.Options .withPassModes`), as a bot's seat has at the table, so the engine passes those windows without asking
it. A filling the processor refuses, or a wait while asked, is a fallback (`REFUSED`, `WAITED`) and the first listed
answer plays. Between decisions a seat is asked only about its Motive Cards, the one anytime answer at a table (the test
fixtures' own anytime event isn't one). The round cap is 300: bots that send each other to the "Brig" play long games.
`-PhumanTuning` and `-PcylonTuning` move a side's weights for a run (`ArenaTuning`:
`helpRate=0.5,value.jump=0.5,suspicion.sabotage=0.3`, a dotted name reaching into the position and evidence weights),
the coordinate search by hand; the report's run line names them, and `-Preport` writes the report elsewhere. `-Presults`
keeps who won each game, and `-Pbaseline` sets a run against such a file (`ArenaPairs`): the same seeds, so the
difference comes with a smaller error than two win rates of different games would. The bots talk before each answer as
at a table (`ArenaTalk`, each line through its text and its reader), `-Ptalk` silences them or leaves them some kinds of
lines, to measure each on its own. The fuzzer's games have the same seats, all "Steady" (`ArenaSeat.bots`), without the
toggles, so every window is asked ([testing.md](testing.md#random-playouts)).

`ArenaReport` writes `bot-report.md` between its markers: win rates and game lengths per player count and per objective,
the endings per player count (the fuzzer's `Endings`), the losses per game (each resource, the Skill Cards that left and
reached the hands, the Mutiny Cards drawn and the players sent to the "Brig", each by the events it happened in, and the
loss that emptied the resource a game ended on), what each side did with its actions (`ArenaGame.acted`: an action's
decision, its option, a viper's activation by its kind, and `no action` where a bot let one go), how often each event
ran, the skill checks by their stakes when their cards were first asked for (how many passed, partly passed, the cards
in, the humans' cards that changed nothing, and how many the hidden Cylons flipped: the journal played again at the end,
each card by the hand it left, a check whose result would have been another without their cards), what the bots said by
side and what came of it (the solos and pledges kept, the orders used as promised, the claims that were true), how
suspect the human bots found the true hidden Cylons and the humans by the round (`ArenaGame.observe`, once a turn per
seat, outside the answer's time), the hidden Cylons (each player who held a "You Are a Cylon" card, a Cylon Leader not
counted: whether he revealed, at his execution, which the journal shows as a reveal inside a
`RevealCylonOnExecutionEvent` scope, and whether he went to the "Brig" while hidden), the reveals by the reason of the
bot's answer (`ArenaGame.revealing`, its numbers left out) and by power, each with its round, distance and how often the
Cylons won in its turn, the fuzzer's findings (a `NO_END` with every human in the "Brig" is the valid stall, and every
other stop is listed), the fallbacks, the decisions by kind and by policy (a Rookie's slips as `slip`), the kinds the
default policy answered with the share of each kind's answers it gave, and the time per answer and per fold. `-Pseed`
plays one game, prints how it ended with the inputs before a finding, and traces it in
`core/build/arena/<players>p-<seed>.txt`: each answer with its policy, reason and move, each check's difficulty with the
seat's matching cards, and a line per turn with the resources, the jump track and the ships in space.

Measured at 200 games per player count (3 to 7, Kobol), with no fallback and no finding (2026-12-11, after the
pilots' launches below):

- "Steady" humans win 68 games in 1,000 against "Steady" Cylons (Earth 18), 242 against `default` Cylons, and
  `default` humans none. The coordinate search before the tunings below (`helpRate` 0.2 to 0.5, `thrift` 0 to 1,
  `temperature` up to 3, `value.jump`, `value.resourceScale` 4 to 8, `value.cliff`, `value.civilianShip`) left every
  run within the noise of 2.5% to 4.5% at 500 games: the weights change how a bot plays, not how often the humans
  win. So the defaults stand, and the human side falls short with heuristics (decision 4).
- The three objectives by turns (`-Pobjective=all`, 300 games per player count, 2026-12-13, with `IonianPolicy`):
  "Steady" humans win 31 Kobol games in 500, 14 Earth and 36 Ionian Nebula games, no fallback and no finding. In 22
  of the Ionian games the morale a human's elimination in the Trial costs was the last loss.
- The four objectives by turns (`-Pobjective=all`, 300 games per player count, 2026-12-21, with `NewCapricaPolicy`):
  "Steady" humans win 50 Kobol games in 375, 17 Earth, 19 Ionian Nebula and 12 New Caprica games, no fallback and no
  finding, and the default policy answers no New Caprica decision. New Caprica alone (200 games per player count): the
  humans win 33 games in 1,000, and 48 more lose at the Admiral's order to leave, 26 to the Personal Goals after it and
  22 to the ships it leaves behind. The occupation forces destroying Locked ships end 105 games; a human takes the
  "Shipyard" 2.1 times a game and "Detention" 1.1 times, a Cylon "Breeder's Canyon" 1.1 times.
- The runs before 2026-12-22 had the Personal Goals and the Final Five in the Loyalty deck, which the arena's games, on
  the lobby's default options, leave out since. Those up to 2026-12-26 waited for everyone's interrupt cards. Kobol without them (200 games per player count, seeds 1 to 200):
  "Steady" humans win 143 games in 1,000, no fallback and no finding.
- Where the humans lose: the population (10.2 a game of 12; raiders reaching civilian ships 4.5, "FTL Control"'s roll
  1.7) ends a third of the games, a raider's attack on a civilian ship being the last loss in 324 of 1,000; morale 7.6
  (4.0 from failed checks). The checks pass 26% to 40% by stakes with 2.9 to 4.8 cards. The hands aren't what fails
  them: before the first tuning below, in 47 traced crisis checks the humans held the matching strength to pass 38
  and put in about half of it, the first to decide holding back most. A game draws 8.2 Mutiny Cards, and 3.1 players
  go to the "Brig" (from 4.3 in a four-player game before a "Bait" discard paid the Mutiny Card it draws).
- The first tuning of 2026-12-10, at 5,000 games a run on the seeds from 5001 and from 10001: the humans won 337 of
  10,000 games before it (3.4%) and 426 after (4.3%, about three standard errors). A lead into a check no longer
  counts the cards its followers spend against itself: 4.3 cards a check instead of 3.9, 40% of the checks passed
  instead of 38%. "FTL Control"'s roll has its step (7), so "Strategic Planning" and "Calculations" are worth the
  population it saves: 2.0 lost to the roll a game instead of 2.3. Measured and left out, none past the noise: more
  "Executive Order" (4.4 a game; weighing it at 3 or 4 actions, or a move and an action on his ship, took it to 7.3
  and won no more), counting on trusted players for more cards (fewer went in: the first players left the check to
  them), trusted players following a lead further, holding "FTL Control" until the Cylon ships in space press,
  `helpRate` 0.25 and 0.5, `thrift` 0.3. `thrift` 0.6 on both sides won 4.7% (1.5 standard errors), not taken: it
  would put "Steady" below "Bold".
- The second tuning of 2026-12-10, on the same seeds: the humans won 559 of 10,000 games (5.6%, from 426, about four
  standard errors). They use their actions: a human bot lets 0.4 go a game instead of 1.8, most of them having been
  in the "Brig" (he now tries its check) or a granted "movement or action" he stayed for. The pilots launch from the
  "Hangar Deck" and escort the civilian ships in danger (2.3 escorts a game instead of 0.1), "Command" escorts and
  moves its vipers too, and on the seeds from 5001 the raiders took 5.3 population a game instead of 6.0, the last
  loss of 1,834 games in 5,000 instead of 2,507. "Launch Scout" looks for the distance, and "Main Batteries" fires 0.33
  times a game instead of 0.10, the nuke 1.6 instead of 1.4, as the battle goes badly. A forced "Brig" check (the
  accuse policy's) crowded out "Consolidate Power" and won less, so the check is only the floor of the human's action.
- The third tuning of 2026-12-11, on the same seeds, one change at a time: the humans won 609 of 10,000 games with
  the cards before a check (from 559, about 1.5 standard errors), 590 with the Personal Goals and 591 with the pilots
  (both within the noise). A human plays 3.4 cards before a check a game instead of 1.4. The first try, one card a
  check with no cost for a Reckless card's Treachery draw, won 250 of 5,000 on the seeds from 5001 instead of 293: a
  card played before a check isn't put into it, and "Investigative Committee" is worth the sabotage it prevents, not a
  share of the stakes. A human reveals a Personal Goal 1.0 times a game instead of 0.86, and the goals still cost
  1,830 games in 10,000 at Kobol: most never hold while their human acts (10 raiders, two titles, the President in
  the "Brig", a 1-distance jump). The pilots launch from the "Hangar Deck" 2.9 times a game instead of 2.0 and play
  "Maximum Firepower" 0.21 times instead of 0.11, "Full Throttle" 0.26 instead of 0.12; the raiders' population loss
  ended 1,792 games in 5,000 on the seeds from 5001 instead of 1,886, and no more were won. Taking a draw offered with
  a pass, which the default policy had passed ("Support the People" draws 3.4 cards a game instead of 1.7), and
  answering the tiebreak of the cards before a check won 598, within the noise too.
- The hidden Cylons' cover (2026-12-11, on the same seeds): face down, a hidden Cylon who holds a card the check
  counts helps in 56% of the checks whose fail costs the humans less than 1.5 (sabotaging in 13%), in 36% from 1.5 to
  3 and in 17% above, instead of 15% below 3 and 11% above; under "Investigative Committee" in 79% to 91%, with 1.6
  to 2 cards, instead of 66% to 85%. The humans won 641 of 10,000 games (from 598, about 1.3 standard errors), the
  checks below stakes of 3 passing 39% and 43% instead of 36% and 41%. The human bots suspect the hidden Cylons about
  as much as before (0.24 in rounds 1 to 3 instead of 0.25): a card face down clears its player little.
- The civilian ships' placement and the Cylons' tank (2026-12-11, on the same seeds): placed furthest from the raiders,
  the civilian ships lose 5.03 and 4.89 population a game to them instead of 5.15 and 4.99, and the humans won 678 of
  10,000 games (from 641, about 1.1 standard errors). With a hidden Cylon who plays next and would reveal then anyway
  tanking the check, the checks pass a point or two less at every stake, the reveals of an exposed Cylon rise from
  0.14 a game to 0.24 as those of the weighing fall as much, and the humans win 614.
- "Change of Plans", the unmanned launches and the assault raptor (2026-12-11, on the same seeds): the humans won 670
  of 10,000 games (from 614, about 1.6 standard errors). In 300 traced games a human played "Change of Plans" on 135
  of the 136 passed checks he could, 48 of them the "Brig"'s check and 26 of those his own release; now on 75 of
  150, never a release from the "Brig". A third of the unmanned launches (943 of 2,873) had nothing to guard: an
  unmanned viper now launches 3.5 times a game instead of 3.8, "Command" goes 3.8 times instead of 4.0 and the CAG's
  action 1.5 instead of 1.9. A pilot stays in his assault raptor at every jump (290 in the traced games, from none),
  and launches from the "Hangar Deck" 2.6 times a game instead of 2.9.
- The assault raptor's landing and the suspects kept in the "Brig" (2026-12-11, on the same seeds): the humans won 697
  of 10,000 games (from 670, within the noise; from 614 before the entry above, about 2.4 standard errors). In 2,000
  games the raptor pilots had landed 2,661 times with Cylon ships or more than 2 civilian ships in space; now never,
  and 168 times with the space clear. They launch from the "Hangar Deck" 2.0 times a game instead of 2.6, the CAG's
  action goes 2.1 times instead of 1.5, and the population falls by 10.2 a game instead of 10.5. On the "Brig"'s pass
  a human with "Change of Plans" suspected 15 of 154 prisoners, about the 16 the weighing had kept in at a third or
  more: none of them was a Cylon, and the 2 Cylons among the 154 weren't suspected. What the bots read into a
  prisoner's checks points at humans.
- The pilots' launches (2026-12-11, on the same seeds): a pilot launches next to a heavy raider in a launch area, else
  nearer the civilian ships, and not while another pilot flies. The humans won 724 of 10,000 games (from 700 at the
  commit before, within the noise). A pilot launches from the "Hangar Deck" 1.7 times a game instead of 2.0, the
  raiders still take 4.6 population a game, and the centurions reaching the end of the Boarding Party track ended
  1,486 games instead of 1,519.
- The turn's plan and the "Brig" (2026-12-11, at 4,000 games per player count on the seeds from 5001, 20,000 games a
  run): the humans won 1,700 of 20,000 games (8.5%, from 1,370 at the commit before, about six standard errors); 11%,
  13%, 6%, 7% and 5% from 3 to 7 players instead of 10%, 10%, 5%, 6% and 4%. Most of it is the centurions: the
  "Armory" had counted a destroyed centurion as a loss and went unused; now a human takes it 1.1 times a game, and
  the centurions reaching the end of the track end 1,312 games instead of 3,085. More games reach Kobol and lose
  there to a resource after the Personal Goals (4,562 instead of 3,837). A human lets 0.10 actions go a game instead
  of 0.30, and plays fewer cards as his action, the free actions beating them: "Executive Order" 3.1 times a game
  instead of 4.5, "Consolidate Power" 0.37 instead of 1.48, "Launch Scout" 0.11 instead of 0.79; "Command" 4.0
  instead of 3.5. A Mutiny Card drawn by a crisis section's choice sent fewer than 0.08 players a game to the "Brig"
  instead of 0.16; 3.26 go there a game, from 3.20, and 8.2 Mutiny Cards are drawn as before. "FTL Control" goes 1.6
  times a game instead of 1.5, its roll taking 1.76 population instead of 1.73. The raiders take 5.0 population a game
  instead of 4.6, past the noise and not traced yet: the population at 0 ended 6,727 games instead of 6,413.
- The hidden Cylons staying hidden, "Captain's Cabin", the moves and the Crisis Cards looked at (2026-12-12, on the
  same 20,000 games): the humans won 2,147 (10.7%, from 1,700, about seven standard errors); 14%, 16%, 7%, 11% and 6%
  from 3 to 7 players. The reveal rule alone won 1,982: most of the gain is the Cylons' loss. They reveal in round 4.1
  instead of 3.4, 45% of them exposed, 41% from the "Brig" and 11% for their power; 15% never reveal instead of 5%,
  and 35% go to the "Brig" while hidden instead of 20%. The revealed Cylons act less ("Cylon Fleet" 1.7 times a game
  instead of 2.3, "Caprica"'s Crisis Cards 1.3 instead of 1.7), and the humans accuse more ("Admiral's Quarters" 1.0
  times a game instead of 0.6, 3.6 players a game to the "Brig" instead of 3.3). The hidden Cylons flip 12% of the
  checks below stakes of 1 instead of 8% and 7% from 1 to 3 instead of 5%, yet those checks pass 40% and 43% instead
  of 36% and 40%: the cover they give in the checks of small stakes lasts longer. Staying hidden, a hidden Cylon had
  answered at random, and where the choice was to act or stay he stayed half the time: the Cylons let 1.3 actions a
  game go; with the turn's answer 0.08, and the humans won as many (2,073 before it). The humans' rules won 165 games
  more than the reveal rule alone (about 2.7 standard errors): spread over the locations, they take the "Engine Room"
  3.8 times a game instead of 4.2 and the "Armory" 0.9 instead of 1.1, and the centurions reaching the end of the
  track end 1,069 games instead of 1,314 (1,135 with the reveal rule alone). At Earth, at 1,000 games per player count,
  the humans won 186 of 5,000 instead of 130 (about three standard errors). In 60 traced Earth games a human named
  Politics at "Captain's Cabin" in 151 of 303 uses, then Leadership (72), Engineering (39), Piloting (28) and Tactics
  (13), the color of the use before in 19 of 254, where he had named Tactics in 416 of 459 and the same color in 331
  of 410; he takes it 5.4 times a game instead of 9.2, the color he names now drawing less than the best one did.
- The hidden Cylons' neutral actions (2026-12-12, at 400 games per player count on the seeds from 5001, 2,000 games a
  run): staying hidden, a hidden Cylon draws, looks and plays the cards whose good isn't sure rather than a plausible
  action: "Launch Scout" 0.79 times a game instead of 0.14, the "Research Lab" 0.49 instead of 0.10, "Consolidate
  Power" 0.48 instead of 0.20; "Executive Order" 0.05 instead of 0.46, "Main Batteries" and "Weapons Control" never
  instead of 0.19 and 0.17. The humans won 218 games, against 246 with the plausible action and 187 at the commit
  before the entry above, a standard error of about 20 games. On these seeds the plausible action won 12.3%, against
  10.7% on the 20,000 games: 2,000 games don't measure a change of a point.
- The "President's Office" for everyone (2026-12-12, on the same 2,000 games): its 2 Politics Skill Cards had counted
  only for the President on the move there, though anyone there draws them. A human takes it 1.17 times a game instead
  of 0.33, the "Research Lab" 0.29 instead of 0.44, the "Engine Room" 3.7 instead of 3.9, a hidden Cylon 0.15 instead
  of 0.10; the humans won 216 games instead of 218.
- The rules of 2026-12-15 and 16, at 2,000 games per player count on the seeds from 5001 (10,000 games a run, a
  standard error of about 42 games between two runs): the humans won 999 games before them (10.0%; 13%, 15%, 7%, 9% and
  6% from 3 to 7 players) and 1,197 with them all (12.0%; 15%, 17%, 9%, 11% and 8%): the recommended auto-pass toggles,
  no fighter flown straight back, a crisis's check left for a mild other section, escorts before launches, Piloting
  cards before the plain attack, and the discards' strengths (`Outcomes.discardStrength`, a human's Treachery first).
  Without the discard strengths they won 1,127, and without the crisis rule too 1,008 against 1,038 (with the launch
  limits below). Limits on unmanned launches beside a fighter in space (one only for a raider in a civilian ship's
  area, or a heavy raider with more than one heavy raider or centurion counting those on the track) cost about 90
  games and were taken out; counting a raider next to a civilian ship as well won 1,050. Now an unmanned viper launches
  0.80 times a game instead of 1.39 (the CAG's action 1.5 instead of 2.2) and escorts 1.51 times instead of 1.19;
  morale at 0 ends 1,239 games instead of 1,451, six damaged Galactica locations 857 instead of 719. The humans play
  15.6 checks a game instead of 17.3, passing 46% of those below stakes of 3 instead of 42% and 44%, with 0.3 cards
  more in each below stakes of 10. "Maximum Firepower" goes 0.48 times a game instead of 0.42: a pilot seldom holds it
  when he could attack. The launch types' order after them (an unmanned launch a Mark VII first, a pilot an assault
  raptor, then each a Mark II) won 1,183, the same within the noise.
- The Destiny cards at 6 against a check of two colors, a human's stop at what the check needs, the face up cards
  counted as they are and the Personal Goals kept short of 7 distance (2026-12-20, together, at 2,000 games per player
  count on the seeds from 5001, 10,000 games per objective): the humans won 1,234 Kobol games instead of 943 (12.3%
  from 9.4%, about 6.6 standard errors), 465 Earth games instead of 301 (about six) and 559 Ionian Nebula games instead
  of 416 (about five). At Kobol the checks of stakes 1 to 3 pass 51% instead of 47% (Earth 57% and 52%, Ionian Nebula
  53% and 49%), there are 84,943 of them instead of 92,402, and those of 3 to 10 take 5.3 cards instead of 5.6. A
  human reveals a Personal Goal 0.57 times a game instead of 0.99 (Earth 0.64 and 1.05, Ionian Nebula 0.44 and 0.93),
  and a resource at 0 after the Personal Goals ends 2,393 Kobol games instead of 2,358; the population at 0 ends 3,101
  instead of 3,459. No fallback; the Ionian Nebula runs stop in 3 and 5 three-player games on a title with nobody in
  line, a finding before the change as well.
- The Engine Room, the cards of strength 0 for their abilities, the Destiny cards at 6 for a check of four colors,
  the Cylons kept out of hopeless checks and the abilities judged by the pile a card lies on (2026-12-22, together, at
  5,000 games per player count on the seeds from 5001, 25,000 games per objective): the humans won 7,670 of 100,000
  games instead of 7,001 (7.7% from 7.0%, about 5.7 standard errors). Kobol 14.1% from 12.7% (about 4.6, every
  player count 1.2 to 1.5 points up), Earth 5.6% from 5.4% (1.2, within the noise), Ionian Nebula 6.7% from 6.2%
  (2.3) and New Caprica 4.3% from 3.8% (3.0). The "Engine Room" goes 3.1 times a game at Kobol instead of 4.2 (Earth
  1.3 and 1.7, Ionian Nebula 3.0 and 4.1, New Caprica 2.9 and 4.0). The checks of stakes 1 to 3 pass 54% at Kobol
  instead of 51% (Earth 58% and 57%, Ionian Nebula 55% and 53%, New Caprica 52% and 49%) with 0.4 cards more, most of
  them cards of 0 for their abilities, and the hidden Cylons flip 13% to 14% of the checks below stakes of 1 instead
  of 16% to 17%. Cally's "Quick Fix" had no value of its own: it discarded a card at random every time, a helping one
  as often as not. No fallback at Kobol, Earth or the Ionian Nebula, which stop one three-player game each at the
  round cap; New Caprica stops 6 games of 25,000 before and 8 after on a queued `ExecuteEvent` found invalid (after a
  discard, "Necessary Steps" or the Admiral's order to leave) and one on a `NullPointerException` with 2 fallbacks
  on `MoveFromDetentionEvent`, engine findings the change only moves to other seeds.
- The pooled scores and the first round of play rules (2026-12-25, together, at 4,000 games per player count on the
  seeds from 1, the four objectives by turns, 20,000 games a run): the humans won 2,369 games instead of 2,043 (11.8%
  from 10.2%, about five standard errors): Kobol 21.0% from 17.8%, Earth 8.7% from 6.7%, Ionian Nebula 10.7% from 8.7%,
  New Caprica 6.9% from 7.6% (6.7% and 6.8% on 5,000 more games of it each, from 20001: no change past the noise). The
  checks of stakes 1 to 3 pass 59% instead of 54% and those of 3 to 10 51% instead of 47%, with 0.6 and 0.8 cards more.
  3.1 players go to the "Brig" a game instead of 3.6, 24% of the hidden Cylons while hidden instead of 33%. Morale at 0
  ends 17% of the games instead of 22%, population at 0 51% instead of 44%: a civilian ship the raiders destroy is the
  last loss of 6,958 games instead of 5,809. Two games stopped, on engine findings the baseline's seeds missed: a queued
  `ExecuteEvent` found invalid after the order to leave New Caprica, and a `MoveFromDetentionEvent` without a legal
  answer (2 fallbacks); both are fixed since.
- The accusation threshold (`accuse`, the humans' only, 1,000 games per player count a step on the seeds from 20001):
  the humans won 12.1% at 65%, 11.9%, 12.0%, 12.2%, 12.4%, 12.3%, 12.7% at 95% and 13.0% accusing only known Cylons, a
  standard error of 0.7 points between two steps. An accusation named a Cylon 27% of the time at 65% and 33% at 95%, a
  random player being one 26% of the time. The suspicion was overconfident then: a player it gave 10% to 20% was a Cylon
  16% of the time, 30% to 50% 27%, 50% to 70% 30%, 70% to 85% 22% and 85% to 99% 19%, partly because an exposed Cylon
  reveals (40% in the last band when they never do). Hence the executions only on known Cylons.
- The second round of play rules (2026-12-25: the suspicion by what each player did, "Executive Order" for the
  fight in space, two actions before a move and one, free abilities never passed; the same 20,000 games as the round
  before): the humans won 2,638 games instead of 2,369 (13.2% from 11.8%, about four standard errors): Kobol 23.7% from
  21.0%, Earth 9.2% from 8.7%, Ionian Nebula 12.6% from 10.7%, New Caprica 7.3% from 6.9%. Population at 0 ends 44% of
  the games instead of 51%, morale at 0 19% instead of 17%. No game stopped and no answer fell back.
- The suspicion's weights (the same day) were fitted by the log-likelihood of the true Cylons over the deals still
  possible, on the evidence of 3,000 games, then moved one after the other, 5,000 games a step on the seeds from 10001.
  A hidden Cylon looks more suspect than a random human 87% of the time (65% in the round before, 71% with the first
  values), a suspicion of 50% to 70% is a Cylon 68% of the time and one of 85% to 99% 91%, and the "Admiral's Quarters"
  names a Cylon 96% of the time (34%), 45 times in 1,000 games (136). The win rate doesn't follow: 13.2% with the first
  values and with the fitted ones. Nor does a lower `accuse`: 12.5% at 95%, 12.2% at 85% and 70%, 12.0% at 60% and 11.5%
  at 50%, though 69% of the accusations at 50% name a Cylon.
- Some of the fit is the bots' own habits, so the weights stay below it: a hidden Cylon bot hardly plays an "Executive
  Order", a card on a roll or a card before a check, shows more helping cards than a human under "Investigative
  Committee" (its cover). A person may do otherwise. The Admiral's 3-distance destinations counted for him in the second
  round and don't since: a hidden Cylon picks them as often as a human.
- "Dradis Contact" went into nine in ten of the checks it suits whatever its worth: each Treachery card of strength 0 in
  a set counted `ALL_IN` (10), which is for the Treachery cards a human holds back under "At Any Cost" (fixed the same
  day; it now goes into 72%, and 54% to 61% in a quiet game).
- The third round of play rules (2026-12-26: titles, Mutiny Cards and the "Brig" for a player considered a
  Cylon (`distrust`), nukes held back early, "Preventive Policy" on population, more "Investigative Committee", no 3
  distance in the suspicion; 10,000 games, the first half of the round before's seeds): no measurable change, 1,246
  games won by the humans instead of 1,264 (12.5% from 12.6%): Kobol 22.4% from 22.8%, Earth 9.1% from 8.9%, Ionian
  Nebula 11.2% from 12.1%, New Caprica 7.1% from 6.8%. No game stopped and no answer fell back.
- `distrust` at 60%, 45% and 30% won 11.4%, 11.3% and 11.3% (2,500 games each on the seeds from 10001, 11.8% before the
  round), while the accusations at the "Admiral's Quarters" went from 102 to 320 in 1,000 games and named a Cylon 89% to
  70% of the time. A hidden Cylon holds the titles as long as before and isn't in the "Brig" longer: an accused one
  reveals.
- The hold on the nukes (`NUKE_HELD`) is the user's wish, not a gain: on the 10,000 games, all else equal, the humans
  won 12.5% with it, 12.5% with half of it and 13.8% with the second round's nuke rule, and population at 0 ended 46.0%,
  44.5% and 43.5% of the games. The 13.8% is about 2.7 standard errors, but the best of three runs and not confirmed on
  other seeds.
- The fourth round of play rules (2026-12-26: the "Brig", "Sickbay" and Mutiny Cards for the most suspect player,
  planned accusations and the planned way to a President's title from `accuse` on, accusing a trusted player counted
  against the accuser; 10,000 games, 500 per player count and objective on the seeds from 1): no measurable change,
  1,228 games won by the humans instead of 1,255 (12.3% from 12.6%, a standard error of 0.5 points): Kobol 21.3% from
  21.3%, Earth 9.0% from 10.0%, Ionian Nebula 11.4% from 11.4%, New Caprica 7.4% from 7.5%. No game stopped and no
  answer fell back.
- The same rules acting from `distrust` on won 11.7% (1,166 games, about 1.9 standard errors below the 12.6%, 1.3 below
  the 12.3%), so the user chose `accuse`. In 300 Kobol games the humans called the "Admiral's Quarters" 179 times from
  `distrust` on, 82% of them on a Cylon, and 32 times from `accuse` on, each on a Cylon (44 times, 84%, before the
  round). An accused Cylon reveals in the "Brig": 2,657 in the 10,000 games from `distrust` on, 982 from `accuse` on,
  902 before. From `accuse` on the way to the title is hardly ever planned: 6 of the 25 "Press Room" actions and none
  of the 9 "Administration" actions in the 300 games.
- The fifth round of play rules (2026-12-29: the suspicion after the Sleeper Agent phase, "The Search for Home",
  "Captain's Cabin", `Flights`, "Scientific Research", the Destiny cards by their deck, the hidden Cylons' cards, the
  orders out of "Sickbay"; "Steady" on both sides with the options recommended for a practice game, the 7-player games
  with their Cylon Leader; 10,000 games a run, 500 per player count and objective on the seeds from 1, a standard error
  of 0.3 to 0.5 points). The humans won 22.1% before it, and with one rule alone:

| Rule | Humans won | Change |
|---|---|---|
| `Flights`, the plan | 23.3% | +1.1 ± 0.5 (Kobol +4.3 ± 1.1, New Caprica -1.4 ± 1.0) |
| Orders out of "Sickbay" | 23.1% | +1.0 ± 0.3 |
| "Scientific Research" with Engineering to follow | 22.5% | +0.4 ± 0.3 |
| `sleeperPress` | 22.2% | +0.1 ± 0.4 |
| `Flights`, the pilots' civilian ship | 21.9% | -0.3 ± 0.5 |
| The Destiny cards at their deck's mean | 21.4% | -0.8 ± 0.5 |
| The hidden Cylons' cards | 20.0% | -2.1 ± 0.4 |
| "The Search for Home" (2,500 Earth games) | 21.1% from 17.0% | +4.0 ± 1.0 |
| "Captain's Cabin" (2,500 Earth games) | 17.8% from 17.0% | +0.8 ± 0.9 |

- The fifth round's rules together, on 20,000 games (the seeds from 501 too): 21.6% from 22.4% (-0.8 ± 0.35), Kobol
  27.8% from 29.7%, Earth 21.0% from 17.2%, Ionian Nebula 19.5% from 21.7%, New Caprica 18.2% from 21.1%. Without the
  hidden Cylons' cards the humans won 24.4% (+2.0 ± 0.4), most of it at Earth (23.9%): Kobol 30.7%, Ionian Nebula 22.2%
  and New Caprica 20.9% are within the noise, so what `Flights` won alone at Kobol may be partly luck. With the default
  options (10,000 games): 12.8% from 12.9%, Kobol 19.1% from 22.0%, Earth 13.7% from 10.4%, Ionian Nebula 11.7%
  from 11.9%, New Caprica 6.6% from 7.5%. No game stopped and no answer fell back.
- What they changed in the play (the seeds from 501): a hidden Cylon's cards against the checks 6.2 a game instead of
  4.7, those that help 2.3 instead of 7.8, and 48% of the checks pass instead of 54%; 5.6 cards go into a check instead
  of 5.8, and a passed one has 1.3 points less to spare. The vipers escort 4.4 times instead of 3.9 and launch 4.2 times
  instead of 3.4: fewer games end on the population and more on Galactica's sixth damage. An
  "Executive Order" takes a player out of "Sickbay" in every other game (one in 21), and "Scientific Research" is played
  1.5 times instead of 2.5. At Earth "The Search for Home" is passed in 62% of the games instead of 12%, and "Captain's
  Cabin" used 3.9 times instead of 6.7, as the hands are seldom small.
- The values were picked on 5,000 games each on the seeds from 10001, none past the noise but the Cylons' cards: a plan
  at 0.4 of its worth launched less than before; a margin of 2 or 4 above a check's difficulty won no more than none and
  wasted more cards; a `sleeperPress` of 2.5 won 0.8 less, a `HURT` of 1 changed little, and "Captain's Cabin" at 2 for
  an empty hand was used twice as often for 1.0 less at Earth.
- What the search found and fixed besides: a fighter shields the civilian ships beside it (`Board`), "Main Batteries"
  hits only raiders, a jump puts the Cylon ships off rather than destroying them, the final jump weighs a roll that may
  take the last population, the humans still to play follow a human's lead into a check, and a chosen "Bait" or "Dradis
  Contact" discard pays for its Mutiny Card.
- The talk (2026-12-30; "Steady" on both sides with the options recommended for a practice game, the 7-player games with
  their Cylon Leader; 20,000 games a run, 1,000 per player count and objective on the seeds from 1, compared as pairs):
  the humans won 23.6% instead of 21.6% (+1.9 ± 0.4). Each run adds one line, or something the bots make of the lines,
  to the run before:

| Added | Humans won | Against silence | Step |
|---|---|---|---|
| Fixes of the silent play | 21.9% | +0.3 ± 0.3 | +0.3 ± 0.3 |
| `Solo`, and `Offer` for it | 22.0% | +0.4 ± 0.3 | +0.1 ± 0.3 |
| `Pledge` | 22.9% | +1.3 ± 0.3 | +0.9 ± 0.3 |
| `Save`: we can't pass this | 23.2% | +1.6 ± 0.3 | +0.3 ± 0.2 |
| `Save`: failing this costs little | 23.5% | +1.8 ± 0.4 | +0.3 ± 0.3 |
| The words as evidence (`Suspicion.Words`) | 23.5% | +1.8 ± 0.4 | 0.0 ± 0.3 |
| The hidden Cylons' lies about checks | 23.2% | +1.5 ± 0.3 | -0.3 ± 0.2 |
| `OrderRequest` | 24.1% | +2.5 ± 0.4 | +1.0 ± 0.3 |
| `RollRequest`, and `Offer` for it | 23.9% | +2.3 ± 0.4 | -0.2 ± 0.1 |
| `Claim` | 23.9% | +2.2 ± 0.4 | -0.1 ± 0.1 |
| `Denial` | 23.9% | +2.2 ± 0.4 | 0.0 ± 0.0 |
| `Playing` | 23.6% | +1.9 ± 0.4 | -0.3 ± 0.3 |

- On seeds that nothing was tuned on (from 20001, 20,000 games each) the same code won 4,709 games with all lines and
  4,450 in silence: +1.3 ± 0.4, where the ladder's seeds give the talk alone, without the fixes, +1.7 ± 0.4. New Caprica
  (+4.0 ± 0.7) and 3 and 4 players (+1.9 ± 0.8, +3.5 ± 0.9) gain there too, the rest stays within the noise.
- By objective the talk won 29.3% at Kobol from 27.8%, 21.7% at Earth from 21.0%, 20.1% at the Ionian Nebula from 19.5%
  and 23.2% at New Caprica from 18.2%, most of that with the orders asked for; from 3 to 7 players 24.6%, 34.4%, 17.1%,
  25.4% and 16.3%, from 21.9%, 30.3%, 15.7%, 24.1% and 16.3%. No game stopped and no answer fell back.
- What it changes in the play, against the fixed silent one: 53% of the checks pass instead of 47%, the humans win 49%
  of the stakes of the checks they want to pass instead of 45%, 64% of their cards change nothing instead of 67%, and
  the hidden Cylons flip 3.7% of the checks instead of 6.3%. The humans play 7.0 "Executive Orders" a game instead of
  5.6, and go to the "President's Office" 2.0 times instead of 1.1. They say 69 lines a game (27 pledges, 17 asks for an
  order, 12 times the cards they play), the hidden Cylons 4, 3 of them the cards they play.
- What came of the words, a game: 2.9 of the humans' 4.7 solos had their cards there, and 94% of those checks passed;
  1.6 asked for a card nobody played. They put in all they promised in 89% of their pledges, and did what they promised
  with 99% of the 4.8 "Executive Orders" that went to one who asked. Hidden Cylons name their cards falsely in 7 of 10
  cases, and hardly ever get the order they ask for (154 of 12,355 asks in 20,000 games with the default options).
- With the default options the talk won 14.3% instead of 13.4% (+0.9 ± 0.3 on 20,000 games): Kobol 21.5% both ways,
  Earth 13.9% from 13.4%, Ionian Nebula 12.7% from 12.2%, New Caprica 9.0% from 6.5%. The tables of `bot-report.md` are
  of these games.
- The ask for a card before a check (`CardAsk`, 2026-12-31; 5,000 games a run, 250 per player count and objective on the
  seeds from 30001, the practice options) won the humans 25.0% instead of 24.6% (+0.4 ± 0.2): Earth +0.7 ± 0.3, the
  other objectives within the noise. Bots ask 1.4 times a game, and 0.2 times somebody then says that he plays the card.
  What they answer people doesn't come up between bots.
- Seeing the Cylons better wins the humans no games: with `Playing` more checks pass (53.2% from 52.8%) and fewer are
  flipped (3.7% from 4.2%), but the exposed Cylons reveal in round 3.8 instead of 4.0, and a revealed one does more harm
  than a hidden one. On the seeds from 10001 the words as evidence cost 0.5 ± 0.3 points, and in a trial of 500 games
  humans who knew every Cylon won 7.6 ± 2.1 less. The words are weighed all the same, as the user wants them to be.
- The values were picked in labs, which play the same check or turn on from the same state with one value changed and
  compare what it leaves the humans. The talk is worth 0.20 ± 0.01 resources a check (65,000 checks; 0.5 at 10 to 20
  resources at stake, 2.6 above), an ask for an order 0.05 ± 0.01 a turn (6,900 turns), one for "Strategic Planning"
  nothing measurable. Most values lie on a plateau: `hopeless` from 0 to 0.4, `sure` to 0.99, `spare` to 0.995, `enough`
  from 0.35, asks from 0.5 to 2, a `counts` of 2 to 4 and an `orders.word` of 0 to 2 changed little or nothing.
- The first row of the table is what the work on the talk fixed in the silent play: a full hand no longer gives away its
  strong cards for free (`Outcomes.cost`), the odds count no Destiny cards after "Guts and Initiative" and no revealed
  card that left the check, and know how many cards a player may put in (`CheckLimit`), and an "Executive Order" reckons
  with what the target's sheet keeps him from (`barred`), a location that works once a turn (`onceATurn`) and a "Hangar
  Deck" without a fighter left (`launches`).
- The presets (2026-12-30, with the options recommended for a practice game, 5,000 or 10,000 games a run, compared as
  pairs with "Steady" on both sides): the practice lobby's mix of "Steady", "Bold" and "Wary" plays like "Steady" alone
  (22.7%, -0.1 ± 0.5). With "Wary" on both sides the humans win 2.7 ± 0.7 more, 1.9 ± 0.5 of it from its Cylons, who
  sabotage less and reveal later; with "Bold" 2.0 ± 0.7 less. As humans they come close to "Steady": "Wary" +1.3 ± 0.5
  and on fresh seeds +0.4 ± 0.5, "Bold" -0.8 ± 0.5. The talk costs none of them anything against their own silence: the
  mix +0.8 ± 0.5, "Bold" +0.3 ± 0.7, "Wary" +1.4 ± 0.7. "Rookie" (`slips` 0.4) loses to "Steady" on either side: its
  humans win 3.8% against "Steady" Cylons (1.4% in silence), and "Steady" humans 36.5% against its Cylons (35.3%).
- The Cylons ("Steady" on both sides, the 20,000 games of 2026-12-12): 85% of the hidden Cylons reveal, in round 4.1
  on average: 45% of them exposed, 41% from the "Brig" (after a round there, accused, or with no way out), 11% for
  their power and 3% at their execution; 35% go to the "Brig" while hidden. They flip up to 12% of the checks, help
  included.
- The decisions: the default policy answers 0.4% of them (1,900 of 493,016); a bot answers in 0.05 ms at the median,
  0.76 ms at the 99th percentile.

## Backend

The bots are users (`app_user.bot`, six of each preset, `V23`) who hold seats like anyone: the host seats one in his
lobby or a vacant seat (`addBot`), removes it (`removeBot`), and a player may leave his seat to one (`leave {toBot}`). A
game needs a person: its start, and it is abandoned once no person holds a seat. The bots never vote and don't count
among the voters, and no vote vacates a bot's seat. A bot user has the recommended auto-pass toggles
(`PassModes.RECOMMENDED`, `V36`, `V46` and `V67`; `BotSeatsTest` holds the migrations to them), which its seats copy
as a person's do.

`BotDriver` plays them (see [Backend](backend.md)): each `GameAdvanced` queues a task for the bot seats it names (the
asked ones, and a Cylon Leader holding Motive Cards, who may reveal one at any time). The task takes the seat's view
(`GameSessions.botView`: the projection, its token, and the log since the memory's sequence) and folds it into the
seat's memory. The memory is kept per game and seat, whoever holds it, and folded anew from 0 on a miss, an undo or a
restore: the view's `epoch` changes whenever stored entries were replaced. The bot thinks off the game's lock and
answers at once with the token it was given: the table plays the answers one log line at a time, each for as long as
what it tells takes ([frontend-table.md](frontend-table.md)), so it shows nothing of how long the bot thought. Before a
bot answers, the bots of its table talk about what there is to talk about ([Talk](#talk)), also where only people are
asked and after a person's line; the bots of a table think one at a time, so each has heard the others. What a bot says
of its answer goes into the chat before the answer goes in. Before a check they give their cards after the people, who
may still say something until then. The seat's tuning is its preset's, jittered by the game's seed and the seat; its
randomness is `Bot.random(seed, seat, playedSize)`, so a bot answers a position the same way after a restart. A stale
token drops the answer (the game moved on, and the task runs again if it was asked meanwhile); any other refusal is a
bug, logged, and the first listed answer plays instead. The sweep wakes the bot seats a running game waits for without a
task, as after a restart.

## Frontend

A bot's seat is marked as one (`SeatState` `bot`), and the waiting line names the bot. The lobby's host seats bots in
the free seats and removes them; at the table he gives a vacant seat to a bot and removes one, and a player leaves his
seat to a bot (`table/session/BotMenu`). The last person's leave, and the host's hand-over or ban of him, warn that the game is abandoned. "Practice vs
bots" on the play page opens a lobby of the user and a "Steady", a "Bold" and a "Wary" bot (`POST /api/practice`), and the sandbox's "Let the bot
answer" answers its asked seat once through the standard bot at the default preset and shows its policy and reason: the
tool to look at a policy in a set-up position.

The bots' lines stand in the chat, each once the table has played what came before it, and a player may hide them. A
person says a line by typing it, which the chat completes, through the chat's quick lines, which ask the bots too, with
an answer under a bot's line, or as he confirms his cards for a skill check; the lines the bots understood are marked as
such ([frontend-table.md](frontend-table.md)).

## Decisions

What the bots plan and the talk's plan decided (both are done and deleted; roadmap J keeps what is left):

1. Bots live in `core` (`bot/`), and the backend only drives them: the arena measures them without Spring, and `core`
   stays without libraries.
2. A bot reads only its seat's projection, its viewer's log (`ArchitectureTest`) and the text of the chat, so it is fair
   to the table and to the seat's next holder.
3. Bots answer only with the listed answers, through `GameSessions.submit`/`choose` with the state token, the event
   written by the codec as a client's. The journal can't tell a bot from a person: no fact, event or `FORMAT_VERSION`
   came with them.
4. Heuristics, no search: one-step scores with closed-form odds and a memory folded from the log. The arena shows them
   falling short on the human side (see "Arena"), so search with determinization over the hidden cards is the next
   step (roadmap J).
5. The effects come from the engine: `EffectTable` is measured through the real processors and locked by a test,
   never a second copy of the card text.
6. A bot's randomness is its own, seeded from the game, the seat and the journal's size; never `Game.randomness()`.
7. A bot is an `app_user` with a preset, six per preset (`V23`). Each bot seat is a different bot user, so the seats,
   their history and the results need nothing new. Bot users skip `GameLimit`, aren't listed among the users, never
   vote and don't count among the voters.
8. The host controls every bot: he seats and removes them, in his lobby and in a running game's vacant seats. A seated
   player may hand his own seat to a bot as he leaves, the only bot command of anyone else. Nobody takes a bot's seat
   until the host removes the bot.
9. A game starts with a person, and a running game with no person seated is abandoned at once, as a passed ABANDON
   vote would abandon it; whoever is about to empty the last person's seat is warned first. Only the arena plays bots
   alone.
10. The bots answer as fast as they think, and the table paces what they did: a line shows for as long as what it tells
    takes, so its timing tells nothing of what the bot thought. The bots leave no gap between their answers, so a person
    playing a Cylon Leader reveals a Motive Card only while the game waits for a person: a requirement met only between
    two bot answers passes unseen. Before a check they answer after the people the game asks with them, who can still
    say what they plan.
11. A bot never stalls a game: a refused answer falls back to the first listed answer, and the sweep wakes any game
    that waits for a bot without a task.
12. Presets only, no difficulty levels: "Steady" (the default), "Bold", "Wary", and "Rookie" for new players.
13. The bots talk in the chat and nowhere else: lines of a fixed wording, which people can say too, read and counted
    alike whoever says them. No back channel, and no pause, question or event for it: they speak in the time the game
    takes anyway.
14. A bot's name carries its preset ("Steady Bot 1"), so the table sees how each one plays.
15. Practice games are games like any other: they count toward the user's 8 games, show in the players' pages and
    results, and can be the site's last game. Only the play page tells them apart (`game_bundle.practice`), and its all
    games hide them unless asked.
16. Human bots never lie. A hidden Cylon lies from the start of the game, about every second time where 2 resources or
    more are at stake, and only where the lie is worth the suspicion it brings. The cards he puts in against a check he
    calls something else every time: every bot says which cards it puts in, so silence would tell on him.
17. The first word that a player passes a check alone stands, a person's before a bot's. Keeping out for it, or because
    somebody said that the cards are better saved, is never held against anyone. "Let's save our cards" is advice.
18. A bot says of others only what it saw, and whom it suspects only when a person asks. Only a look of its own is
    certain to it.
19. An ask for an "Executive Order" adds to the giver's own estimate and never replaces it: taking the askers' word for
    what their actions are worth cost the humans 5.0 ± 2.1 points in 500 games. So the line carries no worth, and an ask
    counts the same from whoever is trusted alike.
20. A Cylon Leader's bot is silent. What a person says in that seat counts by how far he is trusted.
21. What was said before an undo stays in the chat and counts no more. A promise binds who made it, not who takes over
    his seat.
22. A line's place in the journal stays on the server, since it would tell how many secret entries a player wasn't
    shown: each viewer gets its place in his own log.
23. The lines' wording lives in `core`, as the bots read it back: the one exception to the wording in
    `frontend/src/labels/`.
24. The bots answer people's questions, not each other's: what a bot has to say it says without being asked. An answer
    gives no reason, and "I won't" leaves open whether he can't or doesn't want to.
